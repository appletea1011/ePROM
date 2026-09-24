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
}
