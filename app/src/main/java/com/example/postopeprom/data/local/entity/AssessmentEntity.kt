package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.postopeprom.data.model.AssessmentStatus

@Entity(
    tableName = "assessments",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["study_id"],
            childColumns = ["study_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["study_id", "target_hour"], unique = true)]
)
data class AssessmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "assessment_id")
    val assessmentId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "target_hour")
    val targetHour: Int,
    @ColumnInfo(name = "planned_time_epoch_ms")
    val plannedTimeEpochMs: Long,
    @ColumnInfo(name = "actual_time_epoch_ms")
    val actualTimeEpochMs: Long? = null,
    @ColumnInfo(name = "status")
    val status: AssessmentStatus = AssessmentStatus.PENDING,
    @ColumnInfo(name = "late_flag")
    val lateFlag: Boolean = false,
    @ColumnInfo(name = "first_submitted_at_epoch_ms")
    val firstSubmittedAtEpochMs: Long? = null,
    @ColumnInfo(name = "patient_finalized")
    val patientFinalized: Boolean = false,
    /** missed 시점 이유 코드 (MissingReason.code). 거절은 환자 거부, 퇴원·기타는 연구진 사후 입력. quiet_hours는 예전 값. */
    @ColumnInfo(name = "missing_reason")
    val missingReason: String? = null,
    @ColumnInfo(name = "questionnaire_open_datetime_epoch_ms")
    val questionnaireOpenDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "first_response_datetime_epoch_ms")
    val firstResponseDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "elapsed_completion_duration_sec")
    val elapsedCompletionDurationSec: Long? = null,
    @ColumnInfo(name = "active_completion_duration_sec")
    val activeCompletionDurationSec: Long? = null,
    @ColumnInfo(name = "questionnaire_resume_count")
    val questionnaireResumeCount: Int? = null,
    @ColumnInfo(name = "opening_to_submission_duration_sec")
    val openingToSubmissionDurationSec: Long? = null,
    /** 퇴원 전 QoR-15K 구제 수집. 시간창 안 일반 완료가 아님. */
    @ColumnInfo(name = "pre_discharge_qor_rescue", defaultValue = "0")
    val preDischargeQorRescue: Boolean = false,
    @ColumnInfo(name = "qor_rescue_submitted_at_epoch_ms")
    val qorRescueSubmittedAtEpochMs: Long? = null
)
