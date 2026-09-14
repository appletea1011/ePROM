package com.example.postopeprom.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.ExitSurveyIncomplete
import com.example.postopeprom.domain.IncompletePromItem
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.DeclineThisSurveyOutlineButton
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.IncompleteAnswersDialog
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.QuestionnairePageProgress
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.ui.layout.PromFormLayout
import com.example.postopeprom.ui.patient.InspectUsabilityPreview

private enum class DiscontinueStep {
    Reason,
    Survey,
    Confirm
}

@Composable
fun StudyDiscontinueFlowScreen(
    vm: MainViewModel,
    uiState: UiState,
    onBackToHub: () -> Unit
) {
    var step by remember { mutableStateOf(DiscontinueStep.Reason) }
    var reason by remember { mutableStateOf<StudyDiscontinuationReason?>(null) }
    var usability by remember { mutableStateOf(OutpatientUsabilityAnswers.EMPTY) }
    var surveyRefused by remember { mutableStateOf(false) }
    var surveyPage by remember { mutableIntStateOf(0) }
    var incompleteDialogItems by remember { mutableStateOf<List<IncompletePromItem>>(emptyList()) }
    var showIncompleteHighlight by remember { mutableStateOf(false) }
    var pxComment by remember { mutableStateOf("") }
    val lockedId = uiState.lockedStudyId
    val registration = uiState.adminPatientSummary?.patientRegistrationNumber
        ?.takeIf { it.isNotBlank() }
        ?: uiState.patientLoggedInRegistrationNumber
    val fillingSurvey = step == DiscontinueStep.Survey && !surveyRefused
    val lockOuterScroll = PromFormLayout.lockOuterScroll(
        hostIsSurveyStep = step == DiscontinueStep.Survey,
        fillingSurvey = fillingSurvey
    )

    fun incompleteItems(): List<IncompletePromItem> = ExitSurveyIncomplete.all(usability)

    LaunchedEffect(Unit) {
        vm.refreshAdminPatientSummary()
    }

    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "연구 중단",
        onBackToHub = if (fillingSurvey) null else onBackToHub,
        fillBody = lockOuterScroll,
        message = uiState.message,
        messageIsError = staffMessageLooksLikeError(uiState.message)
    ) {
        when {
            lockedId.isBlank() -> {
                Text(
                    "연결된 환자가 없습니다. 「연결된 환자」에서 대상을 확인한 뒤, 연결된 상태에서 연구를 중단하세요.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            step == DiscontinueStep.Reason -> {
                ReasonStep(
                    studyId = lockedId,
                    registration = registration,
                    reason = reason,
                    onReason = { reason = it },
                    onNext = {
                        if (reason == null) {
                            return@ReasonStep
                        }
                        surveyRefused = false
                        surveyPage = 0
                        step = DiscontinueStep.Survey
                    }
                )
            }
            step == DiscontinueStep.Survey -> {
                SurveyStep(
                    usability = usability,
                    onUsabilityChange = { usability = it },
                    page = surveyPage,
                    onPageChange = { surveyPage = it },
                    highlightedIds = if (showIncompleteHighlight) {
                        incompleteItems().map { it.id }.toSet()
                    } else {
                        emptySet()
                    },
                    fillHeight = lockOuterScroll,
                    onBack = { step = DiscontinueStep.Reason },
                    onRefuse = {
                        surveyRefused = true
                        usability = OutpatientUsabilityAnswers.EMPTY
                        step = DiscontinueStep.Confirm
                    },
                    onNext = {
                        val missing = ExitSurveyIncomplete.onPage(surveyPage, incompleteItems())
                        if (missing.isNotEmpty()) {
                            showIncompleteHighlight = true
                            incompleteDialogItems = missing
                        } else {
                            showIncompleteHighlight = false
                            if (surveyPage < ExitSurveyIncomplete.PAGE_COUNT - 1) {
                                surveyPage += 1
                            } else {
                                surveyRefused = false
                                step = DiscontinueStep.Confirm
                            }
                        }
                    }
                )
            }
            else -> {
                ConfirmStep(
                    studyId = lockedId,
                    registration = registration,
                    reason = reason,
                    surveyRefused = surveyRefused,
                    pxComment = pxComment,
                    onPxComment = { pxComment = it },
                    onBack = { step = DiscontinueStep.Survey },
                    onConfirm = {
                        val selected = reason ?: return@ConfirmStep
                        vm.discontinueLockedStudy(
                            reason = selected,
                            exitSurveyRefused = surveyRefused,
                            usability = usability,
                            patientExperienceComment = pxComment,
                            onDone = onBackToHub
                        )
                    }
                )
            }
        }
    }

    if (incompleteDialogItems.isNotEmpty()) {
        IncompleteAnswersDialog(
            items = incompleteDialogItems,
            onDismiss = { incompleteDialogItems = emptyList() }
        )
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
        PrimaryBlueButton(
            text = "다음 · 중단 설문",
            onClick = onNext,
            enabled = reason != null,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ColumnScope.SurveyStep(
    usability: OutpatientUsabilityAnswers,
    onUsabilityChange: (OutpatientUsabilityAnswers) -> Unit,
    page: Int,
    onPageChange: (Int) -> Unit,
    highlightedIds: Set<String>,
    fillHeight: Boolean,
    onBack: () -> Unit,
    onRefuse: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeclineThisSurveyOutlineButton(
            text = "환자가 거부함 · 설문 없이 진행",
            onClick = onRefuse
        )
    }
    QuestionnairePageProgress(
        answeredCount = ExitSurveyIncomplete.answeredCount(usability),
        totalCount = ExitSurveyIncomplete.REQUIRED_COUNT,
        currentPage = page,
        totalPages = ExitSurveyIncomplete.PAGE_COUNT
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.weight(1f) else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HospitalElevatedCard(modifier = Modifier.fillMaxWidth()) {
            when (page) {
                InspectUsabilityPreview.PAGE_BURDEN -> {
                    GlobalBurdenPage(
                        value = usability.burden0to10,
                        onValueChange = { onUsabilityChange(usability.withBurden(it)) },
                        incomplete = OutpatientUsability.ID_GLOBAL_BURDEN in highlightedIds
                    )
                }
                else -> {
                    UsabilityLikertPage(
                        pageOffset = page - 1,
                        scores = usability.paddedLikert(),
                        onScoreChange = { index, score ->
                            onUsabilityChange(usability.withLikert(index, score))
                        },
                        incompleteIds = highlightedIds,
                        numberItems = true
                    )
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SecondaryOutlineButton(
            text = if (page == 0) "이전" else "이전 문항",
            onClick = {
                if (page == 0) onBack() else onPageChange(page - 1)
            },
            modifier = Modifier.weight(1f)
        )
        EmphasizedSubmitButton(
            text = if (page < ExitSurveyIncomplete.PAGE_COUNT - 1) "다음" else "확인으로",
            onClick = onNext,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ConfirmStep(
    studyId: String,
    registration: String,
    reason: StudyDiscontinuationReason?,
    surveyRefused: Boolean,
    pxComment: String,
    onPxComment: (String) -> Unit,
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
                    if (surveyRefused) "중단 설문  환자가 거부하여 시행하지 않음"
                    else "중단 설문  작성 완료",
                    style = MaterialTheme.typography.bodyLarge
                )
                OutlinedTextField(
                    value = pxComment,
                    onValueChange = onPxComment,
                    label = { Text("환자경험 자유기술(선택)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Text(
                    "확인을 누르면 알람이 취소되고 연결이 해제되며, 해제 시각이 기록됩니다. 같은 환자에게 다시 연결할 수 없습니다.",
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
                text = "연구 중단하고 연결 해제",
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
