package com.example.postopeprom.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object SurgeryEndDateTime {
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    val TEN_MINUTE_STEPS: List<Int> = listOf(0, 10, 20, 30, 40, 50)

    /** 현재 시각을 가장 가까운 10분 단위로 반올림한 HHmm */
    fun nowDefaultHhmm(clock: LocalTime = LocalTime.now()): String =
        formatHhmm(roundToTenMinutes(clock))

    fun formatHhmm(time: LocalTime): String =
        String.format(Locale.US, "%02d%02d", time.hour, time.minute)

    fun parseHhmmToLocalTime(hhmm: String): LocalTime? {
        val minuteOfDay = DndTimeFormat.parseCompactToMinuteOfDay(hhmm.trim()) ?: return null
        return LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
    }

    fun snapHhmmToTenMinuteStep(hhmm: String): String {
        val time = parseHhmmToLocalTime(hhmm) ?: return nowDefaultHhmm()
        return formatHhmm(roundToTenMinutes(time))
    }

    fun roundToTenMinutes(time: LocalTime): LocalTime {
        val total = time.hour * 60 + time.minute
        val rounded = ((total + 5) / 10) * 10
        val capped = rounded.coerceAtMost(23 * 60 + 50)
        return LocalTime.of(capped / 60, capped % 60)
    }

    /**
     * @param dateYyyyMmDd `yyyy-MM-dd`
     * @param timeHhMm 시·분 네 자리(HHmm) 또는 DndTimeFormat 규칙과 동일
     */
    fun parseEpochMillis(dateYyyyMmDd: String, timeHhMm: String): Long? {
        val d = dateYyyyMmDd.trim()
        val minuteOfDay = DndTimeFormat.parseCompactToMinuteOfDay(timeHhMm.trim()) ?: return null
        return try {
            val ld = LocalDate.parse(d, dateFmt)
            val lt = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
            LocalDateTime.of(ld, lt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun todayIso(): String = LocalDate.now().format(dateFmt)

    fun epochMillisToLocalDateString(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)

    fun epochMillisToLocalHhmm(epochMs: Long): String {
        val t = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime()
        return String.format(Locale.US, "%02d%02d", t.hour, t.minute)
    }
}
