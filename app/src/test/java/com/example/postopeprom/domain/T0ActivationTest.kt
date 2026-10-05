package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class T0ActivationTest {

    @Test
    fun activate_requires_t0_and_rejects_onboarding_level_4() {
        assertNotNull(T0ActivationRules.validateActivate(0L, 0))
        assertNull(T0ActivationRules.validateActivate(1_000L, 0))
        assertEquals(
            "온보딩 수준 4는 수술후 활성화를 허용하지 않습니다.",
            T0ActivationRules.validateActivate(1_000L, 4)
        )
        assertNull(T0ActivationRules.validateActivate(1_000L, 3))
    }

    /** 2026-09-29 연구자 결정: 미래 T0는 지금부터 4시간 뒤까지. 모든 창이 닫힌 과거 T0는 막음. */
    @Test
    fun t0_timing_allows_up_to_four_hours_ahead_and_rejects_fully_closed_past() {
        val now = 1_800_000_000_000L
        val hour = 3_600_000L
        assertNull(T0ActivationRules.validateActivate(now + 4 * hour, 0, now))
        assertNotNull(T0ActivationRules.validateActivate(now + 4 * hour + 60_000L, 0, now))
        assertNull(T0ActivationRules.validateActivate(now - 73 * hour, 0, now))
        assertNotNull(T0ActivationRules.validateActivate(now - 75 * hour, 0, now))
        assertFalse(T0ActivationRules.isStale(now - 23 * hour, now))
        assertTrue(T0ActivationRules.isStale(now - 25 * hour, now))
        assertEquals("지금부터 2시간 10분 전", T0ActivationRules.offsetFromNow(now - 130 * 60_000L, now))
        assertEquals("지금부터 3시간 뒤", T0ActivationRules.offsetFromNow(now + 3 * hour, now))
        assertEquals("지금부터 3일 2시간 전", T0ActivationRules.offsetFromNow(now - 74 * hour - 20 * 60_000L, now))
    }

    /** 2026-09-29 연구자 결정: T0 수정은 첫 수술후 시점(4시간) 입력 창이 열리기 전까지만. 방해금지와 무관. */
    @Test
    fun t0_change_locks_when_the_first_postoperative_window_opens() {
        val t0 = 1_800_000_000_000L
        val hour = 3_600_000L
        val opensAt = T0ActivationRules.firstWindowOpensAtEpochMs(t0)
        assertEquals(t0 + 3 * hour, opensAt)
        assertNull(T0ActivationRules.changeLockedProblem(t0, opensAt - 1))
        assertEquals(
            "첫 설문(수술 후 4시간) 입력 창이 열려 수술 종료 시각을 고칠 수 없습니다.",
            T0ActivationRules.changeLockedProblem(t0, opensAt)
        )
        assertNull("T0가 없으면 잠그지 않음", T0ActivationRules.changeLockedProblem(0L, opensAt))
    }

    /** 2026-10-06 연구자 결정: 입력 실수 대비로 첫 창이 열려도 활성화 후 30분까지는, 환자 기록이 없으면 고칠 수 있음. */
    @Test
    fun surgery_end_stays_editable_for_thirty_minutes_after_activation_without_patient_records() {
        val hour = 3_600_000L
        val minute = 60_000L
        val activatedAt = 1_800_000_000_000L
        // 수술 종료를 3시간 30분 전으로 넣어 첫 창(T0 + 3h)이 활성화 30분 전에 이미 열린 경우.
        val t0 = activatedAt - 3 * hour - 30 * minute
        val rule = { now: Long, record: Boolean ->
            T0ActivationRules.surgeryEndChangeLockedProblem(t0, activatedAt, record, now)
        }
        assertNull(rule(activatedAt + 29 * minute, false))
        assertEquals(
            "환자가 수술후 설문에 이미 응답해 수술 종료 시각을 고칠 수 없습니다.",
            rule(activatedAt + 10 * minute, true)
        )
        assertEquals(
            "첫 설문(수술 후 4시간) 입력 창이 열렸고 활성화 후 30분이 지나 수술 종료 시각을 고칠 수 없습니다.",
            rule(activatedAt + 30 * minute, false)
        )
        assertEquals(activatedAt + 30 * minute, T0ActivationRules.surgeryEndEditableUntilEpochMs(t0, activatedAt))

        // 첫 창이 30분 유예보다 늦게 열리면 지금처럼 창이 열리기 전까지.
        val lateT0 = activatedAt
        val opensAt = T0ActivationRules.firstWindowOpensAtEpochMs(lateT0)
        assertNull(T0ActivationRules.surgeryEndChangeLockedProblem(lateT0, activatedAt, false, opensAt - 1))
        assertNotNull(T0ActivationRules.surgeryEndChangeLockedProblem(lateT0, activatedAt, false, opensAt))
        assertEquals(opensAt, T0ActivationRules.surgeryEndEditableUntilEpochMs(lateT0, activatedAt))

        // 활성화 시각이 없는 옛 환자는 유예 없이 첫 창 기준.
        assertEquals(
            T0ActivationRules.changeLockedProblem(t0, activatedAt),
            T0ActivationRules.surgeryEndChangeLockedProblem(t0, null, false, activatedAt)
        )
    }

    @Test
    fun all_failure_reasons_are_accepted_and_other_text_is_optional() {
        ActivationFailureReason.entries.forEach { reason ->
            assertNull(T0ActivationRules.validateDoNotActivate(reason, null))
        }
        assertNull(T0ActivationRules.validateDoNotActivate(ActivationFailureReason.Other, ""))
        assertNull(T0ActivationRules.validateDoNotActivate(ActivationFailureReason.Other, "자유 기술"))
        assertNotNull(T0ActivationRules.validateDoNotActivate(null, null))
    }

    @Test
    fun legacy_null_status_may_keep_existing_schedule_semantics() {
        assertTrue(T0ActivationRules.mayCreatePostoperativeSchedule(null, 10L))
        assertTrue(T0ActivationRules.mayCreatePostoperativeSchedule("activated", 10L))
        assertFalse(T0ActivationRules.mayCreatePostoperativeSchedule("not_activated", 10L))
        assertFalse(T0ActivationRules.mayCreatePostoperativeSchedule("activated", 0L))
    }

    @Test
    fun onboarding_validation_bounds() {
        assertNotNull(OnboardingAssistance.validate(null))
        assertNotNull(OnboardingAssistance.validate(5))
        assertNull(OnboardingAssistance.validate(4))
        assertNull(OnboardingAssistance.validate(0))
        assertTrue(OnboardingAssistanceLevel.blocksActivation(4))
        assertFalse(OnboardingAssistanceLevel.blocksActivation(3))
    }
}
