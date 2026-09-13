package com.example.postopeprom.ui

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.ReminderSlotOptions

fun buildPatientWaitAlarmOptions(
    plannedTimeEpochMs: Long,
    targetHour: Int,
    preferredIndex: Int,
    isDndEnabled: Boolean,
    dndStartMinuteOfDay: Int,
    dndEndMinuteOfDay: Int,
    formatLabel: (Long) -> String
): Pair<Int, List<PatientWaitAlarmOptionUi>> {
    val count = AppConstants.reminderOptionCount(targetHour).coerceAtLeast(1)
    fun blocked(idx: Int): Boolean {
        val trigger = AppConstants.reminderOptionTriggerEpochMs(
            plannedTimeEpochMs,
            targetHour,
            idx
        )
        return ReminderSlotOptions.isBlockedByDnd(
            triggerEpochMs = trigger,
            isDndEnabled = isDndEnabled,
            dndStartMinuteOfDay = dndStartMinuteOfDay,
            dndEndMinuteOfDay = dndEndMinuteOfDay
        )
    }
    val selected = ReminderSlotOptions.coerceSelectableIndex(preferredIndex, count, ::blocked)
    val options = (0 until count).map { idx ->
        val trigger = AppConstants.reminderOptionTriggerEpochMs(
            plannedTimeEpochMs,
            targetHour,
            idx
        )
        PatientWaitAlarmOptionUi(
            optionIndex = idx,
            label = formatLabel(trigger),
            isSelected = idx == selected,
            blockedByDnd = blocked(idx)
        )
    }
    return selected to options
}
