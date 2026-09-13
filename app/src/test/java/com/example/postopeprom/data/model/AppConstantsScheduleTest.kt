package com.example.postopeprom.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class AppConstantsScheduleTest {

    @Test
    fun release_target_hours() {
        val expected = listOf(4, 8, 12, 16, 20, 24, 32, 40, 48, 56, 64, 72)
        assertEquals(expected, AppConstants.TARGET_HOURS)
    }

    @Test
    fun qor15_at_24_48_72_hours() {
        assertEquals(setOf(24, 48, 72), AppConstants.QOR15_TARGET_HOURS)
    }

    @Test
    fun window_half_width_one_hour_for_early_timepoints() {
        listOf(4, 8, 12, 16, 20, 24).forEach { hour ->
            assertEquals(
                TimeUnit.HOURS.toMillis(1),
                AppConstants.windowHalfWidthMillis(hour)
            )
        }
    }

    @Test
    fun window_half_width_two_hours_for_late_timepoints() {
        listOf(32, 40, 48, 56, 64, 72).forEach { hour ->
            assertEquals(
                TimeUnit.HOURS.toMillis(2),
                AppConstants.windowHalfWidthMillis(hour)
            )
        }
    }

    @Test
    fun reminder_interval_is_30_minutes() {
        assertEquals(30L, AppConstants.REMINDER_INTERVAL_MINUTES)
    }

    @Test
    fun reminder_slots_skip_window_end_and_default_to_planned_time() {
        val planned = 1_700_000_000_000L
        assertEquals(4, AppConstants.reminderOptionCount(4))
        assertEquals(8, AppConstants.reminderOptionCount(48))
        assertEquals(
            AppConstants.windowStartEpochMs(planned, 4),
            AppConstants.reminderOptionTriggerEpochMs(planned, 4, 0)
        )
        assertEquals(
            planned,
            AppConstants.reminderOptionTriggerEpochMs(
                planned,
                4,
                AppConstants.defaultReminderOptionIndex(4)
            )
        )
        assertEquals(
            planned,
            AppConstants.reminderOptionTriggerEpochMs(
                planned,
                48,
                AppConstants.defaultReminderOptionIndex(48)
            )
        )
        assertEquals(
            AppConstants.windowEndInclusiveEpochMs(planned, 4) -
                TimeUnit.MINUTES.toMillis(30),
            AppConstants.reminderOptionTriggerEpochMs(
                planned,
                4,
                AppConstants.reminderOptionCount(4) - 1
            )
        )
        assertEquals(
            TimeUnit.MINUTES.toMillis(30),
            AppConstants.reminderOptionTriggerEpochMs(planned, 4, 1) -
                AppConstants.reminderOptionTriggerEpochMs(planned, 4, 0)
        )
        assertEquals(
            AppConstants.windowEndInclusiveEpochMs(planned, 4) -
                TimeUnit.MINUTES.toMillis(10),
            AppConstants.finalReminderEpochMs(planned, 4)
        )
    }
}
