package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingAssistanceTest {

    @Test
    fun labels_match_staff_protocol() {
        assertEquals("표준 설명만으로 사용 가능", OnboardingAssistanceLevel.StandardOnly.labelKo)
        assertEquals("한두 번의 추가 구두 설명 후 사용 가능", OnboardingAssistanceLevel.ExtraVerbal.labelKo)
        assertEquals("반복적인 설명이나 화면 위치 안내 후 사용 가능", OnboardingAssistanceLevel.RepeatedGuidance.labelKo)
        assertEquals("일부 직접적인 조작 도움이 필요", OnboardingAssistanceLevel.PartialHandsOn.labelKo)
        assertEquals("독립적인 사용이 어려움", OnboardingAssistanceLevel.UnableIndependent.labelKo)
        assertEquals(listOf(0, 1, 2, 3, 4), OnboardingAssistanceLevel.entries.map { it.code })
    }

    /** WP-4: 전달 대기 목록에서 도움 수준이 빠진 환자를 바로 알아볼 수 있게 합니다. */
    @Test
    fun handoff_caption_flags_missing_level() {
        assertEquals(
            "수술전 설문 제출 9/29 10:00 · 도움 수준 미기록",
            OnboardingAssistance.handoffCaption("9/29 10:00", null)
        )
        assertEquals("수술전 설문 제출 9/29 10:00", OnboardingAssistance.handoffCaption("9/29 10:00", 2))
        // 다른 태블릿에서 설명한 환자는 도움 수준도 그 태블릿에 있어 미기록으로 표시하지 않습니다(2026-10-06).
        assertEquals(
            "수술전 설명·설문: 다른 태블릿",
            OnboardingAssistance.handoffCaption("제출됨", null, preopOnOtherDevice = true)
        )
    }

    /** 수술전 설문을 제출하고 도움 수준을 저장하기 전에는 등록 화면을 떠날 수 없습니다(2026-09-29). */
    @Test
    fun leaving_enrollment_requires_saved_level_after_submission() {
        assertTrue(OnboardingAssistance.mustRecordBeforeLeaving(submitted = true, saved = false, inspect = false))
        assertFalse(OnboardingAssistance.mustRecordBeforeLeaving(submitted = true, saved = true, inspect = false))
        assertFalse(OnboardingAssistance.mustRecordBeforeLeaving(submitted = false, saved = false, inspect = false))
        assertFalse("화면 점검은 저장하지 않음", OnboardingAssistance.mustRecordBeforeLeaving(true, false, inspect = true))
    }
}
