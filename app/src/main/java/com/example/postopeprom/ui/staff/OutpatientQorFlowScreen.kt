package com.example.postopeprom.ui.staff

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.domain.IncompletePromItem
import com.example.postopeprom.domain.OutpatientFormIncomplete
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.PainControlSatisfaction
import com.example.postopeprom.domain.SexCode
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.R
import com.example.postopeprom.ui.components.AppConfirmDialog
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.delay
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.IncompleteAnswersDialog
import com.example.postopeprom.ui.components.IncompleteQuestionFrame
import com.example.postopeprom.ui.components.QuestionTitleRow
import com.example.postopeprom.ui.components.IntegerScaleAndSlider
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.QuestionnairePageProgress
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.ui.components.StaffAbortOutlineButton
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
import com.example.postopeprom.ui.components.SuccessBanner
import com.example.postopeprom.ui.components.detectActiveFill
import com.example.postopeprom.ui.components.rememberFormActiveFillClock
import com.example.postopeprom.ui.UtcDatePickerMillis
import com.example.postopeprom.ui.layout.PromFormLayout
import com.example.postopeprom.ui.patient.Qor15PagedPage
import com.example.postopeprom.ui.theme.HospitalBrand
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class OutpatientStep {
    Register,
    Survey
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutpatientQorFlowScreen(
    vm: MainViewModel,
    uiState: UiState,
    onBackToHub: () -> Unit
) {
    val visit = uiState.outpatientQor
    var step by remember { mutableStateOf(OutpatientStep.Register) }
    var patientReg by remember { mutableStateOf("") }
    var ageYears by remember { mutableStateOf("") }
    var sex by remember { mutableStateOf<SexCode?>(null) }
    var administeredOn by remember { mutableStateOf(LocalDate.now().toString()) }
    // 병동 Study ID(2026-11-09). 처음엔 고르지 않은 상태로 두어 실수로 기본값이 들어가지 않게 합니다.
    var studyName by remember { mutableStateOf("") }
    var studySerial by remember { mutableIntStateOf(StudyIds.SERIAL_MIN) }
    var studyIdSuggested by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val fillingSurvey = visit.preparing ||
        (!visit.visitId.isNullOrBlank() && !visit.submitted)
    val lockOuterScroll = PromFormLayout.lockOuterScroll(
        hostIsSurveyStep = step == OutpatientStep.Survey,
        fillingSurvey = fillingSurvey
    )
    val focusManager = LocalFocusManager.current
    val stepScroll = rememberScrollState()

    LaunchedEffect(visit.preparing, visit.visitId, visit.submitted) {
        when {
            visit.preparing || !visit.visitId.isNullOrBlank() || visit.submitted -> {
                step = OutpatientStep.Survey
            }
            step == OutpatientStep.Survey -> {
                step = OutpatientStep.Register
            }
        }
    }

    fun finishToHub() {
        vm.resetOutpatientForm()
        onBackToHub()
    }

    fun startAnotherPatient() {
        vm.resetOutpatientForm()
        patientReg = ""
        studyName = ""
        studySerial = StudyIds.SERIAL_MIN
        studyIdSuggested = false
        ageYears = ""
        sex = null
        administeredOn = LocalDate.now().toString()
        step = OutpatientStep.Register
    }

    // 등록번호를 넣으면 이 태블릿 병동 기록에서 Study ID를 찾아 채웁니다. 이미 직접 고른 값은 덮지 않습니다.
    LaunchedEffect(patientReg) {
        delay(400)
        if (studyName.isNotBlank() && !studyIdSuggested) return@LaunchedEffect
        val found = vm.suggestWardStudyId(patientReg)?.let { StudyIds.parse(it) }
        if (found != null) {
            studyName = found.study
            studySerial = found.serial
            studyIdSuggested = true
        } else if (studyIdSuggested) {
            studyName = ""
            studySerial = StudyIds.SERIAL_MIN
            studyIdSuggested = false
        }
    }

    fun startVisit(mismatchConfirmed: Boolean) {
        focusManager.clearFocus(force = true)
        vm.startOutpatientVisit(
            registrationNumber = patientReg,
            ageYearsRaw = ageYears,
            sexCode = sex?.code,
            administeredOnIsoDate = administeredOn,
            studyName = studyName,
            studySerial = studySerial,
            mismatchConfirmed = mismatchConfirmed
        )
    }

    visit.studyIdWarning?.let { warning ->
        AppConfirmDialog(
            title = "Study ID를 확인하세요",
            confirmText = "그대로 진행",
            onConfirm = { startVisit(mismatchConfirmed = true) },
            onDismiss = { vm.dismissOutpatientStudyIdWarning() },
            icon = R.drawable.ic_lucide_triangle_alert,
            body = AnnotatedString(warning),
            dismissText = "다시 고치기"
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = UtcDatePickerMillis.fromIsoDate(administeredOn),
            yearRange = UtcDatePickerMillis.YEAR_RANGE
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            UtcDatePickerMillis.toIsoDate(millis)?.let { iso ->
                                administeredOn = iso
                            }
                        }
                        showDatePicker = false
                    }
                ) { Text("선택") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "수술 후 외래 설문",
        onBackToHub = if (fillingSurvey || visit.submitted) null else ::finishToHub,
        fillBody = true,
        message = uiState.message,
        messageIsError = staffMessageLooksLikeError(uiState.message)
    ) {
        if (!fillingSurvey) {
            HospitalElevatedCard {
                StatusBadge(
                    text = when (step) {
                        OutpatientStep.Register -> "1 / 2 방문 정보"
                        OutpatientStep.Survey -> "2 / 2 설문"
                    },
                    tone = StatusTone.Info
                )
                Text(
                    "방문 정보 → QoR-15K · 통증 조절 만족도 · 사용성",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
        when (step) {
            OutpatientStep.Register -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll)
                        .staffTourTarget(StaffTourTarget.OutpatientForm),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = patientReg,
                        onValueChange = { patientReg = it },
                        label = { Text("환자등록번호") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    StudyIdPicker(
                        studyName = studyName,
                        serial = studySerial,
                        onStudyNameChange = {
                            studyName = it
                            studyIdSuggested = false
                        },
                        onSerialChange = {
                            // 미리 채운 번호를 휠이 다시 알려 오는 경우는 직접 고친 것으로 보지 않습니다.
                            if (it != studySerial) {
                                studySerial = it
                                studyIdSuggested = false
                            }
                        },
                        choices = StudyIds.OUTPATIENT_CHOICES,
                        showSerial = studyName.isNotBlank() && studyName != StudyIds.NO_STUDY_ID,
                        note = when {
                            studyName == StudyIds.NO_STUDY_ID ->
                                "병동 Study ID가 없는 외래 환자입니다. 외래 파일 이름에는 「${StudyIds.NO_STUDY_ID_FILE_TAG}」로 나갑니다."
                            studyIdSuggested -> "이 태블릿 병동 기록에서 찾은 Study ID입니다. 맞는지 확인하세요."
                            StudyIds.isNoneStudy(studyName) -> "병동에서 해당없음으로 등록된 환자면 그 번호를 고르세요."
                            studyName.isBlank() -> "병동에서 받은 Study ID를 고르세요. 다른 태블릿에서 등록한 환자도 같은 ID를 씁니다."
                            else -> null
                        }
                    )
                    OutlinedTextField(
                        value = ageYears,
                        onValueChange = { ageYears = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("나이") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Text("성별", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SelectableChoiceRow(
                            title = SexCode.Male.labelKo,
                            selected = sex == SexCode.Male,
                            onClick = { sex = SexCode.Male },
                            modifier = Modifier.weight(1f)
                        )
                        SelectableChoiceRow(
                            title = SexCode.Female.labelKo,
                            selected = sex == SexCode.Female,
                            onClick = { sex = SexCode.Female },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Box {
                        OutlinedTextField(
                            value = formatAdministeredDate(administeredOn),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("시행일") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true }
                        )
                    }
                    PrimaryBlueButton(
                        text = "설문 시작",
                        enabled = LocalStaffTour.current?.session == null,
                        onClick = { startVisit(mismatchConfirmed = false) }
                    )
                }
            }

            OutpatientStep.Survey -> {
                val visitId = visit.visitId
                if (visit.preparing || visitId.isNullOrBlank()) {
                    Text(
                        "설문을 준비하는 중입니다.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (visit.submitted) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(stepScroll),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        SuccessBanner(message = "외래 QoR-15K가 저장되었습니다.")
                        Text(
                            "등록번호 ${visit.patientRegistrationNumber.ifBlank { patientReg }}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "Study ID ${visit.studyId ?: StudyIds.NO_STUDY_ID}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PrimaryBlueButton(
                            text = "다음 환자",
                            onClick = { startAnotherPatient() }
                        )
                        SecondaryOutlineButton(
                            text = "직원 홈",
                            onClick = ::finishToHub
                        )
                    }
                } else {
                    OutpatientQorSurveyForm(
                        visitId = visitId,
                        vm = vm,
                        fillHeight = lockOuterScroll,
                        onStaffAbortConfirmed = ::finishToHub,
                        modifier = Modifier
                            .then(if (lockOuterScroll) Modifier.weight(1f).fillMaxSize() else Modifier)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, FlowPreview::class)
@Composable
private fun OutpatientQorSurveyForm(
    visitId: String,
    vm: MainViewModel,
    fillHeight: Boolean,
    onStaffAbortConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    var qor15Scores by remember(visitId) { mutableStateOf(List(15) { null as Int? }) }
    var satisfaction by remember(visitId) { mutableStateOf<Int?>(null) }
    var usability by remember(visitId) { mutableStateOf(OutpatientUsabilityAnswers.EMPTY) }
    var formPage by remember(visitId) { mutableIntStateOf(0) }
    var showSubmitConfirm by remember(visitId) { mutableStateOf(false) }
    var showStaffAbortConfirm by remember(visitId) { mutableStateOf(false) }
    var showIncompleteHighlight by remember(visitId) { mutableStateOf(false) }
    var incompleteDialogItems by remember(visitId) {
        mutableStateOf<List<IncompletePromItem>>(emptyList())
    }
    val totalPages = OutpatientFormIncomplete.TOTAL_PAGES
    val scope = rememberCoroutineScope()
    val fillClock = rememberFormActiveFillClock(visitId)
    val qor15Requesters = remember(visitId) { List(15) { BringIntoViewRequester() } }

    fun incompleteItems(): List<IncompletePromItem> =
        OutpatientFormIncomplete.all(qor15Scores, satisfaction, usability)

    fun updateQor15Score(index: Int, score: Int) {
        qor15Scores = qor15Scores.toMutableList().also { it[index] = score }
    }

    suspend fun persistDraft() {
        vm.autoSaveOutpatientVisit(
            visitId = visitId,
            qor15Scores = qor15Scores,
            painControlSatisfaction7 = satisfaction,
            usability = usability,
            activeFillMs = fillClock.snapshot()
        )
    }

    LaunchedEffect(visitId) {
        fillClock.onInteraction()
        snapshotFlow { Triple(qor15Scores, satisfaction, usability) }
            .drop(1)
            .debounce(450)
            .distinctUntilChanged()
            .collect { persistDraft() }
    }

    LaunchedEffect(formPage) {
        fillClock.onInteraction()
    }

    // 환자가 작성 중이므로 시스템 뒤로가기도 「의료진 종료」와 같은 확인을 거칩니다.
    BackHandler { showStaffAbortConfirm = true }

    Column(
        modifier = modifier
            .then(if (fillHeight) Modifier.fillMaxSize() else Modifier)
            .detectActiveFill(fillClock)
    ) {
        QuestionnairePageProgress(
            answeredCount = OutpatientFormIncomplete.answeredCount(qor15Scores, satisfaction, usability),
            totalCount = OutpatientFormIncomplete.REQUIRED_COUNT,
            currentPage = formPage,
            totalPages = totalPages
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StaffAbortOutlineButton(onClick = { showStaffAbortConfirm = true })
        }
        val highlightedIds = if (showIncompleteHighlight) {
            incompleteItems().map { it.id }.toSet()
        } else {
            emptySet()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.weight(1f) else Modifier)
        ) {
            when {
                formPage < OutpatientFormIncomplete.QOR_PAGES -> {
                    Qor15PagedPage(
                        pageIndex = formPage,
                        scores = qor15Scores,
                        onScoreChange = ::updateQor15Score,
                        requesters = qor15Requesters,
                        incompleteIds = highlightedIds
                    )
                }
                formPage == OutpatientFormIncomplete.PAGE_SATISFACTION -> {
                    val nrsScroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (fillHeight) {
                                    Modifier.fillMaxSize().verticalScroll(nrsScroll)
                                } else {
                                    Modifier
                                }
                            ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        PainControlSatisfactionPage(
                            value = satisfaction,
                            onValueChange = { satisfaction = it },
                            incomplete = OutpatientFormIncomplete.ID_PAIN_SATISFACTION in highlightedIds
                        )
                        GlobalBurdenPage(
                            value = usability.burden0to10,
                            onValueChange = { usability = usability.withBurden(it) },
                            incomplete = OutpatientUsability.ID_GLOBAL_BURDEN in highlightedIds
                        )
                    }
                }
                else -> {
                    UsabilityLikertPage(
                        pageOffset = formPage - OutpatientFormIncomplete.PAGE_LIKERT_FIRST,
                        scores = usability.paddedLikert(),
                        onScoreChange = { index, score ->
                            usability = usability.withLikert(index, score)
                        },
                        incompleteIds = highlightedIds
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (formPage > 0) {
                SecondaryOutlineButton(
                    text = "이전",
                    onClick = { formPage -= 1 },
                    modifier = Modifier.weight(1f)
                )
            }
            if (formPage < totalPages - 1) {
                EmphasizedSubmitButton(
                    text = "다음",
                    onClick = {
                        val missing = OutpatientFormIncomplete.onPage(formPage, incompleteItems())
                        if (missing.isNotEmpty()) {
                            showIncompleteHighlight = true
                            incompleteDialogItems = missing
                        } else {
                            showIncompleteHighlight = false
                            formPage += 1
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                EmphasizedSubmitButton(
                    text = "제출하기",
                    onClick = {
                        val missing = incompleteItems()
                        if (missing.isNotEmpty()) {
                            showIncompleteHighlight = true
                            incompleteDialogItems = missing
                            val firstPage = missing.first().page
                            if (firstPage != formPage) formPage = firstPage
                        } else {
                            showSubmitConfirm = true
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (incompleteDialogItems.isNotEmpty()) {
        IncompleteAnswersDialog(
            items = incompleteDialogItems,
            onDismiss = {
                val firstPage = incompleteDialogItems.firstOrNull()?.page
                incompleteDialogItems = emptyList()
                if (firstPage != null && firstPage != formPage) formPage = firstPage
            }
        )
    }
    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("설문을 제출할까요?") },
            text = { Text("제출하면 이 방문 기록은 수정할 수 없습니다.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSubmitConfirm = false
                        scope.launch {
                            persistDraft()
                            vm.submitOutpatientVisit(
                                visitId = visitId,
                                qor15Scores = qor15Scores,
                                painControlSatisfaction7 = satisfaction,
                                usability = usability,
                                activeFillMs = fillClock.snapshot()
                            )
                        }
                    }
                ) { Text("제출") }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("취소") }
            }
        )
    }
    if (showStaffAbortConfirm) {
        AlertDialog(
            onDismissRequest = { showStaffAbortConfirm = false },
            title = { Text("설문을 종료할까요?") },
            text = {
                Text("아직 제출되지 않았습니다. 종료하면 이 작성 화면으로 돌아올 수 없습니다. 환자가 작성 중이면 「이어서 작성」을 누르세요.")
            },
            confirmButton = {
                TextButton(onClick = { showStaffAbortConfirm = false }) { Text("이어서 작성") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStaffAbortConfirm = false
                        scope.launch {
                            persistDraft()
                            onStaffAbortConfirmed()
                        }
                    }
                ) { Text("종료") }
            }
        )
    }
}

@Composable
private fun PainControlSatisfactionPage(
    value: Int?,
    onValueChange: (Int) -> Unit,
    incomplete: Boolean
) {
    IncompleteQuestionFrame(incomplete = incomplete) {
        QuestionTitleRow {
            Text("통증 조절 만족도", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text = PainControlSatisfaction.QUESTION,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = PainControlSatisfaction.HINT,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IntegerScaleAndSlider(
            value = value,
            onValueChange = onValueChange,
            min = PainControlSatisfaction.MIN,
            max = PainControlSatisfaction.MAX,
            leftLabel = PainControlSatisfaction.LABEL_0,
            rightLabel = PainControlSatisfaction.LABEL_10
        )
    }
}

@Composable
internal fun GlobalBurdenPage(
    value: Int?,
    onValueChange: (Int) -> Unit,
    incomplete: Boolean
) {
    IncompleteQuestionFrame(incomplete = incomplete) {
        QuestionTitleRow {
            Text("A. 전반적 부담", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text = OutpatientUsability.QUESTION_BURDEN,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        IntegerScaleAndSlider(
            value = value,
            onValueChange = onValueChange,
            min = OutpatientUsability.BURDEN_MIN,
            max = OutpatientUsability.BURDEN_MAX,
            leftLabel = OutpatientUsability.LABEL_BURDEN_0,
            rightLabel = OutpatientUsability.LABEL_BURDEN_10
        )
    }
}

@Composable
internal fun UsabilityLikertPage(
    pageOffset: Int,
    scores: List<Int?>,
    onScoreChange: (Int, Int) -> Unit,
    incompleteIds: Set<String>,
    numberItems: Boolean = false
) {
    val start = pageOffset * OutpatientUsability.LIKERT_PER_PAGE
    val items = OutpatientUsability.likertItems.drop(start).take(OutpatientUsability.LIKERT_PER_PAGE)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("B. 사용성", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        items.forEachIndexed { offset, item ->
            val index = start + offset
            IncompleteQuestionFrame(incomplete = OutpatientUsability.likertId(index) in incompleteIds) {
                QuestionTitleRow {
                    Text(
                        text = if (numberItems) "${index + 1}. ${item.text}" else item.text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IntegerScaleAndSlider(
                    value = scores.getOrNull(index),
                    onValueChange = { onScoreChange(index, it) },
                    min = OutpatientUsability.LIKERT_MIN,
                    max = OutpatientUsability.LIKERT_MAX,
                    leftLabel = OutpatientUsability.likertLabelsKo.first(),
                    rightLabel = OutpatientUsability.likertLabelsKo.last()
                )
            }
            if (offset < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = 2.dp,
                    color = HospitalBrand.QuestionDivider
                )
            }
        }
    }
}

private fun formatAdministeredDate(isoDate: String): String =
    runCatching {
        LocalDate.parse(isoDate).format(
            DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREA)
        )
    }.getOrDefault(isoDate)
