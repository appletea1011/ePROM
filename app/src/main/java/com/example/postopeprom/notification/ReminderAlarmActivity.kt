package com.example.postopeprom.notification

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.postopeprom.data.model.AppConstants

class ReminderAlarmActivity : Activity() {
    private var player: ReminderAlarmPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        setContentView(buildContent())
        player = ReminderAlarmPlayer(this).also { it.start() }
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun buildContent(): LinearLayout {
        val studyId = intent.getStringExtra(AssessmentReminderReceiver.EXTRA_STUDY_ID).orEmpty()
        val targetHour = intent.getIntExtra(AssessmentReminderReceiver.EXTRA_TARGET_HOUR, -1)
        val title = TextView(this).apply {
            text = "PROM 입력 알림"
            textSize = 30f
            setTextColor(ContextCompat.getColor(this@ReminderAlarmActivity, android.R.color.black))
            gravity = Gravity.CENTER
        }
        val message = TextView(this).apply {
            text = buildString {
                append("${AppConstants.timepointLabel(targetHour)} 설문 입력이 필요합니다.")
                if (studyId.isNotBlank()) append("\nStudy ID: $studyId")
            }
            textSize = 22f
            setTextColor(ContextCompat.getColor(this@ReminderAlarmActivity, android.R.color.black))
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 28)
        }
        val button = Button(this).apply {
            text = "확인"
            textSize = 22f
            setOnClickListener {
                player?.stop()
                finish()
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(ContextCompat.getColor(this@ReminderAlarmActivity, android.R.color.white))
            addView(title, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(message, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(button, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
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
