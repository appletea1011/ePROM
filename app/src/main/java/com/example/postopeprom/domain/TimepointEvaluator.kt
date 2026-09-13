package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus

/**
 * 시점 상태를 계산합니다.
 *
 * P2-1: 제출 확정(final submission)은 수정·재제출할 수 없습니다. 과거의 10분
 * 수정창(EDIT_WINDOW_MINUTES / isEditable)은 현재 제품 규칙이 아니어서 제거했습니다.
 * 입력 가능 여부는 window 내 ACTIVE 상태와 patientFinalized로만 결정됩니다.
 */
data class TimepointEvaluation(
    val status: AssessmentStatus,
    val isLate: Boolean
)

class TimepointEvaluator {
    fun evaluate(
        nowEpochMs: Long,
        plannedTimeEpochMs: Long,
        targetHour: Int,
        completedAtEpochMs: Long?,
        firstSubmittedAtEpochMs: Long?
    ): TimepointEvaluation {
        val activeStart = AppConstants.windowStartEpochMs(plannedTimeEpochMs, targetHour)
        val activeEndInclusive = AppConstants.windowEndInclusiveEpochMs(plannedTimeEpochMs, targetHour)

        if (completedAtEpochMs != null) {
            val isLate = completedAtEpochMs > activeEndInclusive
            return TimepointEvaluation(status = AssessmentStatus.COMPLETED, isLate = isLate)
        }

        return when {
            nowEpochMs < activeStart ->
                TimepointEvaluation(AssessmentStatus.PENDING, isLate = false)
            nowEpochMs <= activeEndInclusive ->
                TimepointEvaluation(AssessmentStatus.ACTIVE, isLate = false)
            else ->
                TimepointEvaluation(AssessmentStatus.MISSED, isLate = true)
        }
    }
}
