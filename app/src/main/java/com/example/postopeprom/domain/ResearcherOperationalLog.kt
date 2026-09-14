package com.example.postopeprom.domain

enum class SupportInitiator(val code: String, val labelKo: String) {
    Patient("patient", "환자"),
    Caregiver("caregiver", "보호자"),
    WardStaff("ward_staff", "병동 직원"),
    System("system", "시스템"),
    ResearcherDetection("researcher_detection", "연구자 발견");

    companion object {
        fun fromCode(code: String?): SupportInitiator? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

enum class SupportType(val code: String, val labelKo: String) {
    Device("device", "기기"),
    App("app", "앱"),
    Alarm("alarm", "알람"),
    Charging("charging", "충전"),
    DataExport("data_export", "데이터 내보내기"),
    Other("other", "기타");

    companion object {
        fun fromCode(code: String?): SupportType? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

enum class TechnicalEventType(val code: String) {
    App("app"),
    Device("device"),
    BatteryPower("battery_power"),
    AlarmNotification("alarm_notification"),
    DataPersistence("data_persistence"),
    Export("export"),
    Other("other");

    companion object {
        fun fromCode(code: String?): TechnicalEventType? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

object ResearcherOperationalLogRules {
    fun validateVisit(visitDatetimeEpochMs: Long?, durationSec: Int?): String? {
        if (visitDatetimeEpochMs == null || visitDatetimeEpochMs <= 0L) {
            return "방문 시각을 입력해 주세요."
        }
        if (durationSec != null && durationSec < 0) {
            return "방문 시간은 0초 이상이어야 합니다."
        }
        return null
    }

    fun validateSupport(
        datetimeEpochMs: Long?,
        initiator: SupportInitiator?,
        type: SupportType?
    ): String? {
        if (datetimeEpochMs == null || datetimeEpochMs <= 0L) {
            return "지원 시각을 입력해 주세요."
        }
        if (initiator == null) return "지원 요청자를 선택해 주세요."
        if (type == null) return "지원 유형을 선택해 주세요."
        return null
    }
}
