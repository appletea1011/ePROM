package com.example.postopeprom.data

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.postopeprom.data.local.DatabaseProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * P0-3 / P2-2: v16 fixture에서 v16->v17 마이그레이션이 기존 데이터를 보존하며
 * 새 nullable 컬럼(및 legacy null 의미)을 추가하는지 검증합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration16To17Test {

    private val dbName = "migration_16_17_test.db"
    private lateinit var helper: SupportSQLiteOpenHelper

    private val migration16to17 =
        DatabaseProvider.MIGRATIONS.first { it.startVersion == 16 && it.endVersion == 17 }

    @Before
    fun setUp() {
        val ctx = RuntimeEnvironment.getApplication()
        ctx.deleteDatabase(dbName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(ctx)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE patients (" +
                            "study_id TEXT NOT NULL PRIMARY KEY, " +
                            "patient_registration_number TEXT NOT NULL, " +
                            "is_dnd_enabled INTEGER NOT NULL, " +
                            "dnd_start_minute_of_day INTEGER NOT NULL, " +
                            "dnd_end_minute_of_day INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE notification_policy_history (" +
                            "history_id TEXT NOT NULL PRIMARY KEY, " +
                            "changed_at_epoch_ms INTEGER NOT NULL, " +
                            "changed_by TEXT NOT NULL, " +
                            "prev_dnd_start_minute_of_day INTEGER, " +
                            "prev_dnd_end_minute_of_day INTEGER, " +
                            "new_dnd_start_minute_of_day INTEGER, " +
                            "new_dnd_end_minute_of_day INTEGER, " +
                            "reason TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO patients VALUES ('Welpass-801','88000001',1,1380,420)"
                    )
                    db.execSQL(
                        "INSERT INTO notification_policy_history VALUES " +
                            "('h1',1000,'admin',NULL,NULL,1320,400,'legacy')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    // no-op; migration applied manually in the test.
                }
            })
            .build()
        helper = factory.create(config)
    }

    @After
    fun tearDown() {
        helper.close()
        RuntimeEnvironment.getApplication().deleteDatabase(dbName)
    }

    private fun columns(db: SupportSQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info($table)").use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) cols.add(c.getString(nameIdx))
        }
        return cols
    }

    @Test
    fun migrates_and_preserves_existing_rows() {
        val db = helper.writableDatabase
        migration16to17.migrate(db)

        // New patient columns exist.
        val patientCols = columns(db, "patients")
        assertTrue(patientCols.containsAll(listOf(
            "dnd_initial_enabled", "dnd_initial_start_minute_of_day",
            "dnd_initial_end_minute_of_day", "dnd_initial_recorded_at_epoch_ms"
        )))

        // New policy-history columns exist.
        val historyCols = columns(db, "notification_policy_history")
        assertTrue(historyCols.containsAll(listOf("study_id", "prev_enabled", "new_enabled")))

        // Existing patient row preserved; new initial columns are NULL (not invented).
        db.query(
            "SELECT patient_registration_number, dnd_initial_enabled FROM patients WHERE study_id='Welpass-801'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("88000001", c.getString(0))
            assertTrue("legacy initial must stay NULL", c.isNull(1))
        }

        // Legacy history row preserved; study_id is NULL (identifier not invented).
        db.query(
            "SELECT reason, study_id, new_dnd_start_minute_of_day FROM notification_policy_history WHERE history_id='h1'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("legacy", c.getString(0))
            assertTrue(c.isNull(1))
            assertEquals(1320, c.getInt(2))
        }
    }
}
