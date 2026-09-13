package com.example.postopeprom.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Material3 DatePicker는 선택 연도가 yearRange 밖이면 composition에서 죽습니다.
 * UTC 자정 millis만 넘기고, 범위 밖·파싱 실패는 null로 둡니다.
 */
object UtcDatePickerMillis {
    val YEAR_RANGE: IntRange = 2000..2100

    fun fromIsoDate(isoDate: String): Long? =
        runCatching {
            val date = LocalDate.parse(isoDate.trim())
            if (date.year !in YEAR_RANGE) return null
            date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()

    fun toIsoDate(millis: Long): String? =
        runCatching {
            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
        }.getOrNull()
}
