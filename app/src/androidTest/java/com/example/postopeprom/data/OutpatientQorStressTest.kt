package com.example.postopeprom.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.postopeprom.data.export.CsvExporter
import com.example.postopeprom.data.export.JsonExporter
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.ExportInclusion
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.Qor15Scoring
import com.example.postopeprom.domain.SexCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * 외래 태블릿에서 일어나는 연속 시작·초안 저장·제출·다음 환자·내보내기.
 * 병동 Room과는 분리된 in-memory DB만 씁니다.
 */
@RunWith(AndroidJUnit4::class)
class OutpatientQorStressTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository
    private val seoul = ZoneId.of("Asia/Seoul")
    private val fullScores = List(15) { 10 as Int? }
    private val completeUsability = OutpatientUsabilityAnswers.complete()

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
    fun rapid_draft_taps_keep_single_visit_and_last_write() = runBlocking {
        val visitId = start("31580001")
        repeat(40) { tap ->
            assertTrue(
                repository.saveOutpatientVisitDraft(
                    visitId = visitId,
                    qor15Scores = List(15) { tap % 11 },
                    painControlSatisfaction7 = (tap % 7) + 1,
                    nowMs = 1_000L + tap
                )
            )
        }
        val stored = db.outpatientQorVisitDao().getById(visitId)!!
        assertTrue(stored.isDraft)
        assertEquals(39 % 11, stored.qor15Breathing)
        assertEquals(39 % 11, stored.qor15Sadness)
        assertEquals((39 % 7) + 1, stored.painControlSatisfaction7)
        assertEquals(1, db.outpatientQorVisitDao().listRecent(50).count { it.visitId == visitId })
        assertEquals(0, repository.countSubmittedOutpatientVisits())
        assertFalse(ExportInclusion.includeOutpatientVisit(stored.isDraft))
    }

    @Test
    fun concurrent_draft_writes_do_not_duplicate_or_crash() = runBlocking {
        val visitId = start("31580002")
        val results = (0 until 24).map { tap ->
            async(Dispatchers.IO) {
                repository.saveOutpatientVisitDraft(
                    visitId = visitId,
                    qor15Scores = List(15) { tap % 11 },
                    painControlSatisfaction7 = (tap % 7) + 1,
                    nowMs = 2_000L + tap
                )
            }
        }.awaitAll()
        assertTrue(results.all { it })
        assertEquals(1, db.outpatientQorVisitDao().listRecent(50).count { it.visitId == visitId })
        val stored = db.outpatientQorVisitDao().getById(visitId)!!
        assertTrue(stored.isDraft)
        assertNotNull(stored.qor15Breathing)
        val sat = stored.painControlSatisfaction7
        assertNotNull(sat)
        assertTrue(sat!! in 1..7)
    }

    @Test
    fun concurrent_start_same_registration_creates_separate_visits() = runBlocking {
        val results = (1..12).map { index ->
            async(Dispatchers.IO) {
                repository.startOutpatientVisit(
                    registrationNumber = "31580003",
                    ageYears = 61,
                    sexCode = SexCode.Female.code,
                    administeredOnEpochMs = 1_704_067_200_000L,
                    nowMs = 3_000L + index
                )
            }
        }.awaitAll()
        assertTrue(results.all { it is StartOutpatientVisitResult.Ok })
        val ids = results.map { (it as StartOutpatientVisitResult.Ok).session.visitId }.toSet()
        assertEquals(12, ids.size)
        assertEquals(12, db.outpatientQorVisitDao().listRecent(20).size)
        assertEquals(0, repository.countSubmittedOutpatientVisits())
    }

    @Test
    fun clinic_morning_sixteen_next_patients_all_export() = runBlocking {
        val started = (1..16).map { index ->
            val reg = "%08d".format(31000000 + index)
            val visitId = start(reg, age = 30 + index, sex = if (index % 2 == 0) "M" else "F")
            assertTrue(
                repository.finalizeOutpatientVisit(
                    visitId = visitId,
                    qor15Scores = fullScores,
                    painControlSatisfaction7 = (index % 7) + 1,
                    nowMs = 10_000L + index,
                    usability = completeUsability
                )
            )
            reg to visitId
        }
        assertEquals(16, repository.countSubmittedOutpatientVisits())
        val csv = CsvExporter(seoul).exportOutpatientVisits(
            repository.listSubmittedOutpatientVisits()
        )
        val json = JsonExporter(zoneId = seoul, appVersion = "1.39").export(
            emptyList(),
            repository.listSubmittedOutpatientVisits(),
            "외래패드"
        )
        started.forEach { (reg, visitId) ->
            assertTrue(csv.contains(visitId))
            assertTrue(json.contains(visitId))
            assertFalse(csv.contains(reg))
            assertFalse(json.contains(reg))
        }
        assertFalse(csv.contains("patient_registration_number"))
        assertEquals(16, csv.lineSequence().drop(1).filter { it.isNotBlank() }.count())
        assertFalse(csv.contains("epoch_ms"))
        assertFalse(json.contains("\"record_kind\""))
    }

    @Test
    fun concurrent_eight_different_patients_then_submit() = runBlocking {
        val results = (1..8).map { index ->
            async(Dispatchers.IO) {
                val reg = "%08d".format(32000000 + index)
                val started = repository.startOutpatientVisit(
                    registrationNumber = reg,
                    ageYears = 40,
                    sexCode = SexCode.Male.code,
                    administeredOnEpochMs = 1_704_067_200_000L,
                    nowMs = 4_000L + index
                )
                val visitId = (started as StartOutpatientVisitResult.Ok).session.visitId
                repository.finalizeOutpatientVisit(
                    visitId = visitId,
                    qor15Scores = fullScores,
                    painControlSatisfaction7 = 7,
                    nowMs = 5_000L + index,
                    usability = completeUsability
                )
            }
        }.awaitAll()
        assertTrue(results.all { it })
        assertEquals(8, repository.countSubmittedOutpatientVisits())
        assertEquals(8, repository.listSubmittedOutpatientVisits().map { it.patientRegistrationNumber }.toSet().size)
    }

    @Test
    fun same_registration_same_day_keeps_every_submitted_visit() = runBlocking {
        repeat(5) { index ->
            val visitId = start("31581111", nowMs = 6_000L + index)
            assertTrue(
                repository.finalizeOutpatientVisit(
                    visitId = visitId,
                    qor15Scores = List(15) { 7 },
                    painControlSatisfaction7 = 3,
                    nowMs = 7_000L + index,
                    usability = completeUsability
                )
            )
        }
        val rows = repository.listSubmittedOutpatientVisits().filter { it.patientRegistrationNumber == "31581111" }
        assertEquals(5, rows.size)
        assertEquals(5, rows.map { it.visitId }.toSet().size)
    }

    @Test
    fun submitted_visit_ignores_later_draft_and_finalize_is_idempotent() = runBlocking {
        val visitId = start("31582222")
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = visitId,
                qor15Scores = fullScores,
                painControlSatisfaction7 = 2,
                nowMs = 8_000L,
                usability = completeUsability
            )
        )
        assertFalse(
            repository.saveOutpatientVisitDraft(
                visitId = visitId,
                qor15Scores = List(15) { 1 },
                painControlSatisfaction7 = 7,
                nowMs = 9_000L
            )
        )
        val afterDraft = db.outpatientQorVisitDao().getById(visitId)!!
        assertFalse(afterDraft.isDraft)
        assertEquals(150, Qor15Scoring.total(afterDraft.qor15Scores()))
        assertEquals(2, afterDraft.painControlSatisfaction7)
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = visitId,
                qor15Scores = List(15) { 0 },
                painControlSatisfaction7 = 1,
                nowMs = 10_000L
            )
        )
        val afterSecond = db.outpatientQorVisitDao().getById(visitId)!!
        assertEquals(150, Qor15Scoring.total(afterSecond.qor15Scores()))
        assertEquals(2, afterSecond.painControlSatisfaction7)
        assertEquals(1, repository.countSubmittedOutpatientVisits())
    }

    @Test
    fun incomplete_qor_or_satisfaction_stays_draft_and_off_export() = runBlocking {
        val hole = start("31583333")
        assertFalse(
            repository.finalizeOutpatientVisit(
                visitId = hole,
                qor15Scores = List(15) { index -> if (index == 14) null else 8 },
                painControlSatisfaction7 = 6,
                nowMs = 11_000L
            )
        )
        val missingSat = start("31583334")
        assertFalse(
            repository.finalizeOutpatientVisit(
                visitId = missingSat,
                qor15Scores = fullScores,
                painControlSatisfaction7 = null,
                nowMs = 12_000L
            )
        )
        val badSat = start("31583335")
        assertFalse(
            repository.finalizeOutpatientVisit(
                visitId = badSat,
                qor15Scores = fullScores,
                painControlSatisfaction7 = 11,
                nowMs = 13_000L
            )
        )
        val missingUsability = start("31583336")
        assertFalse(
            repository.finalizeOutpatientVisit(
                visitId = missingUsability,
                qor15Scores = fullScores,
                painControlSatisfaction7 = 6,
                nowMs = 13_500L
            )
        )
        listOf(hole, missingSat, badSat, missingUsability).forEach { visitId ->
            val stored = db.outpatientQorVisitDao().getById(visitId)!!
            assertTrue(stored.isDraft)
        }
        assertEquals(0, repository.countSubmittedOutpatientVisits())
        val csv = CsvExporter(seoul).exportOutpatientVisits(
            repository.listSubmittedOutpatientVisits()
        )
        assertFalse(csv.contains("31583333"))
        assertFalse(csv.contains("31583334"))
        assertFalse(csv.contains("31583335"))
        assertFalse(csv.contains("31583336"))
    }

    @Test
    fun whitespace_registration_and_age_edges() = runBlocking {
        val trimmed = repository.startOutpatientVisit(
            registrationNumber = "  31584444  ",
            ageYears = 1,
            sexCode = "f",
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = 14_000L
        )
        assertTrue(trimmed is StartOutpatientVisitResult.Ok)
        assertEquals(
            "31584444",
            (trimmed as StartOutpatientVisitResult.Ok).session.patientRegistrationNumber
        )
        val oldest = repository.startOutpatientVisit(
            registrationNumber = "31584445",
            ageYears = 120,
            sexCode = "M",
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = 15_000L
        )
        assertTrue(oldest is StartOutpatientVisitResult.Ok)
        assertTrue(
            repository.startOutpatientVisit("31584446", 0, "M", 1_704_067_200_000L, 16_000L)
                is StartOutpatientVisitResult.Failed
        )
        assertTrue(
            repository.startOutpatientVisit("31584447", 121, "M", 1_704_067_200_000L, 17_000L)
                is StartOutpatientVisitResult.Failed
        )
    }

    @Test
    fun mixed_ward_and_outpatient_export_then_delete_all() = runBlocking {
        enroll("Welpass-080", "88880000")
        val preop = repository.ensurePreopSurveySession("88880000", 18_000L)
        assertTrue(preop is EnsurePreopResult.Ok)
        val assessmentId = (preop as EnsurePreopResult.Ok).session.assessmentId
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = assessmentId,
                painRestNrs = 2,
                freeText = null,
                isDraft = false,
                submittedAtEpochMs = 19_000L
            )
        )
        val assessment = db.assessmentDao().getById(assessmentId)!!
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                firstSubmittedAtEpochMs = 19_000L,
                actualTimeEpochMs = 19_000L
            )
        )

        val visitId = start("31585555")
        assertTrue(
            repository.finalizeOutpatientVisit(
                visitId = visitId,
                qor15Scores = fullScores,
                painControlSatisfaction7 = 5,
                nowMs = 20_000L,
                usability = completeUsability
            )
        )

        repository.setDeviceLabel("외래패드")
        val wardRows = repository.buildExportRows("1.39")
        val outpatient = repository.listSubmittedOutpatientVisits()
        assertTrue(wardRows.any { it.patient.studyId == "Welpass-080" })
        assertTrue(wardRows.any { it.patient.patientRegistrationNumber == "88880000" })
        assertEquals(1, outpatient.size)
        val bundle = CsvExporter(seoul).exportBundle(wardRows, outpatient)
        val json = JsonExporter(zoneId = seoul, appVersion = "1.39").export(wardRows, outpatient, "외래패드")
        assertTrue(bundle.patients.contains("Welpass-080"))
        assertTrue(bundle.assessments.contains("Welpass-080"))
        assertTrue(bundle.outpatientVisits.contains(visitId))
        assertFalse(bundle.patients.contains("88880000"))
        assertFalse(bundle.assessments.contains("88880000"))
        assertFalse(bundle.outpatientVisits.contains("31585555"))
        assertFalse(json.contains("88880000"))
        assertFalse(json.contains("31585555"))
        assertFalse(bundle.patients.contains("patient_registration_number"))
        val outHeader = bundle.outpatientVisits.lineSequence().first().removePrefix("\uFEFF").split(',')
        val outLine = bundle.outpatientVisits.lineSequence().drop(1).first { it.contains(visitId) }.split(',')
        assertEquals("64", outLine[outHeader.indexOf("age_years")])
        assertEquals("5", outLine[outHeader.indexOf("pain_control_satisfaction_0_10")])
        assertEquals("2", outLine[outHeader.indexOf("usability_global_burden_0_10")])
        assertEquals("4", outLine[outHeader.indexOf("usability_future_use_5")])
        assertTrue(json.contains("\"patients\""))
        assertTrue(json.contains("\"outpatient_visits\""))
        assertTrue(wardRows.isNotEmpty())

        repository.deleteAllStudyPayloadAndClearSessionLock()
        assertTrue(db.patientDao().listAll().isEmpty())
        assertEquals(0, repository.countSubmittedOutpatientVisits())
        assertTrue(db.outpatientQorVisitDao().listRecent(10).isEmpty())
    }

    private suspend fun start(
        registration: String,
        age: Int = 64,
        sex: String = SexCode.Male.code,
        nowMs: Long = 1_000L
    ): String {
        val result = repository.startOutpatientVisit(
            registrationNumber = registration,
            ageYears = age,
            sexCode = sex,
            administeredOnEpochMs = 1_704_067_200_000L,
            nowMs = nowMs
        )
        assertTrue("$registration 시작 실패: $result", result is StartOutpatientVisitResult.Ok)
        return (result as StartOutpatientVisitResult.Ok).session.visitId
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
}
