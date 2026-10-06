package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.export.ExportStatus
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.MissingReason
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

/**
 * 2026-10-06 연구자 결정: 수술전 설명·설문을 한 태블릿(A)에서 하고 수술 후 전달은 다른 태블릿(B)에서 할 수 있습니다.
 * B는 등록 뒤 「다른 태블릿에서 설명·설문 완료」로 수술전 설문 없이 전달 목록에 올리고(도움 수준 입력 없음),
 * A는 드랍의 「다른 태블릿에서 진행」으로 자료를 남긴 채 전달 목록에서 뺍니다(활성화 실패로 세지 않음).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OtherDeviceHandoffTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val sid = "Welpass-005"
    private val reg = "99999999"
    private val now = System.currentTimeMillis()
    private val minute = 60_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
        runBlocking { repo.enrollPatient(sid, reg, now - 30 * minute, true, 1380, 420) }
    }

    @After fun tearDown() = db.close()

    private suspend fun preop() = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!

    private suspend fun submitPreopHere() {
        val p = preop()
        db.assessmentDao().update(p.copy(patientFinalized = true, firstSubmittedAtEpochMs = now - 20 * minute))
        db.promResponseDao().upsert(
            PromResponseEntity(assessmentId = p.assessmentId, freeText = null, painRestNrs = 4, isDraft = false)
        )
    }

    @Test fun ward_tablet_skips_the_preop_survey_and_activates_without_a_help_level() = runBlocking {
        assertEquals(ActivationResult.Ok, repo.markPreopDoneOnOtherDevice(reg, now - 10 * minute))

        val p = preop()
        assertFalse(p.patientFinalized)
        assertEquals(MissingReason.OTHER_DEVICE.code, p.missingReason)
        val candidate = repo.listHandoffCandidates().single()
        assertEquals(sid, candidate.studyId)
        assertTrue(candidate.preopOnOtherDevice)
        assertNull(candidate.onboardingAssistanceLevel)
        // 등록 취소로 지워지지 않고, 이 태블릿에서 수술전 설문을 다시 열지 않습니다.
        assertFalse(repo.abandonIncompleteEnrollment(sid))
        assertTrue(repo.ensurePreopSurveySession(reg, now) is EnsurePreopResult.Failed)

        assertEquals(ActivationResult.Ok, repo.activatePostoperative(sid, now - 2 * 60 * minute, now))
        val preopRow = repo.buildExportRows("test").single { it.assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR }
        assertEquals(ExportStatus.MISSED, preopRow.status)
        assertEquals(MissingReason.OTHER_DEVICE.code, preopRow.missingReason)
    }

    @Test fun ward_tablet_cannot_mark_a_survey_already_submitted_here() = runBlocking {
        submitPreopHere()
        assertTrue(repo.markPreopDoneOnOtherDevice(reg, now) is ActivationResult.Failed)
        assertNull(preop().missingReason)
    }

    @Test fun clinic_tablet_drop_keeps_data_and_is_not_a_screen_failure() = runBlocking {
        submitPreopHere()
        repo.recordOnboarding(sid, 1, now - 15 * minute)
        assertEquals(1, repo.listHandoffCandidates().size)

        assertEquals(ActivationResult.Ok, repo.markContinuedOnOtherDevice(sid, now))

        val patient = repo.getPatient(sid)!!
        assertEquals(T0ActivationStatus.OtherDevice.code, patient.t0ActivationStatus)
        assertEquals(false, patient.activationScreenFailure)
        assertNull(patient.activationFailureReason)
        assertEquals(1, patient.onboardingAssistanceLevel)
        assertTrue(repo.listHandoffCandidates().isEmpty())
        assertNotNull(db.promResponseDao().getByAssessmentId(preop().assessmentId))
        assertTrue(repo.activatePostoperative(sid, now - 60 * minute, now + 1) is ActivationResult.Failed)
        assertEquals(1, repo.buildExportRows("test").size)
    }
}
