package com.example.postopeprom.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.postopeprom.data.local.dao.AssessmentDao
import com.example.postopeprom.data.local.dao.NotificationJobDao
import com.example.postopeprom.data.local.dao.OutpatientQorVisitDao
import com.example.postopeprom.data.local.dao.PatientDao
import com.example.postopeprom.data.local.dao.PatientReminderSlotDao
import com.example.postopeprom.data.local.dao.PromResponseDao
import com.example.postopeprom.data.local.dao.SessionDao
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.NotificationPreferencesEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PatientReminderSlotEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity

@Database(
    entities = [
        PatientEntity::class,
        AssessmentEntity::class,
        PromResponseEntity::class,
        AppSessionEntity::class,
        NotificationPreferencesEntity::class,
        NotificationJobEntity::class,
        NotificationPolicyHistoryEntity::class,
        PatientReminderSlotEntity::class,
        OutpatientQorVisitEntity::class
    ],
    version = 16,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun patientDao(): PatientDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun promResponseDao(): PromResponseDao
    abstract fun sessionDao(): SessionDao
    abstract fun notificationJobDao(): NotificationJobDao
    abstract fun patientReminderSlotDao(): PatientReminderSlotDao
    abstract fun outpatientQorVisitDao(): OutpatientQorVisitDao
}
