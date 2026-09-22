package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DndChangeEpisodesTest {
    private val baseline = DndChangeEpisodes.Snapshot(
        enabled = true,
        startMinuteOfDay = 1380,
        endMinuteOfDay = 420
    )
    private val t0 = 1_700_000_000_000L

    @Test
    fun initial_only_or_identical_resave_is_zero() {
        val initialEvent = event(t0, baseline, initial = true)
        val sameAgain = event(t0 + 60_000L, baseline, initial = false)
        assertEquals(0, DndChangeEpisodes.count(baseline, listOf(initialEvent, sameAgain)))
        assertEquals(0, DndChangeEpisodes.count(baseline, emptyList()))
    }

    @Test
    fun first_change_then_10_min_and_exactly_30_min_stay_one_episode() {
        val first = event(t0, baseline.copy(startMinuteOfDay = 1370))
        val plus10 = event(t0 + 10 * 60_000L, baseline.copy(startMinuteOfDay = 1360))
        val plus30FromFirst = event(t0 + DndChangeEpisodes.GAP_MS, baseline.copy(startMinuteOfDay = 1350))
        assertEquals(1, DndChangeEpisodes.count(baseline, listOf(first, plus10, plus30FromFirst)))
        assertEquals(
            1,
            DndChangeEpisodes.count(
                baseline,
                listOf(first, event(t0 + DndChangeEpisodes.GAP_MS, baseline.copy(endMinuteOfDay = 400)))
            )
        )
    }

    @Test
    fun rolling_gap_keeps_0900_0920_0949_as_one_and_1020_as_two() {
        val min = 60_000L
        val changes = listOf(
            event(t0, baseline.copy(startMinuteOfDay = 1320)),
            event(t0 + 20 * min, baseline.copy(startMinuteOfDay = 1260)),
            event(t0 + 49 * min, baseline.copy(startMinuteOfDay = 1200)),
            event(t0 + 80 * min, baseline.copy(startMinuteOfDay = 1140))
        )
        assertEquals(1, DndChangeEpisodes.count(baseline, changes.take(3)))
        assertEquals(2, DndChangeEpisodes.count(baseline, changes))
    }

    @Test
    fun gap_over_30_minutes_starts_a_new_episode() {
        val first = event(t0, baseline.copy(startMinuteOfDay = 1300))
        val later = event(
            t0 + DndChangeEpisodes.GAP_MS + 1L,
            baseline.copy(startMinuteOfDay = 1200)
        )
        assertEquals(2, DndChangeEpisodes.count(baseline, listOf(first, later)))
    }

    @Test
    fun enabled_change_and_window_change_both_count() {
        val enabledOff = event(t0, baseline.copy(enabled = false))
        val windowOnly = event(
            t0 + DndChangeEpisodes.GAP_MS + 1L,
            baseline.copy(enabled = false, startMinuteOfDay = 1200)
        )
        assertEquals(2, DndChangeEpisodes.count(baseline, listOf(enabledOff, windowOnly)))
    }

    private fun event(
        at: Long,
        snapshot: DndChangeEpisodes.Snapshot,
        initial: Boolean = false
    ) = DndChangeEpisodes.Event(
        atEpochMs = at,
        enabled = snapshot.enabled,
        startMinuteOfDay = snapshot.startMinuteOfDay,
        endMinuteOfDay = snapshot.endMinuteOfDay,
        initial = initial
    )
}
