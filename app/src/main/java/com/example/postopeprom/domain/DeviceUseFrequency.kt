package com.example.postopeprom.domain

/**
 * 수술전 설문 전용. 평소 스마트폰·태블릿 사용 빈도.
 * 내보내기 코드는 영어, 화면 문구는 한국어입니다.
 */
enum class DeviceUseFrequency(val code: String, val labelKo: String) {
    Rarely("rarely", "거의 사용하지 않음"),
    Sometimes("sometimes", "가끔 사용함"),
    Daily("daily", "거의 매일 사용함");

    companion object {
        const val QUESTION = "평소 스마트폰이나 태블릿을 얼마나 자주 사용하십니까?"
        const val COLUMN = "device_use_frequency"
        const val REVIEW_LABEL = "스마트폰·태블릿 사용"

        fun fromCode(code: String?): DeviceUseFrequency? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}
