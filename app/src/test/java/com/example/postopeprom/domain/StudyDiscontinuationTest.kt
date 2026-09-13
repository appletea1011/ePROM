package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyDiscontinuationTest {

    @Test
    fun `staff can choose the four interruption reasons`() {
        assertEquals(
            listOf(
                "환자 요청에 의한 중단",
                "연구자 판단에 의한 중단 (또는 응답을 기록할 수 없는 의학적 상태)",
                "앱/태블릿 문제에 의한 중단",
                "퇴원에 의한 중단"
            ),
            StudyDiscontinuationReason.entries.map { it.labelKo }
        )
    }

    @Test
    fun `discharge fills remaining timepoints as discharged, others as other`() {
        assertEquals(
            MissingReason.DISCHARGED,
            StudyDiscontinuationReason.Discharge.remainingMissingReason
        )
        StudyDiscontinuationReason.entries
            .filter { it != StudyDiscontinuationReason.Discharge }
            .forEach { reason ->
                assertEquals(MissingReason.OTHER, reason.remainingMissingReason)
            }
    }

    @Test
    fun `fromCode round trips stored reason codes`() {
        StudyDiscontinuationReason.entries.forEach { reason ->
            assertEquals(reason, StudyDiscontinuationReason.fromCode(reason.code))
        }
        assertNull(StudyDiscontinuationReason.fromCode(null))
        assertNull(StudyDiscontinuationReason.fromCode("handoff_drop"))
    }

    @Test
    fun `exit survey incomplete spans burden and two likert pages`() {
        val empty = OutpatientUsabilityAnswers.EMPTY
        val items = ExitSurveyIncomplete.all(empty)
        assertEquals(ExitSurveyIncomplete.REQUIRED_COUNT, items.size)
        assertEquals(1 + OutpatientUsability.likertPageCount(), ExitSurveyIncomplete.PAGE_COUNT)
        assertEquals(1, ExitSurveyIncomplete.onPage(0, items).size)
        assertEquals(OutpatientUsability.LIKERT_PER_PAGE, ExitSurveyIncomplete.onPage(1, items).size)
        assertEquals(OutpatientUsability.LIKERT_PER_PAGE, ExitSurveyIncomplete.onPage(ExitSurveyIncomplete.PAGE_COUNT - 1, items).size)
        assertEquals(0, ExitSurveyIncomplete.answeredCount(empty))
        assertEquals(
            ExitSurveyIncomplete.REQUIRED_COUNT,
            ExitSurveyIncomplete.answeredCount(OutpatientUsabilityAnswers.complete())
        )
        assertTrue(OutpatientUsability.isComplete(OutpatientUsabilityAnswers.complete()))
    }
}
