package com.example.postopeprom.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminPinTest {

    @Test
    fun `default pin matches empty stored hash`() {
        assertTrue(AdminPin.matches(AdminPin.DEFAULT_PIN, null))
        assertTrue(AdminPin.matches(AdminPin.DEFAULT_PIN, ""))
    }

    @Test
    fun `hash is not plaintext and wrong pin fails`() {
        val hash = AdminPin.hash("5678")
        assertNotEquals("5678", hash)
        assertTrue(AdminPin.matches("5678", hash))
        assertFalse(AdminPin.matches("1234", hash))
    }
}
