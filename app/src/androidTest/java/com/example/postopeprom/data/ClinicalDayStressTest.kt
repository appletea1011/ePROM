package com.example.postopeprom.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.AssessmentProgression
import com.example.postopeprom.domain.AssessmentSnapshot
import com.example.postopeprom.domain.ExportInclusion
import com.example.postopeprom.domain.MissingReason
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 병동 하루: 오전 등록·수술전 → 수술실 대기 → 종료 시각 입력·전달 →
 * 환자 작성 → 야간 방해금지 → 연구진 방문 → 다른 환자에게 다시 연결.
 */
@RunWith(AndroidJUnit4::class)
class ClinicalDayStressTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

    private val hourMs = TimeUnit.HOURS.toMillis(1)

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun morning_queue_or_handoff_and_lock_switch_on_one_tablet() = runBlocking {
        enroll("Welpass-001", "11111111")
        enroll("Maxigesic-001", "22222222")
        assertEquals(2, repository.nextSerialForStudy("Welpass"))
        enroll("Welpass-002", "33333333")
        assertEquals(3, repository.nextSerialForStudy("Welpass"))
        assertEquals(2, repository.nextSerialForStudy("Maxigesic"))

        submitPreop("Welpass-001", atMs = 1_000L)
        submitPreop("Maxigesic-001", atMs = 2_000L)
        val interrupted = (repository.ensurePreopSurveySession("33333333", 3_000L) as EnsurePreopResult.Ok)
        saveDraft(interrupted.session.assessmentId, painRest = 2)

        val waiting = repository.listHandoffCandidates().map { it.studyId }
        assertEquals(listOf("Maxigesic-001", "Welpass-001"), waiting)

        val firstEnd = localToday(14, 0)
        repository.updateSurgeryEndForStudy("Welpass-001", firstEnd, firstEnd)
        repository.lockPatientSession("Welpass-001", firstEnd)
        assertEquals("Welpass-001", repository.getLockedStudyId())
        assertTrue(repository.listHandoffCandidates().none { it.studyId == "Welpass-001" })
        assertEquals(listOf("Maxigesic-001"), repository.listHandoffCandidates().map { it.studyId })

        val hours = db.assessmentDao().listAssessmentsForStudy("Welpass-001").map { it.targetHour }
        assertTrue(hours.containsAll(AppConstants.TARGET_HOURS))
        AppConstants.TARGET_HOURS.forEach { hour ->
            assertNotNull(db.patientReminderSlotDao().get("Welpass-001", hour))
        }

        val secondEnd = localToday(16, 30)
        repository.updateSurgeryEndForStudy("Maxigesic-001", secondEnd, secondEnd)
        repository.lockPatientSession("Maxigesic-001", secondEnd)
        assertEquals("Maxigesic-001", repository.getLockedStudyId())
        val relink = repository.listRelinkCandidates("Maxigesic-001")
        assertTrue(relink.any { it.studyId == "Welpass-001" })
        assertTrue(relink.none { it.studyId == "Welpass-002" })
    }

    @Test
    fun late_surgery_end_opens_8h_and_leaves_4h_missed() = runBlocking {
        enroll("Welpass-010", "10101010")
        submitPreop("Welpass-010", atMs = 1_000L)
        val now = localToday(16, 0)
        val actualEnd = now - (7 * hourMs)
        repository.updateSurgeryEndForStudy("Welpass-010", actualEnd, actualEnd)
        repository.lockPatientSession("Welpass-010", now)

        val snaps = snapshots("Welpass-010")
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(hourSnap(snaps, 4), now))
        assertEquals(8, AssessmentProgression.pickWritable(snaps, now)?.targetHour)
        repository.applyAutomaticMissingReasons("Welpass-010", now)
        assertNull(
            "낮에 놓친 4시간은 방해금지로 자동 기록하면 안 됩니다",
            db.assessmentDao().getByStudyAndHour("Welpass-010", 4)!!.missingReason
        )
    }

    @Test
    fun overnight_4h_miss_is_not_auto_labeled_quiet_hours() = runBlocking {
        enroll("Welpass-011", "11112222")
        submitPreop("Welpass-011", atMs = 1_000L)
        val surgeryEnd = localToday(22, 0)
        repository.updateSurgeryEndForStudy("Welpass-011", surgeryEnd, surgeryEnd)

        val nextMorning = surgeryEnd + (10 * hourMs)
        repository.applyAutomaticMissingReasons("Welpass-011", nextMorning)
        assertNull(db.assessmentDao().getByStudyAndHour("Welpass-011", 4)!!.missingReason)
        assertNull(db.assessmentDao().getByStudyAndHour("Welpass-011", 8)!!.missingReason)
        assertNull(db.assessmentDao().getByStudyAndHour("Welpass-011", 12)!!.missingReason)
        val snaps = snapshots("Welpass-011")
        assertNull(AssessmentProgression.pickWritable(snaps, nextMorning))
        assertEquals(12, AssessmentProgression.findNextPending(snaps, nextMorning)?.targetHour)
    }

    @Test
    fun staff_visit_dnd_change_does_not_invent_quiet_hours() = runBlocking {
        enroll("Welpass-012", "12121212")
        submitPreop("Welpass-012", atMs = 1_000L)
        val surgeryEnd = localToday(22, 0)
        repository.updateSurgeryEndForStudy("Welpass-012", surgeryEnd, surgeryEnd)
        val nextMorning = surgeryEnd + (10 * hourMs)
        repository.applyAutomaticMissingReasons("Welpass-012", nextMorning)
        repository.updatePatientDnd(
            studyId = "Welpass-012",
            changedBy = "admin",
            reason = "daily_visit_adjustment",
            startMinute = 22 * 60,
            endMinute = 8 * 60,
            enabled = true,
            nowMs = nextMorning
        )
        repository.updateStaffNote("Welpass-012", "야간 통증 호소, DND 22–08로 조정")
        repository.applyAutomaticMissingReasons("Welpass-012", nextMorning)
        assertNull(db.assessmentDao().getByStudyAndHour("Welpass-012", 4)!!.missingReason)
        val patient = repository.getPatient("Welpass-012")!!
        assertEquals("야간 통증 호소, DND 22–08로 조정", patient.staffNote)
        assertEquals(22 * 60, patient.dndStartMinuteOfDay)
    }

    @Test
    fun surgery_end_correction_moves_every_timepoint_until_first_window_opens() = runBlocking {
        enroll("Welpass-013", "13131313")
        submitPreop("Welpass-013", atMs = 1_000L)
        val firstEnd = localToday(14, 0)
        repository.updateSurgeryEndForStudy("Welpass-013", firstEnd, firstEnd)

        // 첫 창(firstEnd + 3h)이 열리기 전: 모든 수술후 시점이 새 T0로 옮겨집니다.
        val correctedEnd = firstEnd + (2 * hourMs)
        assertEquals(
            ActivationResult.Ok,
            repository.updateSurgeryEndForStudy("Welpass-013", correctedEnd, firstEnd + hourMs)
        )
        AppConstants.TARGET_HOURS.forEach { hour ->
            assertEquals(
                correctedEnd + AppConstants.targetOffsetMillis(hour),
                db.assessmentDao().getByStudyAndHour("Welpass-013", hour)!!.plannedTimeEpochMs
            )
        }

        // 첫 창이 열린 뒤(4h 제출 후): 더 고칠 수 없고 제출 시점도 그대로입니다.
        val four = db.assessmentDao().getByStudyAndHour("Welpass-013", 4)!!
        submitHour(four.assessmentId, atMs = four.plannedTimeEpochMs)
        val late = repository.updateSurgeryEndForStudy(
            "Welpass-013",
            correctedEnd + hourMs,
            four.plannedTimeEpochMs + 1
        )
        assertTrue(late is ActivationResult.Failed)
        assertEquals(correctedEnd, repository.getPatient("Welpass-013")!!.surgeryEndTimeEpochMs)
        val fourAfter = db.assessmentDao().getByStudyAndHour("Welpass-013", 4)!!
        assertEquals(four.plannedTimeEpochMs, fourAfter.plannedTimeEpochMs)
        assertTrue(fourAfter.patientFinalized)
    }

    @Test
    fun in_window_refusal_keeps_later_hour_open() = runBlocking {
        enroll("Welpass-014", "14141414")
        submitPreop("Welpass-014", atMs = 1_000L)
        val surgeryEnd = localToday(9, 0)
        repository.updateSurgeryEndForStudy("Welpass-014", surgeryEnd, surgeryEnd)
        val eight = db.assessmentDao().getByStudyAndHour("Welpass-014", 8)!!
        repository.setMissingReason(eight.assessmentId, MissingReason.REFUSED.code)
        val nowIn8h = eight.plannedTimeEpochMs
        assertNull(AssessmentProgression.pickWritable(snapshots("Welpass-014"), nowIn8h))
        assertEquals(12, AssessmentProgression.findNextPending(snapshots("Welpass-014"), nowIn8h)?.targetHour)
        val twelveNow = db.assessmentDao().getByStudyAndHour("Welpass-014", 12)!!.plannedTimeEpochMs
        assertEquals(12, AssessmentProgression.pickWritable(snapshots("Welpass-014"), twelveNow)?.targetHour)
    }

    @Test
    fun rapid_nrs_taps_keep_single_draft_row() = runBlocking {
        enroll("Welpass-015", "15151515")
        submitPreop("Welpass-015", atMs = 1_000L)
        val surgeryEnd = localToday(10, 0)
        repository.updateSurgeryEndForStudy("Welpass-015", surgeryEnd, surgeryEnd)
        val fourId = db.assessmentDao().getByStudyAndHour("Welpass-015", 4)!!.assessmentId
        repeat(40) { tap ->
            saveDraft(fourId, painRest = tap % 11)
        }
        val stored = db.promResponseDao().getByAssessmentId(fourId)!!
        assertTrue(stored.isDraft)
        assertEquals(39 % 11, stored.painRestNrs)
        val export = repository.buildExportRows("1.37")
        val fourRow = export.single { it.patient.studyId == "Welpass-015" && it.assessment.targetHour == 4 }
        assertNull(fourRow.response)
        assertFalse(ExportInclusion.includePromResponse(patientFinalized = false, isDraft = true))
    }

    @Test
    fun export_keeps_completed_and_refused_omits_draft_answers() = runBlocking {
        enroll("Welpass-016", "16161616")
        enroll("Welpass-017", "17171717")
        submitPreop("Welpass-016", atMs = 1_000L)
        val draftSession = (repository.ensurePreopSurveySession("17171717", 2_000L) as EnsurePreopResult.Ok).session
        saveDraft(draftSession.assessmentId, painRest = 1)

        val surgeryEnd = localToday(11, 0)
        repository.updateSurgeryEndForStudy("Welpass-016", surgeryEnd, surgeryEnd)
        val fourId = db.assessmentDao().getByStudyAndHour("Welpass-016", 4)!!.assessmentId
        submitHour(fourId, atMs = surgeryEnd + AppConstants.targetOffsetMillis(4))
        val eight = db.assessmentDao().getByStudyAndHour("Welpass-016", 8)!!
        repository.setMissingReason(eight.assessmentId, MissingReason.REFUSED.code)

        repository.setDeviceLabel("병동태블릿-2")
        val rows = repository.buildExportRows("1.37")
        val preop016 = rows.single { it.patient.studyId == "Welpass-016" && it.assessment.targetHour == 0 }
        assertNotNull(preop016.response)
        assertEquals("병동태블릿-2", preop016.deviceLabel)
        assertNotNull(rows.single { it.patient.studyId == "Welpass-016" && it.assessment.targetHour == 4 }.response)
        val eightRow = rows.single { it.patient.studyId == "Welpass-016" && it.assessment.targetHour == 8 }
        assertEquals(MissingReason.REFUSED.code, eightRow.missingReason)
        assertNull(eightRow.response)
        val preop017 = rows.filter { it.patient.studyId == "Welpass-017" }
        assertEquals(1, preop017.size)
        assertNull(preop017.single().response)
    }

    @Test
    fun serial_continues_after_largest_and_same_number_across_studies_is_ok() = runBlocking {
        enroll("Welpass-001", "10000001")
        enroll("Welpass-003", "10000003")
        enroll("Maxigesic-001", "20000001")
        // 2026-11-16: 빈 번호(002)를 채우지 않고 가장 큰 번호 다음을 제안합니다. 002는 직접 고를 수 있습니다.
        assertEquals(4, repository.nextSerialForStudy("Welpass"))
        assertEquals(2, repository.nextSerialForStudy("Maxigesic"))
        enroll("Welpass-002", "10000002")
        assertEquals(4, repository.nextSerialForStudy("Welpass"))
    }

    @Test
    fun delete_waiting_patient_does_not_unlock_or_wipe_active() = runBlocking {
        enroll("Welpass-020", "20202020")
        enroll("Welpass-021", "21212121")
        submitPreop("Welpass-020", atMs = 1_000L)
        submitPreop("Welpass-021", atMs = 2_000L)
        val end = localToday(13, 0)
        repository.updateSurgeryEndForStudy("Welpass-020", end, end)
        repository.lockPatientSession("Welpass-020", end)
        assertTrue(repository.deleteStudyPayloadAndClearSessionLockIfNeeded("Welpass-021"))
        assertEquals("Welpass-020", repository.getLockedStudyId())
        assertNotNull(repository.getPatient("Welpass-020"))
        assertNull(repository.getPatient("Welpass-021"))
        assertTrue(repository.listHandoffCandidates().isEmpty())
    }

    @Test
    fun lock_before_surgery_end_does_not_invent_postop_hours() = runBlocking {
        enroll("Welpass-022", "22223333")
        submitPreop("Welpass-022", atMs = 1_000L)
        repository.lockPatientSession("Welpass-022", 5_000L)
        val hours = db.assessmentDao().listAssessmentsForStudy("Welpass-022").map { it.targetHour }
        assertEquals(listOf(AppConstants.PREOP_BASELINE_TARGET_HOUR), hours)
        assertEquals("Welpass-022", repository.getLockedStudyId())
        assertEquals(1, repository.listHandoffCandidates().size)
    }

    @Test
    fun withdraw_after_preop_drops_handoff_but_keeps_row() = runBlocking {
        enroll("Welpass-023", "23232323")
        submitPreop("Welpass-023", atMs = 1_000L)
        repository.withdrawPatient("Welpass-023")
        assertTrue(repository.listHandoffCandidates().none { it.studyId == "Welpass-023" })
        assertTrue(repository.getPatient("Welpass-023")!!.isWithdrawn)
        assertTrue(repository.listRelinkCandidates(null).none { it.studyId == "Welpass-023" })
    }

    @Test
    fun qor_24h_is_writable_after_missed_20h() = runBlocking {
        enroll("Welpass-024", "24242424")
        submitPreop("Welpass-024", atMs = 1_000L)
        val surgeryEnd = localToday(8, 0)
        repository.updateSurgeryEndForStudy("Welpass-024", surgeryEnd, surgeryEnd)
        val at24 = surgeryEnd + AppConstants.targetOffsetMillis(24)
        val snaps = snapshots("Welpass-024")
        assertEquals(AssessmentStatus.MISSED, AssessmentProgression.statusOf(hourSnap(snaps, 20), at24))
        assertEquals(24, AssessmentProgression.pickWritable(snaps, at24)?.targetHour)
        assertTrue(AppConstants.includesQor15(24))
    }

    @Test
    fun dnd_and_note_updates_do_not_wipe_submitted_preop() = runBlocking {
        enroll("Welpass-025", "25252525")
        submitPreop("Welpass-025", atMs = 1_000L)
        val preopId = db.assessmentDao().getByStudyAndHour(
            "Welpass-025",
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        )!!.assessmentId
        repository.updatePatientDnd(
            studyId = "Welpass-025",
            changedBy = "admin",
            reason = "daily_visit_adjustment",
            startMinute = 22 * 60,
            endMinute = 8 * 60,
            enabled = true,
            nowMs = 9_000L
        )
        repository.updateStaffNote("Welpass-025", "메모")
        val preop = db.assessmentDao().getById(preopId)
        assertNotNull("DND·메모 저장이 수술전 설문을 지우면 안 됩니다", preop)
        assertTrue(preop!!.patientFinalized)
        assertNotNull(db.promResponseDao().getByAssessmentId(preopId))
    }

    private suspend fun enroll(studyId: String, registrationNumber: String) {
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = registrationNumber,
            nowMs = 1_700_000_000_000L,
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
    }

    private suspend fun submitPreop(studyId: String, atMs: Long) {
        val patient = repository.getPatient(studyId)!!
        val session = (repository.ensurePreopSurveySession(patient.patientRegistrationNumber, atMs)
            as EnsurePreopResult.Ok).session
        saveDraft(session.assessmentId, painRest = 3)
        val assessment = db.assessmentDao().getById(session.assessmentId)!!
        db.promResponseDao().upsert(
            db.promResponseDao().getByAssessmentId(session.assessmentId)!!.copy(
                isDraft = false,
                submittedAtEpochMs = atMs
            )
        )
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                firstSubmittedAtEpochMs = atMs,
                actualTimeEpochMs = atMs
            )
        )
    }

    private suspend fun submitHour(assessmentId: String, atMs: Long) {
        saveDraft(assessmentId, painRest = 4)
        db.promResponseDao().upsert(
            db.promResponseDao().getByAssessmentId(assessmentId)!!.copy(
                isDraft = false,
                submittedAtEpochMs = atMs
            )
        )
        val assessment = db.assessmentDao().getById(assessmentId)!!
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                firstSubmittedAtEpochMs = atMs,
                actualTimeEpochMs = atMs
            )
        )
    }

    private suspend fun saveDraft(assessmentId: String, painRest: Int) {
        val existing = db.promResponseDao().getByAssessmentId(assessmentId)
        db.promResponseDao().upsert(
            (existing ?: PromResponseEntity(assessmentId = assessmentId, freeText = null)).copy(
                painRestNrs = painRest,
                isDraft = true,
                updatedAtEpochMs = 8_000L
            )
        )
    }

    private suspend fun snapshots(studyId: String): List<AssessmentSnapshot> =
        db.assessmentDao().listAssessmentsForStudy(studyId).map { a ->
            AssessmentSnapshot(
                targetHour = a.targetHour,
                plannedTimeEpochMs = a.plannedTimeEpochMs,
                patientFinalized = a.patientFinalized,
                actualTimeEpochMs = a.actualTimeEpochMs,
                firstSubmittedAtEpochMs = a.firstSubmittedAtEpochMs,
                missingReason = a.missingReason
            )
        }

    private fun hourSnap(snaps: List<AssessmentSnapshot>, hour: Int): AssessmentSnapshot =
        snaps.first { it.targetHour == hour }

    private fun localToday(hourOfDay: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
