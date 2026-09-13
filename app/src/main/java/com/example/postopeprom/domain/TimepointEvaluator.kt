package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import java.util.concurrent.TimeUnit

data class TimepointEvaluation(
    val status: AssessmentStatus,
    val isLate: Boolean,
    val isEditable: Boolean
)

class TimepointEvaluator {
    fun evaluate(
        nowEpochMs: Long,
        plannedTimeEpochMs: Long,
        targetHour: Int,
        completedAtEpochMs: Long?,
        firstSubmittedAtEpochMs: Long?
    ): TimepointEvaluation {
        val editWindowMs = TimeUnit.MINUTES.toMillis(AppConstants.EDIT_WINDOW_MINUTES)
        val activeStart = AppConstants.windowStartEpochMs(plannedTimeEpochMs, targetHour)
        val activeEndInclusive = AppConstants.windowEndInclusiveEpochMs(plannedTimeEpochMs, targetHour)

        if (completedAtEpochMs != null) {
            val isLate = completedAtEpochMs > activeEndInclusive
            val isEditable = firstSubmittedAtEpochMs != null && nowEpochMs <= firstSubmittedAtEpochMs + editWindowMs
            return TimepointEvaluation(
                status = AssessmentStatus.COMPLETED,
                isLate = isLate,
                isEditable = isEditable
            )
        }

        return when {
            nowEpochMs < activeStart ->
                TimepointEvaluation(AssessmentStatus.PENDING, isLate = false, isEditable = false)
            nowEpochMs <= activeEndInclusive ->
                TimepointEvaluation(AssessmentStatus.ACTIVE, isLate = false, isEditable = true)
            else ->
                TimepointEvaluation(AssessmentStatus.MISSED, isLate = true, isEditable = false)
        }
    }
}
