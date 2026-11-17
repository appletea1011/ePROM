package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** WP-8: 삭제 확인창에 이 기기의 마지막 보내기 시각을 보여 주고, 기록이 없으면 경고합니다. */
class ExportBeforeDeleteTest {
    private val fmt: (Long) -> String = { "T$it" }

    @Test fun exported_shows_time_without_warning() {
        val note = ExportBeforeDelete.note(exportedAt = 10L, format = fmt)
        assertFalse(note.warning)
        assertEquals("마지막 보내기 — T10. 그 뒤에 들어온 자료는 보내지 않았을 수 있습니다.", note.text)
    }

    @Test fun missing_export_is_a_warning() {
        val none = ExportBeforeDelete.note(null, fmt)
        assertTrue(none.warning)
        assertEquals("이 기기에서 보낸 기록이 없습니다. 지우기 전에 먼저 보내세요.", none.text)
    }
}
