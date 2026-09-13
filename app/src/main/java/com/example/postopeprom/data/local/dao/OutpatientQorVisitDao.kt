package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity

@Dao
interface OutpatientQorVisitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(visit: OutpatientQorVisitEntity)

    @Query("SELECT * FROM outpatient_qor_visits WHERE visit_id = :visitId LIMIT 1")
    suspend fun getById(visitId: String): OutpatientQorVisitEntity?

    @Query(
        """
        SELECT * FROM outpatient_qor_visits
        WHERE is_draft = 0
        ORDER BY submitted_at_epoch_ms DESC
        """
    )
    suspend fun listSubmitted(): List<OutpatientQorVisitEntity>

    @Query(
        """
        SELECT * FROM outpatient_qor_visits
        ORDER BY created_at_epoch_ms DESC
        LIMIT :limit
        """
    )
    suspend fun listRecent(limit: Int): List<OutpatientQorVisitEntity>

    @Query("SELECT COUNT(*) FROM outpatient_qor_visits WHERE is_draft = 0")
    suspend fun countSubmitted(): Int

    @Query(
        """
        SELECT * FROM outpatient_qor_visits
        ORDER BY is_draft ASC, submitted_at_epoch_ms DESC, created_at_epoch_ms DESC
        """
    )
    suspend fun listAllForAdmin(): List<OutpatientQorVisitEntity>

    @Query("DELETE FROM outpatient_qor_visits WHERE visit_id = :visitId")
    suspend fun deleteByVisitId(visitId: String)

    @Query("DELETE FROM outpatient_qor_visits")
    suspend fun deleteAll()
}
