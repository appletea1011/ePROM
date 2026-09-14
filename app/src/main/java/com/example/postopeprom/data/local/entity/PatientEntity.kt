package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.postopeprom.domain.OutpatientUsabilityAnswers

@Entity(tableName = "patients")
data class PatientEntity(
    @PrimaryKey
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "patient_registration_number")
    val patientRegistrationNumber: String,
    @ColumnInfo(name = "surgery_end_time_epoch_ms")
    val surgeryEndTimeEpochMs: Long,
    @ColumnInfo(name = "group_name")
    val groupName: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "is_dnd_enabled")
    val isDndEnabled: Boolean = true,
    /** 24h 시각 중 분(0..1439). 기본 23:00(밤 11시) = 1380 */
    @ColumnInfo(name = "dnd_start_minute_of_day")
    val dndStartMinuteOfDay: Int = 1380,
    /** 기본 07:00 = 420 */
    @ColumnInfo(name = "dnd_end_minute_of_day")
    val dndEndMinuteOfDay: Int = 420,
    /** 수술 전 baseline·설명용. 활성 환자 등록·알람 대상이 아닙니다. */
    @ColumnInfo(name = "is_preop_only", defaultValue = "0")
    val isPreopOnly: Boolean = false,
    /** 연구진 전용 메모. 환자 화면에는 보이지 않습니다. */
    @ColumnInfo(name = "staff_note", defaultValue = "")
    val staffNote: String = "",
    /** 중도 탈락·등록 해제. 수술 종료 입력 대기 목록에서 제외합니다. */
    @ColumnInfo(name = "is_withdrawn", defaultValue = "0")
    val isWithdrawn: Boolean = false,
    @ColumnInfo(name = "withdrawal_reason_code")
    val withdrawalReasonCode: String? = null,
    @ColumnInfo(name = "withdrawn_at_epoch_ms", defaultValue = "0")
    val withdrawnAtEpochMs: Long = 0L,
    @ColumnInfo(name = "exit_survey_refused", defaultValue = "0")
    val exitSurveyRefused: Boolean = false,
    @ColumnInfo(name = "usability_global_burden_0_10")
    val usabilityGlobalBurden0to10: Int? = null,
    @ColumnInfo(name = "usability_learn_app_5")
    val usabilityLearnApp5: Int? = null,
    @ColumnInfo(name = "usability_complete_alone_5")
    val usabilityCompleteAlone5: Int? = null,
    @ColumnInfo(name = "usability_understand_alarm_5")
    val usabilityUnderstandAlarm5: Int? = null,
    @ColumnInfo(name = "usability_alarm_method_5")
    val usabilityAlarmMethod5: Int? = null,
    @ColumnInfo(name = "usability_survey_count_5")
    val usabilitySurveyCount5: Int? = null,
    @ColumnInfo(name = "usability_survey_length_5")
    val usabilitySurveyLength5: Int? = null,
    @ColumnInfo(name = "usability_night_sleep_5")
    val usabilityNightSleep5: Int? = null,
    @ColumnInfo(name = "usability_overall_satisfaction_5")
    val usabilityOverallSatisfaction5: Int? = null,
    @ColumnInfo(name = "usability_future_use_5")
    val usabilityFutureUse5: Int? = null,
    @ColumnInfo(name = "t0_activation_status")
    val t0ActivationStatus: String? = null,
    @ColumnInfo(name = "t0_activation_datetime_epoch_ms")
    val t0ActivationDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "activation_screen_failure")
    val activationScreenFailure: Boolean? = null,
    @ColumnInfo(name = "activation_failure_reason")
    val activationFailureReason: String? = null,
    @ColumnInfo(name = "activation_failure_other_text")
    val activationFailureOtherText: String? = null,
    @ColumnInfo(name = "dnd_initial_enabled")
    val dndInitialEnabled: Boolean? = null,
    @ColumnInfo(name = "dnd_initial_start_minute_of_day")
    val dndInitialStartMinuteOfDay: Int? = null,
    @ColumnInfo(name = "dnd_initial_end_minute_of_day")
    val dndInitialEndMinuteOfDay: Int? = null,
    @ColumnInfo(name = "dnd_initial_recorded_datetime_epoch_ms")
    val dndInitialRecordedDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "discharge_datetime_epoch_ms")
    val dischargeDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "digital_self_efficacy_1to5")
    val digitalSelfEfficacy1to5: Int? = null,
    @ColumnInfo(name = "self_efficacy_recorded_datetime_epoch_ms")
    val selfEfficacyRecordedDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "onboarding_assistance_level")
    val onboardingAssistanceLevel: Int? = null,
    /** Room leftover. Not collected or exported. */
    @ColumnInfo(name = "additional_instruction_count")
    val additionalInstructionCount: Int? = null,
    /** Room leftover. Not collected or exported. */
    @ColumnInfo(name = "onboarding_duration_sec")
    val onboardingDurationSec: Int? = null,
    @ColumnInfo(name = "onboarding_recorded_datetime_epoch_ms")
    val onboardingRecordedDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "patient_experience_comment")
    val patientExperienceComment: String? = null,
    /** Room leftover. Not exported. */
    @ColumnInfo(name = "patient_experience_completion_status")
    val patientExperienceCompletionStatus: String? = null,
    /** Room leftover. Not exported. */
    @ColumnInfo(name = "patient_experience_noncompletion_reason")
    val patientExperienceNoncompletionReason: String? = null,
    /** Room leftover. Not exported. */
    @ColumnInfo(name = "patient_experience_admin_context")
    val patientExperienceAdminContext: String? = null,
    /** Room leftover. Not exported. */
    @ColumnInfo(name = "patient_experience_instrument_version")
    val patientExperienceInstrumentVersion: String? = null,
    /** Room leftover. Not exported. */
    @ColumnInfo(name = "patient_experience_administered_at_epoch_ms")
    val patientExperienceAdministeredAtEpochMs: Long? = null
) {
    fun exitUsabilityAnswers(): OutpatientUsabilityAnswers = OutpatientUsabilityAnswers(
        burden0to10 = usabilityGlobalBurden0to10,
        likert5 = listOf(
            usabilityLearnApp5,
            usabilityCompleteAlone5,
            usabilityUnderstandAlarm5,
            usabilityAlarmMethod5,
            usabilitySurveyCount5,
            usabilitySurveyLength5,
            usabilityNightSleep5,
            usabilityOverallSatisfaction5,
            usabilityFutureUse5
        )
    )

    fun withExitUsability(answers: OutpatientUsabilityAnswers): PatientEntity {
        val likert = answers.paddedLikert()
        return copy(
            usabilityGlobalBurden0to10 = answers.burden0to10,
            usabilityLearnApp5 = likert.getOrNull(0),
            usabilityCompleteAlone5 = likert.getOrNull(1),
            usabilityUnderstandAlarm5 = likert.getOrNull(2),
            usabilityAlarmMethod5 = likert.getOrNull(3),
            usabilitySurveyCount5 = likert.getOrNull(4),
            usabilitySurveyLength5 = likert.getOrNull(5),
            usabilityNightSleep5 = likert.getOrNull(6),
            usabilityOverallSatisfaction5 = likert.getOrNull(7),
            usabilityFutureUse5 = likert.getOrNull(8)
        )
    }
}
