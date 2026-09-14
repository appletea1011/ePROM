package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderProgressionPlannerTest {

    private val t0 = 1_700_000_000_000L
    private val hour4 = snapshot(4)
    private val hour8 = snapshot(8)

    @Test
    fun current_window_schedules_initial_final_and_window_expired() {
        val now = AppConstants.windowStartEpochMs(hour4.plannedTimeEpochMs, 4) - 60_000L
        val plan = ReminderProgressionPlanner.plan(now, listOf(hour4, hour8)) { 0 }
        val kinds = plan.alarms.map { it.kind }.toSet()
        assertTrue(kinds.contains(PlannedReminderKind.Initial))
        assertTrue(kinds.contains(PlannedReminderKind.Final))
        assertTrue(kinds.contains(PlannedReminderKind.WindowExpired))
        assertEquals(setOf(4), plan.alarms.map { it.targetHour }.toSet())
        val expired = plan.alarms.single { it.kind == PlannedReminderKind.WindowExpired }
        assertEquals(
            AppConstants.windowEndInclusiveEpochMs(hour4.plannedTimeEpochMs, 4) + 1L,
            expired.triggerAtEpochMs
        )
    }

    @Test
    fun after_n_expires_without_resume_n_plus_1_initial_is_planned() {
        val afterN = AppConstants.windowEndInclusiveEpochMs(hour4.plannedTimeEpochMs, 4) + 1L
        val plan = ReminderProgressionPlanner.plan(afterN, listOf(hour4, hour8)) { 0 }
        assertTrue(plan.alarms.none { it.targetHour == 4 })
        assertTrue(plan.alarms.any { it.targetHour == 8 && it.kind == PlannedReminderKind.Initial })
        assertTrue(plan.alarms.any { it.targetHour == 8 && it.kind == PlannedReminderKind.Final })
        assertTrue(plan.alarms.any { it.targetHour == 8 && it.kind == PlannedReminderKind.WindowExpired })
    }

    @Test
    fun finalized_or_missing_reason_is_not_rescheduled() {
        val now = AppConstants.windowStartEpochMs(hour4.plannedTimeEpochMs, 4)
        val refused = hour4.copy(missingReason = "refused")
        val plan = ReminderProgressionPlanner.plan(now, listOf(refused, hour8)) { 0 }
        assertTrue(plan.alarms.none { it.targetHour == 4 })
        assertTrue(plan.alarms.any { it.targetHour == 8 })
    }

    @Test
    fun past_completed_assessment_is_not_requeued() {
        val now = AppConstants.windowStartEpochMs(hour8.plannedTimeEpochMs, 8)
        val done = hour4.copy(patientFinalized = true, actualTimeEpochMs = now - 1)
        val plan = ReminderProgressionPlanner.plan(now, listOf(done, hour8)) { 0 }
        assertTrue(plan.alarms.none { it.targetHour == 4 })
        assertEquals(setOf(8), plan.alarms.map { it.targetHour }.toSet())
    }

    private fun snapshot(hour: Int) = AssessmentSnapshot(
        targetHour = hour,
        plannedTimeEpochMs = t0 + AppConstants.targetOffsetMillis(hour)
    )
}
