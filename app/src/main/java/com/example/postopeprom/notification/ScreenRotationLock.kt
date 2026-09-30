package com.example.postopeprom.notification

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.provider.Settings
import android.view.Display
import android.view.Surface

/**
 * 앱을 켤 때 기기 자동 회전을 끄고 세로로 고정합니다(2026-09-30 연구자 결정).
 * 앱 화면은 매니페스트에서 이미 세로이지만, 기기 설정까지 고정해 알람·설정 화면을 오가도 돌아가지 않게 합니다.
 * 「시스템 설정 수정」 특별 권한이 있어야 하며, 없으면 아무것도 바꾸지 않습니다(기기 설정 탭에서 허용).
 */
object ScreenRotationLock {
    /** 패널의 원래 방향이 세로면 0, 원래 가로(에뮬레이터 등)면 90도가 세로입니다. */
    fun portraitUserRotation(naturalWidth: Int, naturalHeight: Int): Int =
        if (naturalWidth <= naturalHeight) Surface.ROTATION_0 else Surface.ROTATION_90

    fun canApply(context: Context): Boolean = Settings.System.canWrite(context)

    fun apply(context: Context, canWrite: Boolean = canApply(context)): Boolean {
        if (!canWrite) return false
        return try {
            val resolver = context.contentResolver
            Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0)
            Settings.System.putInt(resolver, Settings.System.USER_ROTATION, portraitRotation(context))
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun isLockedPortrait(context: Context): Boolean {
        val resolver = context.contentResolver
        val auto = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 1)
        val user = Settings.System.getInt(resolver, Settings.System.USER_ROTATION, -1)
        return auto == 0 && user == portraitRotation(context)
    }

    fun openPermissionSettings(context: Context): Boolean =
        SettingsActivityLauncher.start(
            context,
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            },
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        )

    private fun portraitRotation(context: Context): Int {
        val mode = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
            ?.mode
            ?: return Surface.ROTATION_0
        return portraitUserRotation(mode.physicalWidth, mode.physicalHeight)
    }
}
