package com.example.postopeprom.notification

import android.content.Intent
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 수신기 코드가 확인하는 action이 매니페스트에도 같은 문자열로 등록돼 있어야 실제로 호출됩니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManifestReceiverRegistrationTest {
    private fun receiversFor(action: String): List<String> =
        RuntimeEnvironment.getApplication().packageManager
            .queryBroadcastReceivers(
                Intent(action).setPackage(RuntimeEnvironment.getApplication().packageName),
                0
            )
            .map { it.activityInfo.name }

    @Test fun clock_change_receiver_gets_the_real_system_broadcasts() {
        for (action in listOf(
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED
        )) {
            assertTrue(action, ClockChangeReceiver::class.java.name in receiversFor(action))
        }
    }

    /** 2026-09-29 연구자 결정: 태블릿은 세로 고정. 가로에서는 설문 문항이 버튼 뒤로 잘립니다. */
    @Test fun every_activity_is_locked_to_portrait() {
        val app = RuntimeEnvironment.getApplication()
        for (activity in listOf(com.example.postopeprom.MainActivity::class.java, ReminderAlarmActivity::class.java)) {
            val info = app.packageManager.getActivityInfo(android.content.ComponentName(app, activity), 0)
            assertTrue(
                activity.simpleName,
                info.screenOrientation == android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            )
        }
    }

    @Test fun boot_receiver_gets_boot_and_update_broadcasts() {
        for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) {
            assertTrue(action, BootReminderReceiver::class.java.name in receiversFor(action))
        }
    }
}
