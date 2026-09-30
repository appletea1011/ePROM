package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.ActivationPreflight
import com.example.postopeprom.domain.ActivationReadiness
import com.example.postopeprom.domain.KoreanRelativeDateTime
import com.example.postopeprom.domain.T0ActivationRules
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
    onDismiss: () -> Unit,
    surgeryEndEpochMs: Long? = null,
    nowEpochMs: () -> Long = System::currentTimeMillis
) {
    var clockText by remember {
        mutableStateOf(ActivationPreflight.formatLocalClock(LocalDateTime.now()))
    }
    var now by remember { mutableStateOf(nowEpochMs()) }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = ActivationPreflight.formatLocalClock(LocalDateTime.now())
            now = nowEpochMs()
            delay(1_000)
        }
    }
    val hardBlocks = ActivationPreflight.hardBlocks(readiness)
    val softWarnings = ActivationPreflight.softWarnings(readiness)
    // 입력한 T0를 마지막에 한 번 더 보여 주고, 날짜 오타(먼 미래·모든 창이 닫힌 과거)는 막습니다.
    val t0Problem = surgeryEndEpochMs?.let { T0ActivationRules.timingProblem(it, now) }
    val canActivate = ActivationPreflight.canActivate(readiness, clockConfirmed) && t0Problem == null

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
                if (surgeryEndEpochMs != null) {
                    Text(
                        text = "수술 종료 ${KoreanRelativeDateTime.formatDateTime(surgeryEndEpochMs, now)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("activation-preflight-t0")
                    )
                    Text(
                        text = T0ActivationRules.offsetFromNow(surgeryEndEpochMs, now),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    when {
                        t0Problem != null -> Text(
                            t0Problem,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        T0ActivationRules.isStale(surgeryEndEpochMs, now) -> Text(
                            "수술 종료가 24시간보다 오래전입니다. 지난 시점은 미제출로 남습니다. 날짜가 맞는지 확인하세요.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    HorizontalDivider()
                }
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
                // 작은 체크박스만이 아니라 문구를 눌러도 확인되게 합니다(에뮬레이터 점검에서 문구 탭이 무시됨).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = clockConfirmed,
                            role = Role.Checkbox,
                            onValueChange = onClockConfirmedChange
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = clockConfirmed,
                        onCheckedChange = null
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
