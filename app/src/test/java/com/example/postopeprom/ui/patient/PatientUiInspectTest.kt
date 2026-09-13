package com.example.postopeprom.ui.patient

import com.example.postopeprom.ui.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatientUiInspectTest {

    @Test
    fun stepsWalkFromEnrollToOutpatient() {
        assertEquals(
            listOf(
                "환자 등록 · 수술전",
                "병동 대기 · 알람 선택",
                "병동 설문 · 8시간",
                "병동 설문 · QoR",
                "알람 화면",
                "수술 후 외래"
            ),
            PatientUiInspectStep.entries.map { it.title }
        )
        assertEquals(PatientUiInspectStep.WardWait, PatientUiInspectStep.Enroll.next())
        assertEquals(PatientUiInspectStep.Alarm, PatientUiInspectStep.Outpatient.previous())
        assertEquals(null, PatientUiInspectStep.Enroll.previous())
        assertEquals(null, PatientUiInspectStep.Outpatient.next())
    }

    @Test
    fun wardDisplayMatchesPatientKioskFields() {
        val wait = PatientUiInspect.displayUiState(
            live = UiState(),
            step = PatientUiInspectStep.WardWait,
            reminderSlotIndex = -1
        )
        assertTrue(wait.patientLoggedIn)
        assertFalse(wait.currentPatientAssessment.canEnterData)
        assertEquals(PatientUiInspect.WAIT_HOUR, wait.currentPatientAssessment.waitForNextSurvey?.targetHour)

        val qor = PatientUiInspect.displayUiState(
            live = UiState(),
            step = PatientUiInspectStep.WardPromQor,
            reminderSlotIndex = -1
        )
        assertTrue(qor.currentPatientAssessment.canEnterData)
        assertEquals(PatientUiInspect.WARD_QOR_ASSESSMENT_ID, qor.currentPatientAssessment.assessmentId)
        assertEquals(PatientUiInspect.QOR_HOUR, qor.currentPatientAssessment.targetHour)
        assertTrue(PatientUiInspect.isInspectId(qor.currentPatientAssessment.assessmentId))
        assertFalse(PatientUiInspect.isInspectId("real-assessment"))
    }
}
