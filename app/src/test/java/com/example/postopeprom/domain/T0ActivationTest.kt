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
        assertNotNull(OnboardingAssistance.validate(null, 0, 0))
        assertNotNull(OnboardingAssistance.validate(5, 0, 0))
        assertNotNull(OnboardingAssistance.validate(0, -1, 0))
        assertNotNull(OnboardingAssistance.validate(0, 0, -1))
        assertNull(OnboardingAssistance.validate(4, 0, 0))
        assertTrue(OnboardingAssistanceLevel.blocksActivation(4))
        assertFalse(OnboardingAssistanceLevel.blocksActivation(3))
    }
}
