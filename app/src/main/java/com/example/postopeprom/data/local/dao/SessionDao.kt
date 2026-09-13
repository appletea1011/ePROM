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

    /** 특정 참가자의 DND 변경 이력을 유효해진 순서(시간 오름차순)로 반환합니다. */
    @Query(
        "SELECT * FROM notification_policy_history WHERE study_id = :studyId " +
            "ORDER BY changed_at_epoch_ms ASC, history_id ASC"
    )
    suspend fun getPolicyHistoryForStudy(studyId: String): List<NotificationPolicyHistoryEntity>

    /** 내보내기용 전체 DND 변경 이력(참가자·시간 순). */
    @Query(
        "SELECT * FROM notification_policy_history " +
            "ORDER BY study_id ASC, changed_at_epoch_ms ASC, history_id ASC"
    )
    suspend fun getAllPolicyHistory(): List<NotificationPolicyHistoryEntity>
}
