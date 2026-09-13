package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MissingReasonAutoAssignTest {

    @Test
    fun night_window_majority_in_quiet_hours_assigns() {
        val start = epoch(2026, Calendar.AUGUST, 26, 3, 0)
        val end = epoch(2026, Calendar.AUGUST, 26, 5, 0)
        assertTrue(
            MissingReasonAutoAssign.shouldAssignQuietHours(
                windowStartEpochMs = start,
                windowEndInclusiveEpochMs = end,
                quietHoursEnabled = true,
                startMinuteOfDay = 23 * 60,
                endMinuteOfDay = 7 * 60
            )
        )
    }

    @Test
    fun daytime_window_does_not_assign() {
        val start = epoch(2026, Calendar.AUGUST, 26, 10, 0)
        val end = epoch(2026, Calendar.AUGUST, 26, 12, 0)
        assertFalse(
            MissingReasonAutoAssign.shouldAssignQuietHours(
                windowStartEpochMs = start,
                windowEndInclusiveEpochMs = end,
                quietHoursEnabled = true,
                startMinuteOfDay = 23 * 60,
                endMinuteOfDay = 7 * 60
            )
        )
    }

    @Test
    fun evening_window_clipping_quiet_hours_start_does_not_assign() {
        val start = epoch(2026, Calendar.AUGUST, 26, 21, 0)
        val end = epoch(2026, Calendar.AUGUST, 26, 23, 0)
        assertFalse(
            MissingReasonAutoAssign.shouldAssignQuietHours(
                windowStartEpochMs = start,
                windowEndInclusiveEpochMs = end,
                quietHoursEnabled = true,
                startMinuteOfDay = 23 * 60,
                endMinuteOfDay = 7 * 60
            )
        )
    }

    @Test
    fun disabled_quiet_hours_never_assigns() {
        val start = epoch(2026, Calendar.AUGUST, 26, 3, 0)
        val end = epoch(2026, Calendar.AUGUST, 26, 5, 0)
        assertFalse(
            MissingReasonAutoAssign.shouldAssignQuietHours(
                windowStartEpochMs = start,
                windowEndInclusiveEpochMs = end,
                quietHoursEnabled = false,
                startMinuteOfDay = 23 * 60,
                endMinuteOfDay = 7 * 60
            )
        )
    }

    @Test
    fun legacy_codes_map_to_new_reasons() {
        assertEquals(MissingReason.QUIET_HOURS, MissingReason.fromCode("asleep"))
        assertEquals("quiet_hours", MissingReason.canonicalCode("asleep"))
        assertEquals("other", MissingReason.canonicalCode("procedure"))
        assertEquals("other", MissingReason.canonicalCode("too_unwell"))
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
