package com.example.postopeprom.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

internal object ReminderAlarmIntents {
    fun alarmActivityIntent(
        context: Context,
        studyId: String,
        targetHour: Int
    ): Intent = Intent(context, ReminderAlarmActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(AssessmentReminderReceiver.EXTRA_STUDY_ID, studyId)
        putExtra(AssessmentReminderReceiver.EXTRA_TARGET_HOUR, targetHour)
    }

    fun alarmActivityPendingIntent(
        context: Context,
        studyId: String,
        targetHour: Int,
        optionIndex: Int
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode(studyId, targetHour, optionIndex) + 1_500_000,
        alarmActivityIntent(context, studyId, targetHour),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun broadcastPendingIntent(
        context: Context,
        studyId: String,
        targetHour: Int,
        optionIndex: Int,
        triggerAtEpochMs: Long? = null
    ): PendingIntent {
        val intent = Intent(context, AssessmentReminderReceiver::class.java).apply {
            putExtra(AssessmentReminderReceiver.EXTRA_STUDY_ID, studyId)
            putExtra(AssessmentReminderReceiver.EXTRA_TARGET_HOUR, targetHour)
            putExtra(AssessmentReminderReceiver.EXTRA_OPTION_INDEX, optionIndex)
            // 이벤트 로그용 예약 시각. 취소 경로에서는 생략(매칭에 영향 없음).
            if (triggerAtEpochMs != null) {
                putExtra(AssessmentReminderReceiver.EXTRA_TRIGGER_AT, triggerAtEpochMs)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(studyId, targetHour, optionIndex),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCode(studyId: String, targetHour: Int, optionIndex: Int): Int =
        "$studyId-$targetHour-$optionIndex".hashCode()
}
