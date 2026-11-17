package com.example.postopeprom.domain

import java.time.LocalDate
import java.time.ZoneId

object OutpatientExport {
    const val RECORD_KIND = "outpatient"
    const val TIMEPOINT = "outpatient"
}

/**
 * 수술 후 통증 조절 만족도. 0–10 NRS.
 * 0 = 전혀 만족하지 않음, 10 = 매우 만족.
 */
object PainControlSatisfaction {
    const val MIN = 0
    const val MAX = 10
    const val COLUMN = "pain_control_satisfaction_0_10"

    const val QUESTION =
        "수술 후 통증 조절에 얼마나 만족하셨습니까?"

    const val HINT =
        "지난 24시간이 아니라, 이번 수술 이후 통증 조절 전반을 기준으로 고르세요."

    const val LABEL_0 = "전혀 만족하지 않음"
    const val LABEL_10 = "매우 만족"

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
    val PAGE_BURDEN: Int = QOR_PAGES
    val PAGE_LIKERT_FIRST: Int = QOR_PAGES + 1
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

/** 이 태블릿 병동 기록 한 줄(등록번호와 Study ID). 외래 Study ID 확인에만 씁니다. */
data class WardIdentity(
    val studyId: String,
    val registrationNumber: String
)

/**
 * 외래 방문 정보의 Study ID(2026-11-09). 병동 환자와 분석 파일에서 잇는 키입니다.
 * 태블릿끼리는 자료를 나누지 않으므로, 확인은 이 태블릿의 병동 기록과만 합니다.
 * 다른 태블릿 기록과의 대조는 보낸 파일을 모은 뒤 등록번호 칸으로 합니다.
 */
object OutpatientStudyIdRules {

    /** 화면에서 고른 연구·번호를 저장값으로. 「Study ID 없음」이면 null. */
    fun resolve(studyName: String, serial: Int): String? {
        val study = studyName.trim()
        if (study.isBlank() || study == StudyIds.NO_STUDY_ID) return null
        return StudyIds.format(study, serial)
    }

    /** 연구를 아직 고르지 않았으면 안내 문구, 아니면 null. */
    fun choiceProblem(studyName: String): String? =
        if (studyName.isBlank()) {
            "Study ID를 고르세요. 병동 Study ID가 없는 환자는 「${StudyIds.NO_STUDY_ID}」을 고릅니다."
        } else {
            null
        }

    /**
     * 이 태블릿 병동 기록과 맞지 않으면 확인 문구를 돌려줍니다. 맞거나 대조할 기록이 없으면 null.
     * 막지는 않습니다. 연구진이 확인하고 그대로 진행할 수 있습니다.
     */
    fun mismatchWarning(
        registrationNumber: String,
        studyId: String?,
        ward: List<WardIdentity>
    ): String? {
        val reg = registrationNumber.trim()
        if (studyId != null) {
            val sameId = ward.firstOrNull { it.studyId == studyId }
            if (sameId != null && sameId.registrationNumber.trim() != reg) {
                return "이 태블릿의 $studyId 는 다른 등록번호로 등록돼 있습니다. Study ID와 등록번호를 다시 확인하세요."
            }
        }
        val sameReg = ward.filter { it.registrationNumber.trim() == reg }
        if (sameReg.isNotEmpty() && sameReg.none { it.studyId == studyId }) {
            val ids = sameReg.joinToString(", ") { it.studyId }
            return "이 태블릿에는 이 등록번호가 $ids(으)로 등록돼 있습니다. 고른 Study ID와 다릅니다."
        }
        return null
    }

    /** 등록번호로 이 태블릿 병동 Study ID를 찾아 미리 채웁니다. 여러 개면 가장 최근 등록. */
    fun suggestedStudyId(registrationNumber: String, wardNewestFirst: List<WardIdentity>): String? {
        val reg = registrationNumber.trim()
        if (reg.isEmpty()) return null
        return wardNewestFirst.firstOrNull { it.registrationNumber.trim() == reg }?.studyId
    }
}
