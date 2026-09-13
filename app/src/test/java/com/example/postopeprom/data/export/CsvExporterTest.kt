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

    @Test
    fun `export uses iso timestamps flags and skips unanswered optional items`() {
        val csv = CsvExporter(seoul).export(listOf(sampleRow()))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(
            csv.contains(
                "record_kind,study_id,patient_registration_number,group_name,device_label,app_version,surgery_end_at,timepoint,target_hour"
            )
        )
        assertTrue(csv.contains("includes_qor15,status,window_closed,missing_reason,planned_at"))
        assertTrue(csv.contains("form_opened_at,submitted_at,time_to_complete_sec,active_fill_sec"))
        assertTrue(csv.contains("selected_alarm_at,submitted_before_alarm,alarm_shown_count"))
        assertTrue(csv.contains("alarm_suppressed_dnd_count,device_use_frequency,pain_rest"))
        assertTrue(csv.contains("qor15_total,qor15_breathing"))
        assertFalse(csv.contains("qor15_part2_stored_as"))
        assertFalse(csv.contains(",late,"))
        assertFalse(csv.contains("actual_at"))
        assertFalse(csv.contains("alarm_first_shown_at"))
        assertTrue(csv.contains("age_years,sex,administered_on,pain_control_satisfaction_7,usability_global_burden_0_10"))
        assertTrue(csv.contains("is_withdrawn,withdrawal_reason,withdrawn_at,exit_survey_refused"))
        assertFalse(csv.contains("epoch_ms"))
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        val line = csv.lineSequence().drop(1).first().split(',')
        assertEquals(ExportSchema.csvHeader, ExportSchema.columns.map { it.name })
        assertEquals("0", line[header.indexOf("submitted_before_alarm")])
        assertEquals("", line[header.indexOf("device_use_frequency")])
        assertEquals(header.size, line.size)
        assertTrue(csv.contains("inpatient,S001,P123456,A,패드3,1.18,2024-01-01T09:00:00+09:00,24h,24,1,completed,1,"))
        assertTrue(csv.contains("2024-01-01T09:00:02+09:00"))
        assertTrue(csv.contains(",2,4,1,0,1,"))
        assertTrue(csv.contains("\"ok\""))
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
        val csv = CsvExporter(seoul).export(listOf(row))
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        val line = csv.lineSequence().drop(1).first().split(',')
        assertEquals("", line[header.indexOf("vomiting_count")])
        assertEquals("", line[header.indexOf("bowel_gas_passed")])
    }

    @Test
    fun `preop row leaves planned time and alarm counts blank`() {
        val csv = CsvExporter(seoul).export(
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
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        val line = csv.lineSequence().drop(1).first().split(',')
        assertEquals("preop", line[header.indexOf("timepoint")])
        assertEquals("", line[header.indexOf("planned_at")])
        assertEquals("", line[header.indexOf("selected_alarm_at")])
        assertEquals("", line[header.indexOf("submitted_before_alarm")])
        assertEquals("", line[header.indexOf("alarm_shown_count")])
        assertEquals("", line[header.indexOf("alarm_suppressed_dnd_count")])
        assertEquals("daily", line[header.indexOf("device_use_frequency")])
        assertEquals(header.size, line.size)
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

    @Test
    fun `outpatient visit appends dedicated columns and skips ward fields`() {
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
        val csv = CsvExporter(seoul).export(
            rows = emptyList(),
            outpatientVisits = listOf(visit),
            deviceLabel = "외래패드",
            appVersion = "1.38"
        )
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        val line = csv.lineSequence().drop(1).first().split(',')
        assertEquals("outpatient", line[header.indexOf("record_kind")])
        assertEquals("31589189", line[header.indexOf("patient_registration_number")])
        assertEquals("outpatient", line[header.indexOf("timepoint")])
        assertEquals("150", line[header.indexOf("qor15_total")])
        assertEquals("64", line[header.indexOf("age_years")])
        assertEquals("M", line[header.indexOf("sex")])
        assertEquals("2024-01-01", line[header.indexOf("administered_on")])
        assertEquals("6", line[header.indexOf("pain_control_satisfaction_7")])
        assertEquals("2", line[header.indexOf("usability_global_burden_0_10")])
        assertEquals("4", line[header.indexOf("usability_learn_app_5")])
        assertEquals("4", line[header.indexOf("usability_future_use_5")])
        assertEquals(header.size, line.size)
        assertEquals("", line[header.indexOf("study_id")])
        assertEquals("", line[header.indexOf("pain_rest")])
        assertEquals("", line[header.indexOf("device_use_frequency")])
        assertEquals("외래패드", line[header.indexOf("device_label")])
        assertEquals("", line[header.indexOf("planned_at")])
        assertEquals("", line[header.indexOf("selected_alarm_at")])
        assertEquals("", line[header.indexOf("submitted_before_alarm")])
        assertEquals("", line[header.indexOf("alarm_shown_count")])
        assertEquals("", line[header.indexOf("alarm_suppressed_dnd_count")])
        assertEquals("", line[header.indexOf("is_withdrawn")])
        assertEquals("", line[header.indexOf("withdrawal_reason")])
    }

    @Test
    fun `discontinued ward row records reason time and exit usability`() {
        val withdrawnAt = 1_704_067_260_000L
        val row = sampleRow().copy(
            patient = sampleRow().patient.withExitUsability(
                com.example.postopeprom.domain.OutpatientUsabilityAnswers.complete(burden = 3, likert = 5)
            ).copy(
                isWithdrawn = true,
                withdrawalReasonCode = "discharge",
                withdrawnAtEpochMs = withdrawnAt,
                exitSurveyRefused = false
            )
        )
        val csv = CsvExporter(seoul).export(listOf(row))
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        val line = csv.lineSequence().drop(1).first().split(',')
        assertEquals(header.size, line.size)
        assertEquals("1", line[header.indexOf("is_withdrawn")])
        assertEquals("discharge", line[header.indexOf("withdrawal_reason")])
        assertEquals("2024-01-01T09:01:00+09:00", line[header.indexOf("withdrawn_at")])
        assertEquals("0", line[header.indexOf("exit_survey_refused")])
        assertEquals("3", line[header.indexOf("usability_global_burden_0_10")])
        assertEquals("5", line[header.indexOf("usability_future_use_5")])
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
        val csv = CsvExporter(seoul).export(listOf(row))
        val header = csv.lineSequence().first().removePrefix("\uFEFF").split(',')
        val line = csv.lineSequence().drop(1).first().split(',')
        assertEquals("1", line[header.indexOf("is_withdrawn")])
        assertEquals("1", line[header.indexOf("exit_survey_refused")])
        assertEquals("", line[header.indexOf("usability_global_burden_0_10")])
        assertEquals("", line[header.indexOf("usability_learn_app_5")])
    }
}
