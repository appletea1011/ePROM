package com.example.postopeprom.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 20 → 21은 외래 방문에 study_id 칸만 더합니다. 기존 행은 그대로이고 새 칸은 빈 값이어야 합니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration20To21Test {
    @Test fun full_v20_schema_migrates_additively_and_room_validates_v21() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "migration-20-21.db"
        context.deleteDatabase(name)
        val schema = javaClass.classLoader!!.getResourceAsStream(
            "com.example.postopeprom.data.local.AppDatabase/20.json"
        )!!.bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(20) {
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
            sqlite.execSQL("""INSERT INTO outpatient_qor_visits(visit_id,patient_registration_number,age_years,sex_code,
                administered_on_epoch_ms,created_at_epoch_ms,qor15_breathing,is_draft,submitted_at_epoch_ms)
                VALUES ('v1','99999999',50,'F',2000,2000,7,0,2100)""")
            sqlite.execSQL("""INSERT INTO app_session(id,locked_study_id,is_patient_locked,admin_pin_hash)
                VALUES (1,'ePROM-001',1,'test-pin-hash')""")
        } finally { helper.close() }

        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(DatabaseProvider.MIGRATION_20_21, DatabaseProvider.MIGRATION_21_22).allowMainThreadQueries().build()
        try {
            assertEquals(AppDatabase.SCHEMA_VERSION, room.openHelper.writableDatabase.version)
            assertEquals(1000L, room.patientDao().getByStudyId("ePROM-001")?.surgeryEndTimeEpochMs)
            assertEquals("test-pin-hash", room.sessionDao().getAppSession()?.adminPinHash)
            val visit = room.outpatientQorVisitDao().getById("v1")!!
            assertEquals("99999999", visit.patientRegistrationNumber)
            assertEquals(7, visit.qor15Breathing)
            assertFalse(visit.isDraft)
            assertNull(visit.studyId)
            room.outpatientQorVisitDao().upsert(visit.copy(studyId = "ePROM-001"))
            assertEquals("ePROM-001", room.outpatientQorVisitDao().getById("v1")?.studyId)
            room.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertFalse(it.moveToFirst()) }
            assertTrue(room.patientDao().listAllStudyIdChanges().isEmpty())
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
