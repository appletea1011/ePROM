package com.example.postopeprom.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffMemoCopyTest {
    @Test
    fun staff_note_and_patient_comment_labels_stay_distinct() {
        assertNotEquals(StaffMemoCopy.STAFF_NOTE_FIELD, StaffMemoCopy.PATIENT_COMMENT_FIELD)
        assertTrue(StaffMemoCopy.STAFF_NOTE_TITLE.contains("연구진"))
        assertTrue(StaffMemoCopy.PATIENT_COMMENT_FIELD.contains("환자 구두의견(선택, 연구진 대리입력)"))
        assertTrue(StaffMemoCopy.PATIENT_COMMENT_HINT.contains("사용성 점수에 포함하지 않습니다"))
        assertTrue(StaffMemoCopy.STAFF_NOTE_HINT.contains("등록번호"))
        assertFalse(StaffMemoCopy.PATIENT_COMMENT_FIELD.contains("필수"))
    }
}
