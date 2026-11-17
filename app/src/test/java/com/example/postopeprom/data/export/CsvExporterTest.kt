package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CsvExporterTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private val exporter = CsvExporter(seoul)

    @Test
    fun `assessment csv keeps outcome clocks and drops dead columns`() {
        val csv = exporter.exportAssessments(listOf(sampleRow()))
        assertTrue(csv.startsWith("\uFEFF"))
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        assertEquals(ExportSchema.assessmentHeader, header)
        assertTrue(header.contains("opened_at"))
        assertTrue(header.contains("first_response_at"))
        assertTrue(header.contains("active_fill_sec"))
        assertTrue(header.contains("qor15_total"))
        assertFalse(header.contains("window_closed"))
        assertFalse(header.contains("form_opened_at"))
        assertFalse(header.contains("time_to_complete_sec"))
        assertFalse(header.contains("device_use_frequency"))
        assertFalse(header.contains("satisfaction"))
        assertFalse(header.contains("patient_registration_number"))
        assertFalse(csv.contains("epoch_ms"))
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals(header.size, line.size)
        assertEquals("S001", line[header.indexOf("study_id")])
        assertEquals("24h", line[header.indexOf("timepoint")])
        assertEquals("completed", line[header.indexOf("status")])
        assertEquals("2", line[header.indexOf("pain_rest")])
        assertFalse(header.contains("is_withdrawn"))
    }

    @Test
    fun `patient csv holds withdrawn usability once`() {
        val withdrawnAt = 1_704_067_260_000L
        val row = sampleRow().copy(
            patient = sampleRow().patient.withExitUsability(
                com.example.postopeprom.domain.OutpatientUsabilityAnswers.complete(burden = 3, likert = 5)
            ).copy(
                isWithdrawn = true,
                withdrawalReasonCode = "discharge",
                withdrawnAtEpochMs = withdrawnAt,
                exitSurveyRefused = false,
                staffNote = "의료진, \"메모\"\r\n다음 줄",
                patientExperienceComment = "경험 메모\r다음 줄"
            )
        )
        val csv = exporter.exportPatients(listOf(row))
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals(ExportSchema.patientHeader, header)
        assertEquals(header.size, line.size)
        assertEquals("1", line[header.indexOf("is_withdrawn")])
        assertEquals("discharge", line[header.indexOf("withdrawal_reason")])
        assertEquals("2024-01-01T09:01:00+09:00", line[header.indexOf("withdrawn_at")])
        assertEquals("0", line[header.indexOf("exit_survey_refused")])
        assertEquals("3", line[header.indexOf("usability_global_burden_0_10")])
        assertEquals("5", line[header.indexOf("usability_future_use_5")])
        assertEquals(
            header.indexOf("dnd_initial_enabled") + 1,
            header.indexOf("dnd_initial_start_minute_of_day")
        )
        assertEquals(
            header.indexOf("dnd_initial_start_minute_of_day") + 1,
            header.indexOf("dnd_initial_end_minute_of_day")
        )
        assertEquals(
            header.indexOf("dnd_initial_end_minute_of_day") + 1,
            header.indexOf("dnd_change_count")
        )
        assertEquals("0", line[header.indexOf("dnd_change_count")])
        assertEquals(row.patient.staffNote, line[header.indexOf("staff_note")])
        assertEquals(row.patient.patientExperienceComment, line[header.indexOf("patient_experience_comment")])
        assertFalse(header.contains("activation_screen_failure"))
        assertFalse(header.contains("additional_instruction_count"))
        assertFalse(header.contains("onboarding_duration_sec"))
        assertFalse(header.contains("patient_experience_completion_status"))
        assertFalse(header.contains("patient_experience_admin_context"))
        assertTrue(header.contains("staff_note"))
        assertEquals(
            header.indexOf("staff_note") + 1,
            header.indexOf("patient_experience_comment")
        )
    }

    @Test
    fun `refused exit survey leaves usability blank`() {
        val row = sampleRow().copy(
            patient = sampleRow().patient.copy(
                isWithdrawn = true,
                withdrawalReasonCode = "patient_request",
                withdrawnAtEpochMs = 1_704_067_260_000L,
                exitSurveyRefused = true
            )
        )
        val csv = exporter.exportPatients(listOf(row))
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals("1", line[header.indexOf("is_withdrawn")])
        assertEquals("1", line[header.indexOf("exit_survey_refused")])
        assertEquals("", line[header.indexOf("usability_global_burden_0_10")])
        assertEquals("", line[header.indexOf("usability_learn_app_5")])
    }

    @Test
    fun `unanswered vomiting and bowel gas stay blank`() {
        val row = sampleRow().let {
            it.copy(
                response = it.response!!.copy(
                    vomitingAnswered = false,
                    vomitingCount = 0,
                    bowelGasAnswered = false,
                    bowelGasPassed = false
                )
            )
        }
        val csv = exporter.exportAssessments(listOf(row))
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals("", line[header.indexOf("vomiting_count")])
        assertEquals("", line[header.indexOf("bowel_gas_passed")])
    }

    @Test
    fun `preop row leaves planned time and alarm counts blank`() {
        val csv = exporter.exportAssessments(
            listOf(
                sampleRow().copy(
                    assessment = sampleRow().assessment.copy(
                        assessmentId = "PREOP-A",
                        targetHour = 0
                    ),
                    response = sampleRow().response!!.copy(
                        deviceUseFrequency = "daily"
                    ),
                    selectedAlarmEpochMs = null,
                    submittedBeforeAlarm = null,
                    alarmShownCount = 0,
                    alarmSuppressedDndCount = 0
                )
            )
        )
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals("preop", line[header.indexOf("timepoint")])
        assertEquals("", line[header.indexOf("planned_at")])
        assertEquals("", line[header.indexOf("selected_alarm_at")])
        assertEquals("", line[header.indexOf("alarm_shown_count")])
        assertEquals("", line[header.indexOf("alarm_suppressed_dnd_count")])
        assertFalse(header.contains("device_use_frequency"))
        assertEquals(header.size, line.size)
    }

    @Test
    fun `outpatient visit carries registration but no dead ward fields`() {
        val visit = OutpatientQorVisitEntity(
            visitId = "v1",
            patientRegistrationNumber = "31589189",
            ageYears = 64,
            sexCode = "M",
            administeredOnEpochMs = 1_704_067_200_000L,
            createdAtEpochMs = 1_704_067_200_000L,
            qor15Breathing = 10,
            qor15Eating = 10,
            qor15Resting = 10,
            qor15Sleeping = 10,
            qor15Hygiene = 10,
            qor15Communication = 10,
            qor15Support = 10,
            qor15Work = 10,
            qor15EmotionControl = 10,
            qor15Happiness = 10,
            qor15ModeratePain = 10,
            qor15SeverePain = 10,
            qor15NauseaVomiting = 10,
            qor15Anxiety = 10,
            qor15Sadness = 10,
            painControlSatisfaction7 = 6,
            isDraft = false,
            submittedAtEpochMs = 1_704_067_202_000L,
            formOpenedAtEpochMs = 1_704_067_190_000L,
            timeToCompleteSec = 12
        ).withUsability(com.example.postopeprom.domain.OutpatientUsabilityAnswers.complete())
        val csv = exporter.exportOutpatientVisits(listOf(visit))
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals(ExportSchema.outpatientHeader, header)
        assertEquals("v1", line[header.indexOf("visit_id")])
        assertTrue(header.contains("patient_registration_number"))
        // export_version 19: 외래 파일은 병동 Study ID 칸을 가지며, 고르지 않은 방문은 빈 칸.
        assertEquals("", line[header.indexOf("study_id")])
        assertEquals("150", line[header.indexOf("qor15_total")])
        assertEquals("64", line[header.indexOf("age_years")])
        assertEquals("M", line[header.indexOf("sex")])
        assertEquals("2024-01-01", line[header.indexOf("administered_on")])
        assertEquals("6", line[header.indexOf("pain_control_satisfaction_0_10")])
        assertEquals("2", line[header.indexOf("usability_global_burden_0_10")])
        assertEquals("4", line[header.indexOf("usability_future_use_5")])
        assertEquals(header.size, line.size)
        assertTrue(csv.contains("31589189"))
    }

    @Test
    fun `legacy quiet_hours is blanked on export`() {
        val csv = exporter.exportAssessments(
            listOf(
                sampleRow().copy(
                    missingReason = "quiet_hours",
                    status = ExportStatus.MISSED,
                    response = null,
                    qor15Total = null
                )
            )
        )
        val header = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF")).first()
        val line = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))[1]
        assertEquals("", line[header.indexOf("missing_reason")])
        assertEquals("missed", line[header.indexOf("status")])
    }

    private fun sampleRow(): ExportRow = ExportRow(
        patient = PatientEntity("S001", "P123456", 1_704_067_200_000L, "A", 900L),
        assessment = AssessmentEntity(
            assessmentId = "A1",
            studyId = "S001",
            targetHour = 24,
            plannedTimeEpochMs = 1_704_067_200_000L,
            actualTimeEpochMs = 1_704_067_202_000L,
            status = AssessmentStatus.COMPLETED,
            lateFlag = false,
            firstSubmittedAtEpochMs = 1_704_067_202_000L,
            patientFinalized = true
        ),
        response = PromResponseEntity(
            assessmentId = "A1",
            painRestNrs = 2,
            painMovementNrs = 4,
            nauseaScore = 1,
            vomitingCount = 0,
            vomitingAnswered = true,
            bowelGasPassed = true,
            bowelGasAnswered = true,
            dizzinessScore = 0,
            sedationScore = 1,
            satisfactionScore = 9,
            freeText = "ok",
            submittedAtEpochMs = 1_704_067_202_000L
        ),
        editableWindowClosed = true,
        selectedAlarmEpochMs = 1_704_067_200_000L,
        submittedBeforeAlarm = false,
        alarmShownCount = 2,
        alarmSuppressedDndCount = 1,
        surgeryEndEpochMs = 1_704_067_200_000L,
        deviceLabel = "패드3",
        appVersion = "1.18",
        formOpenedAtEpochMs = 1_704_067_190_000L,
        timeToCompleteSec = 12
    )
}
