package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.ActivationResult
import com.example.postopeprom.domain.ActivationStatus
import com.example.postopeprom.domain.OnboardingValidation
import com.example.postopeprom.domain.StudyIds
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

/**
 * P0-1 + P1-1: activation gating, onboarding validation, level-4 block.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActivationAndOnboardingTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository
    private val studyId = StudyIds.format("Welpass", 831)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(), AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun enroll() {
        repository.enrollPatient(studyId, "88300001", 1_000L, true, 1380, 420)
    }

    private suspend fun postopHours(): List<Int> =
        db.assessmentDao().listAssessmentsForStudy(studyId)
            .map { it.targetHour }
            .filter { it != AppConstants.PREOP_BASELINE_TARGET_HOUR }
            .sorted()

    @Test
    fun no_postoperative_assessments_before_activation() = runBlocking {
        enroll()
        assertTrue(postopHours().isEmpty())
    }

    @Test
    fun activation_creates_exactly_the_twelve_targets() = runBlocking {
        enroll()
        val result = repository.activatePatient(studyId, t0EpochMs = 5_000_000L, nowMs = 2_000L)
        assertEquals(ActivationResult.Activated, result)
        assertEquals(AppConstants.TARGET_HOURS.sorted(), postopHours())
        val patient = db.patientDao().getByStudyId(studyId)!!
        assertEquals(ActivationStatus.ACTIVATED, patient.t0ActivationStatus)
        assertEquals(2_000L, patient.t0ActivationAtEpochMs)
        assertEquals(5_000_000L, patient.surgeryEndTimeEpochMs)
    }

    @Test
    fun not_activated_keeps_preop_row_but_no_postop_schedule() = runBlocking {
        enroll()
        repository.markNotActivated(studyId, ActivationFailureReason.SurgeryCancelled, null, 3_000L)
        val patient = db.patientDao().getByStudyId(studyId)!!
        assertEquals(ActivationStatus.NOT_ACTIVATED, patient.t0ActivationStatus)
        assertEquals(true, patient.activationScreenFailure)
        assertEquals("surgery_cancelled", patient.activationFailureReason)
        // preop baseline row remains; no postoperative assessments.
        assertTrue(
            db.assessmentDao().listAssessmentsForStudy(studyId)
                .any { it.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR }
        )
        assertTrue(postopHours().isEmpty())
        // even if a later schedule sync fires, not_activated stays empty.
        repository.updateSurgeryEndForStudy(studyId, 5_000_000L)
        assertTrue(postopHours().isEmpty())
    }

    @Test
    fun other_reason_keeps_text_only_for_other() = runBlocking {
        enroll()
        repository.markNotActivated(studyId, ActivationFailureReason.Other, "특이 사유", 3_000L)
        assertEquals("특이 사유", db.patientDao().getByStudyId(studyId)!!.activationFailureOtherText)

        repository.markNotActivated(studyId, ActivationFailureReason.IcuAdmission, "ignored", 4_000L)
        assertNull(db.patientDao().getByStudyId(studyId)!!.activationFailureOtherText)
    }

    @Test
    fun onboarding_level_4_blocks_activation() = runBlocking {
        enroll()
        assertEquals(
            OnboardingValidation.Ok,
            repository.saveOnboarding(studyId, 2, 4, 3, 120, 1_500L)
        )
        val result = repository.activatePatient(studyId, 5_000_000L, 2_000L)
        assertEquals(
            ActivationResult.Blocked(ActivationFailureReason.UnableIndependentUseAfterOnboarding),
            result
        )
        // Blocked activation does not create a schedule.
        assertTrue(postopHours().isEmpty())
        // Researcher then records the not-activated decision.
        repository.markNotActivated(
            studyId, ActivationFailureReason.UnableIndependentUseAfterOnboarding, null, 2_100L
        )
        assertEquals(
            "unable_independent_use_after_onboarding",
            db.patientDao().getByStudyId(studyId)!!.activationFailureReason
        )
    }

    @Test
    fun onboarding_validation_rejects_out_of_range() = runBlocking {
        enroll()
        assertTrue(repository.saveOnboarding(studyId, 6, 2, 0, 0, 1_500L) is OnboardingValidation.Invalid)
        assertTrue(repository.saveOnboarding(studyId, 3, 5, 0, 0, 1_500L) is OnboardingValidation.Invalid)
        assertTrue(repository.saveOnboarding(studyId, 3, 2, -1, 0, 1_500L) is OnboardingValidation.Invalid)
        assertTrue(repository.saveOnboarding(studyId, 3, 2, 0, -5, 1_500L) is OnboardingValidation.Invalid)
        // valid ordering recorded for export (onboarding before activation).
        assertEquals(OnboardingValidation.Ok, repository.saveOnboarding(studyId, 3, 1, 1, 60, 1_500L))
        val p = db.patientDao().getByStudyId(studyId)!!
        assertEquals(1_500L, p.onboardingRecordedAtEpochMs)
        assertTrue(p.onboardingRecordedAtEpochMs!! < 2_000L) // before a later activation time
    }
}
