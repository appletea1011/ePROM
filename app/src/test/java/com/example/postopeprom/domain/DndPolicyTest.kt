package com.example.postopeprom.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DndPolicyTest {
    @Test
    fun `in-range same-day dnd`() {
        val window = DndWindow(startMinuteOfDay = 600, endMinuteOfDay = 900, enabled = true)
        assertTrue(DndPolicy.isInDnd(700, window))
        assertFalse(DndPolicy.isInDnd(950, window))
    }

    @Test
    fun `overnight dnd works across midnight`() {
        val window = DndWindow(startMinuteOfDay = 1320, endMinuteOfDay = 360, enabled = true)
        assertTrue(DndPolicy.isInDnd(60, window))
        assertTrue(DndPolicy.isInDnd(1400, window))
        assertFalse(DndPolicy.isInDnd(800, window))
    }
}
