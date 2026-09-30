package com.example.postopeprom.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 직원 화면의 「… 저장」 버튼을 누르지 않은 입력. 다른 화면으로 나가려 하면 저장할지 묻습니다(2026-09-29).
 * 화면이 사라지면 항목도 지워집니다.
 */
class UnsavedChangesRegistry {
    /** @param save 저장을 시작하고, 바로 나가도 되면 true. 확인창을 한 번 더 거쳐야 하면 false(화면에 남음). */
    class Entry(val label: String, val save: () -> Boolean)

    private val entries = mutableStateMapOf<String, Pair<Int, Entry>>()

    fun update(key: String, order: Int, entry: Entry?) {
        if (entry == null) entries.remove(key) else entries[key] = order to entry
    }

    fun isEmpty(): Boolean = entries.isEmpty()

    private fun ordered(): List<Entry> = entries.values.sortedBy { it.first }.map { it.second }

    fun pendingLabels(): List<String> = ordered().map { it.label }

    /** 모든 항목을 저장합니다. 모두 바로 끝났으면 true(나가도 됨). */
    fun saveAll(): Boolean = ordered().map { it.save() }.all { it }
}

val LocalUnsavedChanges = staticCompositionLocalOf<UnsavedChangesRegistry?> { null }

object UnsavedChanges {
    fun prompt(labels: List<String>): String {
        val joined = labels.joinToString(", ")
        return "$joined${objectParticle(joined)} 저장하시겠습니까?"
    }

    private fun objectParticle(word: String): String {
        val last = word.lastOrNull() ?: return "을"
        if (last !in '가'..'힣') return "을"
        return if ((last - '가') % 28 == 0) "를" else "을"
    }
}

/**
 * [dirty]인 동안 [LocalUnsavedChanges]에 올립니다. [order]는 화면 위→아래 순서(물음 문구 순서).
 */
@Composable
fun TrackUnsavedChange(key: String, order: Int, label: String, dirty: Boolean, save: () -> Boolean) {
    val registry = LocalUnsavedChanges.current ?: return
    val currentSave by rememberUpdatedState(save)
    DisposableEffect(registry, key, order, label, dirty) {
        registry.update(key, order, if (dirty) UnsavedChangesRegistry.Entry(label) { currentSave() } else null)
        onDispose { registry.update(key, order, null) }
    }
}
