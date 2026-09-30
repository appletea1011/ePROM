package com.example.postopeprom.data.export

/** RFC 4180. 쉼표·따옴표·줄바꿈이 있으면 칸을 따옴표로 감쌉니다. */
object CsvCells {
    fun escape(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        val quote = text.contains(',') ||
            text.contains('"') ||
            text.contains('\n') ||
            text.contains('\r')
        if (!quote) return text
        return "\"" + text.replace("\"", "\"\"") + "\""
    }

    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')

    /**
     * 자유기술 칸이 Excel에서 수식으로 실행되지 않게 앞에 ' 를 붙입니다(CSV만, JSON은 원문).
     * 숫자 칸에는 쓰지 않습니다.
     */
    fun formulaSafe(text: String): String =
        if (text.firstOrNull() in FORMULA_PREFIXES) "'$text" else text
}
