package com.example.postopeprom.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.postopeprom.domain.QuestionnaireTelemetry
import com.example.postopeprom.domain.QuestionnaireTelemetryState
import kotlinx.coroutines.delay

class QuestionnaireTelemetryHolder {
    var state: QuestionnaireTelemetryState = QuestionnaireTelemetryState()
        private set

    fun restore(openEpochMs: Long?, firstResponseEpochMs: Long?) {
        state = QuestionnaireTelemetry.restore(openEpochMs, firstResponseEpochMs)
    }

    fun open(nowMs: Long = System.currentTimeMillis()) {
        state = QuestionnaireTelemetry.onOpen(state, nowMs)
    }

    fun interaction(isFirstAnswer: Boolean, nowMs: Long = System.currentTimeMillis()) {
        state = QuestionnaireTelemetry.onInteraction(state, nowMs, isFirstAnswer)
    }

    fun screenOff(nowMs: Long = System.currentTimeMillis()) {
        state = QuestionnaireTelemetry.onScreenOff(state, nowMs)
    }

    fun idleCheck(nowMs: Long = System.currentTimeMillis()) {
        state = QuestionnaireTelemetry.onIdleCheck(state, nowMs)
    }

    fun submit(nowMs: Long = System.currentTimeMillis()): QuestionnaireTelemetryState {
        state = QuestionnaireTelemetry.onSubmit(state, nowMs)
        return state
    }
}

@Composable
fun rememberQuestionnaireTelemetryHolder(key: Any): QuestionnaireTelemetryHolder {
    val holder = remember(key) { QuestionnaireTelemetryHolder() }
    val context = LocalContext.current
    LaunchedEffect(holder) {
        while (true) {
            delay(1_000L)
            holder.idleCheck()
        }
    }
    DisposableEffect(context, holder) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    holder.screenOff()
                }
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return holder
}
