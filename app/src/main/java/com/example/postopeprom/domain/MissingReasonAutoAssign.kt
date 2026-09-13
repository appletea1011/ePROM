package com.example.postopeprom.domain

/**
 * 창이 지난 미제출에 방해금지를 자동으로 붙일지 판정합니다.
 * 입력 창 길이의 절반 이상이 방해금지와 겹칠 때만 붙입니다.
 * 거절·퇴원·기타가 이미 있으면 호출 쪽에서 덮어쓰지 않습니다.
 */
object MissingReasonAutoAssign {
    private const val SAMPLE_STEP_MS = 60_000L

    fun shouldAssignQuietHours(
        windowStartEpochMs: Long,
        windowEndInclusiveEpochMs: Long,
        quietHoursEnabled: Boolean,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int
    ): Boolean {
        if (!quietHoursEnabled) return false
        if (windowEndInclusiveEpochMs < windowStartEpochMs) return false
        var inQuietMs = 0L
        var totalMs = 0L
        var t = windowStartEpochMs
        while (t <= windowEndInclusiveEpochMs) {
            totalMs += SAMPLE_STEP_MS
            if (
                ReminderDndAligner.isInDndAt(
                    epochMs = t,
                    dndStartMinuteOfDay = startMinuteOfDay,
                    dndEndMinuteOfDay = endMinuteOfDay,
                    enabled = true
                )
            ) {
                inQuietMs += SAMPLE_STEP_MS
            }
            t += SAMPLE_STEP_MS
        }
        if (totalMs <= 0L) return false
        return inQuietMs * 2L >= totalMs
    }
}
