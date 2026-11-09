package com.example.postopeprom.data.export

import com.example.postopeprom.data.export.AnalysisCatalog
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
    fun dictionary_covers_split_csv_headers() {
        val namesByFile = AnalysisCatalog.allColumns().groupBy { it.file }.mapValues { (_, docs) ->
            docs.map { it.name }
        }
        assertEquals(ExportSchema.patientListHeader, namesByFile[AnalysisCatalog.STEM_LIST])
        assertEquals(ExportSchema.assessmentHeader, namesByFile[AnalysisCatalog.STEM_WARD])
        assertEquals(ExportSchema.outpatientHeader, namesByFile[AnalysisCatalog.STEM_OUTPATIENT])
    }

    @Test
    fun refused_exports_as_missed() {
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
    }

    @Test
    fun legacy_quiet_hours_after_window_is_missed_and_blanked() {
        val now = 1_800_000_000_000L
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
        assertEquals("", ExportSchema.exportMissingReason("quiet_hours"))
        assertEquals("", ExportSchema.exportMissingReason("asleep"))
        assertEquals("refused", ExportSchema.exportMissingReason("refused"))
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
        assertEquals(ExportStatus.MISSED, ExportStatus.of(patient, assessment, nowEpochMs = 3L))
        val planned = 1_700_000_000_000L
        val windowEnd = AppConstants.windowEndInclusiveEpochMs(planned, 4)
        assertEquals(
            ExportStatus.MISSED,
            ExportStatus.of(
                patientFinalized = false,
                isWithdrawn = true,
                missingReason = null,
                plannedTimeEpochMs = planned,
                targetHour = 4,
                actualTimeEpochMs = null,
                firstSubmittedAtEpochMs = null,
                nowEpochMs = windowEnd + 86_400_000L
            )
        )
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
        assertTrue(csv.contains("opened_at"))
        assertTrue(csv.contains("full_window_dnd_no_alert"))
        assertFalse(csv.contains("dnd_unalerted_opportunity"))
        assertFalse(csv.contains("record_kind"))
        assertFalse(csv.contains("window_closed"))
        assertFalse(csv.contains("device_use_frequency"))
        assertFalse(csv.contains("submitted_before_alarm"))
        assertFalse(csv.contains("qor15_part2_stored_as"))
        assertFalse(csv.contains("git_commit"))
        assertFalse(csv.contains("additional_instruction_count"))
        assertFalse(csv.contains("onboarding_duration_sec"))
        assertFalse(csv.contains("patient_experience_completion_status"))
        assertFalse(csv.contains("patient_experience_admin_context"))
        assertTrue(csv.contains("staff_note"))
        assertTrue(ExportSchema.analystReadme().contains("quiet_hours 는 없습니다"))
    }
}
