package com.example.postopeprom.notification

import android.content.Context
import android.content.Intent

/**
 * OEM 설정 화면은 인텐트가 없거나 SecurityException을 던질 수 있습니다.
 * 첫 번째부터 순서대로 시도하고, 모두 실패하면 false만 반환합니다.
 */
object SettingsActivityLauncher {
    fun <T> startFirst(targets: List<T>, launch: (T) -> Unit): Boolean {
        for (target in targets) {
            try {
                launch(target)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    fun start(context: Context, vararg intents: Intent): Boolean {
        val prepared = intents.map { intent ->
            Intent(intent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return startFirst(prepared) { context.startActivity(it) }
    }
}
