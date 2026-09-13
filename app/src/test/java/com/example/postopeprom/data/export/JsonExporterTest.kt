package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class JsonExporterTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun `groups a patient preop and postop under one registration number`() {
        val json = JsonExporter(
            zoneId = seoul,
            appVersion = "1.18",
            exportedAtEpochMs = 1_704_067_200_000L
        ).export(
            listOf(
                preopRow(),
                postopRow()
            )
        )
        assertTrue(json.contains("\"export_version\": 5"))
        assertTrue(json.contains("\"app_version\": \"1.18\""))
        assertTrue(json.contains("\"timezone\": \"Asia/Seoul\""))
        assertTrue(json.contains("\"exported_at\": \"2024-01-01T09:00:00+09:00\""))
        assertTrue(json.contains("\"device_label\": \"패드3\""))
        assertTrue(json.contains("\"patient_registration_number\": \"31589189\""))
        assertTrue(json.contains("\"record_kind\": \"inpatient\""))
        assertFalse(json.contains("\"record_kind\": \"postop\""))
        assertFalse(json.contains("\"record_kind\": \"preop\""))
        assertTrue(json.contains("\"timepoint\": \"preop\""))
        assertTrue(json.contains("\"timepoint\": \"4h\""))
        assertTrue(json.contains("\"timepoint_label\": \"수술 후 4시간\""))
        assertTrue(json.contains("\"qor15\""))
        assertTrue(json.contains("\"total\": 140"))
        assertFalse(json.contains("part2_stored_as"))
        assertFalse(json.contains("\"late\""))
        assertFalse(json.contains("\"actual_at\""))
        assertFalse(json.contains("first_shown_at"))
        assertTrue(json.contains("\"submitted_before_alarm\""))
        assertTrue(json.contains("\"pain_rest\": 1"))
        assertTrue(json.contains("\"surgery_end_at\": \"2024-01-01T09:00:00+09:00\""))
        assertFalse(json.contains("epoch_ms"))
        val preopIdx = json.indexOf("\"timepoint\": \"preop\"")
        val postopIdx = json.indexOf("\"timepoint\": \"4h\"")
        assertTrue(preopIdx in 0 until postopIdx)
        val preopBlock = json.substring(preopIdx, postopIdx)
        assertTrue(preopBlock.contains("\"planned_at\": null"))
        assertTrue(preopBlock.contains("\"device_use_frequency\": \"daily\""))
        assertFalse(preopBlock.contains("\"alarm\""))
        assertFalse(preopBlock.contains("shown_count"))
        val postopBlock = json.substring(postopIdx)
        assertFalse(postopBlock.contains("device_use_frequency"))
        assertTrue(json.contains("\"outpatient_visits\""))
    }

    @Test
    fun `outpatient visits are a top-level array and drafts are the caller responsibility`() {
        val json = JsonExporter(
            zoneId = seoul,
            appVersion = "1.38",
            exportedAtEpochMs = 1_704_067_200_000L
        ).export(
            rows = emptyList(),
            outpatientVisits = listOf(outpatientVisit()),
            deviceLabel = "외래패드"
        )
        assertTrue(json.contains("\"device_label\": \"외래패드\""))
        assertTrue(json.contains("\"record_kind\": \"outpatient\""))
        assertTrue(json.contains("\"timepoint\": \"outpatient\""))
        assertTrue(json.contains("\"patient_registration_number\": \"31589189\""))
        assertTrue(json.contains("\"age_years\": 64"))
        assertTrue(json.contains("\"sex\": \"M\""))
        assertTrue(json.contains("\"administered_on\": \"2024-01-01\""))
        assertTrue(json.contains("\"pain_control_satisfaction_7\": 6"))
        assertTrue(json.contains("\"global_burden_0_10\": 2"))
        assertTrue(json.contains("\"future_use_5\": 4"))
        assertTrue(json.contains("\"total\": 150"))
        assertFalse(json.contains("part2_stored_as"))
        assertFalse(json.contains("epoch_ms"))
    }

    @Test
    fun `withdrawn study includes discontinuation and exit usability`() {
        val json = JsonExporter(
            zoneId = seoul,
            appVersion = "1.62",
            exportedAtEpochMs = 1_704_067_200_000L
        ).export(
            listOf(
                postopRow().copy(
                    patient = PatientEntity(
                        studyId = "1",
                        patientRegistrationNumber = "31589189",
                        surgeryEndTimeEpochMs = 1_704_000_000_000L,
                        groupName = "A",
                        createdAtEpochMs = 2L,
                        isWithdrawn = true,
                        withdrawalReasonCode = "investigator_judgment",
                        withdrawnAtEpochMs = 1_704_067_260_000L,
                        exitSurveyRefused = false
                    ).withExitUsability(
                        com.example.postopeprom.domain.OutpatientUsabilityAnswers.complete()
                    )
                )
            )
        )
        assertTrue(json.contains("\"discontinuation\""))
        assertTrue(json.contains("\"reason\": \"investigator_judgment\""))
        assertTrue(json.contains("\"withdrawn_at\": \"2024-01-01T09:01:00+09:00\""))
        assertTrue(json.contains("\"exit_survey_refused\": false"))
        assertTrue(json.contains("\"exit_usability\""))
        assertTrue(json.contains("\"global_burden_0_10\": 2"))
        assertTrue(json.contains("\"future_use_5\": 4"))
    }

    private fun outpatientVisit(): OutpatientQorVisitEntity = OutpatientQorVisitEntity(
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

    private fun preopRow(): ExportRow = ExportRow(
        patient = PatientEntity(
            studyId = "PREOP-31589189-aaaa",
            patientRegistrationNumber = "31589189",
            surgeryEndTimeEpochMs = 0L,
            groupName = "A",
            createdAtEpochMs = 1L,
            isPreopOnly = true
        ),
        assessment = AssessmentEntity(
            assessmentId = "PREOP-A",
            studyId = "PREOP-31589189-aaaa",
            targetHour = 0,
            plannedTimeEpochMs = 1_704_067_200_000L,
            actualTimeEpochMs = 1_704_067_202_000L,
            status = AssessmentStatus.COMPLETED,
            firstSubmittedAtEpochMs = 1_704_067_202_000L,
            patientFinalized = true
        ),
        response = PromResponseEntity(
            assessmentId = "PREOP-A",
            painRestNrs = 1,
            painMovementNrs = 1,
            nauseaScore = 1,
            vomitingCount = 0,
            vomitingAnswered = true,
            bowelGasPassed = false,
            bowelGasAnswered = false,
            dizzinessScore = 1,
            sedationScore = 1,
            satisfactionScore = 0,
            freeText = null,
            submittedAtEpochMs = 1_704_067_202_000L,
            deviceUseFrequency = "daily",
            qor15Breathing = 10,
            qor15Eating = 10,
            qor15Resting = 10,
            qor15Sleeping = 8,
            qor15Hygiene = 10,
            qor15Communication = 10,
            qor15Support = 10,
            qor15Work = 10,
            qor15EmotionControl = 10,
            qor15Happiness = 9,
            qor15ModeratePain = 9,
            qor15SeverePain = 9,
            qor15NauseaVomiting = 9,
            qor15Anxiety = 7,
            qor15Sadness = 9
        ),
        editableWindowClosed = true,
        deviceLabel = "패드3",
        appVersion = "1.18",
        qor15Total = 140
    )

    private fun postopRow(): ExportRow = ExportRow(
        patient = PatientEntity("1", "31589189", 1_704_000_000_000L, "A", 2L),
        assessment = AssessmentEntity(
            assessmentId = "1-4",
            studyId = "1",
            targetHour = 4,
            plannedTimeEpochMs = 1_704_067_200_000L,
            actualTimeEpochMs = 1_704_067_202_000L,
            status = AssessmentStatus.COMPLETED,
            firstSubmittedAtEpochMs = 1_704_067_202_000L
        ),
        response = PromResponseEntity(
            assessmentId = "1-4",
            painRestNrs = 4,
            painMovementNrs = 4,
            nauseaScore = 1,
            vomitingCount = 0,
            vomitingAnswered = true,
            bowelGasPassed = false,
            bowelGasAnswered = true,
            dizzinessScore = 2,
            sedationScore = 2,
            satisfactionScore = 0,
            freeText = null,
            submittedAtEpochMs = 1_704_067_202_000L
        ),
        editableWindowClosed = true,
        selectedAlarmEpochMs = 1_704_067_200_000L,
        submittedBeforeAlarm = false,
        alarmShownCount = 1,
        alarmSuppressedDndCount = 0,
        surgeryEndEpochMs = 1_704_067_200_000L,
        deviceLabel = "패드3",
        appVersion = "1.18"
    )
}
