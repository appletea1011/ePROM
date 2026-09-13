package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.MissingReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportSchemaTest {

    @Test
    fun dictionary_names_match_csv_header_order() {
        assertEquals(ExportSchema.csvHeader, ExportSchema.columns.map { it.name })
    }

    @Test
    fun refused_and_quiet_hours_export_as_missed() {
        val now = 1_800_000_000_000L
        assertEquals(
            ExportStatus.MISSED,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = false,
                missingReason = MissingReason.REFUSED.code,
                plannedTimeEpochMs = now,
                targetHour = 8,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = now
            )
        )
        assertEquals(
            ExportStatus.MISSED,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = false,
                missingReason = MissingReason.QUIET_HOURS.code,
                plannedTimeEpochMs = now - AppConstants.targetOffsetMillis(4),
                targetHour = 4,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = now
            )
        )
    }

    @Test
    fun remaining_hours_after_study_stop_export_as_discontinued() {
        val patient = PatientEntity(
            studyId = "S1",
            patientRegistrationNumber = "88000000",
            surgeryEndTimeEpochMs = 1L,
            groupName = "Welpass",
            createdAtEpochMs = 1L,
            isWithdrawn = true,
            withdrawalReasonCode = "discharge"
        )
        val assessment = AssessmentEntity(
            assessmentId = "S1-16",
            studyId = "S1",
            targetHour = 16,
            plannedTimeEpochMs = 2L,
            status = AssessmentStatus.MISSED,
            missingReason = MissingReason.DISCHARGED.code
        )
        assertEquals(ExportStatus.DISCONTINUED, ExportStatus.of(patient, assessment, nowEpochMs = 3L))
        assertEquals(
            ExportStatus.COMPLETED,
            ExportStatus.of(
                patient.copy(isWithdrawn = true),
                assessment.copy(patientFinalized = true, status = AssessmentStatus.COMPLETED),
                nowEpochMs = 3L
            )
        )
    }

    @Test
    fun window_passed_without_reason_is_missed_future_is_pending() {
        val planned = 1_704_067_200_000L
        val afterWindow = planned + AppConstants.windowHalfWidthMillis(4) + 1
        val beforeWindow = planned - AppConstants.windowHalfWidthMillis(4) - 1
        assertEquals(
            ExportStatus.MISSED,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = false,
                missingReason = null,
                plannedTimeEpochMs = planned,
                targetHour = 4,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = afterWindow
            )
        )
        assertEquals(
            ExportStatus.PENDING,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = false,
                missingReason = null,
                plannedTimeEpochMs = planned,
                targetHour = 4,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = beforeWindow
            )
        )
        assertEquals(
            ExportStatus.PENDING,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = false,
                missingReason = null,
                plannedTimeEpochMs = 1L,
                targetHour = AppConstants.PREOP_BASELINE_TARGET_HOUR,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = 1_800_000_000_000L
            )
        )
        assertEquals(
            ExportStatus.MISSED,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = false,
                missingReason = MissingReason.REFUSED.code,
                plannedTimeEpochMs = 1L,
                targetHour = AppConstants.PREOP_BASELINE_TARGET_HOUR,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = 1_800_000_000_000L
            )
        )
    }

    @Test
    fun dictionary_csv_has_bom_and_no_removed_columns() {
        val csv = ExportSchema.dictionaryCsv()
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("record_kind"))
        assertTrue(csv.contains("inpatient"))
        assertFalse(csv.contains("qor15_part2_stored_as"))
        assertFalse(csv.lineSequence().drop(1).any { it.startsWith("late,") })
        assertFalse(csv.lineSequence().drop(1).any { it.startsWith("actual_at,") })
        assertFalse(csv.lineSequence().drop(1).any { it.startsWith("alarm_first_shown_at,") })
        assertTrue(csv.contains("submitted_before_alarm"))
        assertTrue(csv.contains("device_use_frequency"))
    }

    @Test
    fun submitted_before_alarm_is_true_only_when_submit_precedes_selected_slot() {
        assertEquals(
            true,
            ExportSchema.submittedBeforeAlarm(
                selectedAlarmEpochMs = 2_000L,
                submittedAtEpochMs = 1_000L
            )
        )
        assertEquals(
            false,
            ExportSchema.submittedBeforeAlarm(
                selectedAlarmEpochMs = 1_000L,
                submittedAtEpochMs = 1_000L
            )
        )
        assertEquals(
            false,
            ExportSchema.submittedBeforeAlarm(
                selectedAlarmEpochMs = 1_000L,
                submittedAtEpochMs = 2_000L
            )
        )
        assertEquals(
            null,
            ExportSchema.submittedBeforeAlarm(
                selectedAlarmEpochMs = null,
                submittedAtEpochMs = 1_000L
            )
        )
        assertEquals(
            null,
            ExportSchema.submittedBeforeAlarm(
                selectedAlarmEpochMs = 1_000L,
                submittedAtEpochMs = null
            )
        )
    }
}
