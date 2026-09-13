package com.example.postopeprom.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 환자·대기 화면에 쓰는 상대 날짜. 오늘·내일·어제는 날짜·요일 없이 상대어만 씁니다. */
object KoreanRelativeDateTime {
    fun formatDateTime(
        epochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val target = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        val prefix = datePrefix(target.toLocalDate(), nowEpochMs, zoneId)
        return "$prefix ${formatClock(target.hour, target.minute)}"
    }

    fun formatDateTimeRange(
        startEpochMs: Long,
        endEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val start = Instant.ofEpochMilli(startEpochMs).atZone(zoneId)
        val end = Instant.ofEpochMilli(endEpochMs).atZone(zoneId)
        if (start.toLocalDate() == end.toLocalDate()) {
            val prefix = datePrefix(start.toLocalDate(), nowEpochMs, zoneId)
            return "$prefix ${formatClock(start.hour, start.minute)} ~ ${formatClock(end.hour, end.minute)}"
        }
        return "${formatDateTime(startEpochMs, nowEpochMs, zoneId)} ~ ${formatDateTime(endEpochMs, nowEpochMs, zoneId)}"
    }

    private fun datePrefix(
        date: java.time.LocalDate,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): String {
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val dated = "${date.monthValue}월 ${date.dayOfMonth}일 ${weekdayKo(date.dayOfWeek)}"
        val days = ChronoUnit.DAYS.between(today, date)
        val rel = when (days) {
            0L -> "오늘"
            1L -> "내일"
            -1L -> "어제"
            else -> null
        }
        return rel ?: dated
    }

    private fun weekdayKo(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "월요일"
        DayOfWeek.TUESDAY -> "화요일"
        DayOfWeek.WEDNESDAY -> "수요일"
        DayOfWeek.THURSDAY -> "목요일"
        DayOfWeek.FRIDAY -> "금요일"
        DayOfWeek.SATURDAY -> "토요일"
        DayOfWeek.SUNDAY -> "일요일"
    }

    private fun formatClock(hour24: Int, minute: Int): String {
        val ampm = if (hour24 < 12) "오전" else "오후"
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }
        return if (minute == 0) {
            "$ampm ${hour12}시"
        } else {
            "$ampm ${hour12}시 ${minute}분"
        }
    }
}
