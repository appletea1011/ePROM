package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 기기 이름은 패드1~패드6에서 고르고, 이미 고른 이름을 바꿀 때만 PIN이 필요합니다(2026-11-09). */
class DeviceNamesTest {
    @Test fun choices_are_pad_one_to_six() {
        assertEquals(listOf("패드1", "패드2", "패드3", "패드4", "패드5", "패드6"), DeviceNames.CHOICES)
    }

    @Test fun only_listed_names_count_as_chosen() {
        assertTrue(DeviceNames.isChosen("패드2"))
        assertTrue(DeviceNames.isChosen(" 패드6 "))
        assertFalse(DeviceNames.isChosen(""))
        assertFalse(DeviceNames.isChosen("UGIS2"))
        assertFalse(DeviceNames.isChosen("패드7"))
    }

    @Test fun pin_is_needed_only_to_change_an_already_chosen_name() {
        assertFalse(DeviceNames.needsPinToChange("", "패드1"))
        assertFalse(DeviceNames.needsPinToChange("UGIS2", "패드2"))
        assertFalse(DeviceNames.needsPinToChange("패드3", "패드3"))
        assertTrue(DeviceNames.needsPinToChange("패드3", "패드1"))
    }
}
