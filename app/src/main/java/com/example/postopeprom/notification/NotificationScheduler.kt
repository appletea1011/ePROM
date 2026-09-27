package com.example.postopeprom.notification

import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.content.Context
import android.os.Build

class NotificationScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * 요청된 시각 그대로 예약합니다. 방해금지 시간 억제는
     * 발화 시점에 [AssessmentReminderReceiver]에서 판정합니다.
     */
    fun scheduleAssessmentReminderAt(
        studyId: String,
        targetHour: Int,
        optionIndex: Int,
        triggerAtEpochMs: Long
    ): Boolean {
        val showPi = ReminderAlarmIntents.alarmActivityPendingIntent(
            context, studyId, targetHour, optionIndex
        )
        val broadcastPi = ReminderAlarmIntents.broadcastPendingIntent(
            context, studyId, targetHour, optionIndex, triggerAtEpochMs
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                alarmManager.setAlarmClock(AlarmClockInfo(triggerAtEpochMs, showPi), broadcastPi)
                return true
            } catch (_: SecurityException) {
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    broadcastPi
                )
            } catch (_: SecurityException) {
                return false
            }
        } else {
            @Suppress("DEPRECATION")
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, broadcastPi)
        }
        return true
    }

    fun cancelAssessmentReminder(studyId: String, targetHour: Int, optionIndex: Int) {
        alarmManager.cancel(
            ReminderAlarmIntents.broadcastPendingIntent(context, studyId, targetHour, optionIndex)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                alarmManager.cancel(
                    ReminderAlarmIntents.alarmActivityPendingIntent(
                        context, studyId, targetHour, optionIndex
                    )
                )
            } catch (_: SecurityException) {
            }
        }
    }

    /** 설문 알림과 별개인 무음 연결 해제. 전체화면이나 알람 시계 UI를 만들지 않습니다. */
    fun schedulePatientSessionExpiry(studyId: String, lastHour: Int, triggerAtEpochMs: Long): Boolean {
        val pendingIntent = ReminderAlarmIntents.broadcastPendingIntent(
            context, studyId, lastHour, SESSION_EXPIRED_OPTION_INDEX, triggerAtEpochMs
        )
        return try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pendingIntent)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelAllRemindersForStudy(studyId: String, targetHours: List<Int>) {
        targetHours.forEach { h ->
            repeat(MAX_REMINDER_OPTIONS) { opt ->
                cancelAssessmentReminder(studyId, h, opt)
            }
            cancelAssessmentReminder(studyId, h, REPEAT_CHAIN_OPTION_INDEX)
            cancelAssessmentReminder(studyId, h, FINAL_REMINDER_OPTION_INDEX)
            cancelAssessmentReminder(studyId, h, WINDOW_EXPIRED_OPTION_INDEX)
            cancelAssessmentReminder(studyId, h, SESSION_EXPIRED_OPTION_INDEX)
        }
    }

    fun cancelAllReminderOptionsForHour(studyId: String, targetHour: Int) {
        // 제출·거절로 한 시점 알림을 취소해도 전체 일정 종료 콜백은 유지합니다.
        repeat(MAX_REMINDER_OPTIONS) { opt ->
            cancelAssessmentReminder(studyId, targetHour, opt)
        }
        cancelAssessmentReminder(studyId, targetHour, REPEAT_CHAIN_OPTION_INDEX)
        cancelAssessmentReminder(studyId, targetHour, FINAL_REMINDER_OPTION_INDEX)
        cancelAssessmentReminder(studyId, targetHour, WINDOW_EXPIRED_OPTION_INDEX)
    }

    companion object {
        const val FINAL_REMINDER_OPTION_INDEX = 100
        const val REPEAT_CHAIN_OPTION_INDEX = 101
        const val WINDOW_EXPIRED_OPTION_INDEX = 102
        const val SESSION_EXPIRED_OPTION_INDEX = 103
        private const val MAX_REMINDER_OPTIONS = 12
    }
}
