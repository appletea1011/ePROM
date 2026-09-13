package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-3: initial + append-only change history로 임의 시점 effective DND 재구성 검증.
 */
class DndPolicyHistoryTest {

    private val initial = DndWindow(startMinuteOfDay = 1380, endMinuteOfDay = 420, enabled = true)

    @Test
    fun before_any_change_returns_initial() {
        val at = 1_000L
        val result = DndPolicyHistory.effectiveAt(initial, emptyList(), at)
        assertEquals(initial, result)
    }

    @Test
    fun latest_change_at_or_before_time_wins() {
        val changes = listOf(
            DndPolicyChange(changedAtEpochMs = 100L, enabled = true, startMinuteOfDay = 1320, endMinuteOfDay = 400),
            DndPolicyChange(changedAtEpochMs = 200L, enabled = false, startMinuteOfDay = 0, endMinuteOfDay = 0)
        )
        // before first change -> initial
        assertEquals(initial, DndPolicyHistory.effectiveAt(initial, changes, 50L))
        // at first change -> first change (inclusive boundary)
        assertEquals(
            DndWindow(1320, 400, true),
            DndPolicyHistory.effectiveAt(initial, changes, 100L)
        )
        // between -> first change
        assertEquals(
            DndWindow(1320, 400, true),
            DndPolicyHistory.effectiveAt(initial, changes, 150L)
        )
        // at/after second change -> second change (disabled)
        assertEquals(
            DndWindow(0, 0, false),
            DndPolicyHistory.effectiveAt(initial, changes, 250L)
        )
    }

    @Test
    fun unordered_changes_are_handled() {
        val changes = listOf(
            DndPolicyChange(300L, true, 1400, 300),
            DndPolicyChange(100L, true, 1320, 400)
        )
        assertEquals(DndWindow(1320, 400, true), DndPolicyHistory.effectiveAt(initial, changes, 200L))
        assertEquals(DndWindow(1400, 300, true), DndPolicyHistory.effectiveAt(initial, changes, 400L))
    }

    @Test
    fun legacy_unknown_initial_and_no_change_returns_null() {
        assertNull(DndPolicyHistory.effectiveAt(null, emptyList(), 999L))
    }

    @Test
    fun reconstructed_policy_membership_handles_midnight_crossing() {
        // 23:00-07:00 crossing midnight, reconstructed as effective at some time.
        val policy = DndPolicyHistory.effectiveAt(initial, emptyList(), 5_000L)!!
        // 02:00 (120 min) is inside 23:00-07:00
        assertTrue(DndPolicy.isInDnd(120, policy))
        // 12:00 (720 min) is outside
        assertFalse(DndPolicy.isInDnd(720, policy))
        // exactly 07:00 end is exclusive -> outside
        assertFalse(DndPolicy.isInDnd(420, policy))
        // exactly 23:00 start -> inside
        assertTrue(DndPolicy.isInDnd(1380, policy))
    }
}
