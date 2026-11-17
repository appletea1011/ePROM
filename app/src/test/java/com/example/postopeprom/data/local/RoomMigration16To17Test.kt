package com.example.postopeprom.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration16To17Test {

    @Test
    fun v16_rows_survive_additive_migration() {
        val context = RuntimeEnvironment.getApplication()
        val dbFile = File(context.filesDir, "mig16to17.db")
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        V16SchemaFixture.create(db)
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        sqlite.execSQL(
            """
            INSERT INTO patients(
              study_id, patient_registration_number, surgery_end_time_epoch_ms,
              group_name, created_at_epoch_ms, is_dnd_enabled,
              dnd_start_minute_of_day, dnd_end_minute_of_day
            ) VALUES ('Welpass-001','88001111',1000,'Welpass',1,1,1380,420)
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO assessments(
              assessment_id, study_id, target_hour, planned_time_epoch_ms,
              status, late_flag, patient_finalized
            ) VALUES ('Welpass-001-4','Welpass-001',4,2000,'PENDING',0,0)
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO notification_jobs(job_id, assessment_id, scheduled_at_epoch_ms, status)
            VALUES ('j1','Welpass-001-4',3000,'shown')
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO notification_policy_history(
              history_id, changed_at_epoch_ms, changed_by, reason
            ) VALUES ('h1',4000,'admin','legacy')
            """.trimIndent()
        )
        sqlite.close()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
                DatabaseProvider.MIGRATION_16_17,
                DatabaseProvider.MIGRATION_17_18,
                DatabaseProvider.MIGRATION_18_19,
                DatabaseProvider.MIGRATION_19_20,
                DatabaseProvider.MIGRATION_20_21,
                DatabaseProvider.MIGRATION_21_22
            )
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val patient = room.patientDao().getByStudyId("Welpass-001")
            assertEquals("88001111", patient?.patientRegistrationNumber)
            assertEquals(1000L, patient?.surgeryEndTimeEpochMs)
            assertNull(patient?.t0ActivationStatus)
            assertNull(patient?.dndInitialEnabled)
            assertNull(patient?.dischargeDatetimeEpochMs)
            val assessments = room.assessmentDao().listAssessmentsForStudy("Welpass-001")
            assertEquals(1, assessments.size)
            assertEquals(4, assessments.first().targetHour)
            assertEquals(2000L, assessments.first().plannedTimeEpochMs)
            assertNull(assessments.first().questionnaireOpenDatetimeEpochMs)
            val jobs = room.notificationJobDao().getByAssessmentId("Welpass-001-4")
            assertEquals(1, jobs.size)
            assertEquals("shown", jobs.first().status)
            assertEquals(3000L, jobs.first().scheduledAtEpochMs)
            val history = room.sessionDao().listAllPolicyHistory()
            assertEquals(1, history.size)
            assertEquals("legacy", history.first().reason)
            assertNull(history.first().studyId)
            assertTrue(room.feasibilityEventDao().listAllFollowUp().isEmpty())
        }
        room.close()
    }
}
