package com.example.postopeprom.domain

/**
 * 병동 연구 중단 사유. 연결된 환자를 해제하기 전에 고릅니다.
 */
enum class StudyDiscontinuationReason(
    val code: String,
    val labelKo: String,
    val shortLabelKo: String
) {
    PatientRequest(
        code = "patient_request",
        labelKo = "환자 요청에 의한 중단",
        shortLabelKo = "환자 요청"
    ),
    InvestigatorJudgment(
        code = "investigator_judgment",
        labelKo = "연구자 판단에 의한 중단 (또는 응답을 기록할 수 없는 의학적 상태)",
        shortLabelKo = "연구자 판단"
    ),
    AppTabletProblem(
        code = "app_tablet_problem",
        labelKo = "앱/태블릿 문제에 의한 중단",
        shortLabelKo = "앱/태블릿"
    ),
    Discharge(
        code = "discharge",
        labelKo = "퇴원에 의한 중단",
        shortLabelKo = "퇴원"
    );

    /** 아직 제출하지 않은 수술 후 시점에 남길 미제출 이유. */
    val remainingMissingReason: MissingReason
        get() = if (this == Discharge) MissingReason.DISCHARGED else MissingReason.OTHER

    companion object {
        fun fromCode(code: String?): StudyDiscontinuationReason? {
            if (code.isNullOrBlank()) return null
            return entries.firstOrNull { it.code == code }
        }
    }
}

object ExitSurveyIncomplete {
    val PAGE_COUNT: Int = 1 + OutpatientUsability.likertPageCount()
    const val REQUIRED_COUNT = 1 + OutpatientUsability.LIKERT_COUNT

    fun all(usability: OutpatientUsabilityAnswers): List<IncompletePromItem> {
        val items = mutableListOf<IncompletePromItem>()
        if (!OutpatientUsability.isBurdenValid(usability.burden0to10)) {
            items += IncompletePromItem(
                id = OutpatientUsability.ID_GLOBAL_BURDEN,
                page = 0,
                label = "반복 설문의 전반적 부담"
            )
        }
        usability.paddedLikert().forEachIndexed { index, score ->
            if (!OutpatientUsability.isLikertValid(score)) {
                items += IncompletePromItem(
                    id = OutpatientUsability.likertId(index),
                    page = 1 + OutpatientUsability.likertPageOffset(index),
                    label = "${index + 1}. ${OutpatientUsability.likertItems[index].text}"
                )
            }
        }
        return items
    }

    fun onPage(page: Int, items: List<IncompletePromItem>): List<IncompletePromItem> =
        items.filter { it.page == page }

    fun answeredCount(usability: OutpatientUsabilityAnswers): Int =
        (REQUIRED_COUNT - all(usability).size).coerceAtLeast(0)
}
