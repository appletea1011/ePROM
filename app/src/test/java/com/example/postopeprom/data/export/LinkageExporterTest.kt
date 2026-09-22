package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkageExporterTest {
    @Test
    fun ward_and_outpatient_rows_keep_registration_out_of_analysis_shape() {
        val csv = LinkageExporter.export(
            patients = listOf(patient("Welpass-002", "22222222"), patient("Welpass-001", "11111111")),
            outpatientVisits = listOf(
                visit("v-b", "99999999", draft = false),
                visit("v-a", "99999999", draft = false),
                visit("v-draft", "99999999", draft = true)
            ),
            exportId = "LINK-1",
            generatedAt = "2026-09-22T08:00:00"
        )
        val lines = csv.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() }.toList()
        assertEquals(LinkageExporter.header, lines.first().split(","))
        assertEquals(5, lines.size)
        val ward1 = lines[1].split(",")
        val ward2 = lines[2].split(",")
        val out1 = lines[3].split(",")
        assertEquals(listOf("ward", "Welpass-001", "", "11111111"), ward1.takeLast(4))
        assertEquals(listOf("ward", "Welpass-002", "", "22222222"), ward2.takeLast(4))
        assertEquals("outpatient", out1[2])
        assertEquals("", out1[3])
        assertEquals("v-a", out1[4])
        assertEquals("99999999", out1[5])
        assertTrue(lines[4].split(",")[4] == "v-b")
        assertFalse(csv.contains("v-draft"))
        assertFalse(csv.contains("age_years"))
        assertFalse(csv.contains(",M,"))
        assertFalse(csv.contains("qor15"))
        assertFalse(LinkageExporter.containsOutcomeOrEventColumns(lines.first()))
    }

    @Test
    fun outpatient_only_database_still_writes_visit_rows() {
        val csv = LinkageExporter.export(
            patients = emptyList(),
            outpatientVisits = listOf(visit("visit-1", "88000010", draft = false)),
            exportId = "LINK-2",
            generatedAt = "2026-09-22T08:00:00"
        )
        val body = csv.lineSequence().drop(1).first()
        assertTrue(body.contains("outpatient"))
        assertTrue(body.contains("visit-1"))
        assertTrue(body.contains("88000010"))
        assertFalse(body.contains("Welpass"))
    }

    private fun patient(studyId: String, registration: String) = PatientEntity(
        studyId = studyId,
        patientRegistrationNumber = registration,
        surgeryEndTimeEpochMs = 1L,
        groupName = "Welpass",
        createdAtEpochMs = 1L
    )

    private fun visit(id: String, registration: String, draft: Boolean) = OutpatientQorVisitEntity(
        visitId = id,
        patientRegistrationNumber = registration,
        ageYears = 64,
        sexCode = "M",
        administeredOnEpochMs = 1_700_000_000_000L,
        createdAtEpochMs = 1L,
        isDraft = draft
    )
}
