package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "unscheduled_support_events",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["study_id"],
            childColumns = ["study_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["study_id"])]
)
data class UnscheduledSupportEntity(
    @PrimaryKey
    @ColumnInfo(name = "support_id")
    val supportId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "datetime_epoch_ms")
    val datetimeEpochMs: Long,
    @ColumnInfo(name = "duration_sec")
    val durationSec: Int? = null,
    @ColumnInfo(name = "initiator")
    val initiator: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "action")
    val action: String? = null,
    @ColumnInfo(name = "resolved")
    val resolved: Boolean? = null,
    @ColumnInfo(name = "affected_assessment_id")
    val affectedAssessmentId: String? = null,
    @ColumnInfo(name = "completed_in_window_after_restore")
    val completedInWindowAfterRestore: Boolean? = null,
    @ColumnInfo(name = "prompting_occurred")
    val promptingOccurred: Boolean = false,
    @ColumnInfo(name = "prompting_protocol_deviation")
    val promptingProtocolDeviation: Boolean = false
)
