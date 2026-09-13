package com.example.postopeprom.domain

/**
 * 환자가 고르는 첫 알림 슬롯: 방해금지 시각은 선택 불가, 막히면 목표 시각에 가까운 허용 칸으로 옮깁니다.
 */
object ReminderSlotOptions {
    fun isBlockedByDnd(
        triggerEpochMs: Long,
        isDndEnabled: Boolean,
        dndStartMinuteOfDay: Int,
        dndEndMinuteOfDay: Int
    ): Boolean {
        if (!isDndEnabled) return false
        return ReminderDndAligner.isInDndAt(
            epochMs = triggerEpochMs,
            dndStartMinuteOfDay = dndStartMinuteOfDay,
            dndEndMinuteOfDay = dndEndMinuteOfDay
        )
    }

    /**
     * 선호 칸이 방해금지면 그 이후(더 늦은 시각)부터 찾고, 없으면 이전 칸을 씁니다.
     * 모두 막혀 있으면 선호 칸을 유지합니다(발화 시 게이트가 소리를 막습니다).
     */
    fun coerceSelectableIndex(
        preferredIndex: Int,
        optionCount: Int,
        isBlocked: (index: Int) -> Boolean
    ): Int {
        if (optionCount <= 0) return 0
        val preferred = preferredIndex.coerceIn(0, optionCount - 1)
        if (!isBlocked(preferred)) return preferred
        for (i in (preferred + 1) until optionCount) {
            if (!isBlocked(i)) return i
        }
        for (i in (preferred - 1) downTo 0) {
            if (!isBlocked(i)) return i
        }
        return preferred
    }
}
