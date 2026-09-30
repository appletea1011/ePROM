@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.example.postopeprom.ui.staff

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.DeclineThisSurveyOutlineButton
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.domain.PatientSurveyPaging
import com.example.postopeprom.domain.PromFormIncomplete
import com.example.postopeprom.ui.patient.Qor15PagedPage

private enum class DiscontinueStep {
    Reason,
    Rescue,
    Confirm
}

@Composable
fun StudyDiscontinueFlowScreen(
    vm: MainViewModel,
    uiState: UiState,
    onBackToHub: () -> Unit
) {
    StudyDiscontinueFlowContent(
        uiState = uiState,
        onBackToHub = onBackToHub,
        onRefresh = vm::refreshAdminPatientSummary,
        prepareRescue = vm::prepareDischargeQorRescue,
        onConfirm = { studyId, reason, rescueHour, scores ->
            vm.discontinueStudyFromStaff(
                studyId = studyId,
                reason = reason,
                rescueTargetHour = rescueHour,
                rescueScores = scores,
                onDone = onBackToHub
            )
        }
    )
}

@Composable
internal fun StudyDiscontinueFlowContent(
    uiState: UiState,
    onBackToHub: () -> Unit,
    onRefresh: () -> Unit,
    prepareRescue: (String, (Int?) -> Unit) -> Unit,
    onConfirm: (String, StudyDiscontinuationReason, Int?, List<Int>?) -> Unit
) {
    var step by remember { mutableStateOf(DiscontinueStep.Reason) }
    var reason by remember { mutableStateOf<StudyDiscontinuationReason?>(null) }
    var rescueHour by remember { mutableStateOf<Int?>(null) }
    var rescueScores by remember { mutableStateOf(List<Int?>(15) { null }) }
    var rescuePage by remember { mutableIntStateOf(0) }
    var pendingRescue by remember { mutableStateOf<Pair<Int, List<Int>>?>(null) }
    // WP-6: 연결된 환자가 없으면 「활성 대상 해제」로 연결만 푼 환자 중에서 고릅니다.
    var chosenStudyId by remember { mutableStateOf<String?>(null) }
    val lockedId = uiState.lockedStudyId
    val linked = lockedId.isNotBlank()
    val chosen = uiState.relinkCandidates.firstOrNull { it.studyId == chosenStudyId }
    val targetId = if (linked) lockedId else chosen?.studyId.orEmpty()
    val registration = if (linked) {
        uiState.adminPatientSummary?.patientRegistrationNumber
            ?.takeIf { it.isNotBlank() }
            ?: uiState.patientLoggedInRegistrationNumber
    } else {
        chosen?.patientRegistrationNumber.orEmpty()
    }
    val focusManager = LocalFocusManager.current
    val stepScroll = rememberScrollState()


    LaunchedEffect(Unit) {
        onRefresh()
    }

    LaunchedEffect(step) {
        stepScroll.scrollTo(0)
    }

    // 시스템 뒤로가기는 화면의 「이전」과 같게 한 단계만 돌아갑니다. 구제 QoR 답을 버리고 홈으로 나가지 않습니다.
    // 연결되지 않은 환자를 고른 뒤 사유 단계에서는 환자 고르기로 돌아갑니다.
    BackHandler(enabled = targetId.isNotBlank() && (step != DiscontinueStep.Reason || !linked)) {
        focusManager.clearFocus(force = true)
        if (step == DiscontinueStep.Reason) {
            chosenStudyId = null
            reason = null
            return@BackHandler
        }
        step = when (step) {
            DiscontinueStep.Confirm ->
                if (rescueHour != null) DiscontinueStep.Rescue else DiscontinueStep.Reason
            else -> DiscontinueStep.Reason
        }
    }

    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "연구 중단",
        onBackToHub = onBackToHub,
        fillBody = true,
        message = uiState.message,
        messageIsError = staffMessageLooksLikeError(uiState.message)
    ) {
        when {
            targetId.isBlank() && uiState.relinkCandidates.isEmpty() -> {
                Text(
                    "중단할 수 있는 환자가 없습니다.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            targetId.isBlank() -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "연결되지 않은 환자 중 중단할 환자를 고르세요.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    uiState.relinkCandidates.forEach { candidate ->
                        SelectableChoiceRow(
                            title = "Study ID ${candidate.studyId} · ${candidate.patientRegistrationNumber}",
                            caption = "수술 종료 ${candidate.surgeryEndLabel}",
                            selected = false,
                            onClick = {
                                chosenStudyId = candidate.studyId
                                reason = null
                                step = DiscontinueStep.Reason
                            }
                        )
                    }
                }
            }
            step == DiscontinueStep.Reason -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll)
                ) {
                    ReasonStep(
                        studyId = targetId,
                        registration = registration,
                        reason = reason,
                        onReason = { reason = it },
                        onNext = {
                            if (reason == null) {
                                return@ReasonStep
                            }
                            focusManager.clearFocus(force = true)
                            pendingRescue = null
                            if (reason == StudyDiscontinuationReason.Discharge) {
                                prepareRescue(targetId) { hour ->
                                    rescueHour = hour
                                    rescueScores = List(15) { null }
                                    rescuePage = 0
                                    step = if (hour != null) DiscontinueStep.Rescue else DiscontinueStep.Confirm
                                }
                            } else {
                                rescueHour = null
                                step = DiscontinueStep.Confirm
                            }
                        }
                    )
                }
            }
            step == DiscontinueStep.Rescue -> {
                RescueQorStep(
                    targetHour = rescueHour ?: 0,
                    scores = rescueScores,
                    onScores = { rescueScores = it },
                    page = rescuePage,
                    onPage = { rescuePage = it },
                    onBack = { step = DiscontinueStep.Reason },
                    onSkipUncollected = {
                        pendingRescue = null
                        step = DiscontinueStep.Confirm
                    },
                    onSave = { scores ->
                        val hour = rescueHour ?: return@RescueQorStep
                        pendingRescue = hour to scores
                        step = DiscontinueStep.Confirm
                    }
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll)
                ) {
                ConfirmStep(
                    studyId = targetId,
                    registration = registration,
                    reason = reason,
                    linked = linked,
                    onBack = {
                        focusManager.clearFocus(force = true)
                        step = if (rescueHour != null) DiscontinueStep.Rescue else DiscontinueStep.Reason
                    },
                    onConfirm = {
                        val selected = reason ?: return@ConfirmStep
                        onConfirm(
                            targetId,
                            selected,
                            pendingRescue?.first,
                            pendingRescue?.second
                        )
                    }
                )
                }
            }
        }
    }

}

