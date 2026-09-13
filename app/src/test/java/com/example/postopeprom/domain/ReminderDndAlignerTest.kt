package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReminderDndAlignerTest {

    @Test
    fun isInDndAt_sameDay() {
        // 알람 금지 10:00~15:00
        assertTrue(
            ReminderDndAligner.isInDndAt(
                epochMs = cal(12, 0),
                dndStartMinuteOfDay = 10 * 60,
                dndEndMinuteOfDay = 15 * 60
            )
        )
        // 종료 시각은 미포함
        assertFalse(
            ReminderDndAligner.isInDndAt(
                epochMs = cal(15, 0),
                dndStartMinuteOfDay = 10 * 60,
                dndEndMinuteOfDay = 15 * 60
            )
        )
    }

    @Test
    fun isInDndAt_overnight() {
        assertTrue(
            ReminderDndAligner.isInDndAt(
                epochMs = cal(1, 0),
                dndStartMinuteOfDay = 23 * 60,
                dndEndMinuteOfDay = 7 * 60
            )
        )
        assertFalse(
            ReminderDndAligner.isInDndAt(
                epochMs = cal(12, 0),
                dndStartMinuteOfDay = 23 * 60,
                dndEndMinuteOfDay = 7 * 60
            )
        )
    }

    @Test
    fun isInDndAt_disabled_alwaysFalse() {
        assertFalse(
            ReminderDndAligner.isInDndAt(
                epochMs = cal(1, 0),
                dndStartMinuteOfDay = 23 * 60,
                dndEndMinuteOfDay = 7 * 60,
                enabled = false
            )
        )
    }

    @Test
    fun nextDndEndEpochMs_sameDay() {
        // 12:00 발화, 종료 15:00 → 같은 날 15:00
        assertEquals(
            cal(15, 0),
            ReminderDndAligner.nextDndEndEpochMs(cal(12, 0), 15 * 60)
        )
    }

    @Test
    fun nextDndEndEpochMs_overnight_pushesPastMidnight() {
        // 23:30 발화, 종료 07:00 → 익일 07:00
        val expected = Calendar.getInstance().apply {
            timeInMillis = cal(23, 30)
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(
            expected,
            ReminderDndAligner.nextDndEndEpochMs(cal(23, 30), 7 * 60)
        )
    }

    @Test
    fun nextDndEndEpochMs_overnight_afterMidnight_sameDayEnd() {
        // 01:00 발화, 종료 07:00 → 당일 07:00
        assertEquals(
            cal(7, 0),
            ReminderDndAligner.nextDndEndEpochMs(cal(1, 0), 7 * 60)
        )
    }

    private fun cal(hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.JULY)
            set(Calendar.DAY_OF_MONTH, 13)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
