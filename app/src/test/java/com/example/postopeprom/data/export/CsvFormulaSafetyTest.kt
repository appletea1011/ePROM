package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvFormulaSafetyTest {
    @Test fun formula_like_free_text_is_prefixed_and_plain_text_is_unchanged() {
        assertEquals("'=HYPERLINK(\"x\")", CsvCells.formulaSafe("=HYPERLINK(\"x\")"))
        assertEquals("'+1", CsvCells.formulaSafe("+1"))
        assertEquals("'- 수면 방해 호소", CsvCells.formulaSafe("- 수면 방해 호소"))
        assertEquals("'@SUM(A1)", CsvCells.formulaSafe("@SUM(A1)"))
        assertEquals("알람 소리 작음", CsvCells.formulaSafe("알람 소리 작음"))
        assertEquals("", CsvCells.formulaSafe(""))
    }

    @Test fun patients_csv_protects_staff_text_but_json_keeps_the_original() {
        val patient = PatientEntity(
            studyId = "ePROM-001",
            patientRegistrationNumber = "99999999",
            surgeryEndTimeEpochMs = 0L,
            groupName = "ePROM",
            createdAtEpochMs = 1L,
            staffNote = "=1+1"
        )
        val row = ExportRow(
            patient = patient,
            assessment = AssessmentEntity("ePROM-001-0", "ePROM-001", 0, 1L),
            response = null,
            editableWindowClosed = false
        )
        val csv = CsvExporter().exportPatients(listOf(row))
        assertTrue(csv.contains(",'=1+1,"))
        val json = JsonExporter(appVersion = "test").export(listOf(row), emptyList(), "", AnalysisSideDatasets())
        assertTrue(json.contains("\"staff_note\": \"=1+1\""))
    }
}
