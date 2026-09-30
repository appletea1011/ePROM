package com.example.postopeprom.domain

/** 삭제 확인창에 붙이는 마지막 보내기 안내(WP-8). 보내기 파일 검증(해시·PC 복사)은 하지 않습니다. */
object ExportBeforeDelete {
    data class Note(val text: String, val warning: Boolean)

    fun note(analysisAt: Long?, linkageAt: Long?, format: (Long) -> String): Note {
        val missing = buildList {
            if (analysisAt == null) add("분석 파일")
            if (linkageAt == null) add("연결파일")
        }
        if (missing.isNotEmpty()) {
            return Note(
                text = "이 기기에서 ${missing.joinToString("·")}을 보낸 기록이 없습니다. 지우기 전에 먼저 보내세요.",
                warning = true
            )
        }
        return Note(
            text = "마지막 보내기 — 분석 파일 ${format(analysisAt!!)}, 연결파일 ${format(linkageAt!!)}. " +
                "그 뒤에 들어온 자료는 보내지 않았을 수 있습니다.",
            warning = false
        )
    }
}
