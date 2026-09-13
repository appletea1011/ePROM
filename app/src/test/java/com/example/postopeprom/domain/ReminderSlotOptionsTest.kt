package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReminderSlotOptionsTest {

    @Test
    fun isBlockedByDnd_falseWhenDisabled() {
        assertFalse(
            ReminderSlotOptions.isBlockedByDnd(
                triggerEpochMs = 1L,
                isDndEnabled = false,
                dndStartMinuteOfDay = 23 * 60,
                dndEndMinuteOfDay = 7 * 60
            )
        )
    }

    @Test
    fun coerce_keepsPreferredWhenUnblocked() {
        assertEquals(
            2,
            ReminderSlotOptions.coerceSelectableIndex(
                preferredIndex = 2,
                optionCount = 4,
                isBlocked = { false }
            )
        )
    }

    @Test
    fun coerce_prefersLaterSlotAfterDnd() {
        // 0,1 허용 / 2 금지 / 3 허용 → 목표(2) 대신 3
        assertEquals(
            3,
            ReminderSlotOptions.coerceSelectableIndex(
                preferredIndex = 2,
                optionCount = 4,
                isBlocked = { it == 2 }
            )
        )
    }

    @Test
    fun coerce_fallsBackEarlierWhenLaterAlsoBlocked() {
        // 0 허용 / 1·2·3 금지 → 목표(2) 대신 0
        assertEquals(
            0,
            ReminderSlotOptions.coerceSelectableIndex(
                preferredIndex = 2,
                optionCount = 4,
                isBlocked = { it >= 1 }
            )
        )
    }

    @Test
    fun coerce_keepsPreferredWhenAllBlocked() {
        assertEquals(
            2,
            ReminderSlotOptions.coerceSelectableIndex(
                preferredIndex = 2,
                optionCount = 4,
                isBlocked = { true }
            )
        )
    }

    @Test
    fun coerce_outOfRangePreferredIsClamped() {
        assertEquals(
            3,
            ReminderSlotOptions.coerceSelectableIndex(
                preferredIndex = 9,
                optionCount = 4,
                isBlocked = { false }
            )
        )
    }
}
