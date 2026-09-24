@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.example.postopeprom.ui.staff

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.ExitSurveyIncomplete
import com.example.postopeprom.domain.IncompletePromItem
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.StaffMemoCopy
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.SurgeryEndDateTime
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.UtcDatePickerMillis
import com.example.postopeprom.ui.admin.SurgeryEndTenMinuteTimePicker
import com.example.postopeprom.ui.components.DeclineThisSurveyOutlineButton
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.IncompleteAnswersDialog
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.QuestionnairePageProgress
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.domain.PatientSurveyPaging
import com.example.postopeprom.domain.PromFormIncomplete
import com.example.postopeprom.ui.patient.InspectUsabilityPreview
import com.example.postopeprom.ui.patient.Qor15PagedPage

private enum class DiscontinueStep {
    Reason,
    Rescue,
    Survey,
    Confirm
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var dischargeDate by remember { mutableStateOf(SurgeryEndDateTime.todayIso()) }
    var dischargeTime by remember { mutableStateOf(SurgeryEndDateTime.nowDefaultHhmm()) }
    var showDischargeDatePicker by remember { mutableStateOf(false) }
    var rescueHour by remember { mutableStateOf<Int?>(null) }
    var rescueScores by remember { mutableStateOf(List<Int?>(15) { null }) }
    var rescuePage by remember { mutableIntStateOf(0) }
    var pendingRescue by remember { mutableStateOf<Pair<Int, List<Int>>?>(null) }
    val lockedId = uiState.lockedStudyId
    val registration = uiState.adminPatientSummary?.patientRegistrationNumber
        ?.takeIf { it.isNotBlank() }
        ?: uiState.patientLoggedInRegistrationNumber
    val fillingSurvey = step == DiscontinueStep.Survey && !surveyRefused
    val focusManager = LocalFocusManager.current
    val stepScroll = rememberScrollState()

    fun incompleteItems(): List<IncompletePromItem> = ExitSurveyIncomplete.all(usability)
    val dischargeEpochMs = SurgeryEndDateTime.parseEpochMillis(dischargeDate, dischargeTime)

