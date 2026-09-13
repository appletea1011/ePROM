package com.example.postopeprom.domain

import java.time.LocalDate
import java.time.ZoneId

object OutpatientExport {
    const val RECORD_KIND = "outpatient"
    const val TIMEPOINT = "outpatient"
}

/**
 * 수술 후 통증 조절 만족도. 요청대로 7점 Likert.
 * 1 = 매우 불만족, 7 = 매우 만족.
 */
object PainControlSatisfaction {
    const val MIN = 1
    const val MAX = 7

    const val QUESTION =
        "수술 후 통증 조절에 얼마나 만족하셨습니까?"

    const val HINT =
        "지난 24시간이 아니라, 이번 수술 이후 통증 조절 전반을 기준으로 고르세요."

    val labelsKo: List<String> = listOf(
        "매우 불만족",
        "불만족",
        "다소 불만족",
        "보통",
        "다소 만족",
        "만족",
        "매우 만족"
    )

    fun labelKo(score: Int): String? =
        labelsKo.getOrNull(score - MIN)

    fun isValid(score: Int?): Boolean =
        score != null && score in MIN..MAX
}

enum class SexCode(val code: String, val labelKo: String) {
    Male("M", "남성"),
    Female("F", "여성");

    companion object {
        fun fromCode(code: String?): SexCode? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

object OutpatientVisitRules {
    const val AGE_MIN = 1
    const val AGE_MAX = 120

    fun parseAgeYears(raw: String): Int? {
        val age = raw.trim().toIntOrNull() ?: return null
        return age.takeIf { it in AGE_MIN..AGE_MAX }
    }

    fun normalizeRegistration(raw: String): String? {
        val reg = raw.trim()
        return reg.takeIf { it.isNotEmpty() }
    }

    fun administeredOnEpochMs(isoDate: String, zoneId: ZoneId = ZoneId.systemDefault()): Long? =
        runCatching {
            LocalDate.parse(isoDate.trim()).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }.getOrNull()
}

object OutpatientFormIncomplete {
    const val ID_PAIN_SATISFACTION = "painSatisfaction"
    val QOR_PAGES: Int = PatientSurveyPaging.qorPageCount()
    val PAGE_SATISFACTION: Int = QOR_PAGES
    val PAGE_BURDEN: Int = QOR_PAGES + 1
    val PAGE_LIKERT_FIRST: Int = QOR_PAGES + 2
    val TOTAL_PAGES: Int = PAGE_LIKERT_FIRST + OutpatientUsability.likertPageCount()
    const val REQUIRED_COUNT = 26

    fun likertPage(index: Int): Int =
        PAGE_LIKERT_FIRST + OutpatientUsability.likertPageOffset(index)

    fun all(
        qor15Scores: List<Int?>,
        satisfaction: Int?,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY
    ): List<IncompletePromItem> {
        val items = mutableListOf<IncompletePromItem>()
        Qor15Prompts.ALL.forEachIndexed { index, prompt ->
            if (qor15Scores.getOrNull(index) == null) {
                items += IncompletePromItem(
                    id = PromFormIncomplete.qorId(index),
                    page = PatientSurveyPaging.qorPageIndex(index),
                    label = "${prompt.number}번. ${prompt.text}"
                )
            }
        }
        if (!PainControlSatisfaction.isValid(satisfaction)) {
            items += IncompletePromItem(
                id = ID_PAIN_SATISFACTION,
                page = PAGE_SATISFACTION,
                label = "수술 후 통증 조절 만족도"
            )
        }
        if (!OutpatientUsability.isBurdenValid(usability.burden0to10)) {
            items += IncompletePromItem(
                id = OutpatientUsability.ID_GLOBAL_BURDEN,
                page = PAGE_BURDEN,
                label = "반복 설문의 전반적 부담"
            )
        }
        usability.paddedLikert().forEachIndexed { index, score ->
            if (!OutpatientUsability.isLikertValid(score)) {
                val prompt = OutpatientUsability.likertItems[index]
                items += IncompletePromItem(
                    id = OutpatientUsability.likertId(index),
                    page = likertPage(index),
                    label = prompt.text
                )
            }
        }
        return items
    }

    fun onPage(page: Int, items: List<IncompletePromItem>): List<IncompletePromItem> =
        items.filter { it.page == page }

    fun answeredCount(
        qor15Scores: List<Int?>,
        satisfaction: Int?,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY
    ): Int =
        (REQUIRED_COUNT - all(qor15Scores, satisfaction, usability).size).coerceAtLeast(0)
}
