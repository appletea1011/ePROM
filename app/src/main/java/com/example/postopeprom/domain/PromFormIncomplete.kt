package com.example.postopeprom.domain

data class IncompletePromItem(
    val id: String,
    val page: Int,
    val label: String
)

object PromFormIncomplete {
    const val ID_DEVICE_USE = "deviceUse"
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

    fun pageOffset(showDeviceUseQuestion: Boolean): Int =
        if (showDeviceUseQuestion) 1 else 0

    fun deviceUsePage(): Int = 0

    fun painPage(showDeviceUseQuestion: Boolean): Int =
        PAGE_PAIN + pageOffset(showDeviceUseQuestion)

    fun symptomsPage(showDeviceUseQuestion: Boolean): Int =
        PAGE_SYMPTOMS + pageOffset(showDeviceUseQuestion)

    fun bowelPage(showDeviceUseQuestion: Boolean): Int =
        PAGE_BOWEL + pageOffset(showDeviceUseQuestion)

    fun symptomPageCount(
        showBowelGasQuestion: Boolean,
        showDeviceUseQuestion: Boolean = false
    ): Int =
        (if (showBowelGasQuestion) PAGE_BOWEL + 1 else PAGE_SYMPTOMS + 1) +
            pageOffset(showDeviceUseQuestion)

    fun qorFirstPage(
        showBowelGasQuestion: Boolean,
        showDeviceUseQuestion: Boolean = false
    ): Int = symptomPageCount(showBowelGasQuestion, showDeviceUseQuestion)

    fun totalPages(
        showBowelGasQuestion: Boolean,
        includeQor15: Boolean,
        showDeviceUseQuestion: Boolean = false
    ): Int =
        symptomPageCount(showBowelGasQuestion, showDeviceUseQuestion) +
            if (includeQor15) PatientSurveyPaging.qorPageCount() else 0

    fun qorPage(
        index: Int,
        showBowelGasQuestion: Boolean,
        showDeviceUseQuestion: Boolean = false
    ): Int =
        qorFirstPage(showBowelGasQuestion, showDeviceUseQuestion) +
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
        deviceUseFrequency: DeviceUseFrequency? = null
    ): List<IncompletePromItem> {
        val items = mutableListOf<IncompletePromItem>()
        if (showDeviceUseQuestion && deviceUseFrequency == null) {
            items += IncompletePromItem(ID_DEVICE_USE, deviceUsePage(), DeviceUseFrequency.REVIEW_LABEL)
        }
        val pain = painPage(showDeviceUseQuestion)
        val symptoms = symptomsPage(showDeviceUseQuestion)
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
            items += IncompletePromItem(ID_BOWEL_GAS, bowelPage(showDeviceUseQuestion), "장내 가스 배출")
        }
        if (includeQor15) {
            Qor15Prompts.ALL.forEachIndexed { index, prompt ->
                if (qor15Scores.getOrNull(index) == null) {
                    items += IncompletePromItem(
                        id = qorId(index),
                        page = qorPage(index, showBowelGasQuestion, showDeviceUseQuestion),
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
        showDeviceUseQuestion: Boolean = false
    ): Int =
        6 +
            (if (showBowelGasQuestion) 1 else 0) +
            (if (includeQor15) 15 else 0) +
            (if (showDeviceUseQuestion) 1 else 0)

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
        deviceUseFrequency: DeviceUseFrequency? = null
    ): Int {
        val total = requiredCount(showBowelGasQuestion, includeQor15, showDeviceUseQuestion)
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
            deviceUseFrequency = deviceUseFrequency
        ).size
        return (total - missing).coerceAtLeast(0)
    }
}
