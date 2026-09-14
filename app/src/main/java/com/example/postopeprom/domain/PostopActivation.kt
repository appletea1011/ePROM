package com.example.postopeprom.domain

/** P0-1: T0 activation 결정 상태. */
object ActivationStatus {
    const val ACTIVATED = "activated"
    const val NOT_ACTIVATED = "not_activated"
}

/** P0-1: activation screen failure 사유. */
enum class ActivationFailureReason(val code: String) {
    IcuAdmission("icu_admission"),
    // 장기간 진정·기계환기는 별도 사유로 만들지 않고 icu_admission에 포함한다.
    ImmediatePostoperativeClinicalInability("immediate_postoperative_clinical_inability"),
    UnableIndependentUseAfterOnboarding("unable_independent_use_after_onboarding"),
    SurgeryCancelled("surgery_cancelled"),
    Other("other");

    companion object {
        fun fromCode(code: String?): ActivationFailureReason? =
            code?.let { c -> entries.firstOrNull { it.code == c } }
    }
}

/**
 * P1-1: onboarding assistance level. level 4는 독립 사용 불가로 activation을 차단하고
 * unable_independent_use_after_onboarding screen failure로 연결한다.
 */
object OnboardingAssistance {
    const val MIN_LEVEL = 0
    const val MAX_LEVEL = 4
    const val BLOCKS_ACTIVATION_LEVEL = 4

    fun blocksActivation(level: Int?): Boolean = level == BLOCKS_ACTIVATION_LEVEL

    fun isValidLevel(level: Int?): Boolean = level != null && level in MIN_LEVEL..MAX_LEVEL
}

/** onboarding 입력값 검증 결과. */
sealed interface OnboardingValidation {
    data object Ok : OnboardingValidation
    data class Invalid(val reason: String) : OnboardingValidation
}

object OnboardingInput {
    fun validate(
        selfEfficacy1to5: Int?,
        assistanceLevel: Int?,
        additionalInstructionCount: Int?,
        onboardingDurationSec: Int?
    ): OnboardingValidation {
        if (selfEfficacy1to5 != null && selfEfficacy1to5 !in 1..5) {
            return OnboardingValidation.Invalid("self_efficacy must be 1..5")
        }
        if (!OnboardingAssistance.isValidLevel(assistanceLevel)) {
            return OnboardingValidation.Invalid("onboarding_assistance_level must be 0..4")
        }
        if (additionalInstructionCount != null && additionalInstructionCount < 0) {
            return OnboardingValidation.Invalid("additional_instruction_count must be >= 0")
        }
        if (onboardingDurationSec != null && onboardingDurationSec < 0) {
            return OnboardingValidation.Invalid("onboarding_duration_sec must be >= 0")
        }
        return OnboardingValidation.Ok
    }
}

/** activation 시도 결과. */
sealed interface ActivationResult {
    data object Activated : ActivationResult
    /** onboarding level 4 등으로 activation이 차단됨. 권장 failure reason 포함. */
    data class Blocked(val failureReason: ActivationFailureReason) : ActivationResult
    data class Invalid(val reason: String) : ActivationResult
}
