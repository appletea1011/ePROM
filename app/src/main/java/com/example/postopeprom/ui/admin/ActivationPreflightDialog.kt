package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.ActivationPreflight
import com.example.postopeprom.domain.ActivationReadiness
import com.example.postopeprom.domain.PreflightGap
import com.example.postopeprom.domain.PreflightSetting
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@Composable
fun ActivationPreflightDialog(
    readiness: ActivationReadiness,
    clockConfirmed: Boolean,
    onClockConfirmedChange: (Boolean) -> Unit,
    onOpenSetting: (PreflightSetting) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var clockText by remember {
        mutableStateOf(ActivationPreflight.formatLocalClock(LocalDateTime.now()))
    }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = ActivationPreflight.formatLocalClock(LocalDateTime.now())
            delay(1_000)
        }
    }
    val hardBlocks = ActivationPreflight.hardBlocks(readiness)
    val softWarnings = ActivationPreflight.softWarnings(readiness)
    val canActivate = ActivationPreflight.canActivate(readiness, clockConfirmed)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("활성화 전 확인") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("activation-preflight-clock")
                )
                Text(ActivationPreflight.CLOCK_GUIDANCE, style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { onOpenSetting(PreflightSetting.DATE_TIME) }) {
                    Text("날짜·시간 설정")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = clockConfirmed,
                        onCheckedChange = onClockConfirmedChange
                    )
                    Text(ActivationPreflight.CLOCK_CONFIRM_LABEL, style = MaterialTheme.typography.bodyLarge)
                }
                if (hardBlocks.isNotEmpty()) {
                    Text(
                        "아래 항목이 허용되어야 활성화할 수 있습니다.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    hardBlocks.forEach { gap ->
                        GapRow(gap, onOpenSetting)
                    }
                }
                if (softWarnings.isNotEmpty()) {
                    Text(
                        "아래는 경고입니다. 확인하면 활성화를 계속할 수 있습니다.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    softWarnings.forEach { gap ->
                        GapRow(gap, onOpenSetting)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = canActivate,
                modifier = Modifier.testTag("activation-preflight-confirm")
            ) {
                Text("확인하고 활성화")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        }
    )
}

@Composable
private fun GapRow(gap: PreflightGap, onOpenSetting: (PreflightSetting) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(gap.label, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = { onOpenSetting(gap.setting) }) {
            Text("설정하기")
        }
    }
}
