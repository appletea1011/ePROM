package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.T0ActivationStatus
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StaffEnrollmentLifecycleTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: PostOpRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
        repository = PostOpRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    /** 2026-11-16: 데이터를 지워도 다음 번호 제안은 이 태블릿에서 쓴 가장 큰 번호 다음부터 이어집니다. */
    @Test
    fun next_serial_keeps_counting_after_deleting_data() = runBlocking {
        repository.enrollPatient("Welpass-001", "99999991", 1_000L, true, 1380, 420)
        repository.enrollPatient("Welpass-002", "99999992", 1_000L, true, 1380, 420)
        repository.enrollPatient("Maxigesic-001", "99999993", 1_000L, true, 1380, 420)
        assertEquals(3, repository.nextSerialForStudy("Welpass"))

        assertTrue(repository.deleteStudyPayloadAndClearSessionLockIfNeeded("Welpass-002"))
        assertEquals(3, repository.nextSerialForStudy("Welpass"))

        repository.deleteAllStudyPayloadAndClearSessionLock()
        assertTrue(db.patientDao().listAll().isEmpty())
        assertEquals(3, repository.nextSerialForStudy("Welpass"))
        assertEquals(2, repository.nextSerialForStudy("Maxigesic"))

        // 제안만 바뀝니다. 지운 번호를 직접 골라 다시 등록하는 것은 막지 않습니다.
        repository.enrollPatient("Welpass-001", "99999994", 2_000L, true, 1380, 420)
        assertNotNull(repository.getPatient("Welpass-001"))
        assertEquals(3, repository.nextSerialForStudy("Welpass"))
    }

    @Test
    fun abandon_unsubmitted_enrollment_frees_study_id() = runBlocking {
        repository.enrollPatient("Welpass-001", "99999999", 1_000L, true, 1380, 420)
        assertNotNull(repository.getPatient("Welpass-001"))
        assertEquals(2, repository.nextSerialForStudy("Welpass"))

        assertTrue(repository.abandonIncompleteEnrollment("Welpass-001"))
        assertNull(repository.getPatient("Welpass-001"))
        assertTrue(db.assessmentDao().listAssessmentsForStudy("Welpass-001").isEmpty())
        assertTrue(db.sessionDao().listPolicyHistoryForStudy("Welpass-001").isEmpty())
        assertEquals(1, repository.nextSerialForStudy("Welpass"))

        repository.enrollPatient("Welpass-001", "88888888", 2_000L, true, 1380, 420)
        assertEquals("88888888", repository.getPatient("Welpass-001")?.patientRegistrationNumber)
    }

    @Test
    fun abandon_does_not_delete_submitted_preop_or_activated() = runBlocking {
        repository.enrollPatient("Welpass-002", "77777777", 1_000L, true, 1380, 420)
        val preop = db.assessmentDao().getByStudyAndHour(
            "Welpass-002",
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        )!!
        db.assessmentDao().update(
            preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = 1_200L)
        )
        assertFalse(repository.abandonIncompleteEnrollment("Welpass-002"))
        assertNotNull(repository.getPatient("Welpass-002"))

        repository.enrollPatient("Welpass-003", "66666666", 1_000L, true, 1380, 420)
        repository.recordOnboarding("Welpass-003", 1, 1_100L)
        val storedOnboard = repository.getPatient("Welpass-003")!!
        assertEquals(1, storedOnboard.onboardingAssistanceLevel)
        assertNull(storedOnboard.additionalInstructionCount)
        assertNull(storedOnboard.onboardingDurationSec)
        val preop3 = db.assessmentDao().getByStudyAndHour(
            "Welpass-003",
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        )!!
        db.assessmentDao().update(
            preop3.copy(patientFinalized = true, firstSubmittedAtEpochMs = 1_200L)
        )
        assertTrue(
            repository.activatePostoperative("Welpass-003", 2_000_000L, 3_000L) is ActivationResult.Ok
        )
        assertFalse(repository.abandonIncompleteEnrollment("Welpass-003"))
        assertEquals(
            T0ActivationStatus.Activated.code,
            repository.getPatient("Welpass-003")?.t0ActivationStatus
        )
    }

    @Test
    fun discharge_discontinue_records_confirmation_time_without_actual_discharge_input() = runBlocking {
        repository.enrollPatient("Welpass-004", "55555555", 1_000L, true, 1380, 420)
        val preop = db.assessmentDao().getByStudyAndHour(
            "Welpass-004",
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        )!!
        db.assessmentDao().update(
            preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = 1_200L)
        )
        repository.recordOnboarding("Welpass-004", 0, 1_300L)
        repository.activatePostoperative("Welpass-004", 2_000_000L, 3_000L)
        repository.lockPatientSession("Welpass-004", 3_000L)
        assertTrue(
            repository.discontinueStudy(
                studyId = "Welpass-004",
                reason = StudyDiscontinuationReason.Discharge,
                withdrawnAtEpochMs = 3_500_000L,
            )
        )
        assertNull(repository.getPatient("Welpass-004")?.dischargeDatetimeEpochMs)
        assertEquals(3_500_000L, repository.getPatient("Welpass-004")?.withdrawnAtEpochMs)
        assertEquals("discharge", repository.getPatient("Welpass-004")?.withdrawalReasonCode)

        repository.enrollPatient("Maxigesic-001", "44444444", 1_000L, true, 1380, 420)
        val preopB = db.assessmentDao().getByStudyAndHour(
            "Maxigesic-001",
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        )!!
        db.assessmentDao().update(
            preopB.copy(patientFinalized = true, firstSubmittedAtEpochMs = 1_200L)
        )
        repository.recordOnboarding("Maxigesic-001", 0, 1_300L)
        repository.activatePostoperative("Maxigesic-001", 2_000_000L, 3_000L)
        assertTrue(
            repository.discontinueStudy(
                studyId = "Maxigesic-001",
                reason = StudyDiscontinuationReason.PatientRequest,
                withdrawnAtEpochMs = 4_000_000L,
            )
        )
        assertNull(repository.getPatient("Maxigesic-001")?.dischargeDatetimeEpochMs)
    }
}
