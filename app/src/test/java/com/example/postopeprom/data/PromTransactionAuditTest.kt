package com.example.postopeprom.data

import androidx.room.Room
import androidx.room.withTransaction
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.*
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.StudyDiscontinuationReason
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PromTransactionAuditTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val now = 1_800_000_000_000L
    private val sid = "ePROM-001"

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }

    @After fun tearDown() = db.close()

    private suspend fun seed(hour: Int = 4): PromResponseEntity {
        repo.enrollPatient(sid, "99999999", now - 1000, false, 1380, 420)
        repo.recordSelfEfficacy(sid, 3, now - 900)
        val a = AssessmentEntity("$sid-$hour", sid, hour, now)
        if (hour == 0) db.assessmentDao().deleteByStudyId(sid)
        db.assessmentDao().upsertAll(listOf(a))
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        val response = PromResponseEntity(
            assessmentId = a.assessmentId, freeText = null, isDraft = true,
            painRestNrs = 2, painMovementNrs = 3, nauseaScore = 0, sedationScore = 0,
            dizzinessScore = 0, vomitingAnswered = true, bowelGasAnswered = true,
            qor15Breathing = 8, qor15Eating = 8, qor15Resting = 8, qor15Sleeping = 8,
            qor15Hygiene = 8, qor15Communication = 8, qor15Support = 8, qor15Work = 8,
            qor15EmotionControl = 8, qor15Happiness = 8, qor15ModeratePain = 8,
            qor15SeverePain = 8, qor15NauseaVomiting = 8, qor15Anxiety = 8, qor15Sadness = 8,
            formOpenedAtEpochMs = now - 1000
        )
        db.promResponseDao().upsert(response)
        return response
    }

    @Test fun exception_between_writes_rolls_back_both_rows() = runBlocking {
        val draft = seed()
        val before = db.assessmentDao().getById(draft.assessmentId)
        repo.commitFinalPromBeforeAssessmentUpdate = { error("injected failure") }
        try {
            repo.commitFinalProm(draft.assessmentId, now, 700)
            fail("must throw")
        } catch (e: IllegalStateException) {
            assertEquals("injected failure", e.message)
        }
        assertEquals(draft, db.promResponseDao().getByAssessmentId(draft.assessmentId))
        assertEquals(before, db.assessmentDao().getById(draft.assessmentId))
    }

    @Test fun concurrent_submit_is_idempotent_and_stale_autosave_cannot_overwrite_it() = runBlocking {
        val draft = seed()
        val ready = CompletableDeferred<Unit>()
        val results = (0..1).map { i -> async(Dispatchers.Default) {
            ready.await()
            repo.commitFinalProm(draft.assessmentId, now + i, 700L + i)
        } }
        ready.complete(Unit)
        assertTrue(results.awaitAll().all { it })
        val final = db.promResponseDao().getByAssessmentId(draft.assessmentId)!!
        val assessment = db.assessmentDao().getById(draft.assessmentId)!!
        assertFalse(final.isDraft)
        assertTrue(assessment.patientFinalized)
        assertEquals(final.submittedAtEpochMs, assessment.firstSubmittedAtEpochMs)
        assertEquals(final.submittedAtEpochMs, assessment.actualTimeEpochMs)
        assertFalse(repo.savePromResponseIfStillOpen(draft.copy(painRestNrs = 9)))
        assertTrue(repo.commitFinalProm(draft.assessmentId, now + 999, 999))
        assertEquals(final, db.promResponseDao().getByAssessmentId(draft.assessmentId))
        assertEquals(assessment, db.assessmentDao().getById(draft.assessmentId))
    }

    @Test fun missing_answers_wrong_lock_expired_window_and_rescue_are_rejected() = runBlocking {
        val draft = seed(24)
        for (incomplete in listOf(draft.copy(painRestNrs = null), draft.copy(vomitingAnswered = false),
            draft.copy(bowelGasAnswered = false), draft.copy(qor15Sadness = null))) {
            db.promResponseDao().upsert(incomplete)
            assertFalse(repo.commitFinalProm(draft.assessmentId, now, null))
            assertEquals(incomplete, db.promResponseDao().getByAssessmentId(draft.assessmentId))
        }
        db.promResponseDao().upsert(draft)
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = "ePROM-002", isPatientLocked = true))
        assertFalse(repo.commitFinalProm(draft.assessmentId, now, null))
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        assertFalse(repo.commitFinalProm(draft.assessmentId, now + 3_600_001, null))
        val a = db.assessmentDao().getById(draft.assessmentId)!!
        db.assessmentDao().update(a.copy(preDischargeQorRescue = true, qorRescueSubmittedAtEpochMs = now))
        assertFalse(repo.commitFinalProm(draft.assessmentId, now, null))
        assertEquals(draft, db.promResponseDao().getByAssessmentId(draft.assessmentId))
    }

    @Test fun preop_requires_self_efficacy_but_not_bowel_answer_or_session_lock() = runBlocking {
        val draft = seed(0).copy(bowelGasAnswered = false)
        db.promResponseDao().upsert(draft)
        db.sessionDao().upsertAppSession(AppSessionEntity())
        val patient = repo.getPatient(sid)!!
        for (score in listOf(null, 0, 6)) {
            db.patientDao().update(patient.copy(digitalSelfEfficacy1to5 = score))
            assertFalse(repo.commitFinalProm(draft.assessmentId, now, null))
        }
        db.patientDao().update(patient.copy(digitalSelfEfficacy1to5 = 3))
        assertTrue(repo.commitFinalProm(draft.assessmentId, now, null))
    }

    @Test fun withdrawn_preop_cannot_be_finalized_after_session_is_cleared() = runBlocking {
        val draft = seed(0)
        assertEquals(StudyDiscontinuationOutcome.Completed, repo.confirmStudyDiscontinuation(
            sid, StudyDiscontinuationReason.PatientRequest, now, null, null
        ))
        assertFalse(repo.commitFinalProm(draft.assessmentId, now, null))
    }

    @Test fun export_snapshot_rejects_broken_final_pair_but_accepts_rescue() = runBlocking {
        val draft = seed(24)
        val a = db.assessmentDao().getById(draft.assessmentId)!!
        db.assessmentDao().update(a.copy(patientFinalized = true))
        try {
            repo.loadAnalysisExportSnapshot("test")
            fail("broken final pair must block export")
        } catch (e: IllegalStateException) { assertTrue(e.message!!.contains("INV-1")) }
        db.assessmentDao().update(a.copy(preDischargeQorRescue = true, qorRescueSubmittedAtEpochMs = now))
        db.promResponseDao().upsert(draft.copy(isDraft = false, submittedAtEpochMs = now))
        assertTrue(repo.loadAnalysisExportSnapshot("test").rows.any { it.assessment.preDischargeQorRescue })
    }

    @Test fun concurrent_registration_has_one_winner() = runBlocking {
        val start = CompletableDeferred<Unit>()
        val results = (1..2).map { i -> async(Dispatchers.Default) {
            start.await()
            try {
                repo.enrollPatient("ePROM-00$i", "99999999", now, false, 0, 0)
                true
            } catch (_: DuplicateRegistrationException) { false }
        } }
        start.complete(Unit)
        assertEquals(1, results.awaitAll().count { it })
        assertEquals(1, db.patientDao().listAll().size)
        assertEquals(1, db.sessionDao().listAllPolicyHistory().size)
    }

    @Test fun registration_rolls_back_if_baseline_insert_fails() = runBlocking {
        db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER fail_baseline BEFORE INSERT ON assessments
            BEGIN SELECT RAISE(ABORT, 'injected baseline failure'); END""")
        try {
            repo.enrollPatient(sid, "99999999", now, false, 0, 0)
            fail("must throw")
        } catch (_: android.database.sqlite.SQLiteException) { }
        assertNull(repo.getPatient(sid))
        assertTrue(db.sessionDao().listAllPolicyHistory().isEmpty())
    }

    @Test fun rescue_and_regular_submit_race_preserves_exactly_one_response() = runBlocking {
        val draft = seed(24)
        db.patientDao().update(repo.getPatient(sid)!!.copy(surgeryEndTimeEpochMs = now - 86_400_000))
        val start = CompletableDeferred<Unit>()
        val final = async(Dispatchers.Default) {
            start.await()
            repo.commitFinalProm(draft.assessmentId, now, null)
        }
        val rescue = async(Dispatchers.Default) {
            start.await()
            repo.confirmStudyDiscontinuation(sid, StudyDiscontinuationReason.Discharge,
                now, 24, List(15) { 5 })
        }
        start.complete(Unit)
        val finalWon = final.await()
        val outcome = rescue.await()
        val a = db.assessmentDao().getById(draft.assessmentId)!!
        val response = db.promResponseDao().getByAssessmentId(draft.assessmentId)!!
        assertFalse(response.isDraft)
        assertEquals(finalWon, a.patientFinalized)
        assertEquals(!finalWon, a.preDischargeQorRescue)
        assertEquals(if (finalWon) 8 else 5, response.qor15Breathing)
        assertEquals(!finalWon, repo.getPatient(sid)!!.isWithdrawn)
        if (finalWon) assertTrue(outcome is StudyDiscontinuationOutcome.RescueNotSaved)
        else assertEquals(StudyDiscontinuationOutcome.Completed, outcome)
    }

    @Test fun autosave_and_submit_race_never_restores_a_draft() = runBlocking {
        val draft = seed()
        val start = CompletableDeferred<Unit>()
        val save = async(Dispatchers.Default) {
            start.await()
            repo.savePromResponseIfStillOpen(draft.copy(painRestNrs = 9))
        }
        val submit = async(Dispatchers.Default) {
            start.await()
            repo.commitFinalProm(draft.assessmentId, now, null)
        }
        start.complete(Unit)
        val saved = save.await()
        assertTrue(submit.await())
        val response = db.promResponseDao().getByAssessmentId(draft.assessmentId)!!
        assertFalse(response.isDraft)
        assertEquals(if (saved) 9 else 2, response.painRestNrs)
        assertTrue(db.assessmentDao().getById(draft.assessmentId)!!.patientFinalized)
    }

    @Test fun export_snapshot_does_not_mix_patient_and_history_versions_during_writes() = runBlocking {
        seed()
        fun change(i: Int) = com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity(
            historyId = "h$i",
            studyId = sid,
            changedAtEpochMs = i.toLong(),
            previousSurgeryEndEpochMs = 0L,
            newSurgeryEndEpochMs = i.toLong()
        )
        db.withTransaction {
            db.patientDao().update(repo.getPatient(sid)!!.copy(staffNote = "1"))
            db.patientDao().insertSurgeryEndChange(change(0))
        }
        val start = CompletableDeferred<Unit>()
        val writer = async(Dispatchers.Default) {
            start.await()
            repeat(20) { i -> db.withTransaction {
                db.patientDao().insertSurgeryEndChange(change(i + 1))
                yield()
                db.patientDao().update(repo.getPatient(sid)!!.copy(staffNote = "${i + 2}"))
            } }
        }
        start.complete(Unit)
        repeat(20) {
            val snapshot = repo.loadAnalysisExportSnapshot("test")
            assertEquals(snapshot.rows.first().patient.staffNote, snapshot.side.surgeryEndChanges.size.toString())
        }
        writer.await()
    }

    @Test fun exact_alarm_failure_records_no_os_schedule_or_delivery() = runBlocking {
        val draft = seed()
        repo.logExactAlarmUnavailable(draft.assessmentId, now)
        val event = db.notificationJobDao().getByAssessmentId(draft.assessmentId).single()
        assertEquals("exact_alarm_unavailable", event.eventType)
        assertEquals(now, event.intendedTimestampEpochMs)
        assertNull(event.osScheduledTimestampEpochMs)
        assertNull(event.firedAtEpochMs)
    }

    @Test fun delete_failure_rolls_back_payload_history_and_session() = runBlocking {
        val draft = seed()
        val session = db.sessionDao().getAppSession()
        db.openHelper.writableDatabase.execSQL("""CREATE TRIGGER fail_unlock BEFORE INSERT ON app_session
            BEGIN SELECT RAISE(ABORT, 'injected unlock failure'); END""")
        try {
            repo.deleteStudyPayloadAndClearSessionLockIfNeeded(sid)
            fail("must throw")
        } catch (_: android.database.sqlite.SQLiteException) { }
        assertNotNull(repo.getPatient(sid))
        assertEquals(draft, db.promResponseDao().getByAssessmentId(draft.assessmentId))
        assertEquals(1, db.sessionDao().listPolicyHistoryForStudy(sid).size)
        assertEquals(session, db.sessionDao().getAppSession())
    }

    @Test fun deleting_one_patient_cleans_history_and_jobs_and_preserves_other_patient_and_settings() = runBlocking {
        val draft = seed()
        repo.enrollPatient("ePROM-002", "88888888", now, false, 0, 0)
        repo.logNotificationEvent(draft.assessmentId, now, now, "shown")
        db.notificationJobDao().upsert(NotificationJobEntity("orphan", "old-assessment", now,
            status = "shown", studyId = sid))
        db.feasibilityEventDao().insertTechnical(TechnicalEventEntity("t1", sid, "tablet", now, type = "test"))
        db.feasibilityEventDao().insertTechnical(TechnicalEventEntity("t2", "ePROM-002", "tablet", now, type = "test"))
        val session = AppSessionEntity(lockedStudyId = sid, isPatientLocked = true,
            adminPinHash = "test-pin-hash", lastAdminAuthAtEpochMs = now)
        val prefs = NotificationPreferencesEntity(deviceLabel = "test tablet")
        db.sessionDao().upsertAppSession(session)
        db.sessionDao().upsertPreferences(prefs)
        assertTrue(repo.deleteStudyPayloadAndClearSessionLockIfNeeded(sid))
        assertTrue(db.sessionDao().listPolicyHistoryForStudy(sid).isEmpty())
        assertTrue(db.notificationJobDao().getByAssessmentId(draft.assessmentId).isEmpty())
        assertTrue(db.notificationJobDao().listByStudyId(sid).isEmpty())
        assertTrue(db.feasibilityEventDao().listTechnical(sid).isEmpty())
        assertEquals(1, db.feasibilityEventDao().listTechnical("ePROM-002").size)
        assertNull(db.promResponseDao().getByAssessmentId(draft.assessmentId))
        assertNotNull(repo.getPatient("ePROM-002"))
        assertEquals(1, db.sessionDao().listPolicyHistoryForStudy("ePROM-002").size)
        assertEquals(session.copy(lockedStudyId = null, isPatientLocked = false), db.sessionDao().getAppSession())
        assertEquals(prefs, db.sessionDao().getPreferencesOnce())
        repo.deleteAllStudyPayloadAndClearSessionLock()
        assertTrue(db.sessionDao().listAllPolicyHistory().isEmpty())
        assertTrue(db.feasibilityEventDao().listAllTechnical().isEmpty())
        assertEquals(prefs, db.sessionDao().getPreferencesOnce())
        assertEquals("test-pin-hash", db.sessionDao().getAppSession()?.adminPinHash)
    }
}
