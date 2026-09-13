package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.postopeprom.data.local.entity.PromResponseEntity

@Dao
interface PromResponseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(response: PromResponseEntity)

    @Query("SELECT * FROM prom_responses WHERE assessment_id = :assessmentId LIMIT 1")
    suspend fun getByAssessmentId(assessmentId: String): PromResponseEntity?

    @Query("DELETE FROM prom_responses WHERE assessment_id = :assessmentId")
    suspend fun deleteByAssessmentId(assessmentId: String)

    @Query(
        """
        SELECT EXISTS(
            SELECT 1
            FROM prom_responses r
            INNER JOIN assessments a ON a.assessment_id = r.assessment_id
            WHERE a.study_id = :studyId
              AND a.target_hour < :targetHour
              AND r.bowel_gas_passed = 1
              AND a.patient_finalized = 1
        )
        """
    )
    suspend fun hasPriorBowelGasPassed(studyId: String, targetHour: Int): Boolean
}
