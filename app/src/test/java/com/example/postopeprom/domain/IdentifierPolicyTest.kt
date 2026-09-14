package com.example.postopeprom.domain

import com.example.postopeprom.data.export.AnalysisEventsExporter
import com.example.postopeprom.data.export.ExportSchema
import com.example.postopeprom.data.export.LinkageExporter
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
    fun linkage_has_only_mapping_columns() {
        assertTrue(LinkageExporter.header.contains("study_id"))
        assertTrue(LinkageExporter.header.contains("patient_registration_number"))
        assertFalse(LinkageExporter.containsOutcomeOrEventColumns("export_id,generated_at,study_id,patient_registration_number"))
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
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.visitCsv(emptyList())
        ))
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.supportCsv(emptyList())
        ))
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.technicalCsv(emptyList())
        ))
    }
}
