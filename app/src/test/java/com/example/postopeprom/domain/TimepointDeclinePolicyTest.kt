package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimepointDeclinePolicyTest {

    @Test
    fun preop_decline_is_visible_but_not_enabled() {
        assertFalse(TimepointDeclinePolicy.isEnabled(AppConstants.PREOP_BASELINE_TARGET_HOUR))
        assertFalse(TimepointDeclinePolicy.isEnabled(null))
    }

    @Test
    fun postoperative_decline_is_enabled() {
        AppConstants.TARGET_HOURS.forEach { hour ->
            assertTrue(TimepointDeclinePolicy.isEnabled(hour))
        }
    }
}
