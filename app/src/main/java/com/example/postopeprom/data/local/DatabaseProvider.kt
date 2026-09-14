package com.example.postopeprom.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN patient_registration_number TEXT NOT NULL DEFAULT ''"
            )
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE assessments ADD COLUMN patient_finalized INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN is_dnd_enabled INTEGER NOT NULL DEFAULT 1"
            )
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN dnd_start_minute_of_day INTEGER NOT NULL DEFAULT 1380"
            )
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN dnd_end_minute_of_day INTEGER NOT NULL DEFAULT 420"
            )
            db.execSQL(
                """
                UPDATE patients SET
                  is_dnd_enabled = COALESCE((SELECT is_dnd_enabled FROM notification_preferences WHERE id = 1), 1),
                  dnd_start_minute_of_day = COALESCE((SELECT dnd_start_minute_of_day FROM notification_preferences WHERE id = 1), 1380),
                  dnd_end_minute_of_day = COALESCE((SELECT dnd_end_minute_of_day FROM notification_preferences WHERE id = 1), 420)
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS patient_reminder_slots (
                  study_id TEXT NOT NULL,
                  target_hour INTEGER NOT NULL,
                  slot_index INTEGER NOT NULL,
                  PRIMARY KEY (study_id, target_hour)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO patient_reminder_slots (study_id, target_hour, slot_index)
                SELECT study_id, target_hour, 0 FROM assessments
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO assessments (
                  assessment_id, study_id, target_hour, planned_time_epoch_ms,
                  actual_time_epoch_ms, status, late_flag, first_submitted_at_epoch_ms, patient_finalized
                )
                SELECT
                  study_id || '-30',
                  study_id,
                  30,
                  surgery_end_time_epoch_ms + 108000000,
                  NULL,
                  'PENDING',
                  0,
                  NULL,
                  0
                FROM patients
                WHERE NOT EXISTS (
                  SELECT 1 FROM assessments a WHERE a.study_id = patients.study_id AND a.target_hour = 30
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO assessments (
                  assessment_id, study_id, target_hour, planned_time_epoch_ms,
                  actual_time_epoch_ms, status, late_flag, first_submitted_at_epoch_ms, patient_finalized
                )
                SELECT
                  study_id || '-42',
                  study_id,
                  42,
                  surgery_end_time_epoch_ms + 151200000,
                  NULL,
                  'PENDING',
                  0,
                  NULL,
                  0
                FROM patients
                WHERE NOT EXISTS (
                  SELECT 1 FROM assessments a WHERE a.study_id = patients.study_id AND a.target_hour = 42
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO patient_reminder_slots (study_id, target_hour, slot_index)
                SELECT study_id, target_hour, 0 FROM assessments
                """.trimIndent()
            )
        }
    }

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE patient_reminder_slots ADD COLUMN reminder_enabled INTEGER NOT NULL DEFAULT 1"
            )
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE prom_responses ADD COLUMN bowel_gas_passed INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            listOf(
                "qor15_breathing",
                "qor15_eating",
                "qor15_resting",
                "qor15_sleeping",
                "qor15_hygiene",
                "qor15_communication",
                "qor15_support",
                "qor15_work",
                "qor15_emotion_control",
                "qor15_happiness",
                "qor15_moderate_pain",
                "qor15_severe_pain",
                "qor15_nausea_vomiting",
                "qor15_anxiety",
                "qor15_sadness"
            ).forEach { column ->
                db.execSQL("ALTER TABLE prom_responses ADD COLUMN $column INTEGER")
            }
        }
    }

    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE prom_responses ADD COLUMN vomiting_answered INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE prom_responses ADD COLUMN bowel_gas_answered INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    private val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN is_preop_only INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    private val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE assessments ADD COLUMN missing_reason TEXT")
            db.execSQL("ALTER TABLE app_session ADD COLUMN admin_pin_hash TEXT")
            db.execSQL(
                "ALTER TABLE notification_preferences ADD COLUMN device_label TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL("PRAGMA foreign_keys=OFF")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `prom_responses_new` (
                  `assessment_id` TEXT NOT NULL,
                  `pain_rest_nrs` INTEGER,
                  `pain_movement_nrs` INTEGER,
                  `nausea_score` INTEGER,
                  `vomiting_count` INTEGER,
                  `vomiting_answered` INTEGER NOT NULL DEFAULT 0,
                  `bowel_gas_passed` INTEGER NOT NULL DEFAULT 0,
                  `bowel_gas_answered` INTEGER NOT NULL DEFAULT 0,
                  `dizziness_score` INTEGER,
                  `sedation_score` INTEGER,
                  `satisfaction_score` INTEGER,
                  `free_text` TEXT,
                  `submitted_at_epoch_ms` INTEGER NOT NULL,
                  `updated_at_epoch_ms` INTEGER,
                  `qor15_breathing` INTEGER,
                  `qor15_eating` INTEGER,
                  `qor15_resting` INTEGER,
                  `qor15_sleeping` INTEGER,
                  `qor15_hygiene` INTEGER,
                  `qor15_communication` INTEGER,
                  `qor15_support` INTEGER,
                  `qor15_work` INTEGER,
                  `qor15_emotion_control` INTEGER,
                  `qor15_happiness` INTEGER,
                  `qor15_moderate_pain` INTEGER,
                  `qor15_severe_pain` INTEGER,
                  `qor15_nausea_vomiting` INTEGER,
                  `qor15_anxiety` INTEGER,
                  `qor15_sadness` INTEGER,
                  `is_draft` INTEGER NOT NULL DEFAULT 0,
                  `form_opened_at_epoch_ms` INTEGER,
                  `time_to_complete_sec` INTEGER,
                  PRIMARY KEY(`assessment_id`),
                  FOREIGN KEY(`assessment_id`) REFERENCES `assessments`(`assessment_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `prom_responses_new` (
                  assessment_id, pain_rest_nrs, pain_movement_nrs, nausea_score, vomiting_count,
                  vomiting_answered, bowel_gas_passed, bowel_gas_answered, dizziness_score,
                  sedation_score, satisfaction_score, free_text, submitted_at_epoch_ms,
                  updated_at_epoch_ms, qor15_breathing, qor15_eating, qor15_resting,
                  qor15_sleeping, qor15_hygiene, qor15_communication, qor15_support,
                  qor15_work, qor15_emotion_control, qor15_happiness, qor15_moderate_pain,
                  qor15_severe_pain, qor15_nausea_vomiting, qor15_anxiety, qor15_sadness,
                  is_draft, form_opened_at_epoch_ms, time_to_complete_sec
                )
                SELECT
                  assessment_id, pain_rest_nrs, pain_movement_nrs, nausea_score, vomiting_count,
                  vomiting_answered, bowel_gas_passed, bowel_gas_answered, dizziness_score,
                  sedation_score, satisfaction_score, free_text, submitted_at_epoch_ms,
                  updated_at_epoch_ms, qor15_breathing, qor15_eating, qor15_resting,
                  qor15_sleeping, qor15_hygiene, qor15_communication, qor15_support,
                  qor15_work, qor15_emotion_control, qor15_happiness, qor15_moderate_pain,
                  qor15_severe_pain, qor15_nausea_vomiting, qor15_anxiety, qor15_sadness,
                  0, NULL, NULL
                FROM prom_responses
                """.trimIndent()
            )
            db.execSQL("DROP TABLE prom_responses")
            db.execSQL("ALTER TABLE prom_responses_new RENAME TO prom_responses")
            db.execSQL("PRAGMA foreign_keys=ON")
        }
    }

    private val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN staff_note TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                "ALTER TABLE patients ADD COLUMN is_withdrawn INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    private val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE patient_reminder_slots ADD COLUMN confirmed_trigger_epoch_ms INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE patient_reminder_slots ADD COLUMN selection_locked INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL("ALTER TABLE prom_responses ADD COLUMN active_fill_ms INTEGER")
            db.execSQL("ALTER TABLE outpatient_qor_visits ADD COLUMN active_fill_ms INTEGER")
        }
    }

    private val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE prom_responses ADD COLUMN device_use_frequency TEXT")
        }
    }

    /**
     * P0-3: DND initial setting + append-only change history.
     * - patients에 최초 DND 값(nullable, legacy 미추정)을 추가합니다.
     * - notification_policy_history에 pseudonymous study key와 enabled 이전/이후 값을
     *   추가합니다. 기존 행(legacy)은 study_id/enabled가 null로 보존됩니다.
     * 모든 컬럼은 nullable ADD COLUMN이므로 기존 데이터는 삭제·변경되지 않습니다.
     */
    private val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_enabled INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_start_minute_of_day INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_end_minute_of_day INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_recorded_at_epoch_ms INTEGER")

            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN study_id TEXT")
            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN prev_enabled INTEGER")
            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN new_enabled INTEGER")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS " +
                    "`index_notification_policy_history_study_id_changed_at_epoch_ms` " +
                    "ON `notification_policy_history` (`study_id`, `changed_at_epoch_ms`)"
            )
        }
    }

    private val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE patients ADD COLUMN withdrawal_reason_code TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN withdrawn_at_epoch_ms INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE patients ADD COLUMN exit_survey_refused INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_global_burden_0_10 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_learn_app_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_complete_alone_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_understand_alarm_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_alarm_method_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_survey_count_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_survey_length_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_night_sleep_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_overall_satisfaction_5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN usability_future_use_5 INTEGER")
        }
    }

    private val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_global_burden_0_10 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_learn_app_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_complete_alone_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_understand_alarm_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_alarm_method_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_survey_count_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_survey_length_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_night_sleep_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_overall_satisfaction_5 INTEGER"
            )
            db.execSQL(
                "ALTER TABLE outpatient_qor_visits ADD COLUMN usability_future_use_5 INTEGER"
            )
        }
    }

    private val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `outpatient_qor_visits` (
                  `visit_id` TEXT NOT NULL,
                  `patient_registration_number` TEXT NOT NULL,
                  `age_years` INTEGER NOT NULL,
                  `sex_code` TEXT NOT NULL,
                  `administered_on_epoch_ms` INTEGER NOT NULL,
                  `created_at_epoch_ms` INTEGER NOT NULL,
                  `qor15_breathing` INTEGER,
                  `qor15_eating` INTEGER,
                  `qor15_resting` INTEGER,
                  `qor15_sleeping` INTEGER,
                  `qor15_hygiene` INTEGER,
                  `qor15_communication` INTEGER,
                  `qor15_support` INTEGER,
                  `qor15_work` INTEGER,
                  `qor15_emotion_control` INTEGER,
                  `qor15_happiness` INTEGER,
                  `qor15_moderate_pain` INTEGER,
                  `qor15_severe_pain` INTEGER,
                  `qor15_nausea_vomiting` INTEGER,
                  `qor15_anxiety` INTEGER,
                  `qor15_sadness` INTEGER,
                  `pain_control_satisfaction_7` INTEGER,
                  `is_draft` INTEGER NOT NULL DEFAULT 1,
                  `submitted_at_epoch_ms` INTEGER NOT NULL,
                  `updated_at_epoch_ms` INTEGER,
                  `form_opened_at_epoch_ms` INTEGER,
                  `time_to_complete_sec` INTEGER,
                  PRIMARY KEY(`visit_id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_outpatient_qor_visits_patient_registration_number` ON `outpatient_qor_visits` (`patient_registration_number`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_outpatient_qor_visits_administered_on_epoch_ms` ON `outpatient_qor_visits` (`administered_on_epoch_ms`)"
            )
        }
    }

    /** P0-6: 실제 퇴원 시각(nullable). 기존 데이터 보존. */
    private val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE patients ADD COLUMN discharge_at_epoch_ms INTEGER")
        }
    }

    /**
     * P1-1 + P0-1: onboarding/self-efficacy와 T0 activation 필드(모두 nullable).
     * 기존 v16~v18 participant는 status=null(legacy/unknown)로 보존하며 상태를 추정하지 않는다.
     */
    private val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE patients ADD COLUMN self_efficacy_1to5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN onboarding_assistance_level INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN additional_instruction_count INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN onboarding_duration_sec INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN onboarding_recorded_at_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN t0_activation_status TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN t0_activation_at_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN activation_screen_failure INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN activation_failure_reason TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN activation_failure_other_text TEXT")
        }
    }

    /** 순서대로 등록되는 모든 마이그레이션(테스트에서 개별 접근 가능). */
    val MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14,
        MIGRATION_14_15,
        MIGRATION_15_16,
        MIGRATION_16_17,
        MIGRATION_17_18,
        MIGRATION_18_19
    )

    @Volatile
    private var instance: AppDatabase? = null

    fun get(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "postop_eprom.db"
            )
                .addMigrations(*MIGRATIONS)
                .build().also { instance = it }
        }
    }
}
