package com.example.postopeprom.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DndUnalertedOpportunityTest {

    @Test
    fun full_window_dnd_and_zero_delivery_is_true() {
        val start = epoch(2026, 9, 14, 23, 0)
        val end = epoch(2026, 9, 15, 6, 59)
        val timeline = listOf(
            DndPolicySnapshot(true, 23 * 60, 7 * 60, start - 60_000L)
        )
        assertTrue(DndUnalertedOpportunity.isTrue(timeline, start, end, 0))
    }

    @Test
    fun partial_overlap_is_false() {
        val start = epoch(2026, 9, 14, 22, 0)
        val end = epoch(2026, 9, 14, 23, 30)
        val timeline = listOf(
            DndPolicySnapshot(true, 23 * 60, 7 * 60, start - 60_000L)
        )
        assertFalse(DndUnalertedOpportunity.isTrue(timeline, start, end, 0))
    }

    @Test
    fun delivered_alert_blocks_exclusion() {
        val start = epoch(2026, 9, 14, 23, 0)
        val end = epoch(2026, 9, 15, 6, 59)
        val timeline = listOf(
            DndPolicySnapshot(true, 23 * 60, 7 * 60, start - 60_000L)
        )
        assertFalse(DndUnalertedOpportunity.isTrue(timeline, start, end, 1))
    }

    @Test
    fun policy_change_that_keeps_full_coverage_is_true() {
        val start = epoch(2026, 9, 14, 23, 0)
        val mid = epoch(2026, 9, 15, 2, 0)
        val end = epoch(2026, 9, 15, 6, 59)
        val timeline = DndPolicyHistory.timeline(
            initial = DndPolicySnapshot(true, 22 * 60, 8 * 60, start - 3_600_000L),
            changes = listOf(
                DndPolicyChangeEvent("e1", mid, true, 23 * 60, 7 * 60)
            )
        )
        assertTrue(DndUnalertedOpportunity.isTrue(timeline, start, end, 0))
    }

    @Test
    fun policy_change_that_breaks_coverage_is_false() {
        val start = epoch(2026, 9, 14, 23, 0)
        val mid = epoch(2026, 9, 15, 2, 0)
        val end = epoch(2026, 9, 15, 6, 59)
        val timeline = DndPolicyHistory.timeline(
            initial = DndPolicySnapshot(true, 23 * 60, 7 * 60, start - 3_600_000L),
            changes = listOf(
                DndPolicyChangeEvent("e1", mid, false, 23 * 60, 7 * 60)
            )
        )
        assertFalse(DndUnalertedOpportunity.isTrue(timeline, start, end, 0))
    }

    @Test
    fun reconstruction_uses_previous_values_from_ordered_events() {
        val initial = DndPolicySnapshot(true, 1380, 420, 1_000L)
        val change = DndPolicyChangeEvent(
            eventId = "c1",
            changedDatetimeEpochMs = 2_000L,
            enabled = false,
            startMinuteOfDay = 0,
            endMinuteOfDay = 60,
            previousEnabled = true,
            previousStartMinuteOfDay = 1380,
            previousEndMinuteOfDay = 420
        )
        val atStart = DndPolicyHistory.effectiveAt(DndPolicyHistory.timeline(initial, listOf(change)), 1_500L)
        val after = DndPolicyHistory.effectiveAt(DndPolicyHistory.timeline(initial, listOf(change)), 2_000L)
        assertTrue(atStart!!.enabled)
        assertFalse(after!!.enabled)
    }

    private fun epoch(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, min)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
