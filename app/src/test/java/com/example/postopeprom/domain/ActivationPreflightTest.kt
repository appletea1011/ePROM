package com.example.postopeprom.domain

import com.example.postopeprom.data.export.ExportSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

class ActivationPreflightTest {
    @Test
    fun missing_notification_permission_blocks_activation() {
        val live = ActivationReadiness.allGranted.copy(notificationsGranted = false)
        val gate = confirmedGate()
        assertFalse(gate.canActivate(live))
        assertEquals(
            ActivationPreflight.LABEL_NOTIFICATIONS,
            ActivationPreflight.hardBlocks(live).single().label
        )
    }

    @Test
    fun missing_exact_alarm_blocks_activation() {
        val live = ActivationReadiness.allGranted.copy(exactAlarmGranted = false)
        assertFalse(confirmedGate().canActivate(live))
        assertTrue(
            ActivationPreflight.hardBlocks(live).any {
                it.setting == PreflightSetting.EXACT_ALARM
            }
        )
    }

    @Test
    fun settings_return_asks_for_a_fresh_read() {
        val gate = ActivationPreflightGate()
        assertFalse(gate.onResume())
        gate.markLeavingForSettings()
        assertTrue(gate.onResume())
        assertFalse(gate.onResume())
    }

    @Test
    fun fullscreen_warning_alone_can_continue() {
        val live = ActivationReadiness.allGranted.copy(fullScreenGranted = false)
        assertTrue(ActivationPreflight.hardBlocks(live).isEmpty())
        assertEquals(
            ActivationPreflight.LABEL_FULL_SCREEN,
            ActivationPreflight.softWarnings(live).single().label
        )
        assertTrue(confirmedGate().canActivate(live))
    }

    @Test
    fun battery_warning_alone_can_continue() {
        val live = ActivationReadiness.allGranted.copy(batteryExemptionGranted = false)
        assertTrue(ActivationPreflight.softWarnings(live).any { it.setting == PreflightSetting.BATTERY })
        assertTrue(confirmedGate().canActivate(live))
    }

    @Test
    fun clock_text_shows_seconds_and_five_minute_guidance() {
        val formatted = ActivationPreflight.formatLocalClock(
            LocalDateTime.of(2026, 9, 22, 8, 15, 7)
        )
        assertTrue(formatted.contains("08:15:07"))
        assertTrue(ActivationPreflight.CLOCK_GUIDANCE.contains("병원 표준시와 비교하세요."))
        assertTrue(ActivationPreflight.CLOCK_GUIDANCE.contains("차이가 5분 이상이면"))
        assertFalse(ActivationPreflight.CLOCK_GUIDANCE.contains("자동"))
        assertFalse(ActivationPreflight.CLOCK_CONFIRM_LABEL.contains("자동"))
    }

    @Test
    fun clock_confirmation_is_required() {
        val gate = ActivationPreflightGate()
        assertFalse(gate.canActivate(ActivationReadiness.allGranted))
        gate.setClockConfirmed(true)
        assertTrue(gate.canActivate(ActivationReadiness.allGranted))
    }

    @Test
    fun returning_from_settings_clears_clock_confirmation() {
        val gate = confirmedGate()
        gate.markLeavingForSettings()
        assertTrue(gate.onResume())
        assertFalse(gate.clockConfirmed)
        assertFalse(gate.canActivate(ActivationReadiness.allGranted))
    }

    @Test
    fun final_check_uses_the_live_permission_snapshot() {
        val gate = confirmedGate()
        assertTrue(gate.canActivate(ActivationReadiness.allGranted))
        val revoked = ActivationReadiness.allGranted.copy(notificationsGranted = false)
        assertFalse(gate.canActivate(revoked))
    }

    @Test
    fun passed_preflight_is_the_only_extra_gate_before_existing_activation() {
        val gate = confirmedGate()
        assertTrue(gate.canActivate(ActivationReadiness.allGranted))
        assertEquals(20, ExportSchema.VERSION)
        val database = repoFile(
            "app/src/main/java/com/example/postopeprom/data/local/AppDatabase.kt"
        ).readText(Charsets.UTF_8)
        // 2026-11-16 쓴 Study ID 기록 표 추가로 22 (가산 마이그레이션)
        assertTrue(database.contains("version = 22"))
    }

    @Test
    fun manifest_has_no_internet_permission() {
        val manifest = repoFile("app/src/main/AndroidManifest.xml").readText(Charsets.UTF_8)
        assertFalse(manifest.contains("android.permission.INTERNET"))
        val preflight = repoFile(
            "app/src/main/java/com/example/postopeprom/domain/ActivationPreflight.kt"
        ).readText(Charsets.UTF_8)
        assertFalse(preflight.contains("NTP", ignoreCase = true))
        assertFalse(preflight.contains("오차 5분 미만 자동"))
    }

    private fun confirmedGate(): ActivationPreflightGate =
        ActivationPreflightGate().also { it.setClockConfirmed(true) }

    private fun repoFile(relative: String): File {
        val cwd = File(System.getProperty("user.dir")!!)
        val root = when {
            File(cwd, "app").isDirectory -> cwd
            File(cwd.parentFile, "app").isDirectory -> cwd.parentFile
            else -> cwd
        }
        return File(root, relative)
    }
}
