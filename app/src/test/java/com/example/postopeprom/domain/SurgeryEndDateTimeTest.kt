package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime
import java.util.Calendar
import java.util.TimeZone

class SurgeryEndDateTimeTest {

    @Test
    fun parse_knownInstant() {
        val ms = SurgeryEndDateTime.parseEpochMillis("2026-04-11", "1530")
        assertNotNull(ms)
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = ms!!
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.APRIL, cal.get(Calendar.MONTH))
        assertEquals(11, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(15, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
    }

    @Test
    fun roundToTenMinutes_nearestStep() {
        assertEquals(
            LocalTime.of(14, 40),
            SurgeryEndDateTime.roundToTenMinutes(LocalTime.of(14, 37))
        )
        assertEquals(
            LocalTime.of(14, 30),
            SurgeryEndDateTime.roundToTenMinutes(LocalTime.of(14, 34))
        )
        assertEquals(
            LocalTime.of(23, 50),
            SurgeryEndDateTime.roundToTenMinutes(LocalTime.of(23, 57))
        )
    }

    @Test
    fun nowDefaultHhmm_usesTenMinuteSteps() {
        val hhmm = SurgeryEndDateTime.nowDefaultHhmm(LocalTime.of(9, 8))
        assertEquals("0910", hhmm)
    }
}
