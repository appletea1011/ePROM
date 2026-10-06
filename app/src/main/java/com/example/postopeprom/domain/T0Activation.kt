package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants

enum class T0ActivationStatus(val code: String) {
    Activated("activated"),
    NotActivated("not_activated"),

    /** 수술전 설명·설문은 이 태블릿, 수술 후는 다른 태블릿에서 진행(2026-10-06). 활성화 실패가 아닙니다. */
    OtherDevice("other_device");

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
        "수술 직후 임상적으로 독립 사용 불가"
    ),
    /** 드랍 메뉴에는 없습니다. 수술전 설명 뒤 도움 수준 4를 저장하면 자동으로 기록합니다(2026-09-30). */
    UnableIndependentUse(
        "unable_independent_use_after_onboarding",
        "온보딩 후 독립 사용 불가"
    ),
    SurgeryCancelled("surgery_cancelled", "수술 취소"),
    Other("other", "기타");

    companion object {
        fun fromCode(code: String?): ActivationFailureReason? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

        /** 전달 화면 「드랍」에서 고를 수 있는 사유. */
        val dropMenu: List<ActivationFailureReason> = entries.filter { it != UnableIndependentUse }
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
    /** 수술이 끝날 무렵 미리 넣을 수 있게 지금부터 4시간 뒤까지 받습니다(2026-09-29 연구자 결정). */
    const val MAX_FUTURE_MS: Long = 4L * 60 * 60 * 1000

    /** 이보다 오래된 T0는 활성화할 수 있지만 확인창에서 경고합니다. */
    const val STALE_WARNING_MS: Long = 24L * 60 * 60 * 1000

    fun validateActivate(
        surgeryEndEpochMs: Long?,
        onboardingLevel: Int?,
        nowEpochMs: Long? = null
    ): String? {
        if (OnboardingAssistanceLevel.blocksActivation(onboardingLevel)) {
            return "온보딩 수준 4는 수술후 활성화를 허용하지 않습니다."
        }
        if (surgeryEndEpochMs == null || surgeryEndEpochMs <= 0L) {
            return "수술 종료 시각을 입력해 주세요."
        }
        if (nowEpochMs != null) {
            timingProblem(surgeryEndEpochMs, nowEpochMs)?.let { return it }
        }
        return null
    }

    /** 날짜·시각 오타로 모든 시점이 미제출이 되거나 먼 미래가 되는 T0를 막습니다. */
    fun timingProblem(surgeryEndEpochMs: Long, nowEpochMs: Long): String? = when {
        surgeryEndEpochMs > nowEpochMs + MAX_FUTURE_MS ->
            "수술 종료 시각이 지금부터 4시간보다 뒤입니다. 날짜와 시각을 확인해 주세요."
        FinalAssessmentWindow.hasClosed(surgeryEndEpochMs, nowEpochMs) ->
            "수술 종료 시각이 너무 오래전이라 모든 설문 입력 창이 이미 닫혔습니다. 날짜와 시각을 확인해 주세요."
        else -> null
    }

    /** 첫 수술후 시점의 입력 창이 열리는 시각. 방해금지와 상관없이 창 시작입니다. */
    fun firstWindowOpensAtEpochMs(surgeryEndEpochMs: Long): Long {
        val firstHour = AppConstants.TARGET_HOURS.min()
        return AppConstants.windowStartEpochMs(
            surgeryEndEpochMs + AppConstants.targetOffsetMillis(firstHour),
            firstHour
        )
    }

    /**
     * T0 수정은 저장된 T0의 첫 입력 창이 열리기 전까지만 받습니다(2026-09-29 연구자 결정).
     * 그 전에는 제출·거부가 있을 수 없으므로 모든 수술후 시점을 새 T0로 옮기면 됩니다.
     */
    fun changeLockedProblem(
        currentSurgeryEndEpochMs: Long,
        nowEpochMs: Long,
        subjectWithParticle: String = "수술 종료 시각을"
    ): String? {
        if (currentSurgeryEndEpochMs <= 0L) return null
        if (nowEpochMs < firstWindowOpensAtEpochMs(currentSurgeryEndEpochMs)) return null
        val label = AppConstants.timepointLabel(AppConstants.TARGET_HOURS.min())
        return "첫 설문($label) 입력 창이 열려 $subjectWithParticle 고칠 수 없습니다."
    }

    /** 수술 종료 시각 입력 실수를 고칠 수 있게 활성화(최초 입력) 뒤 이만큼은 첫 창이 열려도 받습니다(2026-10-06). */
    const val CORRECTION_GRACE_MS: Long = 30L * 60 * 1000

    /**
     * 수술 종료 시각 수정 잠금. 첫 설문 창이 열리기 전이면 받고, 열린 뒤라도 활성화 후 30분 안이면서
     * 환자가 수술후 설문에 아무 기록(작성 중·제출·거부)도 남기지 않았으면 받습니다(2026-10-06 연구자 결정).
     * 기록이 없으므로 모든 수술후 시점을 새 T0로 옮기면 됩니다. Study ID 수정은 [changeLockedProblem]을 그대로 씁니다.
     */
    fun surgeryEndChangeLockedProblem(
        currentSurgeryEndEpochMs: Long,
        activatedAtEpochMs: Long?,
        hasPostoperativePatientRecord: Boolean,
        nowEpochMs: Long
    ): String? {
        val firstWindowLock = changeLockedProblem(currentSurgeryEndEpochMs, nowEpochMs) ?: return null
        if (activatedAtEpochMs == null) return firstWindowLock
        if (nowEpochMs >= activatedAtEpochMs + CORRECTION_GRACE_MS) {
            val label = AppConstants.timepointLabel(AppConstants.TARGET_HOURS.min())
            return "첫 설문($label) 입력 창이 열렸고 활성화 후 30분이 지나 수술 종료 시각을 고칠 수 없습니다."
        }
        if (hasPostoperativePatientRecord) {
            return "환자가 수술후 설문에 이미 응답해 수술 종료 시각을 고칠 수 없습니다."
        }
        return null
    }

    /** 응답 기록이 없을 때 수술 종료 시각을 고칠 수 있는 마지막 시각(이 시각부터 잠김). */
    fun surgeryEndEditableUntilEpochMs(currentSurgeryEndEpochMs: Long, activatedAtEpochMs: Long?): Long {
        val firstWindow = firstWindowOpensAtEpochMs(currentSurgeryEndEpochMs)
        val grace = activatedAtEpochMs?.plus(CORRECTION_GRACE_MS) ?: return firstWindow
        return maxOf(firstWindow, grace)
    }

    fun isStale(surgeryEndEpochMs: Long, nowEpochMs: Long): Boolean =
        nowEpochMs - surgeryEndEpochMs > STALE_WARNING_MS

    /** 예: "지금부터 2시간 10분 전", "지금부터 1시간 뒤". */
    fun offsetFromNow(surgeryEndEpochMs: Long, nowEpochMs: Long): String {
        val diffMinutes = (surgeryEndEpochMs - nowEpochMs) / 60_000L
        val abs = kotlin.math.abs(diffMinutes)
        if (abs < 1) return "지금"
        val days = abs / (24 * 60)
        val hours = (abs % (24 * 60)) / 60
        val minutes = abs % 60
        val parts = buildList {
            if (days > 0) add("${days}일")
            if (hours > 0) add("${hours}시간")
            if (minutes > 0 && days == 0L) add("${minutes}분")
        }.joinToString(" ")
        return if (diffMinutes < 0) "지금부터 $parts 전" else "지금부터 $parts 뒤"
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
            T0ActivationStatus.OtherDevice -> false
            T0ActivationStatus.Activated -> true
            null -> true
        }
    }
}
