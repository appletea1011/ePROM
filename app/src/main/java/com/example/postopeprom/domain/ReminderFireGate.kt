package com.example.postopeprom.domain

/** 알람 발화 시점 판정 결과 */
sealed interface ReminderFireDecision {
    /** 정상 발화: 소리·알림 표시 */
    data object Show : ReminderFireDecision

    /** 입력 창 종료 후 발화: 아무것도 하지 않음 */
    data object DropExpired : ReminderFireDecision

    /** 방해금지 시간: 소리 억제 후 종료 시각으로 재예약 */
    data class SuppressAndResume(val resumeAtEpochMs: Long) : ReminderFireDecision

    /** 방해금지 시간이지만 종료가 입력 창 밖: 억제만 하고 종료 */
    data object SuppressDrop : ReminderFireDecision
}

/**
 * 발화 시점에 알람을 울릴지 판정합니다.
 * 방해금지 시간은 예약 시각을 바꾸지 않고, 여기서 소리만 차단합니다.
 */
object ReminderFireGate {
    fun decide(
        firedAtEpochMs: Long,
        windowEndInclusiveEpochMs: Long,
        isDndEnabled: Boolean,
        dndStartMinuteOfDay: Int,
        dndEndMinuteOfDay: Int,
        resumeAfterDnd: Boolean = true
    ): ReminderFireDecision {
        if (firedAtEpochMs > windowEndInclusiveEpochMs) return ReminderFireDecision.DropExpired
        if (isDndEnabled &&
            ReminderDndAligner.isInDndAt(firedAtEpochMs, dndStartMinuteOfDay, dndEndMinuteOfDay)
        ) {
            if (!resumeAfterDnd) return ReminderFireDecision.SuppressDrop
            val resumeAt = ReminderDndAligner.nextDndEndEpochMs(firedAtEpochMs, dndEndMinuteOfDay)
            return if (resumeAt <= windowEndInclusiveEpochMs) {
                ReminderFireDecision.SuppressAndResume(resumeAt)
            } else {
                ReminderFireDecision.SuppressDrop
            }
        }
        return ReminderFireDecision.Show
    }
}
