package com.example.postopeprom.data

import androidx.room.Room
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.T0ActivationStatus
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
 * 2026-09-30 연구자 결정: 수술전 설명 뒤 도움 수준 4(독립 사용 불가)를 저장하면
 * 전달 화면의 「드랍」을 거치지 않고 바로 「활성화하지 않음 · 온보딩 후 독립 사용 불가」로 기록합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingLevelFourTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: PostOpRepository
    private val sid = "ePROM-001"
    private val now = 1_800_000_000_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PostOpRepository(db)
    }

    @After fun tearDown() = db.close()

    private suspend fun seedPreopSubmitted() {
        repo.enrollPatient(sid, "99999999", now - 10_000, false, 1380, 420)
        val preop = db.assessmentDao().getByStudyAndHour(sid, AppConstants.PREOP_BASELINE_TARGET_HOUR)!!
        db.assessmentDao().update(preop.copy(patientFinalized = true, firstSubmittedAtEpochMs = now - 9_000))
    }

    @Test fun level_four_records_not_activated_and_leaves_the_handoff_list() = runBlocking {
        seedPreopSubmitted()
        assertEquals(listOf(sid), repo.listHandoffCandidates().map { it.studyId })

        assertEquals(ActivationResult.Ok, repo.recordOnboarding(sid, 4, now))

        val p = repo.getPatient(sid)!!
        assertEquals(4, p.onboardingAssistanceLevel)
        assertEquals(T0ActivationStatus.NotActivated.code, p.t0ActivationStatus)
        assertEquals(ActivationFailureReason.UnableIndependentUse.code, p.activationFailureReason)
        assertEquals(now, p.t0ActivationDatetimeEpochMs)
        assertTrue(repo.listHandoffCandidates().isEmpty())

        // 확정 뒤에는 수준을 바꿔 활성화 기록과 어긋나게 하지 않습니다.
        assertTrue(repo.recordOnboarding(sid, 2, now + 1) is ActivationResult.Failed)
        assertEquals(4, repo.getPatient(sid)!!.onboardingAssistanceLevel)
    }

    @Test fun lower_levels_do_not_touch_activation() = runBlocking {
        seedPreopSubmitted()
        assertEquals(ActivationResult.Ok, repo.recordOnboarding(sid, 3, now))
        val p = repo.getPatient(sid)!!
        assertNull(p.t0ActivationStatus)
        assertNull(p.activationFailureReason)
        assertEquals(listOf(sid), repo.listHandoffCandidates().map { it.studyId })
    }

    @Test fun drop_menu_no_longer_offers_onboarding_failure() {
        assertTrue(ActivationFailureReason.UnableIndependentUse !in ActivationFailureReason.dropMenu)
        assertEquals(
            listOf(
                ActivationFailureReason.IcuAdmission,
                ActivationFailureReason.ImmediateClinicalInability,
                ActivationFailureReason.SurgeryCancelled,
                ActivationFailureReason.Other
            ),
            ActivationFailureReason.dropMenu
        )
        assertEquals("수술 직후 임상적으로 독립 사용 불가", ActivationFailureReason.ImmediateClinicalInability.labelKo)
    }
}
