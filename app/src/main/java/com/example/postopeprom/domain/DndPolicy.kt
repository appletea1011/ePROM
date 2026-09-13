package com.example.postopeprom.domain

data class DndWindow(
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val enabled: Boolean
)

object DndPolicy {
    fun isInDnd(currentMinuteOfDay: Int, window: DndWindow): Boolean {
        if (!window.enabled) return false
        return if (window.startMinuteOfDay <= window.endMinuteOfDay) {
            currentMinuteOfDay in window.startMinuteOfDay until window.endMinuteOfDay
        } else {
            currentMinuteOfDay >= window.startMinuteOfDay || currentMinuteOfDay < window.endMinuteOfDay
        }
    }
}
