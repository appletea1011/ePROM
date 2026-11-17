package com.example.postopeprom.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 18 → 19는 T0 변경 이력 표만 더합니다. 기존 행은 그대로여야 합니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration18To19Test {
    @Test fun full_v18_schema_migrates_additively_and_room_validates_v19() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "migration-18-19.db"
        context.deleteDatabase(name)
        val schema = javaClass.classLoader!!.getResourceAsStream(
            "com.example.postopeprom.data.local.AppDatabase/18.json"
        )!!.bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(18) {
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
                actual_time_epoch_ms,status,late_flag,patient_finalized,first_submitted_at_epoch_ms,
                pre_discharge_qor_rescue,qor_rescue_submitted_at_epoch_ms)
                VALUES ('a1','ePROM-001',24,2000,2100,'COMPLETED',0,1,2100,0,NULL)""")
            sqlite.execSQL("""INSERT INTO app_session(id,locked_study_id,is_patient_locked,admin_pin_hash)
                VALUES (1,'ePROM-001',1,'test-pin-hash')""")
        } finally { helper.close() }

        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(DatabaseProvider.MIGRATION_18_19, DatabaseProvider.MIGRATION_19_20, DatabaseProvider.MIGRATION_20_21,
                DatabaseProvider.MIGRATION_21_22).allowMainThreadQueries().build()
        try {
            assertEquals(AppDatabase.SCHEMA_VERSION, room.openHelper.writableDatabase.version)
            assertEquals(1000L, room.patientDao().getByStudyId("ePROM-001")?.surgeryEndTimeEpochMs)
            assertTrue(room.assessmentDao().getById("a1")!!.patientFinalized)
            assertEquals("test-pin-hash", room.sessionDao().getAppSession()?.adminPinHash)
            assertTrue(room.patientDao().listAllSurgeryEndChanges().isEmpty())
            val change = SurgeryEndHistoryEntity("h1", "ePROM-001", 5, 1000, 2000)
            room.patientDao().insertSurgeryEndChange(change)
            assertEquals(listOf(change), room.patientDao().listSurgeryEndChanges("ePROM-001"))
            room.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
