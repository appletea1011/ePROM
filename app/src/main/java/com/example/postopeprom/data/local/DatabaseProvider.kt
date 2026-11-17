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

    val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE patients ADD COLUMN t0_activation_status TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN t0_activation_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN activation_screen_failure INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN activation_failure_reason TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN activation_failure_other_text TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_enabled INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_start_minute_of_day INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_end_minute_of_day INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN dnd_initial_recorded_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN discharge_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN digital_self_efficacy_1to5 INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN self_efficacy_recorded_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN onboarding_assistance_level INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN additional_instruction_count INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN onboarding_duration_sec INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN onboarding_recorded_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE patients ADD COLUMN patient_experience_comment TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN patient_experience_completion_status TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN patient_experience_noncompletion_reason TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN patient_experience_admin_context TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN patient_experience_instrument_version TEXT")
            db.execSQL("ALTER TABLE patients ADD COLUMN patient_experience_administered_at_epoch_ms INTEGER")

            db.execSQL("ALTER TABLE assessments ADD COLUMN questionnaire_open_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE assessments ADD COLUMN first_response_datetime_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE assessments ADD COLUMN elapsed_completion_duration_sec INTEGER")
            db.execSQL("ALTER TABLE assessments ADD COLUMN active_completion_duration_sec INTEGER")
            db.execSQL("ALTER TABLE assessments ADD COLUMN questionnaire_resume_count INTEGER")
            db.execSQL("ALTER TABLE assessments ADD COLUMN opening_to_submission_duration_sec INTEGER")

            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN study_id TEXT")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN target_hour INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN event_type TEXT")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN intended_timestamp_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN os_scheduled_timestamp_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN actual_posted_timestamp_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN event_recorded_timestamp_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN suppressed INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN suppression_reason TEXT")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN rescheduled_destination_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN source_event_id TEXT")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN dnd_policy_event_id TEXT")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN dnd_enabled_snapshot INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN dnd_start_snapshot INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN dnd_end_snapshot INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN window_start_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN window_end_epoch_ms INTEGER")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN app_version TEXT")
            db.execSQL("ALTER TABLE notification_jobs ADD COLUMN reminder_configuration_ref TEXT")

            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN study_id TEXT")
            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN prev_dnd_enabled INTEGER")
            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN new_dnd_enabled INTEGER")
            db.execSQL("ALTER TABLE notification_policy_history ADD COLUMN event_kind TEXT")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `follow_up_events` (
                  `event_id` TEXT NOT NULL,
                  `study_id` TEXT NOT NULL,
                  `event_datetime_epoch_ms` INTEGER NOT NULL,
                  `status` TEXT NOT NULL,
                  `initiator` TEXT,
                  `primary_reason` TEXT,
                  `detail_reason` TEXT,
                  `is_temporary` INTEGER NOT NULL,
                  `interruption_start_epoch_ms` INTEGER,
                  `interruption_end_epoch_ms` INTEGER,
                  `resumption_datetime_epoch_ms` INTEGER,
                  `resolved` INTEGER,
                  `affected_assessment_id` TEXT,
                  `free_text` TEXT,
                  PRIMARY KEY(`event_id`),
                  FOREIGN KEY(`study_id`) REFERENCES `patients`(`study_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_follow_up_events_study_id` ON `follow_up_events` (`study_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `routine_visits` (
                  `visit_id` TEXT NOT NULL,
                  `study_id` TEXT NOT NULL,
                  `visit_datetime_epoch_ms` INTEGER NOT NULL,
                  `start_epoch_ms` INTEGER,
                  `end_epoch_ms` INTEGER,
                  `duration_sec` INTEGER,
                  `checklist_activities` TEXT,
                  PRIMARY KEY(`visit_id`),
                  FOREIGN KEY(`study_id`) REFERENCES `patients`(`study_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_visits_study_id` ON `routine_visits` (`study_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `unscheduled_support_events` (
                  `support_id` TEXT NOT NULL,
                  `study_id` TEXT NOT NULL,
                  `datetime_epoch_ms` INTEGER NOT NULL,
                  `duration_sec` INTEGER,
                  `initiator` TEXT NOT NULL,
                  `type` TEXT NOT NULL,
                  `action` TEXT,
                  `resolved` INTEGER,
                  `affected_assessment_id` TEXT,
                  `completed_in_window_after_restore` INTEGER,
                  `prompting_occurred` INTEGER NOT NULL,
                  `prompting_protocol_deviation` INTEGER NOT NULL,
                  PRIMARY KEY(`support_id`),
                  FOREIGN KEY(`study_id`) REFERENCES `patients`(`study_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_unscheduled_support_events_study_id` ON `unscheduled_support_events` (`study_id`)"
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `technical_events` (
                  `event_id` TEXT NOT NULL,
                  `study_id` TEXT,
                  `device_id` TEXT,
                  `event_datetime_epoch_ms` INTEGER NOT NULL,
                  `affected_function` TEXT,
                  `affected_assessment_id` TEXT,
                  `type` TEXT NOT NULL,
                  `resolved` INTEGER,
                  `restoration_or_replacement` TEXT,
                  `permanent_data_loss` INTEGER NOT NULL,
                  `primary_outcome_impact` INTEGER,
                  `app_version` TEXT,
                  `configuration_ref` TEXT,
                  `material_change` INTEGER NOT NULL,
                  PRIMARY KEY(`event_id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_technical_events_study_id` ON `technical_events` (`study_id`)")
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

    val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE assessments ADD COLUMN pre_discharge_qor_rescue INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE assessments ADD COLUMN qor_rescue_submitted_at_epoch_ms INTEGER"
            )
        }
    }

    /** 가산만: T0 변경 이력 표를 새로 만듭니다. 기존 행은 건드리지 않습니다. */
    val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `surgery_end_history` (`history_id` TEXT NOT NULL, " +
                    "`study_id` TEXT NOT NULL, `changed_at_epoch_ms` INTEGER NOT NULL, " +
                    "`previous_surgery_end_epoch_ms` INTEGER NOT NULL, `new_surgery_end_epoch_ms` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`history_id`))"
            )
        }
    }

    /** 가산만: Study ID 변경 이력 표를 새로 만듭니다(2026-10-01). 기존 행은 건드리지 않습니다. */
    val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `study_id_history` (`history_id` TEXT NOT NULL, " +
                    "`study_id` TEXT NOT NULL, `changed_at_epoch_ms` INTEGER NOT NULL, " +
                    "`previous_study_id` TEXT NOT NULL, `new_study_id` TEXT NOT NULL, " +
                    "`previous_group_name` TEXT NOT NULL, `new_group_name` TEXT NOT NULL, " +
                    "PRIMARY KEY(`history_id`))"
            )
        }
    }

    /** 가산만: 외래 방문에 병동 Study ID 칸을 더합니다(2026-11-09). 기존 방문은 빈 값(null)으로 남습니다. */
    val MIGRATION_20_21 = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE outpatient_qor_visits ADD COLUMN study_id TEXT")
        }
    }

    /** 쓴 Study ID 기록 표를 더하고, 지금 있는 환자의 ID를 넣습니다(2026-11-16, 가산만). */
    val MIGRATION_21_22 = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `issued_study_ids` (`study_id` TEXT NOT NULL, " +
                    "`issued_at_epoch_ms` INTEGER NOT NULL, PRIMARY KEY(`study_id`))"
            )
            db.execSQL(
                "INSERT OR IGNORE INTO issued_study_ids(study_id, issued_at_epoch_ms) " +
                    "SELECT study_id, created_at_epoch_ms FROM patients"
            )
        }
    }

    @Volatile
    private var instance: AppDatabase? = null

    fun get(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "postop_eprom.db"
            )
                .addMigrations(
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
                    MIGRATION_18_19,
                    MIGRATION_19_20,
                    MIGRATION_20_21,
                    MIGRATION_21_22
                )
                .build().also { instance = it }
        }
    }
}
