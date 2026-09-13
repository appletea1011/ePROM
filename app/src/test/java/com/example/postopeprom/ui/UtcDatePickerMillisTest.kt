package com.example.postopeprom.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UtcDatePickerMillisTest {

    @Test
    fun round_trips_iso_date_in_range() {
        val millis = UtcDatePickerMillis.fromIsoDate("2026-09-08")
        assertEquals("2026-09-08", UtcDatePickerMillis.toIsoDate(millis!!))
    }

    @Test
    fun rejects_blank_and_out_of_range_years() {
        assertNull(UtcDatePickerMillis.fromIsoDate(""))
        assertNull(UtcDatePickerMillis.fromIsoDate("1999-12-31"))
        assertNull(UtcDatePickerMillis.fromIsoDate("2101-01-01"))
        assertNull(UtcDatePickerMillis.fromIsoDate("not-a-date"))
    }
}
