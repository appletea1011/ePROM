package com.example.postopeprom.domain

enum class OnboardingAssistanceLevel(val code: Int, val labelKo: String) {
    StandardOnly(0, "표준 설명만으로 사용 가능"),
    ExtraVerbal(1, "한두 번의 추가 구두 설명 후 사용 가능"),
    RepeatedGuidance(2, "반복적인 설명이나 화면 위치 안내 후 사용 가능"),
    PartialHandsOn(3, "일부 직접적인 조작 도움이 필요"),
    UnableIndependent(4, "독립적인 사용이 어려움");

    companion object {
        const val BLOCKING_LEVEL = 4

        fun fromCode(code: Int?): OnboardingAssistanceLevel? =
            entries.firstOrNull { it.code == code }

        fun isValidLevel(code: Int?): Boolean = fromCode(code) != null

        fun blocksActivation(code: Int?): Boolean = code == BLOCKING_LEVEL
    }
}

object OnboardingAssistance {
    fun validate(level: Int?): String? {
        if (!OnboardingAssistanceLevel.isValidLevel(level)) {
            return "온보딩 도움 수준을 0–4로 입력해 주세요."
        }
        return null
    }
}
