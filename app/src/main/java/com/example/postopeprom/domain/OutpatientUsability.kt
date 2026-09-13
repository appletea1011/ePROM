package com.example.postopeprom.domain

data class OutpatientUsabilityLikertItem(
    val id: String,
    val column: String,
    val jsonKey: String,
    val text: String
)

object OutpatientUsability {
    const val BURDEN_MIN = 0
    const val BURDEN_MAX = 10
    const val LIKERT_MIN = 1
    const val LIKERT_MAX = 5
    const val LIKERT_COUNT = 9
    const val LIKERT_PER_PAGE = 3
    const val ID_GLOBAL_BURDEN = "usabilityBurden"
    const val COLUMN_BURDEN = "usability_global_burden_0_10"

    const val QUESTION_BURDEN =
        "이 연구에서 반복적으로 전자설문에 응답하는 것은 전반적으로 얼마나 불편하거나 부담스러웠습니까?"
    const val LABEL_BURDEN_0 = "전혀 부담되지 않음"
    const val LABEL_BURDEN_10 = "매우 심하게 부담됨"

    val likertLabelsKo: List<String> = listOf(
        "전혀 그렇지 않다",
        "그렇지 않다",
        "보통이다",
        "그렇다",
        "매우 그렇다"
    )

    val likertItems: List<OutpatientUsabilityLikertItem> = listOf(
        OutpatientUsabilityLikertItem(
            id = "learn_app",
            column = "usability_learn_app_5",
            jsonKey = "learn_app_5",
            text = "앱 사용법을 배우기 쉬웠다."
        ),
        OutpatientUsabilityLikertItem(
            id = "complete_alone",
            column = "usability_complete_alone_5",
            jsonKey = "complete_alone_5",
            text = "의료진의 도움 없이 설문을 작성하기 쉬웠다."
        ),
        OutpatientUsabilityLikertItem(
            id = "understand_alarm",
            column = "usability_understand_alarm_5",
            jsonKey = "understand_alarm_5",
            text = "알람 사용법을 이해하기 쉬웠다."
        ),
        OutpatientUsabilityLikertItem(
            id = "alarm_method",
            column = "usability_alarm_method_5",
            jsonKey = "alarm_method_5",
            text = "알람의 방식이 적절했다."
        ),
        OutpatientUsabilityLikertItem(
            id = "survey_count",
            column = "usability_survey_count_5",
            jsonKey = "survey_count_5",
            text = "설문 횟수가 부담스럽지 않았다."
        ),
        OutpatientUsabilityLikertItem(
            id = "survey_length",
            column = "usability_survey_length_5",
            jsonKey = "survey_length_5",
            text = "각 설문의 길이가 적절했다."
        ),
        OutpatientUsabilityLikertItem(
            id = "night_sleep",
            column = "usability_night_sleep_5",
            jsonKey = "night_sleep_5",
            text = "야간 설문 일정이나 알람이 수면을 방해하지 않았다."
        ),
        OutpatientUsabilityLikertItem(
            id = "overall_satisfaction",
            column = "usability_overall_satisfaction_5",
            jsonKey = "overall_satisfaction_5",
            text = "이 앱은 수술 후 내 상태를 정해진 시점에 기록하는 데 도움이 되었다."
        ),
        OutpatientUsabilityLikertItem(
            id = "future_use",
            column = "usability_future_use_5",
            jsonKey = "future_use_5",
            text = "향후 이 앱을 이용한 연구에 참여할 의향이 있다."
        )
    )

    fun likertId(index: Int): String = "usabilityLikert$index"

    fun likertPageCount(): Int =
        (LIKERT_COUNT + LIKERT_PER_PAGE - 1) / LIKERT_PER_PAGE

    fun likertPageOffset(index: Int): Int = index / LIKERT_PER_PAGE

    fun likertLabelKo(score: Int): String? =
        likertLabelsKo.getOrNull(score - LIKERT_MIN)

    fun isBurdenValid(score: Int?): Boolean =
        score != null && score in BURDEN_MIN..BURDEN_MAX

    fun isLikertValid(score: Int?): Boolean =
        score != null && score in LIKERT_MIN..LIKERT_MAX

    fun isComplete(answers: OutpatientUsabilityAnswers): Boolean =
        isBurdenValid(answers.burden0to10) &&
            answers.paddedLikert().all { isLikertValid(it) }
}

data class OutpatientUsabilityAnswers(
    val burden0to10: Int? = null,
    val likert5: List<Int?> = List(OutpatientUsability.LIKERT_COUNT) { null }
) {
    fun paddedLikert(): List<Int?> =
        (0 until OutpatientUsability.LIKERT_COUNT).map { likert5.getOrNull(it) }

    fun withBurden(score: Int): OutpatientUsabilityAnswers =
        copy(burden0to10 = score)

    fun withLikert(index: Int, score: Int): OutpatientUsabilityAnswers {
        val next = paddedLikert().toMutableList()
        if (index in next.indices) next[index] = score
        return copy(likert5 = next)
    }

    companion object {
        val EMPTY = OutpatientUsabilityAnswers()

        fun complete(burden: Int = 2, likert: Int = 4): OutpatientUsabilityAnswers =
            OutpatientUsabilityAnswers(
                burden0to10 = burden,
                likert5 = List(OutpatientUsability.LIKERT_COUNT) { likert }
            )
    }
}
