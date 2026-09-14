package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigitalSelfEfficacyTest {

    @Test
    fun likert_bounds_and_wording() {
        assertTrue(DigitalSelfEfficacy.isValid(1))
        assertTrue(DigitalSelfEfficacy.isValid(5))
        assertFalse(DigitalSelfEfficacy.isValid(0))
        assertFalse(DigitalSelfEfficacy.isValid(6))
        assertEquals(
            "새로운 스마트폰 또는 태블릿 앱을 처음 사용할 때 다른 사람의 도움 없이 사용할 수 있다고 생각한다.",
            DigitalSelfEfficacy.QUESTION
        )
    }
}
