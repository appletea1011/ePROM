package com.example.postopeprom.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration17To18Test {
    @Test fun full_v17_schema_is_validated_by_room_and_preserves_payload_and_settings() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "migration-17-18.db"
        context.deleteDatabase(name)
        val schema = javaClass.classLoader!!.getResourceAsStream(
            "com.example.postopeprom.data.local.AppDatabase/17.json"
        )!!.bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val tables = schema.getJSONArray("entities")
                        for (i in 0 until tables.length()) {
                            val table = tables.getJSONObject(i)
                            fun resolve(sql: String) = sql.replace("\${TABLE_NAME}", table.getString("tableName"))
                            db.execSQL(resolve(table.getString("createSql")))
                            val indices = table.optJSONArray("indices") ?: org.json.JSONArray()
                            for (j in 0 until indices.length()) {
                                db.execSQL(resolve(indices.getJSONObject(j).getString("createSql")))
                            }
                        }
                        val setup = schema.getJSONArray("setupQueries")
                        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        try {
            val sqlite = helper.writableDatabase
            sqlite.execSQL("""INSERT INTO patients(study_id,patient_registration_number,surgery_end_time_epoch_ms,
                group_name,created_at_epoch_ms,is_dnd_enabled,dnd_start_minute_of_day,dnd_end_minute_of_day)
                VALUES ('ePROM-001','99999999',1000,'ePROM',1,1,1380,420)""")
            sqlite.execSQL("""INSERT INTO assessments(assessment_id,study_id,target_hour,planned_time_epoch_ms,
                actual_time_epoch_ms,status,late_flag,patient_finalized,first_submitted_at_epoch_ms)
                VALUES ('a1','ePROM-001',24,2000,2100,'COMPLETED',0,1,2100)""")
            sqlite.execSQL("""INSERT INTO prom_responses(assessment_id,pain_rest_nrs,submitted_at_epoch_ms,is_draft)
                VALUES ('a1',3,2100,0)""")
            sqlite.execSQL("""INSERT INTO notification_jobs(job_id,assessment_id,scheduled_at_epoch_ms,status)
                VALUES ('j1','a1',2000,'shown')""")
            sqlite.execSQL("""INSERT INTO app_session(id,locked_study_id,is_patient_locked,admin_pin_hash)
                VALUES (1,'ePROM-001',1,'test-pin-hash')""")
            sqlite.execSQL("""INSERT INTO notification_preferences(id,is_dnd_enabled,dnd_start_minute_of_day,
                dnd_end_minute_of_day,reminder_interval_minutes,device_label) VALUES (1,1,1380,420,30,'tablet')""")
            sqlite.execSQL("""INSERT INTO notification_policy_history(history_id,changed_at_epoch_ms,changed_by,reason,study_id)
                VALUES ('h1',1,'enrollment','initial','ePROM-001')""")
        } finally { helper.close() }

        // Opening production Room runs its complete schema validator after the migration.
        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(DatabaseProvider.MIGRATION_17_18, DatabaseProvider.MIGRATION_18_19, DatabaseProvider.MIGRATION_19_20, DatabaseProvider.MIGRATION_20_21,
                DatabaseProvider.MIGRATION_21_22)
            .allowMainThreadQueries().build()
        try {
            assertEquals("99999999", room.patientDao().getByStudyId("ePROM-001")?.patientRegistrationNumber)
            val a = room.assessmentDao().getById("a1")!!
            assertTrue(a.patientFinalized)
            assertEquals(2100L, a.firstSubmittedAtEpochMs)
            assertFalse(a.preDischargeQorRescue)
            assertNull(a.qorRescueSubmittedAtEpochMs)
            val response = room.promResponseDao().getByAssessmentId("a1")!!
            assertFalse(response.isDraft)
            assertEquals(3, response.painRestNrs)
            assertEquals(2100L, response.submittedAtEpochMs)
            assertEquals("shown", room.notificationJobDao().getByAssessmentId("a1").single().status)
            assertEquals("test-pin-hash", room.sessionDao().getAppSession()?.adminPinHash)
            assertEquals("ePROM-001", room.sessionDao().getAppSession()?.lockedStudyId)
            assertEquals("tablet", room.sessionDao().getPreferencesOnce()?.deviceLabel)
            assertEquals("h1", room.sessionDao().listPolicyHistoryForStudy("ePROM-001").single().historyId)
            assertEquals(AppDatabase.SCHEMA_VERSION, room.openHelper.writableDatabase.version)
            room.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
