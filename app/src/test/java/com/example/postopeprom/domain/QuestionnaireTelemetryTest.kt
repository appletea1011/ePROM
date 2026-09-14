package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuestionnaireTelemetryTest {

    @Test
    fun first_response_is_sticky_and_not_a_resume() {
        var s = QuestionnaireTelemetry.onOpen(QuestionnaireTelemetryState(), 1_000L)
        s = QuestionnaireTelemetry.onInteraction(s, 2_000L, isFirstAnswer = true)
        s = QuestionnaireTelemetry.onInteraction(s, 2_500L, isFirstAnswer = true)
        assertEquals(2_000L, s.firstResponseEpochMs)
        assertEquals(0, s.resumeCount)
    }

    @Test
    fun pause_29s_does_not_count_resume_30s_does() {
        var s = QuestionnaireTelemetry.onOpen(QuestionnaireTelemetryState(), 0L)
        s = QuestionnaireTelemetry.onInteraction(s, 1_000L, isFirstAnswer = true)
        s = QuestionnaireTelemetry.onInteraction(s, 1_000L + 29_000L, isFirstAnswer = false)
        assertEquals(0, s.resumeCount)
        s = QuestionnaireTelemetry.onInteraction(s, 1_000L + 29_000L + 30_000L, isFirstAnswer = false)
        assertEquals(1, s.resumeCount)
    }

    @Test
    fun screen_off_alone_does_not_increment_resume() {
        var s = QuestionnaireTelemetry.onOpen(QuestionnaireTelemetryState(), 0L)
        s = QuestionnaireTelemetry.onInteraction(s, 1_000L, isFirstAnswer = true)
        s = QuestionnaireTelemetry.onScreenOff(s, 2_000L)
        assertEquals(0, s.resumeCount)
        s = QuestionnaireTelemetry.onInteraction(s, 2_000L + 31_000L, isFirstAnswer = false)
        assertEquals(1, s.resumeCount)
    }

    @Test
    fun elapsed_is_submission_minus_first_response() {
        var s = QuestionnaireTelemetry.onOpen(QuestionnaireTelemetryState(), 0L)
        s = QuestionnaireTelemetry.onInteraction(s, 5_000L, isFirstAnswer = true)
        s = QuestionnaireTelemetry.onSubmit(s, 15_000L)
        assertEquals(10L, s.elapsedCompletionDurationSec)
        assertEquals(15L, s.openingToSubmissionDurationSec)
        assertNull(QuestionnaireTelemetryState().elapsedCompletionDurationSec)
    }

    @Test
    fun ten_second_idle_stops_active_clock() {
        var s = QuestionnaireTelemetry.onOpen(QuestionnaireTelemetryState(), 0L)
        s = QuestionnaireTelemetry.onInteraction(s, 1_000L, isFirstAnswer = true)
        s = QuestionnaireTelemetry.onIdleCheck(s, 1_000L + 10_000L)
        assertEquals(10_000L, s.activeCompletionDurationMs)
        s = QuestionnaireTelemetry.onIdleCheck(s, 1_000L + 40_000L)
        assertEquals(10_000L, s.activeCompletionDurationMs)
    }
}
