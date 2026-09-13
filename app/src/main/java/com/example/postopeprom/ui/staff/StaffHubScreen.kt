package com.example.postopeprom.ui.staff

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.BuildConfig
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.StaffDialogHeader
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone

@Composable
fun StaffHubScreen(
    uiState: UiState,
    onEnrollFlow: () -> Unit,
    onHandoff: () -> Unit,
    onLinkedPatient: () -> Unit,
    onDiscontinue: () -> Unit,
    onPatientScreen: () -> Unit,
    onOutpatientQor: () -> Unit,
    onData: () -> Unit,
    onInspect: () -> Unit,
    onDevice: () -> Unit,
    onGuide: () -> Unit
) {
    val waiting = uiState.handoffCandidates.size
    val locked = uiState.lockedStudyId.isNotBlank()
    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "분당서울대학교병원 · 직원 홈 · v${BuildConfig.VERSION_NAME}",
        message = uiState.message,
        messageIsError = staffMessageLooksLikeError(uiState.message)
    ) {
        StaffDialogHeader(title = "무엇을 할까요?")
        HubActionCard(
            title = "설명서",
            onClick = onGuide
        )
        Text("병동", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        HubActionCard(
            title = "환자 등록 · 설명 · 수술전 설문",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubEnroll),
            onClick = onEnrollFlow
        )
        HubActionCard(
            title = "수술 종료 · 전달",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubHandoff),
            badge = if (waiting > 0) "${waiting}명 대기" else null,
            badgeTone = if (waiting > 0) StatusTone.Warning else StatusTone.Neutral,
            onClick = onHandoff
        )
        HubActionCard(
            title = "연결된 환자",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubLinked),
            badge = if (locked) "연결됨 ${uiState.lockedStudyId}" else null,
            badgeTone = if (locked) StatusTone.Success else StatusTone.Neutral,
            onClick = onLinkedPatient
        )
        HubActionCard(
            title = "연구 중단",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubDiscontinue),
            badge = if (locked) "연결됨 ${uiState.lockedStudyId}" else null,
            badgeTone = if (locked) StatusTone.Warning else StatusTone.Neutral,
            onClick = onDiscontinue
        )
        HubActionCard(
            title = "환자 화면",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubPatient),
            onClick = onPatientScreen
        )
        Text("외래", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        HubActionCard(
            title = "수술 후 외래 설문",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubOutpatient),
            onClick = onOutpatientQor
        )
        Text("앱 · 연구 도구", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        HubActionCard(
            title = "데이터 보내기",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubData),
            onClick = onData
        )
        HubActionCard(
            title = "화면 점검",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubInspect),
            onClick = onInspect
        )
        HubActionCard(
            title = "기기 설정",
            modifier = Modifier.staffTourTarget(StaffTourTarget.HubDevice),
            onClick = onDevice
        )
    }
}

@Composable
private fun HubActionCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeTone: StatusTone = StatusTone.Info
) {
    val touring = LocalStaffTour.current?.session != null
    HospitalElevatedCard(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clickable(enabled = !touring, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (!badge.isNullOrBlank()) {
                StatusBadge(text = badge, tone = badgeTone)
            }
        }
    }
}
