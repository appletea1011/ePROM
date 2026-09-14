package com.example.postopeprom.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class StudyDiscontinuationWorkflowTest {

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
    fun discontinue_records_reason_time_survey_and_unlocks() = runBlocking {
        val studyId = "Welpass-030"
        enroll(studyId, "30303030")
        submitPreop(studyId, atMs = 1_000L)
        val end = 1_700_000_000_000L
        repository.updateSurgeryEndForStudy(studyId, end)
        repository.lockPatientSession(studyId, end)
        val hour4 = db.assessmentDao().getByStudyAndHour(studyId, AppConstants.TARGET_HOURS.first())!!
        submitHour(hour4.assessmentId, atMs = end + TimeUnit.HOURS.toMillis(4))
        val laterHour = AppConstants.TARGET_HOURS[1]
        db.assessmentDao().update(
            db.assessmentDao().getByStudyAndHour(studyId, laterHour)!!.copy(
                missingReason = MissingReason.REFUSED.code,
                status = AssessmentStatus.MISSED
            )
        )

        val withdrawnAt = end + TimeUnit.HOURS.toMillis(5)
        val dischargedAt = end + TimeUnit.HOURS.toMillis(4)
        val ok = repository.discontinueStudy(
            studyId = studyId,
            reason = StudyDiscontinuationReason.Discharge,
            withdrawnAtEpochMs = withdrawnAt,
            exitSurveyRefused = false,
            usability = OutpatientUsabilityAnswers.complete(burden = 1, likert = 5),
            dischargeEpochMs = dischargedAt
        )
        assertTrue(ok)
        val patient = repository.getPatient(studyId)!!
        assertTrue(patient.isWithdrawn)
        assertEquals(StudyDiscontinuationReason.Discharge.code, patient.withdrawalReasonCode)
        assertEquals(withdrawnAt, patient.withdrawnAtEpochMs)
        assertEquals(dischargedAt, patient.dischargeDatetimeEpochMs)
        assertFalse(patient.exitSurveyRefused)
        assertEquals(1, patient.usabilityGlobalBurden0to10)
        assertEquals(5, patient.usabilityFutureUse5)
        assertNull(repository.getLockedStudyId())
        assertTrue(repository.listRelinkCandidates(null).none { it.studyId == studyId })

        val preop = db.assessmentDao().getByStudyAndHour(studyId, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
        assertTrue(preop.patientFinalized)
        assertNull(preop.missingReason)
        val submitted = db.assessmentDao().getById(hour4.assessmentId)!!
        assertTrue(submitted.patientFinalized)
        assertNull(submitted.missingReason)
        assertEquals(
            MissingReason.REFUSED.code,
            db.assessmentDao().getByStudyAndHour(studyId, laterHour)!!.missingReason
        )
        val remaining = db.assessmentDao().listAssessmentsForStudy(studyId).filter { assessment ->
            assessment.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR &&
                assessment.assessmentId != hour4.assessmentId &&
                assessment.targetHour != laterHour
        }
        assertTrue(remaining.isNotEmpty())
        remaining.forEach { assessment ->
            assertEquals(MissingReason.DISCHARGED.code, assessment.missingReason)
            assertEquals(AssessmentStatus.MISSED, assessment.status)
        }
        repository.lockPatientSession(studyId, withdrawnAt + 1)
        assertNull(repository.getLockedStudyId())
    }

    @Test
    fun refused_exit_survey_does_not_store_usability_and_uses_other_missing_reason() = runBlocking {
        val studyId = "Maxigesic-031"
        enroll(studyId, "31313131")
        submitPreop(studyId, atMs = 2_000L)
        val end = 1_700_100_000_000L
        repository.updateSurgeryEndForStudy(studyId, end)
        repository.lockPatientSession(studyId, end)
        val ok = repository.discontinueStudy(
            studyId = studyId,
            reason = StudyDiscontinuationReason.PatientRequest,
            withdrawnAtEpochMs = end + 10_000L,
            exitSurveyRefused = true,
            usability = OutpatientUsabilityAnswers.complete()
        )
        assertTrue(ok)
        val patient = repository.getPatient(studyId)!!
        assertTrue(patient.exitSurveyRefused)
        assertNull(patient.usabilityGlobalBurden0to10)
        assertNull(patient.usabilityLearnApp5)
        val firstPostop = AppConstants.TARGET_HOURS.first()
        assertEquals(
            MissingReason.OTHER.code,
            db.assessmentDao().getByStudyAndHour(studyId, firstPostop)!!.missingReason
        )
        assertNull(repository.getLockedStudyId())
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
}
