package com.example.postopeprom.ui.patient

import com.example.postopeprom.domain.OutpatientUsability

enum class InspectPreviewPane(val label: String) {
    WardSurvey("병동 설문"),
    OutpatientUsability("외래 사용성"),
    AlarmOptions("알림 선택지"),
    AlarmScreen("알람 화면")
}

object InspectUsabilityPreview {
    const val PAGE_BURDEN = 0
    val PAGE_COUNT: Int = 1 + OutpatientUsability.likertPageCount()

    fun chipLabel(page: Int): String {
        if (page == PAGE_BURDEN) return "부담"
        val start = (page - 1) * OutpatientUsability.LIKERT_PER_PAGE + 1
        val end = minOf(start + OutpatientUsability.LIKERT_PER_PAGE - 1, OutpatientUsability.LIKERT_COUNT)
        return if (start == end) "$start" else "$start–$end"
    }
}
