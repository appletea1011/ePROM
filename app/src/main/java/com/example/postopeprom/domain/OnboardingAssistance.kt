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

    /** 수술전 설문 제출 뒤 도움 수준을 저장하기 전에는 등록 화면을 떠나지 못하게 합니다(2026-09-29). */
    fun mustRecordBeforeLeaving(submitted: Boolean, saved: Boolean, inspect: Boolean): Boolean =
        submitted && !saved && !inspect

    /** 전달 대기 목록 한 줄. 도움 수준이 빠지면 활성화가 막히므로 목록에서 먼저 보여 줍니다(WP-4). */
    fun handoffCaption(preopSubmittedLabel: String, level: Int?, preopOnOtherDevice: Boolean = false): String {
        if (preopOnOtherDevice) return "수술전 설명·설문: 다른 태블릿"
        val base = "수술전 설문 제출 $preopSubmittedLabel"
        return if (level == null) "$base · 도움 수준 미기록" else base
    }
}
