package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.export.AnalysisSideDatasets
import com.example.postopeprom.data.export.CsvExporter
import com.example.postopeprom.data.export.CsvRfc4180
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.domain.QorMakeup
import com.example.postopeprom.domain.SubmittedPromReviewFormatter
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/** 24h·48h QoR-15K를 받지 못하면 32h·56h에 함께 받습니다(2026-11-16, 11-17). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QorMakeupTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val now = 1_800_000_000_000L
    private val sid = "Maxigesic-001"

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }

    @After fun tearDown() = db.close()

    private fun a(hour: Int, finalized: Boolean = false, rescue: Boolean = false) =
        AssessmentEntity("$sid-$hour", sid, hour, now, patientFinalized = finalized, preDischargeQorRescue = rescue)

    @Test fun only_32h_makes_up_and_only_when_24h_was_not_collected() {
        assertTrue(QorMakeup.includesQor15(32, listOf(a(24), a(32))))
        assertFalse(QorMakeup.includesQor15(32, listOf(a(24, finalized = true), a(32))))
        assertFalse(QorMakeup.includesQor15(32, listOf(a(24, rescue = true), a(32))))
        assertTrue("48h를 놓치면 56h에 QoR", QorMakeup.includesQor15(56, listOf(a(48), a(56))))
        assertFalse(QorMakeup.includesQor15(56, listOf(a(48, finalized = true), a(56))))
        assertFalse(QorMakeup.includesQor15(56, listOf(a(48, rescue = true), a(56))))
        assertTrue("72h를 놓치면 80h에 QoR", QorMakeup.includesQor15(80, listOf(a(72), a(80))))
        assertFalse(QorMakeup.includesQor15(80, listOf(a(72, rescue = true), a(80))))
        assertFalse(QorMakeup.includesQor15(64, listOf(a(72), a(64))))
        assertFalse(QorMakeup.includesQor15(40, listOf(a(32), a(40))))
        assertFalse(QorMakeup.includesQor15(8, listOf(a(4), a(8))))
        assertEquals("48h", QorMakeup.exportValue(56, finalized = true, hasQorAnswers = true))
        assertEquals("", QorMakeup.exportValue(56, finalized = true, hasQorAnswers = false))
        assertTrue(QorMakeup.includesQor15(48, emptyList()))
    }

    @Test fun missed_24h_makes_32h_require_qor_and_export_marks_it() = runBlocking {
        seed(hour24Finalized = false)
        val id32 = seedDraft(32, withQor = false)
        assertFalse("QoR 없이 32h를 제출할 수 없음", repo.commitFinalProm(id32, now, 500))

        seedDraft(32, withQor = true)
        assertTrue(repo.commitFinalProm(id32, now, 500))

        val row = exportRow("32h")
        assertEquals("24h", row["qor_makeup_for"])
        assertEquals("105", row["qor15_total"])
        assertEquals("", exportRow("24h")["qor_makeup_for"])

        val response = db.promResponseDao().getByAssessmentId(id32)!!
        val review = SubmittedPromReviewFormatter.build(32, now, response, now)
        assertEquals(15, review.qorLines.size)
    }

    @Test fun missed_48h_makes_56h_require_qor_and_export_marks_it() = runBlocking {
        seed(hour24Finalized = true)
        db.assessmentDao().upsertAll(
            listOf(
                AssessmentEntity("$sid-48", sid, 48, now - 8 * 3_600_000L),
                AssessmentEntity("$sid-56", sid, 56, now)
            )
        )
        val id56 = seedDraft(56, withQor = false)
        assertFalse("QoR 없이 56h를 제출할 수 없음", repo.commitFinalProm(id56, now, 500))

        seedDraft(56, withQor = true)
        assertTrue(repo.commitFinalProm(id56, now, 500))

        val row = exportRow("56h")
        assertEquals("48h", row["qor_makeup_for"])
        assertEquals("105", row["qor15_total"])
        assertEquals("", exportRow("48h")["qor_makeup_for"])
    }

    @Test fun collected_24h_leaves_32h_without_qor() = runBlocking {
        seed(hour24Finalized = true)
        val id32 = seedDraft(32, withQor = false)
        assertTrue(repo.commitFinalProm(id32, now, 500))
        val row = exportRow("32h")
        assertEquals("", row["qor_makeup_for"])
        assertEquals("", row["qor15_total"])
    }

    @Test fun discharge_rescue_skips_24h_already_made_up_at_32h() = runBlocking {
        val zone = ZoneId.systemDefault()
        val t0 = LocalDate.of(2027, 1, 10).atTime(1, 0).atZone(zone).toInstant().toEpochMilli()
        val dischargeDay = LocalDate.of(2027, 1, 11).atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
        seed(hour24Finalized = false, surgeryEnd = t0)
        assertEquals(24, repo.findDischargeQorRescueHour(sid, dischargeDay))

        val id32 = seedDraft(32, withQor = true)
        assertTrue(repo.commitFinalProm(id32, now, 500))
        assertNull(repo.findDischargeQorRescueHour(sid, dischargeDay))
    }

    // ---------- 72h → 80h 조건부 보충(2026-11-17) ----------

    private val hourMs = 3_600_000L

    /** 일정 동기화로 12시점을 만든 환자. 수술 종료 = 2027-01-10 20:00(72h 01-13 20:00, 80h 01-14 04:00). */
    private suspend fun seedScheduled(): Long {
        val t0 = LocalDate.of(2027, 1, 10).atTime(20, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        repo.enrollPatient(sid, "99999999", t0 - 10 * hourMs, false, 1380, 420)
        val patient = db.patientDao().getByStudyId(sid)!!
        db.patientDao().update(patient.copy(surgeryEndTimeEpochMs = t0, t0ActivationStatus = "activated"))
        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + hourMs)
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        return t0
    }

    private suspend fun hours(): List<Int> = db.assessmentDao().listAssessmentsForStudy(sid).map { it.targetHour }

    @Test fun missed_72h_creates_80h_only_after_72h_closes_and_keeps_link_until_80h_window_ends() = runBlocking {
        val t0 = seedScheduled()
        assertFalse(80 in hours())

        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 73 * hourMs)
        assertFalse("72h 창 안에서는 80h를 만들지 않음", 80 in hours())
        assertFalse(repo.isObservationFinished(sid, t0 + 73 * hourMs))
        assertEquals("72h 창 끝에 한 번 깨어남", t0 + 74 * hourMs + 1, repo.observationReleaseAtEpochMs(sid, t0 + 73 * hourMs))

        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 74 * hourMs + 1)
        assertTrue(80 in hours())
        assertFalse("80h가 남아 있으면 74h에 끝나지 않음", repo.isObservationFinished(sid, t0 + 75 * hourMs))
        assertEquals(t0 + 82 * hourMs + 1, repo.observationReleaseAtEpochMs(sid, t0 + 75 * hourMs))
        assertTrue(repo.isObservationFinished(sid, t0 + 82 * hourMs + 1))

        val rows = db.assessmentDao().listAssessmentsForStudy(sid)
        assertTrue("80h 설문에 72h QoR", QorMakeup.includesQor15(80, rows))
    }

    @Test fun submitted_72h_never_creates_80h() = runBlocking {
        val t0 = seedScheduled()
        val id72 = seedDraft(72, withQor = true)
        assertTrue(repo.commitFinalProm(id72, t0 + 72 * hourMs, 500))
        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 76 * hourMs)
        assertFalse(80 in hours())
        assertTrue(repo.isObservationFinished(sid, t0 + 72 * hourMs))
    }

    @Test fun old_patient_past_80h_gets_no_new_80h_row() = runBlocking {
        val t0 = seedScheduled()
        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 90 * hourMs)
        assertFalse("이미 지난 환자에게 미제출 80h 행을 만들지 않음", 80 in hours())
        assertTrue(repo.isObservationFinished(sid, t0 + 90 * hourMs))
    }

    @Test fun submitted_80h_ends_observation_exports_72h_and_blocks_discharge_rescue() = runBlocking {
        val t0 = seedScheduled()
        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 75 * hourMs)
        val id80 = seedDraft(80, withQor = false)
        assertFalse("QoR 없이 80h를 제출할 수 없음", repo.commitFinalProm(id80, t0 + 80 * hourMs, 500))
        seedDraft(80, withQor = true)
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
        assertTrue(repo.commitFinalProm(id80, t0 + 80 * hourMs, 500))

        assertTrue(repo.isObservationFinished(sid, t0 + 80 * hourMs))
        assertEquals("72h", exportRow("80h")["qor_makeup_for"])
        assertEquals("105", exportRow("80h")["qor15_total"])
        assertNull("80h에 받았으면 퇴원 구제가 72h를 다시 묻지 않음", repo.findDischargeQorRescueHour(sid, t0 + 81 * hourMs))
    }

    @Test fun discharge_before_80h_rescues_72h_and_removes_untouched_80h() = runBlocking {
        val t0 = seedScheduled()
        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 75 * hourMs)
        assertTrue(80 in hours())

        val discharge = t0 + 79 * hourMs // 01-14 03:00, 80h와 같은 날짜
        assertFalse(repo.isObservationFinished(sid, discharge))
        assertEquals(72, repo.findDischargeQorRescueHour(sid, discharge))
        assertTrue(repo.saveDischargeQorRescue(sid, 72, List(15) { 8 }, discharge, discharge))

        assertFalse("72h를 구제 수집했으면 손대지 않은 80h는 지움", 80 in hours())
        assertNull(repo.findDischargeQorRescueHour(sid, discharge))
        repo.syncAssessmentScheduleForStudy(sid, t0, discharge + hourMs)
        assertFalse("다시 만들지 않음", 80 in hours())
    }

    @Test fun discharge_on_72h_day_after_window_rescues_72h_once() = runBlocking {
        val t0 = seedScheduled()
        repo.syncAssessmentScheduleForStudy(sid, t0, t0 + 75 * hourMs)
        val discharge = t0 + 75 * hourMs // 01-13 23:00, 72h와 같은 날짜
        assertEquals(72, repo.findDischargeQorRescueHour(sid, discharge))
        assertTrue(repo.saveDischargeQorRescue(sid, 72, List(15) { 8 }, discharge, discharge))
        assertFalse(80 in hours())
    }

    private suspend fun seed(hour24Finalized: Boolean, surgeryEnd: Long = now - 32 * 3_600_000L) {
        repo.enrollPatient(sid, "99999999", now - 40 * 3_600_000L, false, 1380, 420)
        val patient = db.patientDao().getByStudyId(sid)!!
        db.patientDao().update(patient.copy(surgeryEndTimeEpochMs = surgeryEnd, t0ActivationStatus = "activated"))
        db.assessmentDao().upsertAll(
            listOf(
                AssessmentEntity("$sid-24", sid, 24, now - 8 * 3_600_000L, patientFinalized = hour24Finalized),
                AssessmentEntity("$sid-32", sid, 32, now)
            )
        )
        if (hour24Finalized) {
            db.promResponseDao().upsert(
                response("$sid-24", withQor = true).copy(isDraft = false, submittedAtEpochMs = now - 8 * 3_600_000L)
            )
        }
        db.sessionDao().upsertAppSession(AppSessionEntity(lockedStudyId = sid, isPatientLocked = true))
    }

    private suspend fun seedDraft(hour: Int, withQor: Boolean): String {
        val id = "$sid-$hour"
        db.promResponseDao().upsert(response(id, withQor))
        return id
    }

    private fun response(id: String, withQor: Boolean): PromResponseEntity {
        val q = if (withQor) 7 else null
        return PromResponseEntity(
            assessmentId = id, freeText = null, isDraft = true,
            painRestNrs = 2, painMovementNrs = 3, nauseaScore = 0, sedationScore = 0,
            dizzinessScore = 0, vomitingAnswered = true, bowelGasAnswered = true, bowelGasPassed = true,
            formOpenedAtEpochMs = now - 1000,
            qor15Breathing = q, qor15Eating = q, qor15Resting = q, qor15Sleeping = q, qor15Hygiene = q,
            qor15Communication = q, qor15Support = q, qor15Work = q, qor15EmotionControl = q, qor15Happiness = q,
            qor15ModeratePain = q, qor15SeverePain = q, qor15NauseaVomiting = q, qor15Anxiety = q, qor15Sadness = q
        )
    }

    private suspend fun exportRow(timepoint: String): Map<String, String> {
        val snapshot = repo.loadAnalysisExportSnapshot("test")
        val csv = CsvExporter().exportAll(snapshot.rows, snapshot.outpatientVisits, AnalysisSideDatasets(), "패드1", now, "test")
        val table = CsvRfc4180.parseRecords(csv.removePrefix(0xFEFF.toChar().toString()))
        val header = table[0]
        val row = table.drop(1).first { it[header.indexOf("timepoint")] == timepoint }
        return header.zip(row).toMap()
    }
}
