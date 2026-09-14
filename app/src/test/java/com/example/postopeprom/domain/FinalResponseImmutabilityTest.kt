package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalResponseImmutabilityTest {

    @Test
    fun finalized_assessment_is_protected_from_overwrite() {
        val finalized = AssessmentEntity(
            assessmentId = "S-4",
            studyId = "S",
            targetHour = 4,
            plannedTimeEpochMs = 1_000L,
            actualTimeEpochMs = 2_000L,
            status = AssessmentStatus.COMPLETED,
            patientFinalized = true,
            firstSubmittedAtEpochMs = 2_000L
        )
        assertTrue(AssessmentSubmissionGuard.isProtected(finalized, true))
        val open = finalized.copy(
            patientFinalized = false,
            actualTimeEpochMs = null,
            firstSubmittedAtEpochMs = null,
            status = AssessmentStatus.ACTIVE
        )
        assertFalse(AssessmentSubmissionGuard.isProtected(open, true))
    }
}
