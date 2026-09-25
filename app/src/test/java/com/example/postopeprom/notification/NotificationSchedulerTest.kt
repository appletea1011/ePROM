package com.example.postopeprom.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationSchedulerTest {
    @Test fun successful_exact_schedule_reports_success() {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(NotificationScheduler(context).scheduleAssessmentReminderAt("ePROM-001", 4, 0, 100_000))
        val alarm = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .scheduledAlarms.single()
        assertEquals(100_000L, alarm.triggerAtTime)
    }

    @Test
    @Config(shadows = [DeniedExactAlarms::class])
    fun permission_race_returns_failure_without_inexact_fallback() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(NotificationScheduler(context).scheduleAssessmentReminderAt("ePROM-001", 4, 0, 100_000))
        assertTrue(shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms.isEmpty())
    }

    @Implements(AlarmManager::class)
    class DeniedExactAlarms : ShadowAlarmManager() {
        @Implementation override fun setAlarmClock(info: AlarmManager.AlarmClockInfo, operation: PendingIntent) {
            throw SecurityException("permission revoked")
        }
        @Implementation override fun setExactAndAllowWhileIdle(type: Int, triggerAtMillis: Long, operation: PendingIntent) {
            throw SecurityException("permission revoked")
        }
    }
}
