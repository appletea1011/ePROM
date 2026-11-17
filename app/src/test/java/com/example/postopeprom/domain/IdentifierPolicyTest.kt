package com.example.postopeprom.domain

import com.example.postopeprom.data.export.ExportSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** export_version 20: 태블릿 한 대 = CSV 한 개. 모든 행에 study_id 와 등록번호를 함께 둡니다(2026-11-16). */
class IdentifierPolicyTest {

    @Test
    fun export_file_starts_with_identifiers() {
        val header = ExportSchema.exportHeader
        assertEquals(
            listOf("study_id", "patient_registration_number", "device_label", "exported_at", "app_version", "timepoint"),
            header.take(6)
        )
        assertFalse(header.contains("patient_name"))
        assertEquals(header.size, header.toSet().size)
    }

    @Test
    fun ward_patient_columns_sit_at_the_end_and_exit_usability_is_separate_from_outpatient() {
        val header = ExportSchema.exportHeader
        assertEquals(
            ExportSchema.patientExportColumns + ExportSchema.historyColumns,
            header.takeLast(ExportSchema.patientExportColumns.size + ExportSchema.historyColumns.size)
        )
        assertTrue(header.contains("is_withdrawn"))
        assertTrue(header.contains("usability_global_burden_0_10"))
        assertTrue(header.contains("exit_usability_global_burden_0_10"))
    }
}
