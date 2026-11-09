package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** 목록(제한 파일, export_version 19): Study ID 1개 = 1줄, 등록번호 + 시점 상태 + 외래 요약. */
class PatientListExporterTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private val exporter = PatientListExporter(seoul)

    @Test
    fun one_line_per_study_id_with_registration_status_and_outpatient_summary() {
        val ward = patient("Welpass-101", "99999999")
        val other = patient("Welpass-102", "99999998")
        val csv = exporter.export(
            patients = listOf(other, ward),
            rows = listOf(
                row(ward, hour = 0, finalized = true),
                row(ward, hour = 4, finalized = true),
                row(ward, hour = 8, finalized = false, missing = "refused")
            ),
            outpatientVisits = listOf(
                visit("v-2", "99999999", "Welpass-101", day = 2),
                visit("v-1", "99999999", "Welpass-101", day = 1),
                visit("v-draft", "99999999", "Welpass-101", day = 3, draft = true),
                visit("v-elsewhere", "99999997", "Maxigesic-201", day = 1),
                visit("v-none", "99999996", null, day = 1)
            ),
            deviceLabel = "패드1",
            exportedAt = "2026-11-09T10:00:00"
        )
        val records = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))
        val header = records.first()
        assertEquals(ExportSchema.patientListHeader, header)
        fun cell(line: List<String>, name: String) = line[header.indexOf(name)]

        // ward 2줄(정렬) → 외래만 있는 Study ID → Study ID 없는 외래
        assertEquals(5, records.size)
        val first = records[1]
        assertEquals("ward", cell(first, "record_type"))
        assertEquals("Welpass-101", cell(first, "study_id"))
        assertEquals("99999999", cell(first, "patient_registration_number"))
        assertEquals("패드1", cell(first, "device_label"))
        assertEquals("completed", cell(first, "status_preop"))
        assertEquals("completed", cell(first, "status_4h"))
        assertEquals("missed", cell(first, "status_8h"))
        assertEquals("", cell(first, "status_12h"))
        assertEquals("1", cell(first, "postop_completed_count"))
        assertEquals("2", cell(first, "outpatient_visit_count"))
        assertEquals("v-1;v-2", cell(first, "outpatient_visit_ids"))

        val second = records[2]
        assertEquals("Welpass-102", cell(second, "study_id"))
        assertEquals("0", cell(second, "outpatient_visit_count"))

        val outpatientOnly = records[3]
        assertEquals("outpatient_only", cell(outpatientOnly, "record_type"))
        assertEquals("Maxigesic-201", cell(outpatientOnly, "study_id"))
        assertEquals("Maxigesic", cell(outpatientOnly, "group_name"))
        assertEquals("99999997", cell(outpatientOnly, "patient_registration_number"))
        assertEquals("", cell(outpatientOnly, "status_preop"))

        val noId = records[4]
        assertEquals("outpatient_no_study_id", cell(noId, "record_type"))
        assertEquals("", cell(noId, "study_id"))
        assertEquals("v-none", cell(noId, "outpatient_visit_ids"))

        assertFalse(csv.contains("v-draft"))
        assertFalse(PatientListExporter.containsOutcomeColumns(csv))
    }

    @Test
    fun ward_files_hold_one_patient_each_and_outpatient_files_one_visit_each() {
        val a = patient("Welpass-101", "99999999")
        val b = patient("Welpass-102", "99999998")
        val csvExporter = CsvExporter(seoul)
        val ward = csvExporter.exportWardPatientFiles(
            listOf(row(b, 4, true), row(a, 4, true), row(a, 0, true)),
            deviceTag = "패드1"
        )
        assertEquals(setOf("병동/Welpass-101_패드1.csv", "병동/Welpass-102_패드1.csv"), ward.keys)
        val aRows = CsvRfc4180.parseRecords(ward.getValue("병동/Welpass-101_패드1.csv").removePrefix("\uFEFF"))
        assertEquals(ExportSchema.assessmentHeader, aRows.first())
        assertEquals(listOf("preop", "4h"), aRows.drop(1).map { it[1] })

        val outpatient = csvExporter.exportOutpatientVisitFiles(
            listOf(
                visit("aaaaaaaa-1", "99999999", "Welpass-101", day = 1),
                visit("bbbbbbbb-2", "99999999", "Welpass-101", day = 1),
                visit("cccccccc-3", "99999996", null, day = 2)
            ),
            deviceTag = "패드1"
        )
        assertEquals(
            setOf(
                "외래/Welpass-101_20261101_패드1_aaaaaaaa.csv",
                "외래/Welpass-101_20261101_패드1_bbbbbbbb.csv",
                "외래/ID없음_20261102_패드1.csv"
            ),
            outpatient.keys
        )
        val one = CsvRfc4180.parseRecords(outpatient.getValue("외래/ID없음_20261102_패드1.csv").removePrefix("\uFEFF"))
        assertEquals(2, one.size)
        assertEquals(ExportSchema.outpatientHeader, one.first())
        assertEquals("", one[1][one.first().indexOf("study_id")])
        assertFalse(outpatient.values.any { it.contains("99999999") })
    }

    @Test
    fun device_tag_is_safe_for_file_names() {
        assertEquals("패드1", ExportNames.deviceTag(" 패드1 "))
        assertEquals("UGI_3", ExportNames.deviceTag("UGI 3"))
        assertEquals("a_b", ExportNames.deviceTag("a/b"))
        assertEquals(ExportNames.UNNAMED_DEVICE, ExportNames.deviceTag("  "))
        assertTrue(ExportNames.listFileName("패드1", "20261109_100000").startsWith("ePROM_목록_패드1_"))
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
