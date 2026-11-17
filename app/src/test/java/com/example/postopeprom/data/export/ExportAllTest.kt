package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.StudyIdHistoryEntity
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** export_version 20: 태블릿 한 대 = CSV 한 개. 수술전·병동·외래가 한 파일이고 모든 행에 study_id·등록번호·기기 이름. */
class ExportAllTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun one_file_holds_preop_ward_and_outpatient_rows_in_study_order() {
        val a = patient("Welpass-101", "99999999")
        val b = patient("Welpass-102", "99999998")
        val csv = CsvExporter(seoul).exportAll(
            rows = listOf(row(b, 4, true), row(a, 4, true), row(a, 0, true), row(a, 8, false, "refused")),
            outpatientVisits = listOf(
                visit("aaaaaaaa-1", "99999999", "Welpass-101", day = 1),
                visit("cccccccc-3", "99999996", null, day = 2)
            ),
            history = AnalysisSideDatasets(
                surgeryEndChanges = listOf(SurgeryEndHistoryEntity("t1", "Welpass-101", 5L, 1_789_990_000_000L, 1_790_000_000_000L)),
                studyIdChanges = listOf(StudyIdHistoryEntity("s1", "Welpass-101", 6L, "Welpass-099", "Welpass-101", "Welpass", "Welpass"))
            ),
            deviceLabel = " 패드1 ",
            exportedAtEpochMs = 1_793_500_000_000L,
            appVersion = "1.85"
        )
        val records = CsvRfc4180.parseRecords(csv.removePrefix("﻿"))
        val header = records.first()
        assertEquals(ExportSchema.exportHeader, header)
        fun cell(line: List<String>, name: String) = line[header.indexOf(name)]
        val body = records.drop(1)

        assertEquals(
            listOf("Welpass-101:preop", "Welpass-101:4h", "Welpass-101:8h", "Welpass-101:outpatient", "Welpass-102:4h", ":outpatient"),
            body.map { cell(it, "study_id") + ":" + cell(it, "timepoint") }
        )
        body.forEach { line ->
            assertEquals("패드1", cell(line, "device_label"))
            assertEquals("1.85", cell(line, "app_version"))
            assertTrue(cell(line, "exported_at").isNotEmpty())
            assertTrue(cell(line, "patient_registration_number").isNotEmpty())
        }
        val ward = body.filter { cell(it, "study_id") == "Welpass-101" && cell(it, "timepoint") != "outpatient" }
        ward.forEach { line ->
            assertEquals("99999999", cell(line, "patient_registration_number"))
            assertEquals("Welpass", cell(line, "group_name"))
            assertEquals("0", cell(line, "is_withdrawn"))
            assertEquals("1", cell(line, "surgery_end_change_count"))
            assertEquals("Welpass-099", cell(line, "previous_study_ids"))
            assertEquals("", cell(line, "visit_id"))
        }
        assertEquals("missed", cell(ward[2], "status"))
        assertEquals("refused", cell(ward[2], "missing_reason"))

        val outpatient = body.first { cell(it, "visit_id") == "aaaaaaaa-1" }
        assertEquals("completed", cell(outpatient, "status"))
        assertEquals("2026-11-01", cell(outpatient, "administered_on"))
        assertEquals("64", cell(outpatient, "age_years"))
        assertEquals("Welpass", cell(outpatient, "group_name"))
        assertEquals("", cell(outpatient, "is_withdrawn"))
        val noId = body.last()
        assertEquals("", cell(noId, "study_id"))
        assertEquals("99999996", cell(noId, "patient_registration_number"))
        assertFalse(csv.contains("Welpass-102,99999999"))
    }

    @Test
    fun device_tag_and_file_name_are_safe() {
        assertEquals("패드1", ExportNames.deviceTag(" 패드1 "))
        assertEquals("UGI_3", ExportNames.deviceTag("UGI 3"))
        assertEquals("a_b", ExportNames.deviceTag("a/b"))
        assertEquals(ExportNames.UNNAMED_DEVICE, ExportNames.deviceTag("  "))
        assertEquals("ePROM_패드1_20261116_100000.csv", ExportNames.exportFile("패드1", "20261116_100000"))
    }

    private fun patient(studyId: String, registration: String) = PatientEntity(
        studyId = studyId,
        patientRegistrationNumber = registration,
        surgeryEndTimeEpochMs = 1_790_000_000_000L,
        groupName = studyId.substringBefore('-'),
        createdAtEpochMs = 1L
    )

    private fun row(patient: PatientEntity, hour: Int, finalized: Boolean, missing: String? = null) = ExportRow(
        patient = patient,
        assessment = AssessmentEntity(
            assessmentId = "${patient.studyId}-$hour",
            studyId = patient.studyId,
            targetHour = hour,
            plannedTimeEpochMs = 1_790_000_000_000L + hour * 3_600_000L,
            status = if (finalized) AssessmentStatus.COMPLETED else AssessmentStatus.MISSED,
            patientFinalized = finalized,
            missingReason = missing
        ),
        response = null,
        editableWindowClosed = true,
        missingReason = missing
    )

    private fun visit(
        id: String,
        registration: String,
        studyId: String?,
        day: Int,
        draft: Boolean = false
    ) = OutpatientQorVisitEntity(
        visitId = id,
        patientRegistrationNumber = registration,
        ageYears = 64,
        sexCode = "M",
        // 2026-11-0d 00:00 KST
        administeredOnEpochMs = 1_793_458_800_000L + (day - 1) * 86_400_000L,
        createdAtEpochMs = 1L,
        isDraft = draft,
        submittedAtEpochMs = if (draft) 0L else 1_793_500_000_000L + day,
        studyId = studyId
    )
}
