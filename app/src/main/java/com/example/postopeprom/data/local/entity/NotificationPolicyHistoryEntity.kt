package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * DND 정책 변경 이벤트 로그(append-only). 이전 이벤트를 덮어쓰지 않으며,
 * [PatientEntity]의 initial DND 값과 이 ordered history만으로 임의 시점의
 * effective DND를 재구성할 수 있어야 합니다.
 *
 * - `study_id`: pseudonymous study key. v17 이전 legacy 행은 null입니다(등록번호를 복제하지 않습니다).
 * - `prev_*`: 변경 직전 값. 항상 null로 저장하지 않습니다(가능하면 실제 이전 값).
 */
@Entity(
    tableName = "notification_policy_history",
    indices = [Index(value = ["study_id", "changed_at_epoch_ms"])]
)
data class NotificationPolicyHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "history_id")
    val historyId: String,
    /** pseudonymous study key. legacy 행은 null. */
    @ColumnInfo(name = "study_id")
    val studyId: String? = null,
    @ColumnInfo(name = "changed_at_epoch_ms")
    val changedAtEpochMs: Long,
    @ColumnInfo(name = "changed_by")
    val changedBy: String,
    @ColumnInfo(name = "prev_enabled")
    val prevEnabled: Boolean? = null,
    @ColumnInfo(name = "prev_dnd_start_minute_of_day")
    val prevDndStartMinuteOfDay: Int?,
    @ColumnInfo(name = "prev_dnd_end_minute_of_day")
    val prevDndEndMinuteOfDay: Int?,
    @ColumnInfo(name = "new_enabled")
    val newEnabled: Boolean? = null,
    @ColumnInfo(name = "new_dnd_start_minute_of_day")
    val newDndStartMinuteOfDay: Int?,
    @ColumnInfo(name = "new_dnd_end_minute_of_day")
    val newDndEndMinuteOfDay: Int?,
    @ColumnInfo(name = "reason")
    val reason: String
)
