package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 이 태블릿에서 등록에 한 번이라도 쓴 Study ID(Room 22, 2026-11-16).
 * 환자 자료를 지워도 남겨, 다음 번호 제안이 쓴 가장 큰 번호 다음부터 이어지게 합니다.
 * 제안에만 쓰고 등록을 막지는 않습니다. 등록번호 등 환자 정보는 넣지 않습니다.
 */
@Entity(tableName = "issued_study_ids")
data class IssuedStudyIdEntity(
    @PrimaryKey
    @ColumnInfo(name = "study_id")
    val studyId: String,
    @ColumnInfo(name = "issued_at_epoch_ms")
    val issuedAtEpochMs: Long
)
