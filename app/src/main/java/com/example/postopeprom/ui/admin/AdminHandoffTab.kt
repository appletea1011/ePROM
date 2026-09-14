package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.OnboardingAssistanceLevel
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.ui.HandoffCandidateUi
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SelectableChoiceRow

@Composable
fun AdminHandoffTab(
    vm: MainViewModel,
    uiState: UiState,
    surgeryDate: String,
    surgeryTime: String,
    surgeryDateField: @Composable () -> Unit,
    surgeryTimeField: @Composable () -> Unit
) {
    LaunchedEffect(Unit) { vm.refreshHandoffCandidates() }
    var selectedStudyId by remember { mutableStateOf<String?>(null) }
    var onboardLevel by remember { mutableStateOf(0) }
    var extraCount by remember { mutableStateOf("0") }
    var durationSec by remember { mutableStateOf("0") }
    var failureReason by remember { mutableStateOf(ActivationFailureReason.IcuAdmission) }
    var otherText by remember { mutableStateOf("") }
    val touring = LocalStaffTour.current?.session != null
    val tourExamples = remember { tourHandoffExamples() }
    val candidates = if (touring) tourExamples else uiState.handoffCandidates
    val selected = candidates.firstOrNull { it.studyId == selectedStudyId }

    LaunchedEffect(touring, candidates) {
        if (touring && selectedStudyId == null) {
            selectedStudyId = candidates.firstOrNull()?.studyId
        }
    }

    Column(
        modifier = Modifier.staffTourTarget(StaffTourTarget.HandoffBody),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (touring) {
            Text(
                text = "설명용 예시입니다. 실제로 전달하지 않습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (candidates.isEmpty()) {
            Text(
                text = "전달할 환자가 없습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            candidates.forEach { candidate ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectableChoiceRow(
                        title = "Study ID ${candidate.studyId} · ${candidate.patientRegistrationNumber}",
                        caption = "수술전 설문 제출 ${candidate.preopSubmittedLabel}",
                        selected = selectedStudyId == candidate.studyId,
                        onClick = { selectedStudyId = candidate.studyId },
                        modifier = Modifier.weight(1f)
                    )
                    if (!touring) {
                        TextButton(
                            onClick = { vm.withdrawHandoffCandidate(candidate.studyId) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("드랍")
                        }
                    }
                }
            }
        }
        if (selected != null) {
            HospitalElevatedCard {
                Text(
                    text = "선택한 환자 ${selected.studyId}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text("온보딩 (활성화 전 필수)", style = MaterialTheme.typography.titleSmall)
                OnboardingAssistanceLevel.entries.forEach { level ->
                    SelectableChoiceRow(
                        title = "${level.code}. ${level.labelKo}",
                        caption = if (level.code == 4) "활성화할 수 없습니다" else "",
                        selected = onboardLevel == level.code,
                        onClick = { onboardLevel = level.code }
                    )
                }
                OutlinedTextField(
                    value = extraCount,
                    onValueChange = { extraCount = it.filter { ch -> ch.isDigit() } },
                    label = { Text("추가 설명 횟수") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationSec,
                    onValueChange = { durationSec = it.filter { ch -> ch.isDigit() } },
                    label = { Text("온보딩 시간(초)") },
                    modifier = Modifier.fillMaxWidth()
                )
                PrimaryBlueButton(
                    text = "온보딩 저장",
                    enabled = !touring,
                    onClick = {
                        vm.recordOnboardingFromAdmin(
                            selected.studyId,
                            onboardLevel,
                            extraCount.toIntOrNull() ?: 0,
                            durationSec.toIntOrNull() ?: 0
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("A. 활성화 — 수술 종료(T0)", style = MaterialTheme.typography.titleSmall)
                surgeryDateField()
                surgeryTimeField()
                PrimaryBlueButton(
                    text = "활성화하고 이 환자에게 전달",
                    enabled = !touring && onboardLevel != 4,
                    onClick = {
                        vm.confirmHandoff(
                            studyId = selected.studyId,
                            surgeryDateYyyyMmDd = surgeryDate,
                            surgeryTimeHhMm = surgeryTime,
                            onboardingLevel = onboardLevel,
                            extraInstructionCount = extraCount.toIntOrNull() ?: 0,
                            onboardingDurationSec = durationSec.toIntOrNull() ?: 0
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("B. 활성화하지 않음", style = MaterialTheme.typography.titleSmall)
                ActivationFailureReason.entries.forEach { reason ->
                    SelectableChoiceRow(
                        title = reason.labelKo,
                        caption = reason.code,
                        selected = failureReason == reason,
                        onClick = { failureReason = reason }
                    )
                }
                if (failureReason == ActivationFailureReason.Other) {
                    OutlinedTextField(
                        value = otherText,
                        onValueChange = { otherText = it },
                        label = { Text("기타 사유 (선택)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                TextButton(
                    onClick = {
                        val reason = if (onboardLevel == 4) {
                            ActivationFailureReason.UnableIndependentUse
                        } else {
                            failureReason
                        }
                        vm.doNotActivateHandoff(selected.studyId, reason, otherText)
                    },
                    enabled = !touring
                ) {
                    Text("활성화하지 않음으로 확정")
                }
            }
        }
    }
}

private fun tourHandoffExamples(): List<HandoffCandidateUi> = listOf(
    HandoffCandidateUi(
        studyId = "Welpass-001",
        patientRegistrationNumber = "12345678",
        preopSubmittedAtEpochMs = 0L,
        preopSubmittedLabel = "제출됨"
    ),
    HandoffCandidateUi(
        studyId = "Maxigesic-012",
        patientRegistrationNumber = "23456789",
        preopSubmittedAtEpochMs = 0L,
        preopSubmittedLabel = "제출됨"
    ),
    HandoffCandidateUi(
        studyId = "해당없음-003",
        patientRegistrationNumber = "34567890",
        preopSubmittedAtEpochMs = 0L,
        preopSubmittedLabel = "제출됨"
    )
)
