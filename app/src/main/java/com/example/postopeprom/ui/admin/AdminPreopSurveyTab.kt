package com.example.postopeprom.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.PrimaryBlueButton

@Composable
fun AdminPreopSurveyTab(
    uiState: UiState,
    onStartPreopSurvey: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PreopStaffInstructionCard()
        PrimaryBlueButton(
            text = "수술전 설문 시작",
            onClick = onStartPreopSurvey,
            modifier = Modifier.fillMaxWidth()
        )
        if (uiState.preopSurvey.screenActive) {
            Text(
                text = "수술전 설문이 열려 있습니다.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun PreopStaffInstructionCard(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "수술 전 설문 안내 (의료진용)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "입원 후 본격적인 수술 후 설문이 시작되기 전, 환자에게 설문 방법을 설명하고 " +
                "기본 PROM과 QoR-15K baseline을 미리 기록할 수 있습니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "점수 선택 방법",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "• 0~10 척도: 숫자를 누르거나 슬라이더로 선택합니다.\n" +
                "• 0은 증상이 전혀 없음, 10은 가장 심함을 의미합니다(통증·메스꺼움 등).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "QoR-15K 주의 — 2부 증상 항목(11~15번)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = "• 1부(감정·기능)는 왼쪽 0점 = 전혀 그렇지 않음, 오른쪽 10점 = 항상 그랬다.\n" +
                "• 2부(통증·구토·불안·우울 등 증상)는 화면 숫자가 반대입니다(왼쪽 10, 오른쪽 0).\n" +
                "  저장값은 높을수록 회복이 좋습니다. 분석 시 2부를 다시 뒤집지 마세요.\n" +
                "• 환자에게는 점수가 아니라 「증상이 없었으면 왼쪽 전혀 그렇지 않았다」라고 안내하세요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "수술 후 본 설문 일정 (등록 후)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "• 시점: ${AppConstants.TARGET_HOURS.joinToString(", ") { AppConstants.timepointShortLabel(it) }}\n" +
                "• 각 시점마다 목표 시각 전후 입력 창이 열립니다(4~24h: ±1h, 32~72h: ±2h).\n" +
                "• 대기 화면에서 고른 첫 알림 시각부터 태블릿이 울리며, 해당 시점 설문을 마칠 때까지 ${AppConstants.alarmRepeatIntervalDescription()} 간격으로 반복됩니다.\n" +
                "• 첫 알림 선택지는 입력 가능 시간을 30분 간격으로 나누되, 끝나는 시각은 넣지 않습니다. 기본값은 목표 시각입니다.\n" +
                "• 방해금지 시간에 해당하는 시각은 고를 수 없습니다.\n" +
                "• 입력 가능 시간이 끝나기 10분 전에도 최종 알림이 한 번 더 울립니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "방해금지 시간 및 관리자 협의",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "• 환자 등록 시 방해금지 시간을 설정합니다. 이 시간에는 알림이 울리지 않고 방해금지 종료 후 재개됩니다.\n" +
                "• 수면·검사 시간은 환자·보호자와 협의한 뒤 관리자가 방해금지 시간을 조정할 수 있습니다.\n" +
                "• 수술전 설문은 알람·활성 등록과 무관하며, CSV에는 target_hour=0(preop) 행으로 저장됩니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
