package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalAssessmentWindowTest {
    private val surgeryEnd = 1_700_000_000_000L

    @Test
    fun stays_connected_until_the_72h_window_closes() {
        val lastHour = AppConstants.TARGET_HOURS.max()
        val planned = surgeryEnd + AppConstants.targetOffsetMillis(lastHour)
        val windowEnd = AppConstants.windowEndInclusiveEpochMs(planned, lastHour)
        assertFalse(FinalAssessmentWindow.hasClosed(surgeryEnd, windowEnd))
        assertTrue(FinalAssessmentWindow.hasClosed(surgeryEnd, windowEnd + 1L))
    }

    @Test
    fun does_not_close_without_a_surgery_end() {
        assertFalse(FinalAssessmentWindow.hasClosed(0L, surgeryEnd + 80 * 3_600_000L))
    }
}