    LaunchedEffect(Unit) {
        vm.refreshAdminPatientSummary()
    }

    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "연구 중단",
        onBackToHub = if (fillingSurvey) null else onBackToHub,
        fillBody = true,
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll)
                ) {
                    ReasonStep(
                        studyId = lockedId,
                        registration = registration,
                        reason = reason,
                        onReason = { reason = it },
                        dischargeDate = dischargeDate,
                        dischargeTime = dischargeTime,
                        onDischargeDateClick = { showDischargeDatePicker = true },
                        onDischargeTimeChange = { dischargeTime = it },
                        onNext = {
                            if (reason == null) {
                                return@ReasonStep
                            }
                            if (reason == StudyDiscontinuationReason.Discharge && dischargeEpochMs == null) {
                                return@ReasonStep
                            }
                            focusManager.clearFocus(force = true)
                            surveyRefused = false
                            surveyPage = 0
                            val epoch = dischargeEpochMs
                            pendingRescue = null
                            if (reason == StudyDiscontinuationReason.Discharge && epoch != null) {
                                vm.prepareDischargeQorRescue(epoch) { hour ->
                                    rescueHour = hour
                                    rescueScores = List(15) { null }
                                    rescuePage = 0
                                    step = if (hour != null) DiscontinueStep.Rescue else DiscontinueStep.Survey
                                }
                            } else {
                                rescueHour = null
                                step = DiscontinueStep.Survey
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
                        step = DiscontinueStep.Survey
                    },
                    onSaved = { step = DiscontinueStep.Survey },
                    onSave = { scores ->
                        val hour = rescueHour ?: return@RescueQorStep
                        pendingRescue = hour to scores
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
                    fillHeight = true,
                    onBack = {
                        focusManager.clearFocus(force = true)
                        step = DiscontinueStep.Reason
                    },
                    onRefuse = {
                        focusManager.clearFocus(force = true)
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
                                focusManager.clearFocus(force = true)
                                step = DiscontinueStep.Confirm
                            }
                        }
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
                    studyId = lockedId,
                    registration = registration,
                    reason = reason,
                    surveyRefused = surveyRefused,
                    pxComment = pxComment,
                    onPxComment = { pxComment = it },
                    dischargeEpochMs = if (reason == StudyDiscontinuationReason.Discharge) {
                        dischargeEpochMs
                    } else {
                        null
                    },
                    onBack = {
                        focusManager.clearFocus(force = true)
                        step = DiscontinueStep.Survey
                    },
                    onConfirm = {
                        val selected = reason ?: return@ConfirmStep
                        vm.discontinueLockedStudy(
                            reason = selected,
                            exitSurveyRefused = surveyRefused,
                            usability = usability,
                            patientExperienceComment = pxComment,
                            dischargeEpochMs = if (selected == StudyDiscontinuationReason.Discharge) {
                                dischargeEpochMs
                            } else {
                                null
                            },
                            rescueTargetHour = pendingRescue?.first,
                            rescueScores = pendingRescue?.second,
                            onDone = onBackToHub
                        )
                    }
                )
                }
            }
        }
    }

    if (incompleteDialogItems.isNotEmpty()) {
        IncompleteAnswersDialog(
            items = incompleteDialogItems,
            onDismiss = { incompleteDialogItems = emptyList() }
        )
    }
    if (showDischargeDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = UtcDatePickerMillis.fromIsoDate(dischargeDate),
            yearRange = UtcDatePickerMillis.YEAR_RANGE
        )
        DatePickerDialog(
            onDismissRequest = { showDischargeDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            UtcDatePickerMillis.toIsoDate(millis)?.let { iso ->
                                dischargeDate = iso
                            }
                        }
                        showDischargeDatePicker = false
                    }
                ) { Text("선택") }
            },
            dismissButton = {
                TextButton(onClick = { showDischargeDatePicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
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
    onSaved: () -> Unit,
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
                text = if (page < pageCount - 1) "다음" else "다음 · 중단 설문",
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
                        if (done.size == 15) onSave(done) else onSaved()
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
    dischargeDate: String,
    dischargeTime: String,
    onDischargeDateClick: () -> Unit,
    onDischargeTimeChange: (String) -> Unit,
    onNext: () -> Unit
) {
    val dischargeReady = reason != StudyDiscontinuationReason.Discharge ||
        SurgeryEndDateTime.parseEpochMillis(dischargeDate, dischargeTime) != null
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
            Text("퇴원 시각", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "퇴원에 의한 중단이면 퇴원 날짜와 시각을 남깁니다. 이미 제출한 설문은 지우지 않습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box {
                OutlinedTextField(
                    value = dischargeDate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("퇴원 날짜") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(onClick = onDischargeDateClick)
                )
            }
            SurgeryEndTenMinuteTimePicker(
                timeHhMm = dischargeTime,
                onTimeChange = onDischargeTimeChange
            )
        }
        PrimaryBlueButton(
            text = "다음 · 중단 설문",
            onClick = onNext,
            enabled = reason != null && dischargeReady,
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
    dischargeEpochMs: Long?,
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
                if (reason == StudyDiscontinuationReason.Discharge && dischargeEpochMs != null) {
                    Text(
                        "퇴원 시각  ${SurgeryEndDateTime.epochMillisToLocalDateString(dischargeEpochMs)} ${
                            SurgeryEndDateTime.epochMillisToLocalHhmm(dischargeEpochMs)
                        }",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                Text(
                    if (surveyRefused) "중단 설문  환자가 거부하여 시행하지 않음"
                    else "중단 설문  작성 완료",
                    style = MaterialTheme.typography.bodyLarge
                )
                OutlinedTextField(
                    value = pxComment,
                    onValueChange = onPxComment,
                    label = { Text(StaffMemoCopy.PATIENT_COMMENT_FIELD) },
                    supportingText = { Text(StaffMemoCopy.PATIENT_COMMENT_HINT) },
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
