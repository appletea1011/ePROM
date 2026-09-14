package com.example.postopeprom.data.local

import androidx.sqlite.db.SupportSQLiteDatabase

/** Room 16 tables used only to verify additive 16→17 migration. */
object V16SchemaFixture {
    fun create(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `patients` (
              `study_id` TEXT NOT NULL,
              `patient_registration_number` TEXT NOT NULL,
              `surgery_end_time_epoch_ms` INTEGER NOT NULL,
              `group_name` TEXT NOT NULL,
              `created_at_epoch_ms` INTEGER NOT NULL,
              `is_dnd_enabled` INTEGER NOT NULL,
              `dnd_start_minute_of_day` INTEGER NOT NULL,
              `dnd_end_minute_of_day` INTEGER NOT NULL,
              `is_preop_only` INTEGER NOT NULL DEFAULT 0,
              `staff_note` TEXT NOT NULL DEFAULT '',
              `is_withdrawn` INTEGER NOT NULL DEFAULT 0,
              `withdrawal_reason_code` TEXT,
              `withdrawn_at_epoch_ms` INTEGER NOT NULL DEFAULT 0,
              `exit_survey_refused` INTEGER NOT NULL DEFAULT 0,
              `usability_global_burden_0_10` INTEGER,
              `usability_learn_app_5` INTEGER,
              `usability_complete_alone_5` INTEGER,
              `usability_understand_alarm_5` INTEGER,
              `usability_alarm_method_5` INTEGER,
              `usability_survey_count_5` INTEGER,
              `usability_survey_length_5` INTEGER,
              `usability_night_sleep_5` INTEGER,
              `usability_overall_satisfaction_5` INTEGER,
              `usability_future_use_5` INTEGER,
              PRIMARY KEY(`study_id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `assessments` (
              `assessment_id` TEXT NOT NULL,
              `study_id` TEXT NOT NULL,
              `target_hour` INTEGER NOT NULL,
              `planned_time_epoch_ms` INTEGER NOT NULL,
              `actual_time_epoch_ms` INTEGER,
              `status` TEXT NOT NULL,
              `late_flag` INTEGER NOT NULL,
              `first_submitted_at_epoch_ms` INTEGER,
              `patient_finalized` INTEGER NOT NULL,
              `missing_reason` TEXT,
              PRIMARY KEY(`assessment_id`),
              FOREIGN KEY(`study_id`) REFERENCES `patients`(`study_id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_assessments_study_id_target_hour` ON `assessments` (`study_id`, `target_hour`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `prom_responses` (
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
              `active_fill_ms` INTEGER,
              `device_use_frequency` TEXT,
              PRIMARY KEY(`assessment_id`),
              FOREIGN KEY(`assessment_id`) REFERENCES `assessments`(`assessment_id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_session` (
              `id` INTEGER NOT NULL,
              `locked_study_id` TEXT,
              `is_patient_locked` INTEGER NOT NULL,
              `last_admin_auth_at_epoch_ms` INTEGER,
              `admin_pin_hash` TEXT,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notification_preferences` (
              `id` INTEGER NOT NULL,
              `is_dnd_enabled` INTEGER NOT NULL,
              `dnd_start_minute_of_day` INTEGER NOT NULL,
              `dnd_end_minute_of_day` INTEGER NOT NULL,
              `reminder_interval_minutes` INTEGER NOT NULL,
              `device_label` TEXT NOT NULL DEFAULT '',
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notification_jobs` (
              `job_id` TEXT NOT NULL,
              `assessment_id` TEXT NOT NULL,
              `scheduled_at_epoch_ms` INTEGER NOT NULL,
              `fired_at_epoch_ms` INTEGER,
              `status` TEXT NOT NULL,
              PRIMARY KEY(`job_id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notification_policy_history` (
              `history_id` TEXT NOT NULL,
              `changed_at_epoch_ms` INTEGER NOT NULL,
              `changed_by` TEXT NOT NULL,
              `prev_dnd_start_minute_of_day` INTEGER,
              `prev_dnd_end_minute_of_day` INTEGER,
              `new_dnd_start_minute_of_day` INTEGER,
              `new_dnd_end_minute_of_day` INTEGER,
              `reason` TEXT NOT NULL,
              PRIMARY KEY(`history_id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `patient_reminder_slots` (
              `study_id` TEXT NOT NULL,
              `target_hour` INTEGER NOT NULL,
              `slot_index` INTEGER NOT NULL,
              `reminder_enabled` INTEGER NOT NULL,
              `confirmed_trigger_epoch_ms` INTEGER NOT NULL DEFAULT 0,
              `selection_locked` INTEGER NOT NULL DEFAULT 0,
              PRIMARY KEY(`study_id`, `target_hour`)
            )
            """.trimIndent()
        )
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
              `usability_global_burden_0_10` INTEGER,
              `usability_learn_app_5` INTEGER,
              `usability_complete_alone_5` INTEGER,
              `usability_understand_alarm_5` INTEGER,
              `usability_alarm_method_5` INTEGER,
              `usability_survey_count_5` INTEGER,
              `usability_survey_length_5` INTEGER,
              `usability_night_sleep_5` INTEGER,
              `usability_overall_satisfaction_5` INTEGER,
              `usability_future_use_5` INTEGER,
              `is_draft` INTEGER NOT NULL DEFAULT 1,
              `submitted_at_epoch_ms` INTEGER NOT NULL,
              `updated_at_epoch_ms` INTEGER,
              `form_opened_at_epoch_ms` INTEGER,
              `time_to_complete_sec` INTEGER,
              `active_fill_ms` INTEGER,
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
