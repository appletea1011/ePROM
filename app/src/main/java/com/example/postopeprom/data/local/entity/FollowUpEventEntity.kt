package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "follow_up_events",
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
data class FollowUpEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "event_id")
    val eventId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "event_datetime_epoch_ms")
    val eventDatetimeEpochMs: Long,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "initiator")
    val initiator: String? = null,
    @ColumnInfo(name = "primary_reason")
    val primaryReason: String? = null,
    @ColumnInfo(name = "detail_reason")
    val detailReason: String? = null,
    @ColumnInfo(name = "is_temporary")
    val isTemporary: Boolean = false,
    @ColumnInfo(name = "interruption_start_epoch_ms")
    val interruptionStartEpochMs: Long? = null,
    @ColumnInfo(name = "interruption_end_epoch_ms")
    val interruptionEndEpochMs: Long? = null,
    @ColumnInfo(name = "resumption_datetime_epoch_ms")
    val resumptionDatetimeEpochMs: Long? = null,
    @ColumnInfo(name = "resolved")
    val resolved: Boolean? = null,
    @ColumnInfo(name = "affected_assessment_id")
    val affectedAssessmentId: String? = null,
    @ColumnInfo(name = "free_text")
    val freeText: String? = null
)
