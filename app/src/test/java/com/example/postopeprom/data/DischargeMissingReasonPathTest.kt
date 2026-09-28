package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.export.ExportStatus
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.StudyDiscontinuationReason
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 퇴원 화면이 호출하는 [PostOpRepository.discontinueStudy]만 실행합니다.
 * 병동 태블릿 DB는 사용하지 않습니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DischargeMissingReasonPathTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun discharge_after_8h_stamps_discharged_on_unsubmitted_4h() = runBlocking {
        val studyId = "Maxigesic-901"
        val surgeryEnd = at(2026, 9, 1, 9, 0)
        val dischargeAt = at(2026, 9, 1, 18, 0)
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = "90000002",
            nowMs = at(2026, 8, 31, 16, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        val patient = repository.getPatient(studyId)!!
        val preop = repository.ensurePreopSurveySession(patient.patientRegistrationNumber, at(2026, 8, 31, 16, 10))
            as EnsurePreopResult.Ok
        finalize(preop.session.assessmentId, at(2026, 8, 31, 16, 20))
        assertEquals(ActivationResult.Ok, repository.recordOnboarding(studyId, 0, at(2026, 8, 31, 16, 25)))
        repository.recordSelfEfficacy(studyId, 4, at(2026, 8, 31, 16, 25))
        assertEquals(
            ActivationResult.Ok,
            repository.activatePostoperative(studyId, surgeryEnd, at(2026, 9, 1, 9, 10))
        )
        val hour8 = db.assessmentDao().getByStudyAndHour(studyId, 8)!!
        finalize(hour8.assessmentId, at(2026, 9, 1, 17, 15))

        val ok = repository.discontinueStudy(
            studyId = studyId,
            reason = StudyDiscontinuationReason.Discharge,
            withdrawnAtEpochMs = dischargeAt,
        )
        assertTrue(ok)

        val four = db.assessmentDao().getByStudyAndHour(studyId, 4)!!
        val eight = db.assessmentDao().getByStudyAndHour(studyId, 8)!!
        val twelve = db.assessmentDao().getByStudyAndHour(studyId, 12)!!
        assertEquals(null, four.missingReason)
        assertEquals(MissingReason.DISCHARGED.code, twelve.missingReason)
        assertNull(eight.missingReason)
        assertTrue(eight.patientFinalized)

        val exportedAt = at(2026, 9, 4, 12, 0)
        val rows = repository.buildExportRows("1.83")
        fun status(hour: Int) = rows.single {
            it.patient.studyId == studyId && it.assessment.targetHour == hour
        }.let { ExportStatus.of(it.patient, it.assessment, exportedAt) to it.missingReason }
        assertEquals(ExportStatus.MISSED to null, status(4))
        assertEquals(ExportStatus.COMPLETED to null, status(8))
        assertEquals(ExportStatus.MISSED to MissingReason.DISCHARGED.code, status(12))
        assertTrue(AppConstants.TARGET_HOURS.contains(72))
    }

    @Test
    fun discharge_day_qor_rescue_stays_missed_and_drops_draft_pain() = runBlocking {
        val studyId = "Welpass-910"
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        val dischargeAt = at(2026, 9, 2, 15, 0)
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = "90000010",
            nowMs = at(2026, 8, 31, 16, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        val patient = repository.getPatient(studyId)!!
        val preop = repository.ensurePreopSurveySession(patient.patientRegistrationNumber, at(2026, 8, 31, 16, 10))
            as EnsurePreopResult.Ok
        finalize(preop.session.assessmentId, at(2026, 8, 31, 16, 20))
        assertEquals(ActivationResult.Ok, repository.recordOnboarding(studyId, 0, at(2026, 8, 31, 16, 25)))
        repository.recordSelfEfficacy(studyId, 4, at(2026, 8, 31, 16, 25))
        assertEquals(
            ActivationResult.Ok,
            repository.activatePostoperative(studyId, surgeryEnd, at(2026, 9, 1, 10, 10))
        )
        assertEquals(24, repository.findDischargeQorRescueHour(studyId, dischargeAt))
        // Historical actual-discharge data must not choose the rescue day or be overwritten.
        val legacyActualDischarge = dischargeAt + 86_400_000L
        repository.recordDischargeDatetime(studyId, legacyActualDischarge)
        val qor = db.assessmentDao().getByStudyAndHour(studyId, 24)!!
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = qor.assessmentId,
                painRestNrs = 9,
                freeText = null,
                isDraft = true
            )
        )
        assertTrue(
            repository.confirmStudyDiscontinuation(
                studyId = studyId,
                reason = StudyDiscontinuationReason.Discharge,
                withdrawnAtEpochMs = dischargeAt,
                rescueTargetHour = 24,
                rescueScores = List(15) { 10 }
            ) is StudyDiscontinuationOutcome.Completed
        )
        val saved = db.assessmentDao().getByStudyAndHour(studyId, 24)!!
        assertTrue(saved.preDischargeQorRescue)
        assertEquals(false, saved.patientFinalized)
        assertEquals(dischargeAt, saved.qorRescueSubmittedAtEpochMs)
        assertEquals(dischargeAt, repository.getPatient(studyId)!!.withdrawnAtEpochMs)
        assertEquals(legacyActualDischarge, repository.getPatient(studyId)!!.dischargeDatetimeEpochMs)

        val row = repository.buildExportRows("1.85").single {
            it.patient.studyId == studyId && it.assessment.targetHour == 24
        }
        assertEquals(ExportStatus.MISSED, ExportStatus.of(row.patient, row.assessment, at(2026, 9, 4, 12, 0)))
        assertEquals(150, row.qor15Total)
        assertNull(row.response?.painRestNrs)
        assertEquals("29.0", com.example.postopeprom.domain.DischargeDayQorRescue.hoursSinceT0(surgeryEnd, dischargeAt))
        assertEquals(false, repository.wardPromFinalizeAllowed(saved.assessmentId))
    }

    @Test
    fun stale_draft_write_after_rescue_keeps_rescue_scores() = runBlocking {
        val studyId = "Welpass-914"
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        val dischargeAt = at(2026, 9, 2, 15, 0)
        activateForRescue(studyId, "90000014", surgeryEnd)
        assertTrue(
            repository.confirmStudyDiscontinuation(
                studyId = studyId,
                reason = StudyDiscontinuationReason.Discharge,
                withdrawnAtEpochMs = dischargeAt,
                rescueTargetHour = 24,
                rescueScores = List(15) { 10 }
            ) is StudyDiscontinuationOutcome.Completed
        )
        val qor = db.assessmentDao().getByStudyAndHour(studyId, 24)!!
        val stored = db.promResponseDao().getByAssessmentId(qor.assessmentId)!!
        val staleDraft = stored.copy(
            qor15Breathing = 1,
            qor15Eating = 1,
            qor15Resting = 1,
            qor15Sleeping = 1,
            qor15Hygiene = 1,
            qor15Communication = 1,
            qor15Support = 1,
            qor15Work = 1,
            qor15EmotionControl = 1,
            qor15Happiness = 1,
            qor15ModeratePain = 1,
            qor15SeverePain = 1,
            qor15NauseaVomiting = 1,
            qor15Anxiety = 1,
            qor15Sadness = 1,
            isDraft = true,
            painRestNrs = 7
        )
        assertEquals(false, repository.savePromResponseIfStillOpen(staleDraft))
        val after = db.promResponseDao().getByAssessmentId(qor.assessmentId)!!
        assertEquals(10, after.qor15Breathing)
        assertEquals(10, after.qor15Sadness)
        assertNull(after.painRestNrs)
        assertTrue(db.assessmentDao().getByStudyAndHour(studyId, 24)!!.preDischargeQorRescue)
    }

    @Test
    fun rejected_rescue_does_not_discharge_the_patient() = runBlocking {
        val studyId = "Welpass-913"
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        val dischargeAt = at(2026, 9, 2, 15, 0)
        activateForRescue(studyId, "90000013", surgeryEnd)
        val qor = db.assessmentDao().getByStudyAndHour(studyId, 24)!!
        finalize(qor.assessmentId, at(2026, 9, 2, 10, 0))
        val outcome = repository.confirmStudyDiscontinuation(
            studyId = studyId,
            reason = StudyDiscontinuationReason.Discharge,
            withdrawnAtEpochMs = dischargeAt,
            rescueTargetHour = 24,
            rescueScores = List(15) { 8 }
        )
        assertTrue(outcome is StudyDiscontinuationOutcome.RescueNotSaved)
        assertEquals(false, repository.getPatient(studyId)!!.isWithdrawn)
        assertEquals(false, db.assessmentDao().getByStudyAndHour(studyId, 24)!!.preDischargeQorRescue)
    }

    @Test
    fun rescue_is_not_stored_when_discharge_day_does_not_match() = runBlocking {
        val studyId = "Welpass-911"
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        activateForRescue(studyId, "90000011", surgeryEnd)
        val otherDay = at(2026, 9, 3, 15, 0)
        val rejected = repository.confirmStudyDiscontinuation(
            studyId, StudyDiscontinuationReason.Discharge, otherDay, 24, List(15) { 8 }
        )
        assertTrue(rejected is StudyDiscontinuationOutcome.RescueNotSaved)
        assertEquals(false, repository.getPatient(studyId)!!.isWithdrawn)
        assertEquals(
            false,
            repository.saveDischargeQorRescue(studyId, 24, List(15) { 8 }, otherDay, otherDay)
        )
        val qor = db.assessmentDao().getByStudyAndHour(studyId, 24)!!
        assertEquals(false, qor.preDischargeQorRescue)
        assertNull(qor.qorRescueSubmittedAtEpochMs)
    }

    @Test
    fun rescue_is_not_stored_after_the_regular_survey_is_submitted() = runBlocking {
        val studyId = "Welpass-912"
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        val dischargeAt = at(2026, 9, 2, 15, 0)
        activateForRescue(studyId, "90000012", surgeryEnd)
        val qor = db.assessmentDao().getByStudyAndHour(studyId, 24)!!
        finalize(qor.assessmentId, at(2026, 9, 2, 10, 0))
        assertEquals(
            false,
            repository.saveDischargeQorRescue(studyId, 24, List(15) { 8 }, dischargeAt, dischargeAt)
        )
        assertEquals(false, db.assessmentDao().getByStudyAndHour(studyId, 24)!!.preDischargeQorRescue)
    }

    @Test
    fun discontinuation_without_exit_survey_does_not_record_refusal_or_completion() = runBlocking {
        val sid = "Welpass-920"
        val t0 = at(2026, 9, 1, 10, 0)
        activateForRescue(sid, "99999999", t0)
        val outcome = repository.confirmStudyDiscontinuation(
            studyId = sid, reason = StudyDiscontinuationReason.PatientRequest,
            withdrawnAtEpochMs = t0 + 1000,
            rescueTargetHour = null, rescueScores = null
        )
        assertEquals(StudyDiscontinuationOutcome.Completed, outcome)
        val patient = repository.getPatient(sid)!!
        assertEquals(false, patient.exitSurveyRefused)
        assertNull(patient.usabilityGlobalBurden0to10)
        assertNull(patient.usabilityFutureUse5)
        assertNull(patient.patientExperienceCompletionStatus)
        assertNull(patient.patientExperienceAdministeredAtEpochMs)
        assertTrue(patient.isWithdrawn)
    }

    @Test
    fun discontinuation_preserves_previously_collected_legacy_exit_answers() = runBlocking {
        val sid = "Welpass-921"
        val t0 = at(2026, 9, 1, 10, 0)
        activateForRescue(sid, "99999999", t0)
        val old = repository.getPatient(sid)!!.withExitUsability(
            OutpatientUsabilityAnswers.complete(burden = 4, likert = 3)
        ).copy(patientExperienceComment = "기존 의견")
        db.patientDao().update(old)
        repository.confirmStudyDiscontinuation(
            studyId = sid, reason = StudyDiscontinuationReason.PatientRequest,
            withdrawnAtEpochMs = t0 + 1000,
            rescueTargetHour = null, rescueScores = null
        )
        val saved = repository.getPatient(sid)!!
        assertEquals(old.exitUsabilityAnswers(), saved.exitUsabilityAnswers())
        assertEquals(old.exitSurveyRefused, saved.exitSurveyRefused)
        assertEquals(old.patientExperienceComment, saved.patientExperienceComment)
        assertEquals(old.patientExperienceCompletionStatus, saved.patientExperienceCompletionStatus)
    }

    private suspend fun activateForRescue(studyId: String, registration: String, surgeryEnd: Long) {
        repository.enrollPatient(
            studyId = studyId,
            patientRegistrationNumber = registration,
            nowMs = at(2026, 8, 31, 16, 0),
            isDndEnabled = true,
            dndStartMinuteOfDay = 23 * 60,
            dndEndMinuteOfDay = 7 * 60
        )
        val patient = repository.getPatient(studyId)!!
        val preop = repository.ensurePreopSurveySession(patient.patientRegistrationNumber, at(2026, 8, 31, 16, 10))
            as EnsurePreopResult.Ok
        finalize(preop.session.assessmentId, at(2026, 8, 31, 16, 20))
        assertEquals(ActivationResult.Ok, repository.recordOnboarding(studyId, 0, at(2026, 8, 31, 16, 25)))
        repository.recordSelfEfficacy(studyId, 4, at(2026, 8, 31, 16, 25))
        assertEquals(
            ActivationResult.Ok,
            repository.activatePostoperative(studyId, surgeryEnd, surgeryEnd + 10 * 60_000L)
        )
    }

    private suspend fun finalize(assessmentId: String, atMs: Long) {
        db.promResponseDao().upsert(
            PromResponseEntity(
                assessmentId = assessmentId,
                painRestNrs = 3,
                painMovementNrs = 4,
                nauseaScore = 1,
                vomitingCount = 0,
                vomitingAnswered = true,
                bowelGasPassed = false,
                bowelGasAnswered = true,
                dizzinessScore = 0,
                sedationScore = 0,
                freeText = null,
                submittedAtEpochMs = atMs,
                isDraft = false
            )
        )
        val assessment = db.assessmentDao().getById(assessmentId)!!
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                actualTimeEpochMs = atMs,
                firstSubmittedAtEpochMs = atMs
            )
        )
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, seoul).toInstant().toEpochMilli()
}
