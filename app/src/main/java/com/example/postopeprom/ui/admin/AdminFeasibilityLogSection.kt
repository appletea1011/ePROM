package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.FollowUpEndStatus
import com.example.postopeprom.domain.SupportInitiator
import com.example.postopeprom.domain.SupportType
import com.example.postopeprom.domain.TechnicalEventType
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SelectableChoiceRow

@Composable
fun AdminFeasibilityLogSection(
    studyId: String,
    touring: Boolean,
    initialPxComment: String?,
    vm: MainViewModel
) {
    var pxComment by remember(studyId, initialPxComment) {
        mutableStateOf(initialPxComment.orEmpty())
    }
    var followStatus by remember(studyId) { mutableStateOf(FollowUpEndStatus.PlannedCompletion) }
    var followDetail by remember(studyId) { mutableStateOf("") }
    var followTemporary by remember(studyId) { mutableStateOf(false) }
    var visitMinutes by remember(studyId) { mutableStateOf("10") }
    var visitChecklist by remember(studyId) { mutableStateOf("") }
    var supportInitiator by remember(studyId) { mutableStateOf(SupportInitiator.WardStaff) }
    var supportType by remember(studyId) { mutableStateOf(SupportType.App) }
    var supportAction by remember(studyId) { mutableStateOf("") }
    var prompting by remember(studyId) { mutableStateOf(false) }
    var promptingDeviation by remember(studyId) { mutableStateOf(false) }
    var techType by remember(studyId) { mutableStateOf(TechnicalEventType.App) }
    var techNote by remember(studyId) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("환자경험 부가 기록", style = MaterialTheme.typography.titleMedium)
        Text(
            "일반 PROM 자유기술과 분리된 환자경험 전용 메모입니다.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = pxComment,
            onValueChange = { pxComment = it },
            label = { Text("환자경험 자유기술(선택)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            enabled = !touring
        )
        PrimaryBlueButton(
            text = "환자경험 부가정보 저장",
            enabled = !touring,
            onClick = { vm.recordPatientExperienceFromAdmin(studyId, pxComment, completed = true) },
            modifier = Modifier.fillMaxWidth()
        )

        Text("추적 종료·중단", style = MaterialTheme.typography.titleMedium)
        FollowUpEndStatus.entries.forEach { status ->
            SelectableChoiceRow(
                title = status.code,
                caption = if (status == FollowUpEndStatus.DischargeBeforeFinalTarget) {
                    "조기퇴원은 ePROM 실패가 아닙니다"
                } else {
                    ""
                },
                selected = followStatus == status,
                onClick = { followStatus = status }
            )
        }
        SelectableChoiceRow(
            title = "일시 중단",
            caption = "해결되면 기존 시점을 삭제하지 않습니다",
            selected = followTemporary,
            onClick = { followTemporary = !followTemporary }
        )
        if (followStatus == FollowUpEndStatus.Other) {
            OutlinedTextField(
                value = followDetail,
                onValueChange = { followDetail = it },
                label = { Text("기타 상세(필수)") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !touring
            )
        }
        PrimaryBlueButton(
            text = "추적 종료 기록",
            enabled = !touring,
            onClick = {
                vm.recordFollowUpFromAdmin(studyId, followStatus, followDetail, followTemporary)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Text("정기 방문", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = visitMinutes,
            onValueChange = { visitMinutes = it.filter { ch -> ch.isDigit() } },
            label = { Text("방문 시간(분)") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !touring
        )
        OutlinedTextField(
            value = visitChecklist,
            onValueChange = { visitChecklist = it },
            label = { Text("점검 내용") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !touring
        )
        PrimaryBlueButton(
            text = "정기 방문 기록",
            enabled = !touring,
            onClick = {
                val minutes = visitMinutes.toIntOrNull() ?: 0
                vm.recordRoutineVisitFromAdmin(studyId, minutes * 60, visitChecklist)
            },
            modifier = Modifier.fillMaxWidth()
        )

        Text("비정기 지원", style = MaterialTheme.typography.titleMedium)
        SupportInitiator.entries.forEach { item ->
            SelectableChoiceRow(
                title = item.labelKo,
                caption = item.code,
                selected = supportInitiator == item,
                onClick = { supportInitiator = item }
            )
        }
        SupportType.entries.forEach { item ->
            SelectableChoiceRow(
                title = item.labelKo,
                caption = item.code,
                selected = supportType == item,
                onClick = { supportType = item }
            )
        }
        OutlinedTextField(
            value = supportAction,
            onValueChange = { supportAction = it },
            label = { Text("조치") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !touring
        )
        SelectableChoiceRow(
            title = "프롬프팅 발생",
            caption = "",
            selected = prompting,
            onClick = { prompting = !prompting }
        )
        SelectableChoiceRow(
            title = "프롬프팅 프로토콜 이탈",
            caption = "",
            selected = promptingDeviation,
            onClick = { promptingDeviation = !promptingDeviation }
        )
        PrimaryBlueButton(
            text = "비정기 지원 기록",
            enabled = !touring,
            onClick = {
                vm.recordSupportFromAdmin(
                    studyId,
                    supportInitiator,
                    supportType,
                    supportAction,
                    prompting,
                    promptingDeviation
                )
            },
            modifier = Modifier.fillMaxWidth()
        )

        Text("기술 이벤트", style = MaterialTheme.typography.titleMedium)
        TechnicalEventType.entries.forEach { item ->
            SelectableChoiceRow(
                title = item.code,
                caption = "",
                selected = techType == item,
                onClick = { techType = item }
            )
        }
        OutlinedTextField(
            value = techNote,
            onValueChange = { techNote = it },
            label = { Text("복구·교체 메모") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !touring
        )
        PrimaryBlueButton(
            text = "기술 이벤트 기록",
            enabled = !touring,
            onClick = { vm.recordTechnicalFromAdmin(studyId, techType, techNote) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
