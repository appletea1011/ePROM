package com.example.postopeprom.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread

class BootReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pendingResult = goAsync()
        thread(name = "eprom-boot-reminder") {
            try {
                runBlocking(Dispatchers.IO) {
                    PatientReminderSynchronizer(context.applicationContext).syncLockedPatient()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
