package com.example.postopeprom.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.postopeprom.R

/** 환자 알람과 같은 비프·안내 음성을 재생합니다. */
class ReminderAlarmPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val stopRunnable = Runnable { stop() }
    private val reminderRunnable = object : Runnable {
        override fun run() {
            playReminderCycle()
        }
    }
    private var mediaPlayer: MediaPlayer? = null
    private var toneGenerator: ToneGenerator? = null
    private var stopAtEpochMs: Long = 0L
    private var running = false
    private var stoppedListener: (() -> Unit)? = null

    val isRunning: Boolean
        get() = running

    fun setOnStopped(listener: (() -> Unit)?) {
        stoppedListener = listener
    }

    fun start() {
        stopInternal(notify = false)
        running = true
        stopAtEpochMs = System.currentTimeMillis() + ALARM_RING_MS
        toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        playReminderCycle()
        handler.postDelayed(stopRunnable, ALARM_RING_MS)
    }

    fun stop() {
        stopInternal(notify = true)
    }

    fun release() {
        stoppedListener = null
        stopInternal(notify = false)
    }

    private fun stopInternal(notify: Boolean) {
        val wasRunning = running
        running = false
        handler.removeCallbacks(stopRunnable)
        handler.removeCallbacks(reminderRunnable)
        toneGenerator?.release()
        toneGenerator = null
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        if (notify && wasRunning) {
            stoppedListener?.invoke()
        }
    }

    private fun playReminderCycle() {
        if (!running || System.currentTimeMillis() >= stopAtEpochMs) {
            stop()
            return
        }
        toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, BEEP_MS)
        handler.postDelayed({ playVoiceFile() }, VOICE_DELAY_MS)
    }

    private fun playVoiceFile() {
        if (!running || System.currentTimeMillis() >= stopAtEpochMs) return
        mediaPlayer?.release()
        val afd = appContext.resources.openRawResourceFd(R.raw.reminder_voice) ?: return
        mediaPlayer = MediaPlayer().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            }
            setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            setOnCompletionListener {
                it.release()
                if (mediaPlayer === it) mediaPlayer = null
                val nextDelay = CYCLE_PAUSE_MS.coerceAtMost(
                    (stopAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                )
                handler.postDelayed(reminderRunnable, nextDelay)
            }
            prepare()
            start()
        }
    }

    companion object {
        const val ALARM_RING_MS = 30_000L
        private const val BEEP_MS = 300
        private const val VOICE_DELAY_MS = 450L
        private const val CYCLE_PAUSE_MS = 1_500L
    }
}
