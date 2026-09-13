package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.postopeprom.data.local.entity.PatientReminderSlotEntity

@Dao
interface PatientReminderSlotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PatientReminderSlotEntity)

    @Query(
        "SELECT * FROM patient_reminder_slots WHERE study_id = :studyId AND target_hour = :targetHour LIMIT 1"
    )
    suspend fun get(studyId: String, targetHour: Int): PatientReminderSlotEntity?

    @Query("DELETE FROM patient_reminder_slots")
    suspend fun deleteAll()

    @Query("DELETE FROM patient_reminder_slots WHERE study_id = :studyId")
    suspend fun deleteByStudyId(studyId: String)

    @Query(
        "DELETE FROM patient_reminder_slots WHERE study_id = :studyId AND target_hour NOT IN (:targetHours)"
    )
    suspend fun deleteByStudyIdExceptHours(studyId: String, targetHours: List<Int>)
}
