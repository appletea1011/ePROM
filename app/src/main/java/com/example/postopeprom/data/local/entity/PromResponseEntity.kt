package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "prom_responses",
    foreignKeys = [
        ForeignKey(
            entity = AssessmentEntity::class,
            parentColumns = ["assessment_id"],
            childColumns = ["assessment_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PromResponseEntity(
    @PrimaryKey
    @ColumnInfo(name = "assessment_id")
    val assessmentId: String,
    @ColumnInfo(name = "pain_rest_nrs")
    val painRestNrs: Int? = null,
    @ColumnInfo(name = "pain_movement_nrs")
    val painMovementNrs: Int? = null,
    @ColumnInfo(name = "nausea_score")
    val nauseaScore: Int? = null,
    @ColumnInfo(name = "vomiting_count")
    val vomitingCount: Int? = null,
    @ColumnInfo(name = "vomiting_answered", defaultValue = "0")
    val vomitingAnswered: Boolean = false,
    @ColumnInfo(name = "bowel_gas_passed", defaultValue = "0")
    val bowelGasPassed: Boolean = false,
    @ColumnInfo(name = "bowel_gas_answered", defaultValue = "0")
    val bowelGasAnswered: Boolean = false,
    @ColumnInfo(name = "dizziness_score")
    val dizzinessScore: Int? = null,
    @ColumnInfo(name = "sedation_score")
    val sedationScore: Int? = null,
    @ColumnInfo(name = "satisfaction_score")
    val satisfactionScore: Int? = 0,
    @ColumnInfo(name = "free_text")
    val freeText: String?,
    @ColumnInfo(name = "submitted_at_epoch_ms")
    val submittedAtEpochMs: Long = 0L,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long? = null,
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
    /** 제출 완료 전 초안 */
    @ColumnInfo(name = "is_draft", defaultValue = "0")
    val isDraft: Boolean = false,
    @ColumnInfo(name = "form_opened_at_epoch_ms")
    val formOpenedAtEpochMs: Long? = null,
    @ColumnInfo(name = "time_to_complete_sec")
    val timeToCompleteSec: Int? = null,
    @ColumnInfo(name = "active_fill_ms")
    val activeFillMs: Long? = null,
    /** 수술전 전용. [com.example.postopeprom.domain.DeviceUseFrequency.code] */
    @ColumnInfo(name = "device_use_frequency")
    val deviceUseFrequency: String? = null
) {
    fun hasStartedAnswers(): Boolean =
        !deviceUseFrequency.isNullOrBlank() ||
            painRestNrs != null ||
            painMovementNrs != null ||
            nauseaScore != null ||
            sedationScore != null ||
            dizzinessScore != null ||
            vomitingAnswered ||
            bowelGasAnswered ||
            listOf(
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
            ).any { it != null }
}
