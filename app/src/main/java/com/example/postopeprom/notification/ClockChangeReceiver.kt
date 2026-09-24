package com.example.postopeprom.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread

/** 시각·시간대가 바뀌면 저장된 T0는 그대로 두고 알람만 다시 잡습니다. */
class ClockChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_DATE_CHANGED
        ) {
            return
        }
        val pending = goAsync()
        thread(name = "eprom-clock-change") {
            try {
                runBlocking(Dispatchers.IO) {
                    PatientReminderSynchronizer(context.applicationContext).syncLockedPatient()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
