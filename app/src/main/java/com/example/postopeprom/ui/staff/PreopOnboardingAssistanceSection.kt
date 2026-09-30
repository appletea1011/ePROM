package com.example.postopeprom.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.OnboardingAssistanceLevel
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone

@Composable
fun PreopOnboardingAssistanceSection(
    selectedLevel: Int?,
    saved: Boolean,
    onSelectLevel: (Int) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmBlocking by remember { mutableStateOf(false) }
    // 수준 4로 저장하면 활성화하지 않음이 확정되어 되돌릴 수 없으므로 더 고르지 못하게 합니다(2026-09-30).
    val lockedAsNotActivated = saved && OnboardingAssistanceLevel.blocksActivation(selectedLevel)
    HospitalElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatusBadge(
                text = if (saved) "기록됨" else "의료진 기록",
                tone = if (saved) StatusTone.Success else StatusTone.Current
            )
            Text(
                text = "최초 앱 안내 후 환자에게 필요한 추가 도움의 수준",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            OnboardingAssistanceLevel.entries.forEach { level ->
                SelectableChoiceRow(
                    title = "${level.code}. ${level.labelKo}",
                    selected = selectedLevel == level.code,
                    onClick = { if (!lockedAsNotActivated) onSelectLevel(level.code) }
                )
            }
            if (lockedAsNotActivated) {
                Text(
                    "독립 사용이 어려워 활성화하지 않음(온보딩 후 독립 사용 불가)으로 기록했습니다. 수술후 설문을 시작하지 않습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                PrimaryBlueButton(
                    text = if (saved) "도움 수준 다시 저장" else "도움 수준 저장",
                    enabled = selectedLevel != null,
                    onClick = {
                        if (OnboardingAssistanceLevel.blocksActivation(selectedLevel)) {
                            confirmBlocking = true
                        } else {
                            onSave()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
    if (confirmBlocking) {
        AlertDialog(
            onDismissRequest = { confirmBlocking = false },
            title = { Text("활성화하지 않음으로 기록할까요?") },
            text = {
                Text(
                    "도움 수준 4(독립적인 사용이 어려움)를 저장하면 이 환자는 「활성화하지 않음 · 온보딩 후 독립 사용 불가」로 바로 기록되고, 수술 종료 · 전달 목록에 나오지 않습니다. 저장 뒤에는 되돌릴 수 없습니다."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmBlocking = false
                    onSave()
                }) { Text("4로 저장") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBlocking = false }) { Text("취소") }
            }
        )
    }
}
