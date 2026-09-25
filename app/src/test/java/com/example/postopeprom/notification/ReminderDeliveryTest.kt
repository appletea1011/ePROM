package com.example.postopeprom.notification

import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderDeliveryTest {
    @Test fun disabled_notifications_and_failed_activity_report_failure_and_allow_retry() {
        val app = RuntimeEnvironment.getApplication()
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val context = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent) { throw SecurityException("activity blocked") }
        }
        shadowOf(manager).setNotificationsEnabled(false)
        assertEquals(AlarmPresentation.Failed, ReminderDelivery.showAlarm(context, "failed", 4, 0, 100_000))
        shadowOf(manager).setNotificationsEnabled(true)
        assertEquals(AlarmPresentation.Shown, ReminderDelivery.showAlarm(context, "failed", 4, 0, 100_001))
        assertEquals(AlarmPresentation.SkippedDuplicate, ReminderDelivery.showAlarm(context, "failed", 4, 1, 100_002))
    }

    @Test fun clock_rollback_does_not_suppress_later_alarms() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(AlarmPresentation.Shown, ReminderDelivery.showAlarm(context, "clock", 4, 0, 100_000))
        SystemClock.sleep(11_000)
        assertEquals(AlarmPresentation.Shown, ReminderDelivery.showAlarm(context, "clock", 4, 1, 50_000))
    }
}
