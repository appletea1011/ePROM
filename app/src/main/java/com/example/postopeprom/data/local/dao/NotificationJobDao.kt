package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.postopeprom.data.local.entity.NotificationJobEntity

@Dao
interface NotificationJobDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: NotificationJobEntity)

    @Query("SELECT * FROM notification_jobs WHERE assessment_id = :assessmentId")
    suspend fun getByAssessmentId(assessmentId: String): List<NotificationJobEntity>

    @Query("DELETE FROM notification_jobs WHERE assessment_id = :assessmentId")
    suspend fun deleteByAssessmentId(assessmentId: String)

    @Query("DELETE FROM notification_jobs WHERE study_id = :studyId")
    suspend fun deleteByStudyId(studyId: String)

    @Query("DELETE FROM notification_jobs")
    suspend fun deleteAll()

    @Query("SELECT * FROM notification_jobs WHERE study_id = :studyId")
    suspend fun listByStudyId(studyId: String): List<NotificationJobEntity>

    @Query("SELECT * FROM notification_jobs")
    suspend fun listAll(): List<NotificationJobEntity>
}
