package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceUseFrequencyTest {

    @Test
    fun `fromCode matches english codes`() {
        assertEquals(DeviceUseFrequency.Rarely, DeviceUseFrequency.fromCode("rarely"))
        assertEquals(DeviceUseFrequency.Sometimes, DeviceUseFrequency.fromCode("SOMETIMES"))
        assertEquals(DeviceUseFrequency.Daily, DeviceUseFrequency.fromCode(" daily "))
        assertNull(DeviceUseFrequency.fromCode(null))
        assertNull(DeviceUseFrequency.fromCode("매주"))
    }
}
