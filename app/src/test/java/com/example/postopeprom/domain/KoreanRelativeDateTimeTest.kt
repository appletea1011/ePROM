package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class KoreanRelativeDateTimeTest {

    private val seoul = ZoneId.of("Asia/Seoul")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(seoul).toInstant().toEpochMilli()

    @Test
    fun `today uses relative word only`() {
        val now = epoch(2026, 9, 5, 22, 0)
        val text = KoreanRelativeDateTime.formatDateTime(
            epochMs = epoch(2026, 9, 5, 18, 0),
            nowEpochMs = now,
            zoneId = seoul
        )
        assertEquals("오늘 오후 6시", text)
    }

    @Test
    fun `tomorrow uses relative word`() {
        val now = epoch(2026, 9, 5, 22, 0)
        val text = KoreanRelativeDateTime.formatDateTime(
            epochMs = epoch(2026, 9, 6, 8, 30),
            nowEpochMs = now,
            zoneId = seoul
        )
        assertEquals("내일 오전 8시 30분", text)
    }

    @Test
    fun `later days keep date and weekday without today or tomorrow`() {
        val now = epoch(2026, 9, 5, 10, 0)
        val text = KoreanRelativeDateTime.formatDateTime(
            epochMs = epoch(2026, 9, 8, 16, 0),
            nowEpochMs = now,
            zoneId = seoul
        )
        assertEquals("9월 8일 화요일 오후 4시", text)
    }

    @Test
    fun `same-day range shares the date prefix`() {
        val now = epoch(2026, 9, 5, 10, 0)
        val text = KoreanRelativeDateTime.formatDateTimeRange(
            startEpochMs = epoch(2026, 9, 6, 16, 0),
            endEpochMs = epoch(2026, 9, 6, 20, 0),
            nowEpochMs = now,
            zoneId = seoul
        )
        assertEquals("내일 오후 4시 ~ 오후 8시", text)
    }
}
