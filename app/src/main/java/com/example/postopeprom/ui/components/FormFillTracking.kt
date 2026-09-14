package com.example.postopeprom.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.postopeprom.domain.FormActiveFillClock

@Composable
fun rememberFormActiveFillClock(key: Any): FormActiveFillClock {
    val clock = remember(key) { FormActiveFillClock() }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, clock) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                clock.pause()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            clock.pause()
            owner.lifecycle.removeObserver(observer)
        }
    }
    return clock
}

fun Modifier.detectActiveFill(
    clock: FormActiveFillClock,
    onInteraction: () -> Unit = {}
): Modifier =
    pointerInput(clock, onInteraction) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.pressed || it.previousPressed }) {
                    clock.onInteraction()
                    onInteraction()
                }
            }
        }
    }
