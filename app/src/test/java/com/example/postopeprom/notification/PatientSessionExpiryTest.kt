package com.example.postopeprom.notification

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.lifecycle.ViewModelStore
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.StudyDiscontinuationOutcome
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PatientSessionExpiryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val sid = "ePROM-001"
    private val t0 = 1_800_000_000_000L
    private val end = t0 + 74 * 3_600_000L
    // 72h를 놓치면 80h 보충(±2h)이 생겨 연결이 T0+82h까지 이어집니다(2026-11-17).
    private val makeupEnd = t0 + 82 * 3_600_000L
    private var now = t0
    private fun synchronizer() = PatientReminderSynchronizer(context, db) { now }
    private fun expiryAlarms() = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
        .scheduledAlarms.filter {
            shadowOf(it.operation).savedIntent.getIntExtra(AssessmentReminderReceiver.EXTRA_OPTION_INDEX, -1) ==
                NotificationScheduler.SESSION_EXPIRED_OPTION_INDEX
        }

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }
    @After fun tearDown() = db.close()

    private suspend fun seed(id: String = sid, start: Long = t0) {
        repo.enrollPatient(id, if (id == sid) "99999999" else "88888888", start - 1000, true, 1380, 420)
        repo.recordOnboarding(id, 0, start)
        repo.activatePostoperative(id, start, start)
        repo.lockPatientSession(id, start)
    }
    private suspend fun expire(id: String = sid) = AssessmentReminderReceiver().handleReminder(
        context, id, 72, NotificationScheduler.SESSION_EXPIRED_OPTION_INDEX, end + 1, db, now
    )

    @Test fun final_callback_remains_when_last_survey_is_unsubmitted_and_reminders_disabled() = runBlocking {
        seed()
        db.assessmentDao().listAssessmentsForStudy(sid).forEach {
            if (it.targetHour != 72) db.assessmentDao().update(it.copy(patientFinalized = true))
        }
        val slot = db.patientReminderSlotDao().get(sid, 72)!!
        db.patientReminderSlotDao().upsert(slot.copy(reminderEnabled = false))
        assertTrue(synchronizer().syncForStudy(sid))
        assertEquals(1, expiryAlarms().size)
        assertEquals(end + 1, expiryAlarms().single().triggerAtTime)
        assertNull(expiryAlarms().single().alarmClockInfo)
        NotificationScheduler(context).cancelAllReminderOptionsForHour(sid, 72)
        assertEquals(1, expiryAlarms().size)
    }

    @Test fun callback_releases_session_without_withdrawal_or_modifying_answers() = runBlocking {
        seed()
        val a = db.assessmentDao().getByStudyAndHour(sid, 4)!!
        val response = PromResponseEntity(assessmentId = a.assessmentId, freeText = null, painRestNrs = 2)
        db.promResponseDao().upsert(response)
        val beforePatient = repo.getPatient(sid)
        val beforeRows = db.assessmentDao().listAssessmentsForStudy(sid)
        now = end + 1
        expire()
        assertEquals("72h를 놓쳐 80h 보충이 남음", sid, repo.getLockedStudyId())
        assertNotNull(db.assessmentDao().getByStudyAndHour(sid, 80))
        assertEquals(makeupEnd + 1, expiryAlarms().single().triggerAtTime)
        now = makeupEnd + 1
        expire()
        assertNull(repo.getLockedStudyId())
        assertEquals(beforePatient, repo.getPatient(sid))
        assertEquals(beforeRows, db.assessmentDao().listAssessmentsForStudy(sid).filter { it.targetHour != 80 })
        assertEquals(response, db.promResponseDao().getByAssessmentId(a.assessmentId))
        assertTrue(db.notificationJobDao().listAll().none { it.assessmentId != "$sid-80" })
        assertTrue(db.feasibilityEventDao().listAllFollowUp().isEmpty())
        assertTrue(expiryAlarms().isEmpty())
    }

    @Test fun exact_window_boundary_stays_open_and_early_callback_reschedules() = runBlocking {
        seed()
        now = end
        expire()
        assertEquals(sid, repo.getLockedStudyId())
        assertEquals(end + 1, expiryAlarms().single().triggerAtTime)
        now++
        expire()
        assertEquals(sid, repo.getLockedStudyId())
        assertEquals(makeupEnd + 1, expiryAlarms().single().triggerAtTime)
        now = makeupEnd
        expire()
        assertEquals(sid, repo.getLockedStudyId())
        now++
        expire()
        assertNull(repo.getLockedStudyId())
    }

    @Test fun stale_callback_cannot_release_another_patient() = runBlocking {
        seed()
        now = end + 1
        seed("ePROM-002", now)
        expire()
        assertEquals("ePROM-002", repo.getLockedStudyId())
        assertFalse(repo.releasePatientLockIfObservationFinished(now, sid))
        assertEquals("ePROM-002", repo.getLockedStudyId())
    }

    @Test fun boot_or_clock_resync_releases_expired_session() = runBlocking {
        seed()
        now = end + 1
        assertTrue(synchronizer().syncLockedPatient())
        assertEquals("80h 보충 전에는 유지", sid, repo.getLockedStudyId())
        now = makeupEnd + 1
        assertTrue(synchronizer().syncLockedPatient())
        assertNull(repo.getLockedStudyId())
        assertFalse(repo.getPatient(sid)!!.isWithdrawn)
    }

    @Test fun stale_discontinuation_confirmation_cannot_create_a_withdrawal_after_final_window() = runBlocking {
        seed()
        now = makeupEnd + 1
        val before = repo.getPatient(sid)
        assertEquals(StudyDiscontinuationOutcome.ObservationFinished, repo.confirmStudyDiscontinuation(
            sid, StudyDiscontinuationReason.Discharge, now, 72, List(15) { 8 }
        ))
        assertNull(repo.getLockedStudyId())
        assertEquals(before, repo.getPatient(sid))
        assertFalse(db.assessmentDao().getByStudyAndHour(sid, 72)!!.preDischargeQorRescue)
        assertTrue(db.feasibilityEventDao().listAllFollowUp().isEmpty())
    }

    @Test
    @Config(shadows = [NotificationSchedulerTest.DeniedExactAlarms::class])
    fun denied_expiry_alarm_is_reported_and_does_not_end_session_early() = runBlocking {
        seed()
        db.assessmentDao().listAssessmentsForStudy(sid).forEach {
            if (it.targetHour != 72) db.assessmentDao().update(it.copy(patientFinalized = true))
        }
        assertFalse(synchronizer().syncForStudy(sid))
        assertEquals(sid, repo.getLockedStudyId())
        assertTrue(expiryAlarms().isEmpty())
        assertTrue(db.notificationJobDao().listAll().any { it.eventType == "exact_alarm_unavailable" })
    }

    private suspend fun completeDraft(hour: Int): String {
        val a = db.assessmentDao().getByStudyAndHour(sid, hour)!!
        repo.savePromResponseIfStillOpen(PromResponseEntity(
            assessmentId = a.assessmentId, freeText = null, isDraft = true,
            painRestNrs = 2, painMovementNrs = 3, nauseaScore = 0, sedationScore = 0,
            dizzinessScore = 0, vomitingAnswered = true, bowelGasAnswered = true,
            qor15Breathing = 8, qor15Eating = 8, qor15Resting = 8, qor15Sleeping = 8,
            qor15Hygiene = 8, qor15Communication = 8, qor15Support = 8, qor15Work = 8,
            qor15EmotionControl = 8, qor15Happiness = 8, qor15ModeratePain = 8,
            qor15SeverePain = 8, qor15NauseaVomiting = 8, qor15Anxiety = 8, qor15Sadness = 8
        ))
        return a.assessmentId
    }

    @Test fun last_regular_submission_releases_immediately_even_if_earlier_surveys_were_missed() = runBlocking {
        seed()
        val id = completeDraft(72)
        now = t0 + 71 * 3_600_000L
        assertTrue(synchronizer().syncForStudy(sid))
        assertTrue(repo.commitFinalProm(id, now, 1000))
        assertNull(repo.getLockedStudyId())
        val saved = db.promResponseDao().getByAssessmentId(id)!!
        assertFalse(saved.isDraft)
        assertTrue(db.assessmentDao().getById(id)!!.patientFinalized)
        assertFalse(repo.getPatient(sid)!!.isWithdrawn)
        assertTrue(db.feasibilityEventDao().listAllFollowUp().isEmpty())
        assertTrue(repo.commitFinalProm(id, now + 1, 2000))
        assertEquals(saved, db.promResponseDao().getByAssessmentId(id))
        assertTrue(synchronizer().syncForStudy(sid))
        assertTrue(expiryAlarms().isEmpty())
        repo.lockPatientSession(sid, now)
        assertNull(repo.getLockedStudyId())
        assertTrue(repo.listRelinkCandidates(null).none { it.studyId == sid })
    }

    @Test fun earlier_submission_or_incomplete_last_submission_does_not_release() = runBlocking {
        seed()
        val earlier = completeDraft(48)
        assertTrue(repo.commitFinalProm(earlier, t0 + 48 * 3_600_000L, null))
        assertEquals(sid, repo.getLockedStudyId())
        val last = completeDraft(72)
        val draft = db.promResponseDao().getByAssessmentId(last)!!
        db.promResponseDao().upsert(draft.copy(qor15Sadness = null))
        assertFalse(repo.commitFinalProm(last, t0 + 72 * 3_600_000L, null))
        assertEquals(sid, repo.getLockedStudyId())
    }

    @Test fun session_write_failure_rolls_back_last_submission() = runBlocking {
        seed()
        val id = completeDraft(72)
        val before = db.promResponseDao().getByAssessmentId(id)
        db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER fail_unlock BEFORE INSERT ON app_session
            WHEN NEW.is_patient_locked = 0 BEGIN SELECT RAISE(ABORT, 'injected unlock failure'); END""")
        try {
            repo.commitFinalProm(id, t0 + 72 * 3_600_000L, null)
            fail("must roll back")
        } catch (_: android.database.sqlite.SQLiteException) { }
        assertEquals(before, db.promResponseDao().getByAssessmentId(id))
        assertFalse(db.assessmentDao().getById(id)!!.patientFinalized)
        assertEquals(sid, repo.getLockedStudyId())
    }

    @Test fun background_release_is_reflected_in_the_open_staff_screen() = verifyOpenScreenRelease(false)

    @Test fun last_submission_release_is_reflected_in_the_open_staff_screen() = verifyOpenScreenRelease(true)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun verifyOpenScreenRelease(finalSubmission: Boolean) = runTest {
        db.close()
        val dispatcher = StandardTestDispatcher(testScheduler)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().setQueryCoroutineContext(dispatcher).build()
        repo = PostOpRepository(db)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            now = System.currentTimeMillis()
            seed(start = if (finalSubmission) now - 71 * 3_600_000L else now)
            val vm = MainViewModel(repo, db, NotificationScheduler(context), synchronizer())
            store.put("expiry-test", vm)
            advanceUntilIdle()
            assertEquals(sid, vm.uiState.value.lockedStudyId)
            if (finalSubmission) {
                assertTrue(repo.commitFinalProm(completeDraft(72), now, null))
            } else {
                val patient = repo.getPatient(sid)!!
                db.patientDao().update(patient.copy(surgeryEndTimeEpochMs = now - 83 * 3_600_000L))
                assertTrue(repo.releasePatientLockIfObservationFinished(System.currentTimeMillis(), sid))
            }
            advanceUntilIdle()
            assertEquals("", vm.uiState.value.lockedStudyId)
            assertFalse(vm.uiState.value.patientLoggedIn)
            assertNull(vm.uiState.value.adminPatientSummary)
            assertFalse(repo.getPatient(sid)!!.isWithdrawn)
            // WP-3: 환자 화면은 종료 안내를 보이고, 직원이 PIN으로 돌려받으면 지웁니다.
            assertTrue(vm.uiState.value.patientSessionFinished)
            assertTrue(vm.verifyAdminPin("1234"))
            assertFalse(vm.uiState.value.patientSessionFinished)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }
}
