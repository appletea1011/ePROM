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
    /** missed 시점 이유 코드 (MissingReason.code). 거절·방해금지는 자동, 퇴원·기타는 연구진 사후 입력. */
    @ColumnInfo(name = "missing_reason")
    val missingReason: String? = null
)
