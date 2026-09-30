package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** WP-3: 연결이 풀린 직후 환자 화면은 직원용 안내 대신 종료 인사를 보입니다(2026-09-29 문구 확정). */
class PatientIdleCopyTest {

    @Test
    fun just_finished_session_thanks_the_patient() {
        val copy = PatientIdleCopy.forUnlocked(sessionJustFinished = true, waitingHandoffCount = 2)
        assertEquals("설문이 모두 끝났습니다", copy.title)
        assertEquals("참여해 주셔서 감사합니다.", copy.body)
    }

    @Test
    fun otherwise_keeps_the_existing_staff_and_empty_messages() {
        assertEquals(
            "의료진 보관 중",
            PatientIdleCopy.forUnlocked(sessionJustFinished = false, waitingHandoffCount = 2).title
        )
        assertEquals(
            "아직 준비 중이에요",
            PatientIdleCopy.forUnlocked(sessionJustFinished = false, waitingHandoffCount = 0).title
        )
    }
}
