package com.example.postopeprom.ui

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class AdminDataExportOverviewTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private val now = 1_704_067_200_000L

    @Test
    fun `preop ward and outpatient land on separate sheets with their own columns`() {
        val preop = PatientEntity(
            studyId = "PREOP-11112222-aaaa",
            patientRegistrationNumber = "11112222",
            surgeryEndTimeEpochMs = 0L,
            groupName = "A",
            createdAtEpochMs = 1L,
            isPreopOnly = true
        )
        val ward = PatientEntity(
            studyId = "Welpass-001",
            patientRegistrationNumber = "33334444",
            surgeryEndTimeEpochMs = now,
            groupName = "Welpass",
            createdAtEpochMs = 2L,
            isPreopOnly = false
        )
        val preopAssessment = AssessmentEntity(
            assessmentId = "preop-a",
            studyId = preop.studyId,
            targetHour = AppConstants.PREOP_BASELINE_TARGET_HOUR,
            plannedTimeEpochMs = now,
            actualTimeEpochMs = now + 2_000L,
            status = AssessmentStatus.COMPLETED,
            firstSubmittedAtEpochMs = now + 2_000L,
            patientFinalized = true
        )
        val wardPreop = AssessmentEntity(
            assessmentId = "ward-preop",
            studyId = ward.studyId,
            targetHour = AppConstants.PREOP_BASELINE_TARGET_HOUR,
            plannedTimeEpochMs = now - 3_600_000L,
            actualTimeEpochMs = now - 3_500_000L,
            status = AssessmentStatus.COMPLETED,
            firstSubmittedAtEpochMs = now - 3_500_000L,
            patientFinalized = true
        )
        val ward4h = AssessmentEntity(
            assessmentId = "ward-4h",
            studyId = ward.studyId,
            targetHour = 4,
            plannedTimeEpochMs = now + 4 * 3_600_000L,
            status = AssessmentStatus.PENDING,
            patientFinalized = false
        )
        val sheets = AdminDataExportOverview.build(
            patients = listOf(preop, ward),
            assessmentsByStudyId = mapOf(
                preop.studyId to listOf(preopAssessment),
                ward.studyId to listOf(wardPreop, ward4h)
            ),
            responsesByAssessmentId = mapOf(
                preopAssessment.assessmentId to qorResponse(preopAssessment.assessmentId, 10)
            ),
            outpatientVisits = listOf(outpatientVisit()),
            nowEpochMs = now,
            zoneId = seoul
        )

        assertEquals(1, sheets.preopRows.size)
        assertEquals(1, sheets.wardRows.size)
        assertEquals(1, sheets.outpatientRows.size)

        val preopRow = sheets.preopRows.single()
        assertEquals("PREOP-11112222-aaaa", preopRow.studyId)
        assertEquals("11112222", preopRow.patientRegistrationNumber)
        assertEquals("제출", preopRow.statusLabel)
        assertEquals("150", preopRow.qor15TotalLabel)
        assertTrue(preopRow.submittedAtLabel != "—")

        val wardRow = sheets.wardRows.single()
        assertEquals("Welpass-001", wardRow.studyId)
        assertEquals("병동", wardRow.statusLabel)
        assertEquals(AdminDataExportOverview.wardTimepointHours.size, wardRow.cells.size)
        assertEquals(
            AdminDataExportOverview.wardTimepointHours,
            wardRow.cells.map { it.targetHour }
        )
        assertEquals("제출", wardRow.cells.first { it.targetHour == 0 }.label)
        assertTrue(wardRow.cells.none { it.targetHour == 0 && it.label == "—" && it.canRecordMissingReason })

        val outpatient = sheets.outpatientRows.single()
        assertEquals("v-out", outpatient.visitId)
        assertEquals("31589189", outpatient.patientRegistrationNumber)
        assertEquals("64", outpatient.ageLabel)
        assertEquals("남성", outpatient.sexLabel)
        assertEquals("2024-01-01", outpatient.administeredOnLabel)
        assertEquals("제출", outpatient.statusLabel)
        assertEquals("150", outpatient.qor15TotalLabel)
        assertEquals("6", outpatient.painSatisfactionLabel)
        assertEquals("2", outpatient.burdenLabel)
    }

    @Test
    fun `unsubmitted preop does not appear on the ward sheet`() {
        val preop = PatientEntity(
            studyId = "PREOP-open",
            patientRegistrationNumber = "55556666",
            surgeryEndTimeEpochMs = 0L,
            groupName = "A",
            createdAtEpochMs = 1L,
            isPreopOnly = true
        )
        val sheets = AdminDataExportOverview.build(
            patients = listOf(preop),
            assessmentsByStudyId = mapOf(
                preop.studyId to listOf(
                    AssessmentEntity(
                        assessmentId = "open",
                        studyId = preop.studyId,
                        targetHour = 0,
                        plannedTimeEpochMs = now,
                        patientFinalized = false
                    )
                )
            ),
            responsesByAssessmentId = emptyMap(),
            outpatientVisits = emptyList(),
            nowEpochMs = now,
            zoneId = seoul
        )
        assertEquals("미제출", sheets.preopRows.single().statusLabel)
        assertEquals("—", sheets.preopRows.single().qor15TotalLabel)
        assertTrue(sheets.wardRows.isEmpty())
        assertTrue(sheets.outpatientRows.isEmpty())
    }

    private fun qorResponse(assessmentId: String, score: Int): PromResponseEntity = PromResponseEntity(
        assessmentId = assessmentId,
        freeText = null,
        submittedAtEpochMs = now + 2_000L,
        qor15Breathing = score,
        qor15Eating = score,
        qor15Resting = score,
        qor15Sleeping = score,
        qor15Hygiene = score,
        qor15Communication = score,
        qor15Support = score,
        qor15Work = score,
        qor15EmotionControl = score,
        qor15Happiness = score,
        qor15ModeratePain = score,
        qor15SeverePain = score,
        qor15NauseaVomiting = score,
        qor15Anxiety = score,
        qor15Sadness = score
    )

    private fun outpatientVisit(): OutpatientQorVisitEntity = OutpatientQorVisitEntity(
        visitId = "v-out",
        patientRegistrationNumber = "31589189",
        ageYears = 64,
        sexCode = "M",
        administeredOnEpochMs = now,
        createdAtEpochMs = now,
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
        submittedAtEpochMs = now + 2_000L
    ).withUsability(OutpatientUsabilityAnswers.complete())
}
