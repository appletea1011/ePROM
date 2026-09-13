package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "patient_reminder_slots",
    primaryKeys = ["study_id", "target_hour"]
)
data class PatientReminderSlotEntity(
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "target_hour")
    val targetHour: Int,
    /** 시점별 알람 옵션 인덱스. 기본값은 AppConstants.defaultReminderOptionIndex(targetHour)입니다. */
    @ColumnInfo(name = "slot_index")
    val slotIndex: Int,
    @ColumnInfo(name = "reminder_enabled")
    val reminderEnabled: Boolean = true,
    /** 환자가 마지막으로 고른 알람 시각. 알람이 한 번 울리면 잠급니다. */
    @ColumnInfo(name = "confirmed_trigger_epoch_ms", defaultValue = "0")
    val confirmedTriggerEpochMs: Long = 0L,
    @ColumnInfo(name = "selection_locked", defaultValue = "0")
    val selectionLocked: Boolean = false
)
