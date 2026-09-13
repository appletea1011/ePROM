package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class TimepointEvaluatorTest {
    private val evaluator = TimepointEvaluator()
    private val planned = 1_000_000L
    private val targetHour = 4
    private val activeStart = AppConstants.windowStartEpochMs(planned, targetHour)
    private val activeEndInclusive = AppConstants.windowEndInclusiveEpochMs(planned, targetHour)
    private val editWindow = TimeUnit.MINUTES.toMillis(AppConstants.EDIT_WINDOW_MINUTES)

    @Test
    fun `short target uses configured half width`() {
        val half = AppConstants.windowHalfWidthMillis(4)
        val expected = if (AppConstants.USE_DEBUG_SHORT_TIMEPOINTS) {
            TimeUnit.MINUTES.toMillis(2)
        } else {
            TimeUnit.HOURS.toMillis(1)
        }
        assertEquals(expected, half)
    }

    @Test
    fun `long target uses configured half width`() {
        val half = AppConstants.windowHalfWidthMillis(32)
        val expected = if (AppConstants.USE_DEBUG_SHORT_TIMEPOINTS) {
            TimeUnit.MINUTES.toMillis(2)
        } else {
            TimeUnit.HOURS.toMillis(2)
        }
        assertEquals(expected, half)
    }

    @Test
    fun `before active window is pending`() {
        val result = evaluator.evaluate(
            nowEpochMs = activeStart - 1,
            plannedTimeEpochMs = planned,
            targetHour = targetHour,
            completedAtEpochMs = null,
            firstSubmittedAtEpochMs = null
        )
        assertEquals(AssessmentStatus.PENDING, result.status)
        assertFalse(result.isLate)
        assertFalse(result.isEditable)
    }

    @Test
    fun `within window is active including end`() {
        val result = evaluator.evaluate(
            nowEpochMs = activeEndInclusive,
            plannedTimeEpochMs = planned,
            targetHour = targetHour,
            completedAtEpochMs = null,
            firstSubmittedAtEpochMs = null
        )
        assertEquals(AssessmentStatus.ACTIVE, result.status)
        assertFalse(result.isLate)
        assertTrue(result.isEditable)
    }

    @Test
    fun `after inclusive end is missed`() {
        val result = evaluator.evaluate(
            nowEpochMs = activeEndInclusive + 1,
            plannedTimeEpochMs = planned,
            targetHour = targetHour,
            completedAtEpochMs = null,
            firstSubmittedAtEpochMs = null
        )
        assertEquals(AssessmentStatus.MISSED, result.status)
        assertTrue(result.isLate)
        assertFalse(result.isEditable)
    }

    @Test
    fun `completed inside edit window is editable`() {
        val firstSubmittedAt = activeStart + 1000
        val result = evaluator.evaluate(
            nowEpochMs = firstSubmittedAt + editWindow - 1,
            plannedTimeEpochMs = planned,
            targetHour = targetHour,
            completedAtEpochMs = firstSubmittedAt,
            firstSubmittedAtEpochMs = firstSubmittedAt
        )
        assertEquals(AssessmentStatus.COMPLETED, result.status)
        assertFalse(result.isLate)
        assertTrue(result.isEditable)
    }

    @Test
    fun `completed after edit window is locked`() {
        val firstSubmittedAt = activeStart + 1000
        val result = evaluator.evaluate(
            nowEpochMs = firstSubmittedAt + editWindow + 1,
            plannedTimeEpochMs = planned,
            targetHour = targetHour,
            completedAtEpochMs = firstSubmittedAt,
            firstSubmittedAtEpochMs = firstSubmittedAt
        )
        assertEquals(AssessmentStatus.COMPLETED, result.status)
        assertFalse(result.isLate)
        assertFalse(result.isEditable)
    }

    @Test
    fun `completed after active window is marked late`() {
        val completedAt = activeEndInclusive + 5_000
        val result = evaluator.evaluate(
            nowEpochMs = completedAt,
            plannedTimeEpochMs = planned,
            targetHour = targetHour,
            completedAtEpochMs = completedAt,
            firstSubmittedAtEpochMs = completedAt
        )
        assertEquals(AssessmentStatus.COMPLETED, result.status)
        assertTrue(result.isLate)
    }
}
