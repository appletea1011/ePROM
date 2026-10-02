package com.example.postopeprom.notification

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 2026-09-30 연구자 결정: 앱을 켜면 기기 자동 회전을 끄고 세로로 고정합니다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScreenRotationLockTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun portrait_rotation_depends_on_the_panel_natural_orientation() {
        // 태블릿(TB335FC)은 원래 세로 1600x2560, 에뮬레이터는 원래 가로 2560x1600입니다.
        assertEquals(Surface.ROTATION_0, ScreenRotationLock.portraitUserRotation(1600, 2560))
        assertEquals(Surface.ROTATION_90, ScreenRotationLock.portraitUserRotation(2560, 1600))
    }

    @Test fun write_settings_is_declared() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(info.requestedPermissions!!.contains(Manifest.permission.WRITE_SETTINGS))
    }

    @Test fun applies_only_with_permission_and_turns_auto_rotate_off() {
        val resolver = context.contentResolver
        Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 1)

        assertFalse(ScreenRotationLock.apply(context, canWrite = false))
        assertEquals(1, Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION))

        assertTrue(ScreenRotationLock.apply(context, canWrite = true))
        assertEquals(0, Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION))
        assertTrue(ScreenRotationLock.isLockedPortrait(context))
    }
}
