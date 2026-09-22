package com.example.postopeprom.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 활성화 직전 확인. 오차를 자동으로 재지 않고, 연구진의 수동 확인만 요구합니다.
 * 결과는 저장하지 않습니다.
 */
object ActivationPreflight {
    const val CLOCK_GUIDANCE =
        "병원 표준시와 비교하세요.\n차이가 5분 이상이면 태블릿 날짜·시간을 수정한 뒤 다시 확인하세요."
    const val CLOCK_CONFIRM_LABEL = "병원 표준시와의 차이가 5분 미만임을 확인했습니다."

    const val LABEL_NOTIFICATIONS = "알림 표시"
    const val LABEL_EXACT_ALARM = "정확한 알람 예약"
    const val LABEL_FULL_SCREEN = "전체 화면 알림"
    const val LABEL_BATTERY = "배터리 최적화 제외"

    private val clockFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd (E) HH:mm:ss", Locale.KOREAN)

    fun formatLocalClock(time: LocalDateTime): String = time.format(clockFormatter)

    fun gaps(readiness: ActivationReadiness): List<PreflightGap> = listOf(
        PreflightGap(PreflightSetting.NOTIFICATIONS, LABEL_NOTIFICATIONS, blocking = true),
        PreflightGap(PreflightSetting.EXACT_ALARM, LABEL_EXACT_ALARM, blocking = true),
        PreflightGap(PreflightSetting.FULL_SCREEN, LABEL_FULL_SCREEN, blocking = false),
        PreflightGap(PreflightSetting.BATTERY, LABEL_BATTERY, blocking = false)
    ).filter { gap ->
        when (gap.setting) {
            PreflightSetting.NOTIFICATIONS -> !readiness.notificationsGranted
            PreflightSetting.EXACT_ALARM -> !readiness.exactAlarmGranted
            PreflightSetting.FULL_SCREEN -> !readiness.fullScreenGranted
            PreflightSetting.BATTERY -> !readiness.batteryExemptionGranted
            PreflightSetting.DATE_TIME -> false
        }
    }

    fun hardBlocks(readiness: ActivationReadiness): List<PreflightGap> =
        gaps(readiness).filter { it.blocking }

    fun softWarnings(readiness: ActivationReadiness): List<PreflightGap> =
        gaps(readiness).filter { !it.blocking }

    /** 최종 확인 직전에 넘긴 현재 권한과, 아직 유효한 수동 시각 확인만 봅니다. */
    fun canActivate(readiness: ActivationReadiness, clockConfirmed: Boolean): Boolean =
        hardBlocks(readiness).isEmpty() && clockConfirmed
}

data class ActivationReadiness(
    val notificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val fullScreenGranted: Boolean,
    val batteryExemptionGranted: Boolean
) {
    companion object {
        val allGranted = ActivationReadiness(
            notificationsGranted = true,
            exactAlarmGranted = true,
            fullScreenGranted = true,
            batteryExemptionGranted = true
        )
    }
}

enum class PreflightSetting {
    NOTIFICATIONS,
    EXACT_ALARM,
    FULL_SCREEN,
    BATTERY,
    DATE_TIME
}

data class PreflightGap(
    val setting: PreflightSetting,
    val label: String,
    val blocking: Boolean
)

/**
 * 설정 화면에서 돌아오면 시각·권한을 다시 읽고, 수동 시각 확인은 지웁니다.
 */
class ActivationPreflightGate {
    var clockConfirmed: Boolean = false
        private set

    private var awaitingSettingsReturn: Boolean = false

    fun setClockConfirmed(confirmed: Boolean) {
        clockConfirmed = confirmed
    }

    fun markLeavingForSettings() {
        awaitingSettingsReturn = true
    }

    fun cancelLeave() {
        awaitingSettingsReturn = false
    }

    /** 설정 화면에서 돌아온 경우 true. 그때 호출한 쪽은 권한과 시각을 다시 읽습니다. */
    fun onResume(): Boolean {
        if (!awaitingSettingsReturn) return false
        awaitingSettingsReturn = false
        clockConfirmed = false
        return true
    }

    fun canActivate(live: ActivationReadiness): Boolean =
        ActivationPreflight.canActivate(live, clockConfirmed)
}
