package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.postopeprom.data.model.AppConstants

@Entity(tableName = "notification_preferences")
data class NotificationPreferencesEntity(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "is_dnd_enabled")
    val isDndEnabled: Boolean = false,
    @ColumnInfo(name = "dnd_start_minute_of_day")
    val dndStartMinuteOfDay: Int = 0,
    @ColumnInfo(name = "dnd_end_minute_of_day")
    val dndEndMinuteOfDay: Int = 0,
    @ColumnInfo(name = "reminder_interval_minutes")
    val reminderIntervalMinutes: Long = AppConstants.REMINDER_INTERVAL_MINUTES,
    /** 내보내기·로그용 기기 이름 (예: 패드2) */
    @ColumnInfo(name = "device_label", defaultValue = "")
    val deviceLabel: String = ""
)
