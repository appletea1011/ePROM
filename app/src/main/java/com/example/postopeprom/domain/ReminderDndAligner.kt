package com.example.postopeprom.domain

import java.util.Calendar

/**
 * 방해금지 시간 판정 유틸.
 * 알람은 원래 시각대로 예약되고, 발화 시점에 방해금지이면 소리를 억제한 뒤
 * [nextDndEndEpochMs]로 계산한 종료 시각에 재예약합니다.
 */
object ReminderDndAligner {
    fun isInDndAt(
        epochMs: Long,
        dndStartMinuteOfDay: Int,
        dndEndMinuteOfDay: Int,
        enabled: Boolean = true
    ): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return DndPolicy.isInDnd(
            minute,
            DndWindow(
                startMinuteOfDay = dndStartMinuteOfDay,
                endMinuteOfDay = dndEndMinuteOfDay,
                enabled = enabled
            )
        )
    }

    fun nextDndEndEpochMs(triggerAtEpochMs: Long, dndEndMinuteOfDay: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAtEpochMs }
        val hour = dndEndMinuteOfDay / 60
        val minute = dndEndMinuteOfDay % 60
        val endCal = Calendar.getInstance().apply {
            timeInMillis = triggerAtEpochMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(cal)) add(Calendar.DAY_OF_MONTH, 1)
        }
        return endCal.timeInMillis
    }
}
