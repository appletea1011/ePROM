package com.example.postopeprom.data.export

/**
 * 보내기 파일 이름(export_version 20). 태블릿 한 대 = CSV 한 개, 다운로드 폴더 바로 아래.
 * 태블릿 구분은 기기 설정의 「기기 이름」을 씁니다. 비어 있으면 [UNNAMED_DEVICE].
 */
object ExportNames {
    const val UNNAMED_DEVICE = "기기이름없음"

    private val unsafe = Regex("""[\/:*?"<>|\s]+""")

    /** 파일 이름에 넣을 수 있게 바꿉니다. 공백·경로 문자는 밑줄로. */
    fun safePart(text: String): String =
        text.trim().replace(unsafe, "_").trim('_')

    fun deviceTag(deviceLabel: String): String =
        safePart(deviceLabel).ifBlank { UNNAMED_DEVICE }

    fun exportFile(deviceTag: String, timestamp: String): String = "ePROM_${deviceTag}_$timestamp.csv"
}
