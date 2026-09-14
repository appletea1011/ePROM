package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_policy_history")
data class NotificationPolicyHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "history_id")
    val historyId: String,
    @ColumnInfo(name = "changed_at_epoch_ms")
    val changedAtEpochMs: Long,
    @ColumnInfo(name = "changed_by")
    val changedBy: String,
    @ColumnInfo(name = "prev_dnd_start_minute_of_day")
    val prevDndStartMinuteOfDay: Int?,
    @ColumnInfo(name = "prev_dnd_end_minute_of_day")
    val prevDndEndMinuteOfDay: Int?,
    @ColumnInfo(name = "new_dnd_start_minute_of_day")
    val newDndStartMinuteOfDay: Int?,
    @ColumnInfo(name = "new_dnd_end_minute_of_day")
    val newDndEndMinuteOfDay: Int?,
    @ColumnInfo(name = "reason")
    val reason: String,
    @ColumnInfo(name = "study_id")
    val studyId: String? = null,
    @ColumnInfo(name = "prev_dnd_enabled")
    val prevDndEnabled: Boolean? = null,
    @ColumnInfo(name = "new_dnd_enabled")
    val newDndEnabled: Boolean? = null,
    @ColumnInfo(name = "event_kind")
    val eventKind: String? = null
)
