package com.example.postopeprom.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
                    onClick = { onSelectLevel(level.code) }
                )
            }
            PrimaryBlueButton(
                text = if (saved) "도움 수준 다시 저장" else "도움 수준 저장",
                enabled = selectedLevel != null,
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
