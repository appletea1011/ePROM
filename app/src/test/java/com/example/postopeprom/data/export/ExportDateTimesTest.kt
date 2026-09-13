package com.example.postopeprom.data.export

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class ExportDateTimesTest {
    @Test
    fun `formats seoul offset`() {
        val seoul = ZoneId.of("Asia/Seoul")
        assertEquals(
            "2024-01-01T09:00:00+09:00",
            ExportDateTimes.format(1_704_067_200_000L, seoul)
        )
        assertEquals("", ExportDateTimes.format(null, seoul))
        assertEquals("", ExportDateTimes.format(0L, seoul))
        assertEquals(
            "2024-01-01",
            ExportDateTimes.formatDate(1_704_067_200_000L, seoul)
        )
        assertEquals("", ExportDateTimes.formatDate(null, seoul))
    }
}
