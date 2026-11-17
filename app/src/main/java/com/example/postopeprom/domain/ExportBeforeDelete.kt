package com.example.postopeprom.domain

/** 삭제 확인창에 붙이는 마지막 보내기 안내(WP-8). 보내기 파일 검증(해시·PC 복사)은 하지 않습니다. */
object ExportBeforeDelete {
    data class Note(val text: String, val warning: Boolean)

    fun note(exportedAt: Long?, format: (Long) -> String): Note {
        if (exportedAt == null) {
            return Note(
                text = "이 기기에서 보낸 기록이 없습니다. 지우기 전에 먼저 보내세요.",
                warning = true
            )
        }
        return Note(
            text = "마지막 보내기 — ${format(exportedAt)}. 그 뒤에 들어온 자료는 보내지 않았을 수 있습니다.",
            warning = false
        )
    }
}
