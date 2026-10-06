package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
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
import android.widget.Toast
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.ActivationPreflightGate
import com.example.postopeprom.domain.ActivationReadiness
import android.content.Context
import com.example.postopeprom.domain.PreflightSetting
import com.example.postopeprom.notification.AlarmPermissionHelper
import com.example.postopeprom.domain.OnboardingAssistance
import com.example.postopeprom.domain.OnboardingAssistanceLevel
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.domain.SurgeryEndDateTime
import com.example.postopeprom.ui.HandoffCandidateUi
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.PreopOnboardingAssistanceSection
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.ui.components.TrackUnsavedChange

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
    var droppingStudyId by remember { mutableStateOf<String?>(null) }
    var failureReason by remember { mutableStateOf(ActivationFailureReason.IcuAdmission) }
    // 「다른 태블릿에서 진행」은 활성화 실패 사유가 아니라 따로 고릅니다(2026-10-06).
    var otherDeviceChosen by remember { mutableStateOf(false) }
    var showDropConfirm by remember { mutableStateOf(false) }
    var otherText by remember { mutableStateOf("") }
    val touring = LocalStaffTour.current?.session != null
    val tourExamples = remember { tourHandoffExamples() }
    val candidates = if (touring) tourExamples else uiState.handoffCandidates
    val selected = candidates.firstOrNull { it.studyId == selectedStudyId }
    val dropping = candidates.firstOrNull { it.studyId == droppingStudyId }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val preflightGate = remember { ActivationPreflightGate() }
    var showPreflight by remember { mutableStateOf(false) }
    var preflightReadiness by remember { mutableStateOf(ActivationReadiness.allGranted) }
    var preflightClockConfirmed by remember { mutableStateOf(false) }

    fun readReadiness(): ActivationReadiness = ActivationReadiness(
        notificationsGranted = AlarmPermissionHelper.canPostNotifications(context),
        exactAlarmGranted = !AlarmPermissionHelper.needsExactAlarmPermission(context),
        fullScreenGranted = !AlarmPermissionHelper.needsFullScreenIntentPermission(context),
        batteryExemptionGranted = !AlarmPermissionHelper.needsBatteryOptimizationExemption(context)
    )

    DisposableEffect(lifecycleOwner, showPreflight) {
        val observer = LifecycleEventObserver { _, event ->
            if (showPreflight && event == Lifecycle.Event.ON_RESUME && preflightGate.onResume()) {
                preflightClockConfirmed = false
                preflightReadiness = readReadiness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
                        caption = OnboardingAssistance.handoffCaption(
                            candidate.preopSubmittedLabel,
                            candidate.onboardingAssistanceLevel,
                            candidate.preopOnOtherDevice
                        ),
                        selected = selectedStudyId == candidate.studyId,
                        onClick = {
                            selectedStudyId = candidate.studyId
                            droppingStudyId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (!touring) {
                        TextButton(
                            onClick = {
                                droppingStudyId = if (droppingStudyId == candidate.studyId) {
                                    null
                                } else {
                                    candidate.studyId
                                }
                                if (droppingStudyId == candidate.studyId) {
                                    selectedStudyId = null
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (droppingStudyId == candidate.studyId) "닫기" else "드랍")
                        }
                    }
                }
            }
        }
        if (dropping != null) {
            HospitalElevatedCard {
                Text(
                    text = "드랍 · ${dropping.studyId}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "이 태블릿에서 수술후 설문을 시작하지 않습니다. 사유를 고르세요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ActivationFailureReason.dropMenu.forEach { reason ->
                    if (reason == ActivationFailureReason.Other) {
                        SelectableChoiceRow(
                            title = "다른 태블릿에서 진행",
                            caption = "자료는 이 태블릿에 남습니다.",
                            selected = otherDeviceChosen,
                            onClick = { otherDeviceChosen = true }
                        )
                    }
                    SelectableChoiceRow(
                        title = reason.labelKo,
                        selected = !otherDeviceChosen && failureReason == reason,
                        onClick = {
                            failureReason = reason
                            otherDeviceChosen = false
                        }
                    )
                }
                if (!otherDeviceChosen && failureReason == ActivationFailureReason.Other) {
                    OutlinedTextField(
                        value = otherText,
                        onValueChange = { otherText = it },
                        label = { Text("기타 사유 (선택)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                PrimaryBlueButton(
                    text = if (otherDeviceChosen) "다른 태블릿에서 진행으로 확정" else "활성화하지 않음으로 확정",
                    enabled = !touring,
                    onClick = { showDropConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (showDropConfirm && dropping != null) {
            // 드랍은 되돌릴 수 없으므로 사유를 보여 주고 한 번 더 묻습니다(2026-10-06).
            AlertDialog(
                onDismissRequest = { showDropConfirm = false },
                title = {
                    Text(
                        if (otherDeviceChosen) "다른 태블릿에서 진행으로 기록할까요?" else "활성화하지 않음으로 확정할까요?"
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Study ID ${dropping.studyId} · ${dropping.patientRegistrationNumber}")
                        if (otherDeviceChosen) {
                            Text(
                                "이 태블릿의 등록·설명·수술전 설문 자료는 그대로 남고 전달 목록에서만 빠집니다. " +
                                    "수술 후 설문은 다른 태블릿에서 진행합니다. 되돌릴 수 없습니다."
                            )
                        } else {
                            Text("사유  ${failureReason.labelKo}")
                            Text("수술후 설문을 시작하지 않으며 되돌릴 수 없습니다. 수술전 자료는 유지됩니다.")
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDropConfirm = false
                            if (otherDeviceChosen) {
                                vm.markContinuedOnOtherDevice(dropping.studyId)
                            } else {
                                vm.doNotActivateHandoff(dropping.studyId, failureReason, otherText)
                            }
                            droppingStudyId = null
                            otherDeviceChosen = false
                        }
                    ) { Text("확정") }
                },
                dismissButton = {
                    TextButton(onClick = { showDropConfirm = false }) { Text("취소") }
                }
            )
        }
        if (selected != null) {
            HospitalElevatedCard {
                Text(
                    text = "선택한 환자 ${selected.studyId}",
                    style = MaterialTheme.typography.titleMedium
                )
                if (selected.onboardingAssistanceLevel == null && !selected.preopOnOtherDevice) {
                    // 앱 재시작 등으로 수술전 설문 뒤 기록을 놓친 경우 여기서 바로 기록합니다(WP-4).
                    Text(
                        "도움 수준이 기록되지 않아 아직 활성화할 수 없습니다. 수술전 설명 때 필요했던 도움 수준을 고르고 저장하세요.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    var pendingLevel by remember(selected.studyId) { mutableStateOf<Int?>(null) }
                    if (!touring) {
                        TrackUnsavedChange(
                            key = "handoff.onboarding",
                            order = 1,
                            label = "도움 수준",
                            dirty = pendingLevel != null
                        ) {
                            pendingLevel?.let { vm.recordOnboardingFromAdmin(selected.studyId, it) }
                            true
                        }
                    }
                    PreopOnboardingAssistanceSection(
                        selectedLevel = pendingLevel,
                        saved = false,
                        onSelectLevel = { pendingLevel = it },
                        onSave = {
                            val level = pendingLevel
                            if (level != null && !touring) vm.recordOnboardingFromAdmin(selected.studyId, level)
                        }
                    )
                } else if (OnboardingAssistanceLevel.blocksActivation(selected.onboardingAssistanceLevel)) {
                    // 새 기록은 수준 4 저장 때 자동으로 처리되고, 예전에 저장된 수준 4만 여기에 남습니다.
                    Text(
                        "수술전 설문 뒤에 기록한 도움 수준이 4라서 활성화할 수 없습니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    PrimaryBlueButton(
                        text = "활성화하지 않음으로 기록 (온보딩 후 독립 사용 불가)",
                        enabled = !touring,
                        onClick = {
                            vm.doNotActivateHandoff(
                                selected.studyId,
                                ActivationFailureReason.UnableIndependentUse,
                                null
                            )
                            selectedStudyId = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        if (selected.preopOnOtherDevice) {
                            "수술전 설명·설문과 도움 수준은 다른 태블릿에 있습니다. 수술 종료 날짜와 시각만 넣고 전달하세요."
                        } else {
                            "수술 종료 날짜와 시각만 넣고 전달하세요. 온보딩 0–4는 수술전 설문 제출 후 기록한 값을 씁니다."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("활성화 — 수술 종료(T0)", style = MaterialTheme.typography.titleSmall)
                    surgeryDateField()
                    surgeryTimeField()
                    PrimaryBlueButton(
                        text = "활성화하고 이 환자에게 전달",
                        enabled = !touring,
                        onClick = {
                            preflightGate.setClockConfirmed(false)
                            preflightClockConfirmed = false
                            preflightReadiness = readReadiness()
                            showPreflight = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (showPreflight && selected != null) {
            ActivationPreflightDialog(
                readiness = preflightReadiness,
                clockConfirmed = preflightClockConfirmed,
                onClockConfirmedChange = { confirmed ->
                    preflightGate.setClockConfirmed(confirmed)
                    preflightClockConfirmed = confirmed
                },
                onOpenSetting = { setting ->
                    preflightGate.markLeavingForSettings()
                    val opened = openPreflightSetting(context, setting)
                    if (!opened) {
                        preflightGate.cancelLeave()
                        Toast.makeText(
                            context,
                            "이 기기에서 해당 설정 화면을 열 수 없습니다. 태블릿 설정에서 직접 확인해 주세요.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                surgeryEndEpochMs = SurgeryEndDateTime.parseEpochMillis(surgeryDate, surgeryTime),
                onConfirm = {
                    val live = readReadiness()
                    preflightReadiness = live
                    if (!preflightGate.canActivate(live)) return@ActivationPreflightDialog
                    showPreflight = false
                    vm.confirmHandoff(
                        studyId = selected.studyId,
                        surgeryDateYyyyMmDd = surgeryDate,
                        surgeryTimeHhMm = surgeryTime
                    )
                },
                onDismiss = { showPreflight = false }
            )
        }
    }
}

private fun openPreflightSetting(context: Context, setting: PreflightSetting): Boolean = when (setting) {
    PreflightSetting.NOTIFICATIONS -> AlarmPermissionHelper.openAppNotificationSettings(context)
    PreflightSetting.EXACT_ALARM -> AlarmPermissionHelper.openExactAlarmSettings(context)
    PreflightSetting.FULL_SCREEN -> AlarmPermissionHelper.openFullScreenIntentSettings(context)
    PreflightSetting.BATTERY -> AlarmPermissionHelper.requestBatteryOptimizationExemption(context)
    PreflightSetting.DATE_TIME -> AlarmPermissionHelper.openDateTimeSettings(context)
}

private fun tourHandoffExamples(): List<HandoffCandidateUi> = listOf(
    HandoffCandidateUi(
        studyId = "Welpass-001",
        patientRegistrationNumber = "12345678",
        preopSubmittedAtEpochMs = 0L,
        preopSubmittedLabel = "제출됨",
        onboardingAssistanceLevel = 0
    ),
    HandoffCandidateUi(
        studyId = "Maxigesic-012",
        patientRegistrationNumber = "23456789",
        preopSubmittedAtEpochMs = 0L,
        preopSubmittedLabel = "제출됨",
        onboardingAssistanceLevel = 1
    ),
    HandoffCandidateUi(
        studyId = "해당없음-003",
        patientRegistrationNumber = "34567890",
        preopSubmittedAtEpochMs = 0L,
        preopSubmittedLabel = "제출됨",
        onboardingAssistanceLevel = 0
    )
)
