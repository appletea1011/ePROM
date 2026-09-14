package com.example.postopeprom.domain

data class IncompletePromItem(
    val id: String,
    val page: Int,
    val label: String
)

object PromFormIncomplete {
    const val ID_DEVICE_USE = "deviceUse"
    const val ID_SELF_EFFICACY = "selfEfficacy"
    const val ID_PAIN_REST = "painRest"
    const val ID_PAIN_MOVE = "painMove"
    const val ID_NAUSEA = "nausea"
    const val ID_DROWSINESS = "drowsiness"
    const val ID_DIZZINESS = "dizziness"
    const val ID_VOMIT = "vomit"
    const val ID_BOWEL_GAS = "bowelGas"

    /** 수술후(기기 사용 문항 없음) 기준 페이지. UI는 [painPage] 등으로 비교하세요. */
    const val PAGE_PAIN = 0
    const val PAGE_SYMPTOMS = 1
    const val PAGE_BOWEL = 2

    fun qorId(index: Int): String = "qor-$index"

    fun pageOffset(
        showDeviceUseQuestion: Boolean,
        showSelfEfficacyQuestion: Boolean = false
    ): Int =
        (if (showDeviceUseQuestion) 1 else 0) + (if (showSelfEfficacyQuestion) 1 else 0)

    fun deviceUsePage(showSelfEfficacyQuestion: Boolean = false): Int =
        if (showSelfEfficacyQuestion) 1 else 0

    fun selfEfficacyPage(): Int = 0

    fun painPage(
        showDeviceUseQuestion: Boolean,
        showSelfEfficacyQuestion: Boolean = false
    ): Int = PAGE_PAIN + pageOffset(showDeviceUseQuestion, showSelfEfficacyQuestion)

    fun symptomsPage(
        showDeviceUseQuestion: Boolean,
        showSelfEfficacyQuestion: Boolean = false
    ): Int = PAGE_SYMPTOMS + pageOffset(showDeviceUseQuestion, showSelfEfficacyQuestion)

    fun bowelPage(
        showDeviceUseQuestion: Boolean,
        showSelfEfficacyQuestion: Boolean = false
    ): Int = PAGE_BOWEL + pageOffset(showDeviceUseQuestion, showSelfEfficacyQuestion)

    fun symptomPageCount(
        showBowelGasQuestion: Boolean,
        showDeviceUseQuestion: Boolean = false,
        showSelfEfficacyQuestion: Boolean = false
    ): Int =
        (if (showBowelGasQuestion) PAGE_BOWEL + 1 else PAGE_SYMPTOMS + 1) +
            pageOffset(showDeviceUseQuestion, showSelfEfficacyQuestion)

    fun qorFirstPage(
        showBowelGasQuestion: Boolean,
        showDeviceUseQuestion: Boolean = false,
        showSelfEfficacyQuestion: Boolean = false
    ): Int = symptomPageCount(showBowelGasQuestion, showDeviceUseQuestion, showSelfEfficacyQuestion)

    fun totalPages(
        showBowelGasQuestion: Boolean,
        includeQor15: Boolean,
        showDeviceUseQuestion: Boolean = false,
        showSelfEfficacyQuestion: Boolean = false
    ): Int =
        symptomPageCount(showBowelGasQuestion, showDeviceUseQuestion, showSelfEfficacyQuestion) +
            if (includeQor15) PatientSurveyPaging.qorPageCount() else 0

    fun qorPage(
        index: Int,
        showBowelGasQuestion: Boolean,
        showDeviceUseQuestion: Boolean = false,
        showSelfEfficacyQuestion: Boolean = false
    ): Int =
        qorFirstPage(showBowelGasQuestion, showDeviceUseQuestion, showSelfEfficacyQuestion) +
            PatientSurveyPaging.qorPageIndex(index)

