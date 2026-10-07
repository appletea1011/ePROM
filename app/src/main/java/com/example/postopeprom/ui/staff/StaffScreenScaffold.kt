package com.example.postopeprom.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.ui.components.StaffHomeTextButton
import com.example.postopeprom.ui.theme.HospitalBrand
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
        StaffPageHeader(appName = title, screenTitle = subtitle)
        // 2026-10-06 디자인: 오류 띠는 화면 제목 바로 아래, 내용 위에 둡니다.
        if (message.isNotBlank()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp)) {
                MessageBanner(message = message, isError = messageIsError)
            }
        }
        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
            if (fillBody) {
                TabletContentContainer(modifier = Modifier.fillMaxSize()) {
                    content()
                    if (backToHub != null) {
                        StaffHomeTextButton(onClick = backToHub)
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
                        if (backToHub != null) {
                            StaffHomeTextButton(onClick = backToHub)
                        }
                    }
                }
            }
        }
    }
}

/** 직원 화면 머리말: 작은 남색 앱 이름 위에 큰 화면 제목(2026-10-06 디자인). */
@Composable
fun StaffPageHeader(appName: String, screenTitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 40.dp, top = 28.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(appName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.Blue)
        Text(
            screenTitle,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Bold,
            color = HospitalBrand.TextStrong
        )
    }
}

/**
 * `UiState.message`는 실패·입력 확인 요청 전용입니다. 성공·안내는 snackbar/toast로 보냅니다.
 * 예전에는 문구 키워드로 추측해 "선택해 주세요"·"저장하지 못했습니다" 같은 실패가 안내색으로 보였습니다.
 */
fun staffMessageLooksLikeError(message: String): Boolean = message.isNotBlank()
