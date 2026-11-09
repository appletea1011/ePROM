package com.example.postopeprom.domain

import com.example.postopeprom.data.export.AnalysisEventsExporter
import com.example.postopeprom.data.export.ExportSchema
import com.example.postopeprom.data.export.PatientListExporter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentifierPolicyTest {

    @Test
    fun analysis_header_has_no_registration_number() {
        ExportSchema.analysisHeaders.forEach { header ->
            assertFalse(header.contains("patient_registration_number"))
        }
        assertTrue(ExportSchema.patientHeader.contains("study_id"))
        assertTrue(ExportSchema.assessmentHeader.contains("study_id"))
    }

    @Test
    fun patient_list_holds_registration_but_no_timepoint_outcomes() {
        val header = ExportSchema.patientListHeader
        assertTrue(header.contains("study_id"))
        assertTrue(header.contains("patient_registration_number"))
        assertTrue(header.contains("record_type"))
        assertFalse(header.contains("age_years"))
        assertFalse(header.contains("sex"))
        assertFalse(PatientListExporter.containsOutcomeColumns(header.joinToString(",")))
    }

    @Test
    fun outpatient_file_links_by_study_id_not_registration() {
        assertTrue(ExportSchema.outpatientHeader.contains("study_id"))
        assertFalse(ExportSchema.outpatientHeader.contains("patient_registration_number"))
    }

    @Test
    fun analysis_event_csvs_have_no_registration_header() {
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.notificationCsv(emptyList())
        ))
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.dndHistoryCsv(emptyList())
        ))
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.followUpCsv(emptyList())
        ))
    }
}
