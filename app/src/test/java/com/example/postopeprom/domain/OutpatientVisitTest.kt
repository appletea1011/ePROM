package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class OutpatientVisitTest {

    @Test
    fun parseAgeRejectsBlankAndOutOfRange() {
        assertNull(OutpatientVisitRules.parseAgeYears(""))
        assertNull(OutpatientVisitRules.parseAgeYears("0"))
        assertNull(OutpatientVisitRules.parseAgeYears("121"))
        assertEquals(64, OutpatientVisitRules.parseAgeYears("64"))
        assertEquals(1, OutpatientVisitRules.parseAgeYears("1"))
        assertEquals(120, OutpatientVisitRules.parseAgeYears("120"))
    }

    @Test
    fun sexCodesAreMaleFemale() {
        assertEquals(SexCode.Male, SexCode.fromCode("m"))
        assertEquals(SexCode.Female, SexCode.fromCode("F"))
        assertNull(SexCode.fromCode("X"))
    }

    @Test
    fun satisfactionIsSevenPoint() {
        assertFalse(PainControlSatisfaction.isValid(null))
        assertFalse(PainControlSatisfaction.isValid(0))
        assertFalse(PainControlSatisfaction.isValid(8))
        assertTrue(PainControlSatisfaction.isValid(1))
        assertTrue(PainControlSatisfaction.isValid(7))
        assertEquals(
            listOf(
                "매우 불만족",
                "불만족",
                "다소 불만족",
                "보통",
                "다소 만족",
                "만족",
                "매우 만족"
            ),
            PainControlSatisfaction.labelsKo
        )
        assertEquals("보통", PainControlSatisfaction.labelKo(4))
    }

    @Test
    fun administeredDateUsesLocalStartOfDay() {
        val seoul = ZoneId.of("Asia/Seoul")
        val epoch = OutpatientVisitRules.administeredOnEpochMs("2024-01-01", seoul)
        assertEquals(
            LocalDate.of(2024, 1, 1).atStartOfDay(seoul).toInstant().toEpochMilli(),
            epoch
        )
        assertNull(OutpatientVisitRules.administeredOnEpochMs("not-a-date", seoul))
    }

    @Test
    fun incompleteListsQorThenSatisfactionThenUsability() {
        val items = OutpatientFormIncomplete.all(List(15) { null }, null)
        assertEquals(26, items.size)
        assertEquals(0, items.first().page)
        assertEquals(OutpatientFormIncomplete.TOTAL_PAGES - 1, items.last().page)
        assertEquals(OutpatientFormIncomplete.ID_PAIN_SATISFACTION, items[15].id)
        assertEquals(OutpatientUsability.ID_GLOBAL_BURDEN, items[16].id)
        assertEquals(OutpatientUsability.likertId(8), items.last().id)
        assertEquals(0, OutpatientFormIncomplete.answeredCount(List(15) { null }, null))
        assertEquals(16, OutpatientFormIncomplete.answeredCount(List(15) { 8 }, 6))
        assertEquals(
            26,
            OutpatientFormIncomplete.answeredCount(
                List(15) { 8 },
                6,
                OutpatientUsabilityAnswers.complete()
            )
        )
        val qorDone = OutpatientFormIncomplete.all(List(15) { 8 }, null)
        assertEquals(11, qorDone.size)
        assertTrue(OutpatientFormIncomplete.onPage(OutpatientFormIncomplete.PAGE_SATISFACTION, qorDone).isNotEmpty())
        assertTrue(OutpatientFormIncomplete.onPage(0, qorDone).isEmpty())
        assertTrue(ExportInclusion.includeOutpatientVisit(false))
        assertFalse(ExportInclusion.includeOutpatientVisit(true))
    }

    @Test
    fun usabilityItemsKeepRequestedWordingAndScales() {
        assertEquals(
            "이 연구에서 반복적으로 전자설문에 응답하는 것은 전반적으로 얼마나 불편하거나 부담스러웠습니까?",
            OutpatientUsability.QUESTION_BURDEN
        )
        assertEquals("전혀 부담되지 않음", OutpatientUsability.LABEL_BURDEN_0)
        assertEquals("매우 심하게 부담됨", OutpatientUsability.LABEL_BURDEN_10)
        assertTrue(OutpatientUsability.isBurdenValid(0))
        assertTrue(OutpatientUsability.isBurdenValid(10))
        assertFalse(OutpatientUsability.isBurdenValid(null))
        assertFalse(OutpatientUsability.isBurdenValid(11))
        assertEquals(9, OutpatientUsability.likertItems.size)
        assertEquals("앱 사용법을 배우기 쉬웠다.", OutpatientUsability.likertItems[0].text)
        assertEquals("의료진의 도움 없이 설문을 작성하기 쉬웠다.", OutpatientUsability.likertItems[1].text)
        assertEquals("알람 사용법을 이해하기 쉬웠다.", OutpatientUsability.likertItems[2].text)
        assertEquals("알람의 방식이 적절했다.", OutpatientUsability.likertItems[3].text)
        assertEquals("설문 횟수가 부담스럽지 않았다.", OutpatientUsability.likertItems[4].text)
        assertEquals("각 설문의 길이가 적절했다.", OutpatientUsability.likertItems[5].text)
        assertEquals("야간 설문 일정이나 알람이 수면을 방해하지 않았다.", OutpatientUsability.likertItems[6].text)
        assertEquals("이 앱은 수술 후 내 상태를 정해진 시점에 기록하는 데 도움이 되었다.", OutpatientUsability.likertItems[7].text)
        assertEquals("향후 이 앱을 이용한 연구에 참여할 의향이 있다.", OutpatientUsability.likertItems[8].text)
        assertEquals(listOf("전혀 그렇지 않다", "그렇지 않다", "보통이다", "그렇다", "매우 그렇다"), OutpatientUsability.likertLabelsKo)
        assertTrue(OutpatientUsability.isComplete(OutpatientUsabilityAnswers.complete()))
        assertFalse(OutpatientUsability.isComplete(OutpatientUsabilityAnswers.EMPTY))
        val hole = OutpatientUsabilityAnswers.complete().withLikert(4, 0)
        assertFalse(OutpatientUsability.isComplete(hole))
        assertEquals(OutpatientFormIncomplete.PAGE_LIKERT_FIRST, OutpatientFormIncomplete.likertPage(0))
        assertEquals(OutpatientFormIncomplete.PAGE_LIKERT_FIRST + 1, OutpatientFormIncomplete.likertPage(4))
        assertEquals(OutpatientFormIncomplete.PAGE_LIKERT_FIRST + 1, OutpatientFormIncomplete.likertPage(5))
        assertEquals(11, OutpatientFormIncomplete.TOTAL_PAGES)
        assertEquals(26, OutpatientFormIncomplete.REQUIRED_COUNT)
    }
}
