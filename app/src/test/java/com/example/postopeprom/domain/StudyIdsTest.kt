package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyIdsTest {
    @Test
    fun `formats study and zero-padded serial`() {
        assertEquals("Welpass-001", StudyIds.format("Welpass", 1))
        assertEquals("Maxigesic-012", StudyIds.format("Maxigesic", 12))
        assertEquals("ePROM-004", StudyIds.format("ePROM", 4))
        assertEquals(StudyIdParts("ePROM", 4), StudyIds.parse("ePROM-004"))
        assertTrue(StudyIds.STUDIES.contains("ePROM"))
        assertEquals("해당없음-003", StudyIds.format("해당없음", 3))
    }

    @Test
    fun `parses composed study id`() {
        assertEquals(StudyIdParts("Welpass", 1), StudyIds.parse("Welpass-001"))
        assertEquals(StudyIdParts("Maxigesic", 12), StudyIds.parse("Maxigesic-012"))
        assertEquals(StudyIdParts("해당없음", 3), StudyIds.parse("해당없음-003"))
    }

    @Test
    fun `none study is a picker choice without being a numbered research arm`() {
        assertEquals("해당없음", StudyIds.NONE_STUDY)
        assertTrue(StudyIds.isNoneStudy("해당없음"))
        assertTrue(StudyIds.STUDY_CHOICES.contains("해당없음"))
        assertFalse(StudyIds.STUDIES.contains("해당없음"))
    }

    @Test
    fun `rejects blank or malformed ids`() {
        assertNull(StudyIds.parse(""))
        assertNull(StudyIds.parse("Welpass"))
        assertNull(StudyIds.parse("-001"))
        assertNull(StudyIds.parse("Welpass-"))
        assertNull(StudyIds.parse("Welpass-000"))
        assertNull(StudyIds.parse("Welpass-1000"))
    }
}