@Composable
private fun ColumnScope.RescueQorStep(
    targetHour: Int,
    scores: List<Int?>,
    onScores: (List<Int?>) -> Unit,
    page: Int,
    onPage: (Int) -> Unit,
    onBack: () -> Unit,
    onSkipUncollected: () -> Unit,
    onSave: (List<Int>) -> Unit
) {
    val requesters = remember { List(15) { BringIntoViewRequester() } }
    var incompleteIds by remember { mutableStateOf(emptySet<String>()) }
    val pageCount = PatientSurveyPaging.qorPageCount()
    val pageItems = PatientSurveyPaging.qorItemIndices(page)
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "퇴원 전 QoR-15K (${targetHour}시간)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "오늘 예정된 QoR-15K가 아직 없습니다. 퇴원 전에 한 번 받을 수 있습니다. 이 답은 정해진 시간창 안의 완료로 계산하지 않습니다. 거부하거나 응답할 수 없으면 미수집으로 남깁니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Qor15PagedPage(
            pageIndex = page,
            scores = scores,
            onScoreChange = { index, score ->
                incompleteIds = incompleteIds - PromFormIncomplete.qorId(index)
                onScores(scores.toMutableList().also { it[index] = score })
            },
            requesters = requesters,
            incompleteIds = incompleteIds
        )
        DeclineThisSurveyOutlineButton(
            text = "거부하거나 응답할 수 없음 · 미수집",
            onClick = onSkipUncollected
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            SecondaryOutlineButton(
                text = if (page == 0) "이전" else "이전 문항",
                onClick = { if (page == 0) onBack() else onPage(page - 1) },
                modifier = Modifier.weight(1f)
            )
            EmphasizedSubmitButton(
                text = if (page < pageCount - 1) "다음" else "다음 · 중단 확인",
                onClick = {
                    val missing = pageItems.filter { scores.getOrNull(it) == null }
                    if (missing.isNotEmpty()) {
                        incompleteIds = missing.map { PromFormIncomplete.qorId(it) }.toSet()
                        return@EmphasizedSubmitButton
                    }
                    incompleteIds = emptySet()
                    if (page < pageCount - 1) {
                        onPage(page + 1)
                    } else {
                        val done = scores.mapNotNull { it }
                        if (done.size == 15) onSave(done)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ReasonStep(
    studyId: String,
    registration: String,
    reason: StudyDiscontinuationReason?,
    onReason: (StudyDiscontinuationReason) -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HospitalElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("중단 대상", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("연구번호  $studyId", style = MaterialTheme.typography.bodyLarge)
                if (registration.isNotBlank()) {
                    Text("환자등록번호  $registration", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Text("중단 사유를 고르세요.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        StudyDiscontinuationReason.entries.forEach { option ->
            SelectableChoiceRow(
                title = option.labelKo,
                selected = reason == option,
                onClick = { onReason(option) }
            )
        }
        if (reason == StudyDiscontinuationReason.Discharge) {
            Text("마지막 확인 버튼을 누른 시각이 퇴원 사유 중단의 종료 시각으로 기록됩니다.",
                style = MaterialTheme.typography.bodyMedium)
        }
        PrimaryBlueButton(
            text = "다음",
            onClick = onNext,
            enabled = reason != null,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ConfirmStep(
    studyId: String,
    registration: String,
    reason: StudyDiscontinuationReason?,
    linked: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HospitalElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("해제 확인", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("연구번호  $studyId", style = MaterialTheme.typography.bodyLarge)
                if (registration.isNotBlank()) {
                    Text("환자등록번호  $registration", style = MaterialTheme.typography.bodyLarge)
                }
                Text(
                    "사유  ${reason?.labelKo.orEmpty()}",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    if (linked) {
                        "확인을 누르면 알람이 취소되고 연결이 해제되며, 해제 시각이 기록됩니다. 같은 환자에게 다시 연결할 수 없습니다."
                    } else {
                        "연결되지 않은 환자입니다. 확인을 누르면 해제 시각이 기록되고, 같은 환자에게 다시 연결할 수 없습니다."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SecondaryOutlineButton(
                text = "이전",
                onClick = onBack,
                modifier = Modifier.weight(1f)
            )
            EmphasizedSubmitButton(
                text = if (linked) "연구 중단하고 연결 해제" else "연구 중단 확정",
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
