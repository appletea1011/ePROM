package com.example.postopeprom.ui.patient

import com.example.postopeprom.domain.OutpatientUsability
import org.junit.Assert.assertEquals
import org.junit.Test

class InspectPreviewPaneTest {
    @Test
    fun panesCoverSurveyUsabilityAlarmOptionsAndAlarmScreen() {
        assertEquals(
            listOf("병동 설문", "외래 사용성", "알림 선택지", "알람 화면"),
            InspectPreviewPane.entries.map { it.label }
        )
    }

    @Test
    fun usabilityInspectHasBurdenThenNineItemsAcrossFourPages() {
        assertEquals(9, OutpatientUsability.LIKERT_COUNT)
        assertEquals(4, InspectUsabilityPreview.PAGE_COUNT)
        assertEquals("부담", InspectUsabilityPreview.chipLabel(0))
        assertEquals("1–3", InspectUsabilityPreview.chipLabel(1))
        assertEquals("4–6", InspectUsabilityPreview.chipLabel(2))
        assertEquals("7–9", InspectUsabilityPreview.chipLabel(3))
    }
}
