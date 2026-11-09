package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.postopeprom.domain.OutpatientUsabilityAnswers

/**
 * 외래 방문 QoR-15K. 병동 등록·알람과 분리합니다.
 * 태블릿끼리 데이터를 나누지 않으므로 등록번호·나이·성별·시행일을 둡니다.
 * 2026-11-09부터 방문 정보에서 병동 Study ID를 함께 받습니다(해당없음이면 null). 분석 파일에서 병동과 이을 때 씁니다.
 */
@Entity(
    tableName = "outpatient_qor_visits",
    indices = [
        Index(value = ["patient_registration_number"]),
        Index(value = ["administered_on_epoch_ms"])
    ]
)
data class OutpatientQorVisitEntity(
    @PrimaryKey
    @ColumnInfo(name = "visit_id")
    val visitId: String,
    @ColumnInfo(name = "patient_registration_number")
    val patientRegistrationNumber: String,
    @ColumnInfo(name = "age_years")
    val ageYears: Int,
    @ColumnInfo(name = "sex_code")
    val sexCode: String,
    @ColumnInfo(name = "administered_on_epoch_ms")
    val administeredOnEpochMs: Long,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "qor15_breathing")
    val qor15Breathing: Int? = null,
    @ColumnInfo(name = "qor15_eating")
    val qor15Eating: Int? = null,
    @ColumnInfo(name = "qor15_resting")
    val qor15Resting: Int? = null,
    @ColumnInfo(name = "qor15_sleeping")
    val qor15Sleeping: Int? = null,
    @ColumnInfo(name = "qor15_hygiene")
    val qor15Hygiene: Int? = null,
    @ColumnInfo(name = "qor15_communication")
    val qor15Communication: Int? = null,
    @ColumnInfo(name = "qor15_support")
    val qor15Support: Int? = null,
    @ColumnInfo(name = "qor15_work")
    val qor15Work: Int? = null,
    @ColumnInfo(name = "qor15_emotion_control")
    val qor15EmotionControl: Int? = null,
    @ColumnInfo(name = "qor15_happiness")
    val qor15Happiness: Int? = null,
    @ColumnInfo(name = "qor15_moderate_pain")
    val qor15ModeratePain: Int? = null,
    @ColumnInfo(name = "qor15_severe_pain")
    val qor15SeverePain: Int? = null,
    @ColumnInfo(name = "qor15_nausea_vomiting")
    val qor15NauseaVomiting: Int? = null,
    @ColumnInfo(name = "qor15_anxiety")
    val qor15Anxiety: Int? = null,
    @ColumnInfo(name = "qor15_sadness")
    val qor15Sadness: Int? = null,
    @ColumnInfo(name = "pain_control_satisfaction_7")
    val painControlSatisfaction7: Int? = null,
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
    @ColumnInfo(name = "is_draft", defaultValue = "1")
    val isDraft: Boolean = true,
    @ColumnInfo(name = "submitted_at_epoch_ms")
    val submittedAtEpochMs: Long = 0L,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long? = null,
    @ColumnInfo(name = "form_opened_at_epoch_ms")
    val formOpenedAtEpochMs: Long? = null,
    @ColumnInfo(name = "time_to_complete_sec")
    val timeToCompleteSec: Int? = null,
    @ColumnInfo(name = "active_fill_ms")
    val activeFillMs: Long? = null,
    @ColumnInfo(name = "study_id")
    val studyId: String? = null
) {
    fun qor15Scores(): List<Int?> = listOf(
        qor15Breathing,
        qor15Eating,
        qor15Resting,
        qor15Sleeping,
        qor15Hygiene,
        qor15Communication,
        qor15Support,
        qor15Work,
        qor15EmotionControl,
        qor15Happiness,
        qor15ModeratePain,
        qor15SeverePain,
        qor15NauseaVomiting,
        qor15Anxiety,
        qor15Sadness
    )

    fun withQor15Scores(scores: List<Int?>): OutpatientQorVisitEntity = copy(
        qor15Breathing = scores.getOrNull(0),
        qor15Eating = scores.getOrNull(1),
        qor15Resting = scores.getOrNull(2),
        qor15Sleeping = scores.getOrNull(3),
        qor15Hygiene = scores.getOrNull(4),
        qor15Communication = scores.getOrNull(5),
        qor15Support = scores.getOrNull(6),
        qor15Work = scores.getOrNull(7),
        qor15EmotionControl = scores.getOrNull(8),
        qor15Happiness = scores.getOrNull(9),
        qor15ModeratePain = scores.getOrNull(10),
        qor15SeverePain = scores.getOrNull(11),
        qor15NauseaVomiting = scores.getOrNull(12),
        qor15Anxiety = scores.getOrNull(13),
        qor15Sadness = scores.getOrNull(14)
    )

    fun usabilityAnswers(): OutpatientUsabilityAnswers = OutpatientUsabilityAnswers(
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

    fun withUsability(answers: OutpatientUsabilityAnswers): OutpatientQorVisitEntity {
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
