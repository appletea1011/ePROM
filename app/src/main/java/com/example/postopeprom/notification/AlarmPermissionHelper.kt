package com.example.postopeprom.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object AlarmPermissionHelper {
    fun needsNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return runCatching {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }.getOrDefault(true)
    }

    fun needsExactAlarmPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
            !am.canScheduleExactAlarms()
        }.getOrDefault(true)
    }

    fun needsFullScreenIntentPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return true
            !nm.canUseFullScreenIntent()
        }.getOrDefault(true)
    }

    fun openExactAlarmSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return SettingsActivityLauncher.start(
            context,
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            },
            appDetailsIntent(context)
        )
    }

    fun openFullScreenIntentSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return SettingsActivityLauncher.start(
            context,
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
            },
            appDetailsIntent(context)
        )
    }

    fun canPostNotifications(context: Context): Boolean =
        runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)

    fun needsBatteryOptimizationExemption(context: Context): Boolean =
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
            !pm.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(true)

    /** 병원 소유 연구 기기 전용 — 시스템 확인 대화상자를 띄워 절전 예외를 요청합니다. */
    @SuppressLint("BatteryLife")
    fun requestBatteryOptimizationExemption(context: Context): Boolean =
        SettingsActivityLauncher.start(
            context,
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            },
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            appDetailsIntent(context)
        )

    fun openAppNotificationSettings(context: Context): Boolean =
        SettingsActivityLauncher.start(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            },
            appDetailsIntent(context)
        )

    /** 오프라인 태블릿. 날짜·시간 화면을 못 열면 일반 설정으로 넘깁니다. */
    fun openDateTimeSettings(context: Context): Boolean =
        SettingsActivityLauncher.start(
            context,
            Intent(Settings.ACTION_DATE_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )

    private fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
}
