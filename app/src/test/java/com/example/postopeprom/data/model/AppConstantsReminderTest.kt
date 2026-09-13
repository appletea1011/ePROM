package com.example.postopeprom.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class AppConstantsReminderTest {

    @Test
    fun nextRepeatReminderEpochMs_stepsEveryIntervalFromFirstTrigger() {
        val interval = AppConstants.REMINDER_INTERVAL_MINUTES
        val stepMs = TimeUnit.MINUTES.toMillis(interval)
        val first = 0L
        val windowEnd = TimeUnit.HOURS.toMillis(2)
        assertEquals(stepMs, AppConstants.nextRepeatReminderEpochMs(first, 0L, windowEnd))
        assertEquals(stepMs * 2, AppConstants.nextRepeatReminderEpochMs(first, stepMs, windowEnd))
        assertEquals(stepMs * 3, AppConstants.nextRepeatReminderEpochMs(first, stepMs * 2 + 1, windowEnd))
    }

    @Test
    fun nextRepeatReminderEpochMs_returnsNullAfterWindowEnd() {
        val first = 0L
        val windowEnd = TimeUnit.MINUTES.toMillis(45)
        assertNull(AppConstants.nextRepeatReminderEpochMs(first, windowEnd + 1, windowEnd))
    }

    @Test
    fun nextChainedRepeatEpochMs_schedulesIntervalAfterLastFire() {
        val interval = AppConstants.REMINDER_INTERVAL_MINUTES
        val fired = TimeUnit.MINUTES.toMillis(20)
        val windowEnd = TimeUnit.HOURS.toMillis(2)
        assertEquals(
            fired + TimeUnit.MINUTES.toMillis(interval),
            AppConstants.nextChainedRepeatEpochMs(fired, windowEnd)
        )
    }

    @Test
    fun nextChainedRepeatEpochMs_returnsNullWhenNextWouldExceedWindow() {
        val interval = AppConstants.REMINDER_INTERVAL_MINUTES
        val fired = TimeUnit.MINUTES.toMillis(30)
        val windowEnd = fired + TimeUnit.MINUTES.toMillis(interval) - 1
        assertNull(AppConstants.nextChainedRepeatEpochMs(fired, windowEnd))
    }

    @Test
    fun nextChainedRepeatEpochMs_allowsFireAtInclusiveWindowEnd() {
        val interval = AppConstants.REMINDER_INTERVAL_MINUTES
        val windowEnd = TimeUnit.HOURS.toMillis(2)
        val fired = windowEnd - TimeUnit.MINUTES.toMillis(interval)
        assertEquals(windowEnd, AppConstants.nextChainedRepeatEpochMs(fired, windowEnd))
        assertNull(AppConstants.nextChainedRepeatEpochMs(windowEnd, windowEnd))
    }
}
