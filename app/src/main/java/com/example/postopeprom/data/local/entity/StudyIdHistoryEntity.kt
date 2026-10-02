package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 활성화 뒤 「연결된 환자」에서 Study ID(연구 이름 포함)를 바꾼 기록(Room 20, append-only, 2026-10-01).
 * [studyId]는 지금 쓰는 ID이고, 다시 바꾸면 이전 행도 새 ID로 옮겨 한 환자의 변경 사슬을 함께 둡니다.
 * 예전에 보낸 파일의 옛 ID와 맞춰 보는 데 씁니다. 누가 바꿨는지는 남기지 않습니다(늘 연구진).
 */
@Entity(tableName = "study_id_history")
data class StudyIdHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "history_id")
    val historyId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "changed_at_epoch_ms")
    val changedAtEpochMs: Long,
    @ColumnInfo(name = "previous_study_id")
    val previousStudyId: String,
    @ColumnInfo(name = "new_study_id")
    val newStudyId: String,
    @ColumnInfo(name = "previous_group_name")
    val previousGroupName: String,
    @ColumnInfo(name = "new_group_name")
    val newGroupName: String
)
