package com.example.postopeprom.data.export

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 내보내기용 시각 포맷. 오프셋이 붙은 ISO-8601이라 엑셀에서도 읽을 수 있고,
 * LLM·분석 스크립트에서도 시간대 손실 없이 파싱할 수 있습니다.
 */
object ExportDateTimes {
    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun format(epochMs: Long?, zoneId: ZoneId): String {
        if (epochMs == null || epochMs <= 0L) return ""
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(formatter)
    }

    fun formatDate(epochMs: Long?, zoneId: ZoneId): String {
        if (epochMs == null || epochMs <= 0L) return ""
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateFormatter)
    }
}
