package com.example.postopeprom.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 직원 화면에서 저장하지 않은 입력을 두고 나갈 때 묻는 문구와 저장 동작(2026-09-29). */
class UnsavedChangesTest {

    @Test
    fun prompt_lists_items_in_screen_order_with_korean_particle() {
        assertEquals("방해금지 시간을 저장하시겠습니까?", UnsavedChanges.prompt(listOf("방해금지 시간")))
        assertEquals("환자경험 메모를 저장하시겠습니까?", UnsavedChanges.prompt(listOf("환자경험 메모")))
        assertEquals(
            "수술 종료 시각, 방해금지 시간을 저장하시겠습니까?",
            UnsavedChanges.prompt(listOf("수술 종료 시각", "방해금지 시간"))
        )
    }

    @Test
    fun registry_tracks_dirty_items_and_save_all_runs_every_save() {
        val registry = UnsavedChangesRegistry()
        val saved = mutableListOf<String>()
        registry.update("dnd", 2, UnsavedChangesRegistry.Entry("방해금지 시간") { saved += "dnd"; true })
        registry.update("t0", 1, UnsavedChangesRegistry.Entry("수술 종료 시각") { saved += "t0"; false })
        assertEquals(listOf("수술 종료 시각", "방해금지 시간"), registry.pendingLabels())

        // 수술 종료 시각은 확인창을 한 번 더 거치므로 바로 나가지 않습니다. 나머지는 그래도 저장합니다.
        assertFalse(registry.saveAll())
        assertEquals(setOf("dnd", "t0"), saved.toSet())

        registry.update("t0", 1, null)
        assertTrue(registry.saveAll())
        registry.update("dnd", 2, null)
        assertTrue(registry.isEmpty())
    }
}
