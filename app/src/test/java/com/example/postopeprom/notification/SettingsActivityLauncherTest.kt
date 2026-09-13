package com.example.postopeprom.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsActivityLauncherTest {

    @Test
    fun tries_next_target_after_first_throws() {
        val started = mutableListOf<String>()
        val opened = SettingsActivityLauncher.startFirst(listOf("a", "b")) { target ->
            started += target
            if (target == "a") throw IllegalStateException("missing activity")
        }
        assertTrue(opened)
        assertEquals(listOf("a", "b"), started)
    }

    @Test
    fun returns_false_when_every_launch_throws() {
        val opened = SettingsActivityLauncher.startFirst(listOf("a", "b")) {
            throw RuntimeException("oem")
        }
        assertFalse(opened)
    }

    @Test
    fun returns_false_for_empty_targets() {
        assertFalse(SettingsActivityLauncher.startFirst(emptyList<String>()) { })
    }
}
