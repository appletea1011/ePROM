package com.example.postopeprom.domain

/**
 * 등록 시 Study ID = 연구명 + 일련번호.
 * 저장 예: `Welpass-001`, `Maxigesic-012`, `ePROM-004`, `해당없음-003`
 */
data class StudyIdParts(
    val study: String,
    val serial: Int
)

object StudyIds {
    const val NONE_STUDY = "해당없음"

    val STUDIES: List<String> = listOf("Welpass", "Maxigesic", "ePROM")
    val STUDY_CHOICES: List<String> = STUDIES + NONE_STUDY

    /**
     * 외래 방문 정보에서만 쓰는 선택지: 병동 Study ID가 아예 없는 외래 환자(2026-11-09).
     * 저장값은 null 이고 외래 파일 이름에는 [NO_STUDY_ID_FILE_TAG]를 씁니다.
     */
    const val NO_STUDY_ID = "Study ID 없음"
    const val NO_STUDY_ID_FILE_TAG = "ID없음"
    val OUTPATIENT_CHOICES: List<String> = STUDY_CHOICES + NO_STUDY_ID

    const val SERIAL_MIN = 1
    const val SERIAL_MAX = 999

    fun isNoneStudy(study: String): Boolean = study.trim() == NONE_STUDY

    fun displaySerial(serial: Int): String =
        serial.coerceIn(SERIAL_MIN, SERIAL_MAX).toString().padStart(3, '0')

    fun format(study: String, serial: Int): String =
        "${study.trim()}-${displaySerial(serial)}"

    fun parse(raw: String): StudyIdParts? {
        val trimmed = raw.trim()
        val dash = trimmed.lastIndexOf('-')
        if (dash <= 0 || dash >= trimmed.lastIndex) return null
        val study = trimmed.substring(0, dash).trim()
        val serial = trimmed.substring(dash + 1).trim().toIntOrNull() ?: return null
        if (study.isBlank()) return null
        if (serial !in SERIAL_MIN..SERIAL_MAX) return null
        return StudyIdParts(study = study, serial = serial)
    }
}
