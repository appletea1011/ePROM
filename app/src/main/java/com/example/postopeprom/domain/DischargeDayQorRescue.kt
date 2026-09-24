package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * 퇴원일 달력에 예정된 QoR-15K(24h·48h·72h)가 아직 제출되지 않았으면
 * 퇴원 전 종료 절차에서 1회 구제 수집할 수 있습니다.
 * 구제 수집은 시간창 안 일반 완료가 아닙니다.
 */
object DischargeDayQorRescue {
    fun scheduledHour(
        surgeryEndEpochMs: Long,
        dischargeEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int? {
        if (surgeryEndEpochMs <= 0L || dischargeEpochMs <= 0L) return null
        val dischargeDate = Instant.ofEpochMilli(dischargeEpochMs).atZone(zoneId).toLocalDate()
        return AppConstants.QOR15_TARGET_HOURS
            .filter { it != AppConstants.PREOP_BASELINE_TARGET_HOUR }
            .sorted()
            .firstOrNull { hour ->
                val planned = surgeryEndEpochMs + AppConstants.targetOffsetMillis(hour)
                Instant.ofEpochMilli(planned).atZone(zoneId).toLocalDate() == dischargeDate
            }
    }

    /** 그날 예정 시점을 이미 제출했거나 구제 수집했으면 다시 묻지 않습니다. */
    fun shouldOffer(
        surgeryEndEpochMs: Long,
        dischargeEpochMs: Long,
        alreadyCollected: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int? {
        if (alreadyCollected) return null
        return scheduledHour(surgeryEndEpochMs, dischargeEpochMs, zoneId)
    }

    fun hoursSinceT0(surgeryEndEpochMs: Long, submittedAtEpochMs: Long): String? {
        if (surgeryEndEpochMs <= 0L || submittedAtEpochMs <= 0L) return null
        val hours = (submittedAtEpochMs - surgeryEndEpochMs) / 3_600_000.0
        return String.format(Locale.US, "%.1f", hours)
    }
}
