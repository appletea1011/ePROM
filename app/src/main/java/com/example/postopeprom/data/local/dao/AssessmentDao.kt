package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.postopeprom.data.local.entity.AssessmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AssessmentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(assessments: List<AssessmentEntity>)

    @Update
    suspend fun update(assessment: AssessmentEntity)

    @Query("SELECT * FROM assessments WHERE study_id = :studyId ORDER BY target_hour ASC")
    fun observeByStudyId(studyId: String): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments WHERE study_id = :studyId ORDER BY target_hour ASC")
    suspend fun listAssessmentsForStudy(studyId: String): List<AssessmentEntity>

    @Query("SELECT * FROM assessments WHERE assessment_id = :assessmentId LIMIT 1")
    suspend fun getById(assessmentId: String): AssessmentEntity?

    @Query("SELECT * FROM assessments WHERE study_id = :studyId AND target_hour = :targetHour LIMIT 1")
    suspend fun getByStudyAndHour(studyId: String, targetHour: Int): AssessmentEntity?

    @Query("DELETE FROM assessments WHERE study_id = :studyId")
    suspend fun deleteByStudyId(studyId: String)

    @Query("DELETE FROM assessments WHERE study_id = :studyId AND target_hour NOT IN (:targetHours)")
    suspend fun deleteByStudyIdExceptHours(studyId: String, targetHours: List<Int>)

    @Query("DELETE FROM assessments WHERE assessment_id = :assessmentId")
    suspend fun deleteByAssessmentId(assessmentId: String)
}
