package com.example.postopeprom.domain

/** Preop current-protocol item. Replaces device-use frequency in the live UI. */
object DigitalSelfEfficacy {
    const val QUESTION =
        "새로운 스마트폰 또는 태블릿 앱을 처음 사용할 때 다른 사람의 도움 없이 사용할 수 있다고 생각한다."
    const val COLUMN = "digital_self_efficacy_1to5"
    const val REVIEW_LABEL = "디지털 자기효능"
    const val MIN = 1
    const val MAX = 5

    val likertLabelsKo: List<String> = OutpatientUsability.likertLabelsKo

    fun isValid(score: Int?): Boolean = score != null && score in MIN..MAX
}
