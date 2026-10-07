package com.example.postopeprom.notification

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import com.example.postopeprom.ui.patient.PromAlarmContent
import com.example.postopeprom.ui.theme.PostOpTheme

class ReminderAlarmActivity : ComponentActivity() {
    private var player: ReminderAlarmPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        val studyId = intent.getStringExtra(AssessmentReminderReceiver.EXTRA_STUDY_ID).orEmpty()
        val targetHour = intent.getIntExtra(AssessmentReminderReceiver.EXTRA_TARGET_HOUR, -1)
        // 2026-10-06 디자인: 화면 점검과 같은 Compose 알람 화면을 씁니다.
        setContent {
            PostOpTheme {
                PromAlarmContent(
                    targetHour = targetHour,
                    extraLine = studyId.takeIf { it.isNotBlank() }?.let { "Study ID: $it" },
                    onConfirm = {
                        player?.stop()
                        finish()
                    }
                )
            }
        }
        player = ReminderAlarmPlayer(this).also { it.start() }
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }
}
