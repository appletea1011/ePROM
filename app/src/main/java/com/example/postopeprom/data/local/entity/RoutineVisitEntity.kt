package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "routine_visits",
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
data class RoutineVisitEntity(
    @PrimaryKey
    @ColumnInfo(name = "visit_id")
    val visitId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "visit_datetime_epoch_ms")
    val visitDatetimeEpochMs: Long,
    @ColumnInfo(name = "start_epoch_ms")
    val startEpochMs: Long? = null,
    @ColumnInfo(name = "end_epoch_ms")
    val endEpochMs: Long? = null,
    @ColumnInfo(name = "duration_sec")
    val durationSec: Int? = null,
    @ColumnInfo(name = "checklist_activities")
    val checklistActivities: String? = null
)