    fun all(
        painRest: Int?,
        painMovement: Int?,
        nausea: Int?,
        drowsiness: Int?,
        dizziness: Int?,
        hadVomit: Boolean?,
        showBowelGasQuestion: Boolean,
        bowelGasPassed: Boolean?,
        includeQor15: Boolean,
        qor15Scores: List<Int?>,
        showDeviceUseQuestion: Boolean = false,
        deviceUseFrequency: DeviceUseFrequency? = null,
        showSelfEfficacyQuestion: Boolean = false,
        selfEfficacy1to5: Int? = null
    ): List<IncompletePromItem> {
        val items = mutableListOf<IncompletePromItem>()
        if (showSelfEfficacyQuestion && !DigitalSelfEfficacy.isValid(selfEfficacy1to5)) {
            items += IncompletePromItem(
                ID_SELF_EFFICACY,
                selfEfficacyPage(),
                DigitalSelfEfficacy.REVIEW_LABEL
            )
        }
        if (showDeviceUseQuestion && deviceUseFrequency == null) {
            items += IncompletePromItem(
                ID_DEVICE_USE,
                deviceUsePage(showSelfEfficacyQuestion),
                DeviceUseFrequency.REVIEW_LABEL
            )
        }
        val pain = painPage(showDeviceUseQuestion, showSelfEfficacyQuestion)
        val symptoms = symptomsPage(showDeviceUseQuestion, showSelfEfficacyQuestion)
        if (painRest == null) {
            items += IncompletePromItem(ID_PAIN_REST, pain, "안정 시 통증")
        }
        if (painMovement == null) {
            items += IncompletePromItem(ID_PAIN_MOVE, pain, "활동 시 통증")
        }
        if (nausea == null) {
            items += IncompletePromItem(ID_NAUSEA, pain, "메스꺼움")
        }
        if (drowsiness == null) {
            items += IncompletePromItem(ID_DROWSINESS, symptoms, "졸림")
        }
        if (dizziness == null) {
            items += IncompletePromItem(ID_DIZZINESS, symptoms, "어지러움")
        }
        if (hadVomit == null) {
            items += IncompletePromItem(ID_VOMIT, symptoms, "구토")
        }
        if (showBowelGasQuestion && bowelGasPassed == null) {
            items += IncompletePromItem(
                ID_BOWEL_GAS,
                bowelPage(showDeviceUseQuestion, showSelfEfficacyQuestion),
                "장내 가스 배출"
            )
        }
        if (includeQor15) {
            Qor15Prompts.ALL.forEachIndexed { index, prompt ->
                if (qor15Scores.getOrNull(index) == null) {
                    items += IncompletePromItem(
                        id = qorId(index),
                        page = qorPage(
                            index,
                            showBowelGasQuestion,
                            showDeviceUseQuestion,
                            showSelfEfficacyQuestion
                        ),
                        label = "${prompt.number}번. ${prompt.text}"
                    )
                }
            }
        }
        return items
    }

    fun onPage(page: Int, items: List<IncompletePromItem>): List<IncompletePromItem> =
        items.filter { it.page == page }

    fun requiredCount(
        showBowelGasQuestion: Boolean,
        includeQor15: Boolean,
        showDeviceUseQuestion: Boolean = false,
        showSelfEfficacyQuestion: Boolean = false
    ): Int =
        6 +
            (if (showBowelGasQuestion) 1 else 0) +
            (if (includeQor15) 15 else 0) +
            (if (showDeviceUseQuestion) 1 else 0) +
            (if (showSelfEfficacyQuestion) 1 else 0)

    fun answeredCount(
        painRest: Int?,
        painMovement: Int?,
        nausea: Int?,
        drowsiness: Int?,
        dizziness: Int?,
        hadVomit: Boolean?,
        showBowelGasQuestion: Boolean,
        bowelGasPassed: Boolean?,
        includeQor15: Boolean,
        qor15Scores: List<Int?>,
        showDeviceUseQuestion: Boolean = false,
        deviceUseFrequency: DeviceUseFrequency? = null,
        showSelfEfficacyQuestion: Boolean = false,
        selfEfficacy1to5: Int? = null
    ): Int {
        val total = requiredCount(
            showBowelGasQuestion,
            includeQor15,
            showDeviceUseQuestion,
            showSelfEfficacyQuestion
        )
        val missing = all(
            painRest = painRest,
            painMovement = painMovement,
            nausea = nausea,
            drowsiness = drowsiness,
            dizziness = dizziness,
            hadVomit = hadVomit,
            showBowelGasQuestion = showBowelGasQuestion,
            bowelGasPassed = bowelGasPassed,
            includeQor15 = includeQor15,
            qor15Scores = qor15Scores,
            showDeviceUseQuestion = showDeviceUseQuestion,
            deviceUseFrequency = deviceUseFrequency,
            showSelfEfficacyQuestion = showSelfEfficacyQuestion,
            selfEfficacy1to5 = selfEfficacy1to5
        ).size
        return (total - missing).coerceAtLeast(0)
    }
}
