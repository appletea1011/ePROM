package com.example.postopeprom.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.postopeprom.data.model.AppConstants

enum class AlarmPresentation { Shown, SkippedDuplicate, Failed }

object ReminderDelivery {
    private const val WAKE_LOCK_TAG = "postopeprom:reminder"
    private const val WAKE_LOCK_MS = 60_000L

    /**
     * 같은 평가의 알람 두 개(예: 슬롯+최종)가 방해금지 종료로 같은 시각에
     * 재예약돼 동시에 발화하는 경우를 흡수하는 짧은 중복 방지 창.
     * 정상 반복 간격(디버그 1분)보다 충분히 짧아야 합니다.
     */
    private const val DEDUPE_WINDOW_MS = 10_000L
    private val lastShownAt = HashMap<String, Long>()

    /** 같은 (studyId, targetHour) 알람이 방금 표시되지 않았으면 표시 시각을 기록하고 true. */
    @Synchronized
    private fun tryMarkShown(studyId: String, targetHour: Int, nowMs: Long): Boolean {
        val key = "$studyId-$targetHour"
        val last = lastShownAt[key]
        if (last != null && nowMs - last < DEDUPE_WINDOW_MS) return false
        lastShownAt[key] = nowMs
        return true
    }

    /** 표시에 실패했을 때 [tryMarkShown] 기록을 되돌려, 곧 이어지는 재시도가 막히지 않게 합니다. */
    @Synchronized
    private fun unmarkShown(studyId: String, targetHour: Int, markedMs: Long) {
        val key = "$studyId-$targetHour"
        if (lastShownAt[key] == markedMs) {
            lastShownAt.remove(key)
        }
    }

    fun acquireWakeLock(context: Context): PowerManager.WakeLock? {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        return pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_MS)
        }
    }

    fun releaseWakeLock(wakeLock: PowerManager.WakeLock?) {
        if (wakeLock?.isHeld == true) {
            wakeLock.release()
        }
    }

    /** 실제로 표시했으면 Shown. 직전 중복은 SkippedDuplicate. 알림·화면 모두 실패하면 Failed */
    fun showAlarm(
        context: Context,
        studyId: String,
        targetHour: Int,
        optionIndex: Int,
        firedAtEpochMs: Long
    ): AlarmPresentation {
        // 중복 억제는 날짜·시각 변경에 영향을 받지 않는 경과 시계로 계산합니다.
        val markedMs = SystemClock.elapsedRealtime()
        if (!tryMarkShown(studyId, targetHour, markedMs)) return AlarmPresentation.SkippedDuplicate
        ensureAlarmChannel(context)
        val alarmPi = ReminderAlarmIntents.alarmActivityPendingIntent(
            context, studyId, targetHour, optionIndex
        )
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val notification = NotificationCompat.Builder(context, AssessmentReminderReceiver.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("PROM 입력 알림")
            .setContentText("${AppConstants.timepointLabel(targetHour)} 설문 입력이 필요합니다.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(alarmSound, AudioManager.STREAM_ALARM)
            .setVibrate(longArrayOf(0, 500, 250, 500, 250, 500))
            .setContentIntent(alarmPi)
            .setFullScreenIntent(alarmPi, true)
            .setAutoCancel(true)
            .build()
        var notified = false
        try {
            val manager = NotificationManagerCompat.from(context)
            val channelEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .getNotificationChannel(AssessmentReminderReceiver.CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
            if (manager.areNotificationsEnabled() && channelEnabled) {
                manager.notify(notificationId(studyId, targetHour, firedAtEpochMs), notification)
                notified = true
            }
        } catch (_: SecurityException) {
        }
        var activityShown = false
        try {
            context.startActivity(
                ReminderAlarmIntents.alarmActivityIntent(context, studyId, targetHour)
            )
            activityShown = true
        } catch (_: Exception) {
        }
        if (!notified && !activityShown) {
            unmarkShown(studyId, targetHour, markedMs)
            return AlarmPresentation.Failed
        }
        return AlarmPresentation.Shown
    }

    private fun notificationId(studyId: String, targetHour: Int, firedAtEpochMs: Long): Int =
        "$studyId-$targetHour-$firedAtEpochMs".hashCode()

    private fun ensureAlarmChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build()
        val ch = NotificationChannel(
            AssessmentReminderReceiver.CHANNEL_ID,
            "수술 후 PROM 알림",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "수술 후 PROM 설문 알림"
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setSound(alarmSound, attrs)
        }
        mgr.createNotificationChannel(ch)
    }
}
