package com.example.postopeprom.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.StudyIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 병동 태블릿에서 실제로 일어나는 등록 → 수술전 설문 시작 → 반복 시작·저장 경로.
 */
@RunWith(AndroidJUnit4::class)
class WardWorkflowStressTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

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
    fun start_preop_without_enroll_fails_instead_of_crashing() = runBlocking {
        val result = repository.ensurePreopSurveySession("99999999", 1_000L)
        assertTrue(result is EnsurePreopResult.Failed)
        assertTrue((result as EnsurePreopResult.Failed).message.contains("등록"))
    }

    @Test
    fun blank_registration_is_rejected() = runBlocking {
        val result = repository.ensurePreopSurveySession("   ", 1_000L)
        assertTrue(result is EnsurePreopResult.Failed)
    }

    @Test
    fun enroll_then_start_preop_twice_is_idempotent() = runBlocking {
        enroll("Welpass-001", "12345678")
        val first = repository.ensurePreopSurveySession("12345678", 2_000L)
        val second = repository.ensurePreopSurveySession("12345678", 3_000L)
        assertTrue(first is EnsurePreopResult.Ok)
        assertTrue(second is EnsurePreopResult.Ok)
        val a = (first as EnsurePreopResult.Ok).session
        val b = (second as EnsurePreopResult.Ok).session
        assertEquals(a.assessmentId, b.assessmentId)
        assertEquals("Welpass-001", a.studyId)
        assertFalse(a.patientFinalized)
        val rows = db.assessmentDao().listAssessmentsForStudy("Welpass-001")
        assertEquals(1, rows.count { it.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR })
    }

    @Test
    fun double_tap_start_does_not_create_orphan_preop_patients() = runBlocking {
        enroll("Welpass-002", "22222222")
        repeat(8) {
            val result = repository.ensurePreopSurveySession("22222222", 4_000L + it)
            assertTrue(result is EnsurePreopResult.Ok)
        }
        val patients = db.patientDao().listAll()
        assertEquals(1, patients.size)
        assertFalse(patients.single().isPreopOnly)
        assertEquals(0L, patients.single().surgeryEndTimeEpochMs)
    }

    @Test
    fun concurrent_start_same_patient_keeps_one_baseline() = runBlocking {
        enroll("Maxigesic-010", "33333333")
        val results = (1..12).map {
            async(Dispatchers.IO) {
                repository.ensurePreopSurveySession("33333333", 5_000L + it)
            }
        }.awaitAll()
        assertTrue(results.all { it is EnsurePreopResult.Ok })
        val ids = results.map { (it as EnsurePreopResult.Ok).session.assessmentId }.toSet()
        assertEquals(1, ids.size)
        val baselines = db.assessmentDao().listAssessmentsForStudy("Maxigesic-010")
            .filter { it.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR }
        assertEquals(1, baselines.size)
    }

    @Test
    fun concurrent_enroll_eight_different_patients_then_start() = runBlocking {
        val results = (1..8).map { index ->
            async(Dispatchers.IO) {
                val studyId = StudyIds.format("Maxigesic", index)
                val reg = "%08d".format(20000000 + index)
                enroll(studyId, reg)
                repository.ensurePreopSurveySession(reg, 9_000L + index)
            }
        }.awaitAll()
        assertTrue(results.all { it is EnsurePreopResult.Ok })
        assertEquals(8, db.patientDao().listAll().size)
        val baselines = db.patientDao().listAll().map { patient ->
            db.assessmentDao().listAssessmentsForStudy(patient.studyId)
                .count { it.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR }
        }
        assertEquals(8, baselines.size)
        assertTrue(baselines.all { it == 1 })
    }

    @Test
    fun twelve_morning_enrolls_then_start_each_preop() = runBlocking {
        val regs = (1..12).map { index ->
            val studyId = StudyIds.format("Welpass", index)
            val reg = "%08d".format(10000000 + index)
            enroll(studyId, reg)
            studyId to reg
        }
        regs.forEach { (_, reg) ->
            val result = repository.ensurePreopSurveySession(reg, System.currentTimeMillis())
            assertTrue("$reg 시작 실패: $result", result is EnsurePreopResult.Ok)
        }
        assertEquals(12, db.patientDao().listAll().size)
        assertTrue(db.patientDao().listAll().none { it.isPreopOnly })
    }

    @Test
    fun duplicate_registration_is_blocked() = runBlocking {
        enroll("Welpass-020", "44444444")
        var thrown = false
        try {
            enroll("Welpass-021", "44444444")
        } catch (_: DuplicateRegistrationException) {
            thrown = true
        }
        assertTrue(thrown)
        assertEquals(1, db.patientDao().listAll().size)
    }

    @Test
    fun withdrawn_patient_cannot_start_preop() = runBlocking {
        enroll("Welpass-030", "55555555")
        val patient = repository.getPatient("Welpass-030")!!
        db.patientDao().upsert(patient.copy(isWithdrawn = true))
        val result = repository.ensurePreopSurveySession("55555555", 6_000L)
        assertTrue(result is EnsurePreopResult.Failed)
        assertTrue((result as EnsurePreopResult.Failed).message.contains("탈락"))
    }

    @Test
    fun draft_autosave_then_finalize_shows_in_handoff_list() = runBlocking {
        enroll("Welpass-040", "66666666")
        val session = (repository.ensurePreopSurveySession("66666666", 7_000L) as EnsurePreopResult.Ok).session
        val draft = PromResponseEntity(
            assessmentId = session.assessmentId,
            painRestNrs = 3,
            painMovementNrs = 4,
            nauseaScore = 1,
            sedationScore = 0,
            dizzinessScore = 2,
            vomitingAnswered = true,
            vomitingCount = 0,
            bowelGasAnswered = true,
            bowelGasPassed = false,
            freeText = null,
            isDraft = true,
            submittedAtEpochMs = 0L
        )
        db.promResponseDao().upsert(draft)
        db.promResponseDao().upsert(draft.copy(painRestNrs = 5, updatedAtEpochMs = 8_000L))
        val assessment = db.assessmentDao().getById(session.assessmentId)!!
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                firstSubmittedAtEpochMs = 9_000L,
                actualTimeEpochMs = 9_000L
            )
        )
        db.promResponseDao().upsert(
            db.promResponseDao().getByAssessmentId(session.assessmentId)!!.copy(isDraft = false, submittedAtEpochMs = 9_000L)
        )
        val handoff = repository.listHandoffCandidates()
        assertEquals(1, handoff.size)
        assertEquals("Welpass-040", handoff.single().studyId)
        assertEquals("66666666", handoff.single().patientRegistrationNumber)
    }

    @Test
    fun refused_preop_is_not_a_handoff_candidate() = runBlocking {
        enroll("Welpass-050", "77777777")
        val session = (repository.ensurePreopSurveySession("77777777", 10_000L) as EnsurePreopResult.Ok).session
        val assessment = db.assessmentDao().getById(session.assessmentId)!!
        db.assessmentDao().update(assessment.copy(missingReason = MissingReason.REFUSED.code))
        assertTrue(repository.listHandoffCandidates().none { it.studyId == "Welpass-050" })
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
