package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DndTimeFormatTest {

    @Test
    fun parse_fourDigits_afternoon() {
        assertEquals(15 * 60 + 30, DndTimeFormat.parseCompactToMinuteOfDay("1530"))
        assertEquals(15 * 60 + 30, DndTimeFormat.parseCompactToMinuteOfDay("15:30"))
    }

    @Test
    fun parse_fourDigits_morning() {
        assertEquals(6 * 60, DndTimeFormat.parseCompactToMinuteOfDay("0600"))
    }

    @Test
    fun parse_threeDigits() {
        assertEquals(9 * 60 + 30, DndTimeFormat.parseCompactToMinuteOfDay("930"))
    }

    @Test
    fun parse_hoursOnly() {
        assertEquals(22 * 60, DndTimeFormat.parseCompactToMinuteOfDay("22"))
    }

    @Test
    fun parse_invalid() {
        assertNull(DndTimeFormat.parseCompactToMinuteOfDay(""))
        assertNull(DndTimeFormat.parseCompactToMinuteOfDay("2460"))
        assertNull(DndTimeFormat.parseCompactToMinuteOfDay("1561"))
        assertNull(DndTimeFormat.parseCompactToMinuteOfDay("24"))
    }

    @Test
    fun format_roundTrip() {
        assertEquals("1530", DndTimeFormat.minuteOfDayToCompact(15 * 60 + 30))
        assertEquals("0600", DndTimeFormat.minuteOfDayToCompact(6 * 60))
        assertEquals("0000", DndTimeFormat.minuteOfDayToCompact(0))
        assertEquals("2345", DndTimeFormat.minuteOfDayToCompact(23 * 60 + 45))
    }

    @Test
    fun format_out_of_range_is_clamped() {
        assertEquals("0000", DndTimeFormat.minuteOfDayToCompact(-40))
        assertEquals("2359", DndTimeFormat.minuteOfDayToCompact(10_000))
        assertEquals("00:00", DndTimeFormat.minuteOfDayToDisplay(-1))
        assertEquals("23:59", DndTimeFormat.minuteOfDayToDisplay(2000))
    }
}
