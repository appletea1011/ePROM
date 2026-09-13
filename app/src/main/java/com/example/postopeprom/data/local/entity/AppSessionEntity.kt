package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_session")
data class AppSessionEntity(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "locked_study_id")
    val lockedStudyId: String? = null,
    @ColumnInfo(name = "is_patient_locked")
    val isPatientLocked: Boolean = false,
    @ColumnInfo(name = "last_admin_auth_at_epoch_ms")
    val lastAdminAuthAtEpochMs: Long? = null,
    /** SHA-256 해시. 비어 있으면 기본 PIN으로 검증합니다. */
    @ColumnInfo(name = "admin_pin_hash")
    val adminPinHash: String? = null
)
