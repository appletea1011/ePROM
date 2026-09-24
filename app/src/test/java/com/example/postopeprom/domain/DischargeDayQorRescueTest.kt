package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DischargeDayQorRescueTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun discharge_day_matches_the_qor_planned_that_calendar_day() {
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        assertEquals(24, DischargeDayQorRescue.scheduledHour(surgeryEnd, at(2026, 9, 2, 15, 0), seoul))
        assertEquals(48, DischargeDayQorRescue.scheduledHour(surgeryEnd, at(2026, 9, 3, 8, 0), seoul))
        assertEquals(72, DischargeDayQorRescue.scheduledHour(surgeryEnd, at(2026, 9, 4, 18, 0), seoul))
        assertNull(DischargeDayQorRescue.scheduledHour(surgeryEnd, at(2026, 9, 1, 20, 0), seoul))
    }

    @Test
    fun already_collected_qor_is_not_offered_again() {
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        val discharge = at(2026, 9, 2, 15, 0)
        assertEquals(24, DischargeDayQorRescue.shouldOffer(surgeryEnd, discharge, false, seoul))
        assertNull(DischargeDayQorRescue.shouldOffer(surgeryEnd, discharge, true, seoul))
    }

    @Test
    fun elapsed_hours_since_t0_are_one_decimal() {
        val surgeryEnd = at(2026, 9, 1, 10, 0)
        val submitted = surgeryEnd + 26L * 3_600_000L + 30L * 60_000L
        assertEquals("26.5", DischargeDayQorRescue.hoursSinceT0(surgeryEnd, submitted))
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(seoul).toInstant().toEpochMilli()
}
