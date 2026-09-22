package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants

/** 마지막 수술후 시점의 입력 창이 닫혔는지. 연구 중단과는 별개입니다. */
object FinalAssessmentWindow {
    fun hasClosed(surgeryEndEpochMs: Long, nowEpochMs: Long): Boolean {
        if (surgeryEndEpochMs <= 0L) return false
        val lastHour = AppConstants.TARGET_HOURS.maxOrNull() ?: return false
        val planned = surgeryEndEpochMs + AppConstants.targetOffsetMillis(lastHour)
        return nowEpochMs > AppConstants.windowEndInclusiveEpochMs(planned, lastHour)
    }
}
