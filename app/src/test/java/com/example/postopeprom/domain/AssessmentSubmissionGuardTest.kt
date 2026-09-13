package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssessmentSubmissionGuardTest {

    private fun assessment(
        finalized: Boolean = false,
        actualMs: Long? = null,
        firstSubmittedMs: Long? = null
    ) = AssessmentEntity(
        assessmentId = "S1-4",
        studyId = "S1",
        targetHour = 4,
        plannedTimeEpochMs = 1000L,
        actualTimeEpochMs = actualMs,
        status = AssessmentStatus.COMPLETED,
        firstSubmittedAtEpochMs = firstSubmittedMs,
        patientFinalized = finalized
    )

    @Test
    fun protects_finalized_assessment() {
        assertTrue(AssessmentSubmissionGuard.isProtected(assessment(finalized = true), hasPromResponse = false))
    }

    @Test
    fun draft_prom_response_does_not_protect() {
        assertFalse(AssessmentSubmissionGuard.isProtected(assessment(), hasPromResponse = true))
    }

    @Test
    fun protects_when_actual_time_recorded() {
        assertTrue(AssessmentSubmissionGuard.isProtected(assessment(actualMs = 2000L), hasPromResponse = false))
    }

    @Test
    fun allows_delete_only_for_empty_pending() {
        assertFalse(AssessmentSubmissionGuard.isProtected(assessment(), hasPromResponse = false))
    }
}
