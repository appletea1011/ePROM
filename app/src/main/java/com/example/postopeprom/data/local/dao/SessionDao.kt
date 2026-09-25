package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.NotificationPreferencesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppSession(session: AppSessionEntity)

    @Query("SELECT * FROM app_session WHERE id = 1")
    fun observeSession(): Flow<AppSessionEntity?>

    @Query("SELECT * FROM app_session WHERE id = 1 LIMIT 1")
    suspend fun getAppSession(): AppSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(preferences: NotificationPreferencesEntity)

    @Query("SELECT * FROM notification_preferences WHERE id = 1")
    fun observePreferences(): Flow<NotificationPreferencesEntity?>

    @Query("SELECT * FROM notification_preferences WHERE id = 1 LIMIT 1")
    suspend fun getPreferencesOnce(): NotificationPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPolicyHistory(history: NotificationPolicyHistoryEntity)

    @Query(
        "SELECT * FROM notification_policy_history WHERE study_id = :studyId ORDER BY changed_at_epoch_ms ASC"
    )
    suspend fun listPolicyHistoryForStudy(studyId: String): List<NotificationPolicyHistoryEntity>

    @Query("SELECT * FROM notification_policy_history ORDER BY changed_at_epoch_ms ASC")
    suspend fun listAllPolicyHistory(): List<NotificationPolicyHistoryEntity>

    @Query("DELETE FROM notification_policy_history WHERE study_id = :studyId")
    suspend fun deletePolicyHistoryForStudy(studyId: String)

    @Query("DELETE FROM notification_policy_history")
    suspend fun deleteAllPolicyHistory()
}
