package com.example.postopeprom.data.local

import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigration17To18Test {
    @Test
    fun v17_assessment_gains_rescue_columns_without_losing_the_row() {
        val context = RuntimeEnvironment.getApplication()
        val dbFile = File(context.filesDir, "mig17to18.db")
        if (dbFile.exists()) dbFile.delete()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE assessments (
                              assessment_id TEXT NOT NULL PRIMARY KEY,
                              study_id TEXT NOT NULL,
                              target_hour INTEGER NOT NULL,
                              planned_time_epoch_ms INTEGER NOT NULL,
                              status TEXT NOT NULL,
                              late_flag INTEGER NOT NULL,
                              patient_finalized INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        sqlite.execSQL(
            """
            INSERT INTO assessments(
              assessment_id, study_id, target_hour, planned_time_epoch_ms,
              status, late_flag, patient_finalized
            ) VALUES ('Welpass-001-24','Welpass-001',24,2000,'COMPLETED',0,1)
            """.trimIndent()
        )
        DatabaseProvider.MIGRATION_17_18.migrate(sqlite)
        val cursor = sqlite.query("SELECT pre_discharge_qor_rescue, qor_rescue_submitted_at_epoch_ms, patient_finalized, study_id FROM assessments")
        cursor.moveToFirst()
        assertEquals(0, cursor.getInt(0))
        assertNull(cursor.getString(1))
        assertEquals(1, cursor.getInt(2))
        assertEquals("Welpass-001", cursor.getString(3))
        cursor.close()
        sqlite.close()
    }
}
