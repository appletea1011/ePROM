package com.example.postopeprom.domain

enum class FollowUpEndStatus(val code: String) {
    PlannedCompletion("planned_completion"),
    ParticipantInitiatedEpromCessation("participant_initiated_eprom_cessation"),
    InvestigatorDirectedCessation("investigator_directed_cessation"),
    PermanentTechnicalCessation("permanent_technical_cessation"),
    DischargeBeforeFinalTarget("discharge_before_final_target"),
    FullStudyConsentWithdrawal("full_study_consent_withdrawal"),
    Other("other");

    companion object {
        fun fromCode(code: String?): FollowUpEndStatus? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

enum class FollowUpInitiator(val code: String) {
    Participant("participant"),
    Investigator("investigator"),
    System("system"),
    Other("other");

    companion object {
        fun fromCode(code: String?): FollowUpInitiator? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

object FollowUpEndRules {
    fun validate(
        status: FollowUpEndStatus?,
        eventDatetimeEpochMs: Long?,
        detail: String?
    ): String? {
        if (status == null) return "추적 종료 상태를 선택해 주세요."
        if (eventDatetimeEpochMs == null || eventDatetimeEpochMs <= 0L) {
            return "종료 시각을 입력해 주세요."
        }
        if (status == FollowUpEndStatus.Other && detail.isNullOrBlank()) {
            return "기타 사유 상세를 입력해 주세요."
        }
        return null
    }

    fun isEpromDiscontinuationFailure(status: FollowUpEndStatus): Boolean =
        status != FollowUpEndStatus.DischargeBeforeFinalTarget &&
            status != FollowUpEndStatus.PlannedCompletion

    fun fromStudyDiscontinuation(reason: StudyDiscontinuationReason): FollowUpEndStatus = when (reason) {
        StudyDiscontinuationReason.PatientRequest ->
            FollowUpEndStatus.ParticipantInitiatedEpromCessation
        StudyDiscontinuationReason.InvestigatorJudgment ->
            FollowUpEndStatus.InvestigatorDirectedCessation
        StudyDiscontinuationReason.AppTabletProblem ->
            FollowUpEndStatus.PermanentTechnicalCessation
        StudyDiscontinuationReason.Discharge ->
            FollowUpEndStatus.DischargeBeforeFinalTarget
    }
}
