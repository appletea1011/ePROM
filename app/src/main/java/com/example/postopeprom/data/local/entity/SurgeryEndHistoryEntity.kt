package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 활성화 뒤 「연결된 환자」에서 수술 종료 시각(T0)을 바꾼 기록(Room 19, append-only).
 * 환자 행에는 최종 T0만 남으므로, 창이 언제 어떻게 옮겨졌는지는 이 표로 봅니다.
 * 수정은 늘 연구진이 하고 연구자를 구분하지 않으므로 누가 바꿨는지는 남기지 않습니다(2026-09-29).
 */
@Entity(tableName = "surgery_end_history")
data class SurgeryEndHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "history_id")
    val historyId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "changed_at_epoch_ms")
    val changedAtEpochMs: Long,
    @ColumnInfo(name = "previous_surgery_end_epoch_ms")
    val previousSurgeryEndEpochMs: Long,
    @ColumnInfo(name = "new_surgery_end_epoch_ms")
    val newSurgeryEndEpochMs: Long
)
