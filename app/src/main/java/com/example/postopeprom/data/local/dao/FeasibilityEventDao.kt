package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.postopeprom.data.local.entity.FollowUpEventEntity
import com.example.postopeprom.data.local.entity.RoutineVisitEntity
import com.example.postopeprom.data.local.entity.TechnicalEventEntity
import com.example.postopeprom.data.local.entity.UnscheduledSupportEntity

@Dao
interface FeasibilityEventDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFollowUp(event: FollowUpEventEntity)

    @Query("SELECT * FROM follow_up_events WHERE study_id = :studyId ORDER BY event_datetime_epoch_ms ASC")
    suspend fun listFollowUp(studyId: String): List<FollowUpEventEntity>

    @Query("SELECT * FROM follow_up_events ORDER BY event_datetime_epoch_ms ASC")
    suspend fun listAllFollowUp(): List<FollowUpEventEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVisit(visit: RoutineVisitEntity)

    @Query("SELECT * FROM routine_visits WHERE study_id = :studyId ORDER BY visit_datetime_epoch_ms ASC")
    suspend fun listVisits(studyId: String): List<RoutineVisitEntity>

    @Query("SELECT * FROM routine_visits ORDER BY visit_datetime_epoch_ms ASC")
    suspend fun listAllVisits(): List<RoutineVisitEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupport(event: UnscheduledSupportEntity)

    @Query("SELECT * FROM unscheduled_support_events WHERE study_id = :studyId ORDER BY datetime_epoch_ms ASC")
    suspend fun listSupport(studyId: String): List<UnscheduledSupportEntity>

    @Query("SELECT * FROM unscheduled_support_events ORDER BY datetime_epoch_ms ASC")
    suspend fun listAllSupport(): List<UnscheduledSupportEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTechnical(event: TechnicalEventEntity)

    @Query("SELECT * FROM technical_events WHERE study_id = :studyId ORDER BY event_datetime_epoch_ms ASC")
    suspend fun listTechnical(studyId: String): List<TechnicalEventEntity>

    @Query("SELECT * FROM technical_events ORDER BY event_datetime_epoch_ms ASC")
    suspend fun listAllTechnical(): List<TechnicalEventEntity>

    @Query("DELETE FROM technical_events WHERE study_id = :studyId")
    suspend fun deleteTechnicalForStudy(studyId: String)

    @Query("DELETE FROM technical_events")
    suspend fun deleteAllTechnical()
}
