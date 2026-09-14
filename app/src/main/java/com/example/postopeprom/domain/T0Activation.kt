package com.example.postopeprom.domain

enum class T0ActivationStatus(val code: String) {
    Activated("activated"),
    NotActivated("not_activated");

    companion object {
        fun fromCode(code: String?): T0ActivationStatus? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

enum class ActivationFailureReason(val code: String, val labelKo: String) {
    IcuAdmission(
        "icu_admission",
        "중환자실 입실(장기간 진정·기계환기 포함)"
    ),
    ImmediateClinicalInability(
        "immediate_postoperative_clinical_inability",
        "직후 임상적으로 독립 사용 불가"
    ),
    UnableIndependentUse(
        "unable_independent_use_after_onboarding",
        "온보딩 후 독립 사용 불가"
    ),
    SurgeryCancelled("surgery_cancelled", "수술 취소"),
    Other("other", "기타");

    companion object {
        fun fromCode(code: String?): ActivationFailureReason? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

sealed class ActivationDecision {
    data class Activate(val surgeryEndEpochMs: Long) : ActivationDecision()
    data class DoNotActivate(
        val reason: ActivationFailureReason,
        val otherText: String? = null
    ) : ActivationDecision()
}

object T0ActivationRules {
    fun validateActivate(
        surgeryEndEpochMs: Long?,
        onboardingLevel: Int?
    ): String? {
        if (OnboardingAssistanceLevel.blocksActivation(onboardingLevel)) {
            return "온보딩 수준 4는 수술후 활성화를 허용하지 않습니다."
        }
        if (surgeryEndEpochMs == null || surgeryEndEpochMs <= 0L) {
            return "수술 종료 시각을 입력해 주세요."
        }
        return null
    }

    fun validateDoNotActivate(
        reason: ActivationFailureReason?,
        otherText: String?
    ): String? {
        if (reason == null) {
            return "활성화하지 않는 사유를 선택해 주세요."
        }
        if (reason == ActivationFailureReason.Other) {
            return null
        }
        if (!otherText.isNullOrBlank() && reason != ActivationFailureReason.Other) {
            return null
        }
        return null
    }

    fun isScreenFailure(status: T0ActivationStatus?): Boolean =
        status == T0ActivationStatus.NotActivated

    fun mayCreatePostoperativeSchedule(
        activationStatus: String?,
        surgeryEndEpochMs: Long
    ): Boolean {
        if (surgeryEndEpochMs <= 0L) return false
        return when (T0ActivationStatus.fromCode(activationStatus)) {
            T0ActivationStatus.NotActivated -> false
            T0ActivationStatus.Activated -> true
            null -> true
        }
    }
}
