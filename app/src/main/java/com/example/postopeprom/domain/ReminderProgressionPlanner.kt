package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants

data class PlannedReminder(
    val targetHour: Int,
    val optionIndex: Int,
    val triggerAtEpochMs: Long,
    val kind: PlannedReminderKind
)

enum class PlannedReminderKind {
    Initial,
    Repeat,
    Final,
    WindowExpired
}

data class ReminderPlan(
    val alarms: List<PlannedReminder>
)

/**
 * Registers current or next assessment reminders and a window-expiry
 * callback so N+1 is scheduled without an activity resume.
 */
object ReminderProgressionPlanner {
    const val WINDOW_EXPIRED_OPTION_INDEX = 102

    fun plan(
        nowEpochMs: Long,
        assessments: List<AssessmentSnapshot>,
        slotIndexForHour: (Int) -> Int
    ): ReminderPlan {
        val writable = AssessmentProgression.pickWritable(assessments, nowEpochMs)
        val nextPending = AssessmentProgression.findNextPending(assessments, nowEpochMs)
        val target = writable ?: nextPending ?: return ReminderPlan(emptyList())
        return ReminderPlan(alarmsFor(nowEpochMs, target, slotIndexForHour(target.targetHour)))
    }

    fun alarmsFor(
        nowEpochMs: Long,
        assessment: AssessmentSnapshot,
        slotIndex: Int
    ): List<PlannedReminder> {
        if (assessment.patientFinalized) return emptyList()
        val planned = assessment.plannedTimeEpochMs
        val hour = assessment.targetHour
        val windowEnd = AppConstants.windowEndInclusiveEpochMs(planned, hour)
        val first = AppConstants.reminderOptionTriggerEpochMs(planned, hour, slotIndex)
        val out = mutableListOf<PlannedReminder>()

        if (nowEpochMs <= windowEnd) {
            when {
                first > nowEpochMs -> out += PlannedReminder(
                    targetHour = hour,
                    optionIndex = slotIndex,
                    triggerAtEpochMs = first,
                    kind = PlannedReminderKind.Initial
                )
                else -> {
                    val repeat = AppConstants.nextRepeatReminderEpochMs(first, nowEpochMs, windowEnd)
                    if (repeat != null) {
                        out += PlannedReminder(
                            targetHour = hour,
                            optionIndex = REPEAT_CHAIN_OPTION_INDEX,
                            triggerAtEpochMs = repeat,
                            kind = PlannedReminderKind.Repeat
                        )
                    }
                }
            }
            val finalReminder = AppConstants.finalReminderEpochMs(planned, hour)
            if (finalReminder > nowEpochMs) {
                out += PlannedReminder(
                    targetHour = hour,
                    optionIndex = FINAL_REMINDER_OPTION_INDEX,
                    triggerAtEpochMs = finalReminder,
                    kind = PlannedReminderKind.Final
                )
            }
            out += PlannedReminder(
                targetHour = hour,
                optionIndex = WINDOW_EXPIRED_OPTION_INDEX,
                triggerAtEpochMs = windowEnd + 1L,
                kind = PlannedReminderKind.WindowExpired
            )
        }
        return out
    }

    const val FINAL_REMINDER_OPTION_INDEX = 100
    const val REPEAT_CHAIN_OPTION_INDEX = 101
}
