package com.example.postopeprom.ui.admin

import com.example.postopeprom.ui.components.dialogBodyWithWarning
import com.example.postopeprom.ui.components.IconTile
import com.example.postopeprom.ui.components.EmptyStateCard
import com.example.postopeprom.ui.components.DialogInfoRow
import com.example.postopeprom.ui.components.AppConfirmDialog
import com.example.postopeprom.ui.components.AppButtonKind
import com.example.postopeprom.ui.components.AppButton
import com.example.postopeprom.ui.theme.HospitalBrand
import com.example.postopeprom.R
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
    // 2026-10-07 상태 정의: 사유를 고르기 전에는 확정 버튼을 흐리게 둡니다.
    var failureReason by remember { mutableStateOf<ActivationFailureReason?>(null) }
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
            EmptyStateCard(
                title = "전달할 환자가 없습니다",
                body = "수술전 설문을 마친 환자가 이곳에 표시됩니다."
            )
        } else {
            // 2026-10-06 디자인: 대기 환자를 한 카드에 줄로 두고, 드랍을 누른 줄 바로 아래에 사유를 펼칩니다.
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = HospitalBrand.SurfaceCard,
                border = BorderStroke(1.dp, HospitalBrand.OutlineSoft)
            ) {
                Column {
                    candidates.forEachIndexed { index, candidate ->
                        if (index > 0) HorizontalDivider(color = HospitalBrand.OutlineSoft)
                        HandoffCandidateRow(
                            candidate = candidate,
                            selected = selectedStudyId == candidate.studyId,
                            dropping = droppingStudyId == candidate.studyId,
                            showDropToggle = !touring,
                            onSelect = {
                                selectedStudyId = candidate.studyId
                                droppingStudyId = null
                            },
                            onToggleDrop = {
                                droppingStudyId = if (droppingStudyId == candidate.studyId) null else candidate.studyId
                                if (droppingStudyId == candidate.studyId) {
                                    selectedStudyId = null
                                    failureReason = null
                                    otherDeviceChosen = false
                                }
                            }
                        )
                        if (dropping != null && dropping.studyId == candidate.studyId) {
                            HorizontalDivider(color = HospitalBrand.OutlineSoft)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFFBFCFE))
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconTile(
                                        icon = R.drawable.ic_lucide_ban,
                                        tile = HospitalBrand.DangerBg,
                                        tint = HospitalBrand.Danger
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        text = "드랍 · ${dropping.studyId}",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HospitalBrand.TextStrong
                                    )
                                }
                                Text(
                                    "이 태블릿에서 수술후 설문을 시작하지 않습니다. 사유를 고르세요.",
                                    fontSize = 18.sp,
                                    color = HospitalBrand.TextBody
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
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                PrimaryBlueButton(
                                    text = if (otherDeviceChosen) "다른 태블릿에서 진행으로 확정" else "활성화하지 않음으로 확정",
                                    enabled = !touring && (otherDeviceChosen || failureReason != null),
                                    onClick = { showDropConfirm = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
        val dropReason = failureReason
        if (showDropConfirm && dropping != null && (otherDeviceChosen || dropReason != null)) {
            // 드랍은 되돌릴 수 없으므로 사유를 보여 주고 한 번 더 묻습니다(2026-10-06).
            AppConfirmDialog(
                title = if (otherDeviceChosen) "다른 태블릿에서 진행으로 기록할까요?" else "활성화하지 않음으로 확정할까요?",
                confirmText = "확정",
                danger = true,
                infoRows = listOf(
                    DialogInfoRow("Study ID", "${dropping.studyId} · ${dropping.patientRegistrationNumber}"),
                    DialogInfoRow("사유", if (otherDeviceChosen) "다른 태블릿에서 진행" else dropReason?.labelKo.orEmpty())
                ),
                body = if (otherDeviceChosen) {
                    dialogBodyWithWarning(
                        "이 태블릿의 등록·설명·수술전 설문 자료는 그대로 남고 전달 목록에서만 빠집니다. 수술 후 설문은 다른 태블릿에서 진행하며 ",
                        "되돌릴 수 없습니다."
                    )
                } else {
                    dialogBodyWithWarning("수술후 설문을 시작하지 않으며 ", "되돌릴 수 없습니다.", " 수술전 자료는 유지됩니다.")
                },
                onDismiss = { showDropConfirm = false },
                onConfirm = {
                    showDropConfirm = false
                    if (otherDeviceChosen) {
                        vm.markContinuedOnOtherDevice(dropping.studyId)
                    } else if (dropReason != null) {
                        vm.doNotActivateHandoff(dropping.studyId, dropReason, otherText)
                    }
                    droppingStudyId = null
                    otherDeviceChosen = false
                    failureReason = null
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

/** 전달 대기 한 줄: 동그라미, 「Study ID」 이름표 + ID · 등록번호, 아래 설명, 오른쪽 드랍/닫기. */
@Composable
private fun HandoffCandidateRow(
    candidate: HandoffCandidateUi,
    selected: Boolean,
    dropping: Boolean,
    showDropToggle: Boolean,
    onSelect: () -> Unit,
    onToggleDrop: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) HospitalBrand.SkyPale else Color.Transparent)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .border(2.dp, if (selected) HospitalBrand.Blue else Color(0xFF8F96A6), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Box(Modifier.size(13.dp).background(HospitalBrand.Blue, CircleShape))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 17.sp, color = HospitalBrand.TextMuted, fontWeight = FontWeight.SemiBold)) {
                        append("Study ID  ")
                    }
                    withStyle(SpanStyle(fontSize = 23.sp, color = HospitalBrand.TextStrong, fontWeight = FontWeight.Bold)) {
                        append(candidate.studyId)
                    }
                    withStyle(SpanStyle(fontSize = 21.sp, color = HospitalBrand.TextMuted)) {
                        append("  · ${candidate.patientRegistrationNumber}")
                    }
                }
            )
            Text(
                OnboardingAssistance.handoffCaption(
                    candidate.preopSubmittedLabel,
                    candidate.onboardingAssistanceLevel,
                    candidate.preopOnOtherDevice
                ),
                fontSize = 17.sp,
                color = HospitalBrand.TextMuted
            )
        }
        if (showDropToggle) {
            AppButton(
                text = if (dropping) "닫기" else "드랍",
                onClick = onToggleDrop,
                kind = if (dropping) AppButtonKind.Text else AppButtonKind.Danger,
                leadingIcon = if (dropping) R.drawable.ic_lucide_x else null,
                minHeight = 48.dp,
                fontSize = 18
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
