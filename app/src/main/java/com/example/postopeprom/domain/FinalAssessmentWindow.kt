package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.model.AppConstants

/** 마지막 수술후 시점의 입력 창이 닫혔는지. 연구 중단과는 별개입니다. */
object FinalAssessmentWindow {
    fun hasClosed(surgeryEndEpochMs: Long, nowEpochMs: Long): Boolean {
        val releaseAt = releaseAtEpochMs(surgeryEndEpochMs) ?: return false
        return nowEpochMs >= releaseAt
    }

    /** 마지막 정규 시점(72h) 창이 닫힌 직후. */
    fun releaseAtEpochMs(surgeryEndEpochMs: Long): Long? {
        if (surgeryEndEpochMs <= 0L) return null
        val lastHour = AppConstants.TARGET_HOURS.maxOrNull() ?: return null
        val planned = surgeryEndEpochMs + AppConstants.targetOffsetMillis(lastHour)
        return AppConstants.windowEndInclusiveEpochMs(planned, lastHour) + 1L
    }

    /**
     * 연결 해제 시각. 72h 창이 닫히기 전에는 72h 창 끝입니다.
     * 그 뒤에도 72h를 받지 못해 80h 보충이 남아 있으면 80h 창 끝까지 늦춥니다(2026-11-17).
     * 72h 창 끝에 한 번 깨어나 80h 행을 만들고 이 시각을 다시 계산합니다.
     */
    fun releaseAtEpochMs(
        surgeryEndEpochMs: Long,
        assessments: List<AssessmentEntity>,
        nowEpochMs: Long,
        withdrawn: Boolean
    ): Long? {
        val base = releaseAtEpochMs(surgeryEndEpochMs) ?: return null
        if (nowEpochMs < base) return base
        return QorMakeup.pendingMakeupReleaseAtEpochMs(assessments, surgeryEndEpochMs, withdrawn) ?: base
    }
}
