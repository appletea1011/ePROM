package com.example.postopeprom.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.ui.components.PatientAppHeader
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.TabletContentContainer

@Composable
fun StaffScreenScaffold(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onBackToHub: (() -> Unit)? = null,
    fillBody: Boolean = false,
    message: String = "",
    messageIsError: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val scroll = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val backToHub = if (LocalStaffTour.current?.session != null) null else onBackToHub
    DisposableEffect(lifecycleOwner, focusManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                focusManager.clearFocus(force = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        PatientAppHeader(title = title, subtitle = subtitle)
        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
            if (fillBody) {
                TabletContentContainer(modifier = Modifier.fillMaxSize()) {
                    content()
                    if (message.isNotBlank()) {
                        MessageBanner(message = message, isError = messageIsError)
                    }
                    if (backToHub != null) {
                        SecondaryOutlineButton(
                            text = "직원 홈",
                            onClick = backToHub,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                ) {
                    TabletContentContainer {
                        content()
                        if (message.isNotBlank()) {
                            MessageBanner(message = message, isError = messageIsError)
                        }
                        if (backToHub != null) {
                            SecondaryOutlineButton(
                                text = "직원 홈",
                                onClick = backToHub,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * `UiState.message`는 실패·입력 확인 요청 전용입니다. 성공·안내는 snackbar/toast로 보냅니다.
 * 예전에는 문구 키워드로 추측해 "선택해 주세요"·"저장하지 못했습니다" 같은 실패가 안내색으로 보였습니다.
 */
fun staffMessageLooksLikeError(message: String): Boolean = message.isNotBlank()
