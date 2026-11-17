@file:OptIn(ExperimentalFoundationApi::class, kotlinx.coroutines.FlowPreview::class)
package com.example.postopeprom.ui.patient

import com.example.postopeprom.R
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.DeviceUseFrequency
import com.example.postopeprom.domain.DigitalSelfEfficacy
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.domain.IncompletePromItem
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.PatientSurveyPaging
import com.example.postopeprom.domain.PromFormIncomplete
import com.example.postopeprom.domain.TimepointDeclinePolicy
import com.example.postopeprom.domain.Qor15Prompt
import com.example.postopeprom.domain.Qor15Prompts
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.staff.PreopOnboardingAssistanceSection
import com.example.postopeprom.ui.staff.GlobalBurdenPage
import com.example.postopeprom.ui.staff.UsabilityLikertPage
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.components.DeclineThisSurveyOutlineButton
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.IncompleteAnswersDialog
import com.example.postopeprom.ui.components.IncompleteQuestionFrame
import com.example.postopeprom.ui.components.IntegerScaleAndSlider
import com.example.postopeprom.ui.components.LoadingState
import com.example.postopeprom.ui.components.PatientAppHeader
import com.example.postopeprom.ui.components.QuestionnairePageProgress
import com.example.postopeprom.ui.components.QuestionTitleRow
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.StaffAbortOutlineButton
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
import com.example.postopeprom.ui.components.SuccessBanner
import com.example.postopeprom.ui.components.TabletContentContainer
import com.example.postopeprom.ui.components.detectActiveFill
import com.example.postopeprom.ui.components.rememberFormActiveFillClock
import com.example.postopeprom.ui.components.rememberQuestionnaireTelemetryHolder
import com.example.postopeprom.ui.theme.HospitalBrand
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private fun emptyQor15Scores(): List<Int?> = List(15) { null }

private enum class PromSurveyFormKind {
    Postoperative,
    PreopBaseline
}

private enum class WardInspectSurveyKind {
    General,
    Qor,
    Preop
}

private fun PromResponseEntity.qor15ScoresOrEmpty(): List<Int?> {
    val stored = listOf(
        qor15Breathing,
        qor15Eating,
        qor15Resting,
        qor15Sleeping,
        qor15Hygiene,
        qor15Communication,
        qor15Support,
        qor15Work,
        qor15EmotionControl,
        qor15Happiness,
        qor15ModeratePain,
        qor15SeverePain,
        qor15NauseaVomiting,
        qor15Anxiety,
        qor15Sadness
    )
    if (stored.all { it == null }) return emptyQor15Scores()
    return stored.map { score -> score?.coerceIn(0, 10) }
}

@Composable
fun PatientPromQuestionnaireSection(
    vm: MainViewModel,
    uiState: UiState,
    modifier: Modifier = Modifier,
    stickyLayout: Boolean = false
) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                vm.refreshCurrentPatientAssessment()
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(uiState.patientLoggedIn, uiState.lockedStudyId) {
        if (!uiState.patientLoggedIn || uiState.lockedStudyId.isBlank()) return@LaunchedEffect
        vm.refreshCurrentPatientAssessment()
        while (true) {
            delay(60_000)
            vm.refreshCurrentPatientAssessment()
        }
    }

    Column(
        modifier = modifier.then(if (stickyLayout) Modifier.fillMaxSize() else Modifier),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val cur = uiState.currentPatientAssessment
        var showDeclineConfirm by remember(cur.assessmentId) { mutableStateOf(false) }
        val th = cur.waitForNextSurvey?.targetHour ?: cur.targetHour
        val questionnaireTitle = if (th != null && (th in AppConstants.TARGET_HOURS || th == AppConstants.PREOP_BASELINE_TARGET_HOUR)) {
            AppConstants.patientQuestionnaireTitle(th)
        } else {
            "설문"
        }
        val windowCaption = th?.let { AppConstants.patientQuestionnaireWindowCaption(it) }
        if (cur.waitForNextSurvey == null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = when {
                            cur.canEnterData && cur.hasInProgressDraft -> "작성 중"
                            cur.canEnterData -> "작성 필요"
                            cur.patientFinalized -> "제출 완료"
                            else -> "안내"
                        },
                        tone = when {
                            cur.canEnterData && cur.hasInProgressDraft -> StatusTone.Current
                            cur.canEnterData -> StatusTone.Info
                            cur.patientFinalized -> StatusTone.Success
                            else -> StatusTone.Neutral
                        }
                    )
                    if (cur.canEnterData) {
                        Spacer(modifier = Modifier.weight(1f))
                        val declineEnabled = TimepointDeclinePolicy.isEnabled(th)
                        DeclineThisSurveyOutlineButton(
                            enabled = declineEnabled,
                            onClick = {
                                if (declineEnabled) showDeclineConfirm = true
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = questionnaireTitle,
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!windowCaption.isNullOrBlank() && cur.canEnterData) {
                            Text(
                                text = windowCaption,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val windowEnd = cur.windowEndInclusiveEpochMs
                    if (cur.canEnterData && windowEnd != null) {
                        WindowRemainingChip(
                            windowEndInclusiveEpochMs = windowEnd,
                            windowStartEpochMs = cur.windowStartEpochMs,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        }
        if (!cur.canEnterData && uiState.timepointProgress.isNotEmpty()) {
            // 2026-10-06 디자인: 진행 막대를 흰 카드에 담습니다.
            HospitalElevatedCard {
                TimepointProgressStrip(items = uiState.timepointProgress)
            }
        }

        val showBlockLoading = uiState.patientAssessmentRefreshing &&
            uiState.patientLoggedIn &&
            uiState.lockedStudyId.isNotBlank() &&
            cur.assessmentId == null &&
            cur.waitForNextSurvey == null &&
            cur.statusDescription.isBlank()

        val allAssessmentsDone = cur.assessmentId == null &&
            (cur.statusDescription.contains("모든 시간대") ||
                cur.statusDescription.contains("설문이 종료"))

        when {
            showBlockLoading -> {
                LoadingState(message = "평가 정보를 불러오는 중이에요.")
            }
            cur.canEnterData -> {
                HospitalElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (stickyLayout) Modifier.weight(1f) else Modifier)
                        .staffTourTarget(StaffTourTarget.InspectSurvey),
                    fillHeight = stickyLayout
                ) {
                    ActivePromForm(
                        vm = vm,
                        assessmentId = cur.assessmentId!!,
                        targetHour = cur.targetHour ?: 0,
                        windowEndInclusiveEpochMs = cur.windowEndInclusiveEpochMs,
                        stickyNavigation = stickyLayout,
                        showDeclineConfirm = showDeclineConfirm,
                        onShowDeclineConfirmChange = { showDeclineConfirm = it },
                        modifier = if (stickyLayout) Modifier.weight(1f) else Modifier
                    )
                }
            }
            cur.waitForNextSurvey != null -> {
                val wait = cur.waitForNextSurvey
                // 32시간부터는 창이 ±2시간이라 알람 선택지가 8개까지 늘어 화면을 넘을 수 있습니다.
                // 설문이 아닌 대기 화면만 남는 높이 안에서 스크롤합니다(2026-10-07).
                // 환자 로그인 중에는 바깥 스크롤이 잠겨 있으므로(PatientKioskScreen) 이때만 안쪽에서 스크롤합니다.
                PatientWaitSurveyCard(
                    wait = wait,
                    onReminderSlotSelected = { optionIndex ->
                        vm.setPatientReminderSlot(wait.targetHour, optionIndex)
                    },
                    modifier = if (uiState.patientLoggedIn) {
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                )
            }
            else -> {
                HospitalElevatedCard {
                    if (allAssessmentsDone) {
                        StatusBadge(text = "제출 완료", tone = StatusTone.Success)
                        SuccessBanner(message = "설문이 정상적으로 제출되었습니다.")
                        if (!cur.lastSubmittedAtLabel.isNullOrBlank()) {
                            Text(
                                text = "마지막 제출: ${cur.lastSubmittedAtLabel}" +
                                    (cur.lastSubmittedHour?.let { " · ${AppConstants.patientQuestionnaireTitle(it)}" } ?: ""),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "모든 시점의 작성이 끝났습니다. 감사합니다.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = cur.statusDescription.ifBlank { "지금은 작성할 설문이 없어요." },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LargeChoiceButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 2026-10-06 디자인: 고르면 남색 바탕 + 흰 글자 + 체크, 고르지 않으면 흰 바탕 테두리.
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .heightIn(min = 58.dp)
            .then(if (selected) Modifier.shadow(4.dp, shape) else Modifier)
            .clip(shape)
            .background(
                when {
                    selected -> HospitalBrand.Blue
                    !enabled -> HospitalBrand.SurfaceCanvas
                    else -> HospitalBrand.SurfaceCard
                }
            )
            .then(if (selected) Modifier else Modifier.border(1.dp, HospitalBrand.OutlineControl, shape))
            .semantics { this.selected = selected }
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_lucide_check),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.padding(end = 10.dp).size(24.dp)
            )
        }
        Text(
            text,
            fontSize = 21.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = when {
                selected -> Color.White
                !enabled -> HospitalBrand.TextFaint
                else -> HospitalBrand.TextStrong
            }
        )
    }
}

@Composable
private fun QuestionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        thickness = 1.dp,
        color = HospitalBrand.QuestionDivider
    )
}

@Composable
private fun NrsQuestion(
    title: String,
    description: String,
    value: Int?,
    onValueChange: (Int) -> Unit,
    enabled: Boolean,
    incomplete: Boolean = false,
    modifier: Modifier = Modifier
) {
    IncompleteQuestionFrame(incomplete = incomplete, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (incomplete) 0.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuestionTitleRow {
                Text(
                    text = title,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = description,
                fontSize = 19.sp,
                lineHeight = 26.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            IntegerScaleAndSlider(
                value = value,
                onValueChange = onValueChange,
                min = 0,
                max = 10,
                leftLabel = "전혀 없음",
                rightLabel = "가장 심함",
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VomitBlock(
    hadVomit: Boolean?,
    onHadVomitChange: (Boolean) -> Unit,
    timesWhenHad: Int,
    onTimesWhenHadChange: (Int) -> Unit,
    enabled: Boolean,
    incomplete: Boolean = false,
    modifier: Modifier = Modifier
) {
    IncompleteQuestionFrame(incomplete = incomplete, modifier = modifier) {
        val countRequester = remember { BringIntoViewRequester() }
        LaunchedEffect(hadVomit) {
            if (hadVomit == true) {
                delay(80)
                countRequester.bringIntoView()
            }
        }
        QuestionTitleRow { Text("구토", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold) }
        Text(
            "지난 설문 이후 토한 적이 있었는지 선택해 주세요.",
            fontSize = 19.sp,
            lineHeight = 26.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LargeChoiceButton(
                text = "없었어요",
                selected = hadVomit == false,
                enabled = enabled,
                onClick = { onHadVomitChange(false) },
                modifier = Modifier.weight(1f)
            )
            LargeChoiceButton(
                text = "있었어요",
                selected = hadVomit == true,
                enabled = enabled,
                onClick = { onHadVomitChange(true) },
                modifier = Modifier.weight(1f)
            )
        }
        if (hadVomit == true) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(countRequester),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "몇 번이었는지 골라 주세요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LargeChoiceButton(
                        text = "1번",
                        selected = timesWhenHad == 1,
                        enabled = enabled,
                        onClick = { onTimesWhenHadChange(1) },
                        modifier = Modifier.weight(1f)
                    )
                    LargeChoiceButton(
                        text = "2번",
                        selected = timesWhenHad == 2,
                        enabled = enabled,
                        onClick = { onTimesWhenHadChange(2) },
                        modifier = Modifier.weight(1f)
                    )
                    LargeChoiceButton(
                        text = "3번 이상",
                        selected = timesWhenHad == 3,
                        enabled = enabled,
                        onClick = { onTimesWhenHadChange(3) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelfEfficacyBlock(
    selected: Int?,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
    incomplete: Boolean = false,
    modifier: Modifier = Modifier
) {
    IncompleteQuestionFrame(incomplete = incomplete, modifier = modifier) {
        QuestionTitleRow {
            Text(
                text = DigitalSelfEfficacy.QUESTION,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            (DigitalSelfEfficacy.MIN..DigitalSelfEfficacy.MAX).forEach { score ->
                val label = DigitalSelfEfficacy.likertLabelsKo.getOrNull(score - 1).orEmpty()
                LargeChoiceButton(
                    text = "$score · $label",
                    selected = selected == score,
                    enabled = enabled,
                    onClick = { onSelect(score) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                )
            }
        }
    }
}

@Composable
private fun DeviceUseBlock(
    selected: DeviceUseFrequency?,
    onSelect: (DeviceUseFrequency) -> Unit,
    enabled: Boolean,
    incomplete: Boolean = false,
    modifier: Modifier = Modifier
) {
    IncompleteQuestionFrame(incomplete = incomplete, modifier = modifier) {
        QuestionTitleRow {
            Text(
                text = DeviceUseFrequency.QUESTION,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DeviceUseFrequency.entries.forEach { option ->
                LargeChoiceButton(
                    text = option.labelKo,
                    selected = selected == option,
                    enabled = enabled,
                    onClick = { onSelect(option) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                )
            }
        }
    }
}

@Composable
private fun BowelGasBlock(
    bowelGasPassed: Boolean?,
    onBowelGasPassedChange: (Boolean) -> Unit,
    enabled: Boolean,
    incomplete: Boolean = false,
    modifier: Modifier = Modifier
) {
    IncompleteQuestionFrame(incomplete = incomplete, modifier = modifier) {
        QuestionTitleRow { Text("장내 가스 배출", fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold) }
        Text(
            "수술 후 장내 가스 배출(방귀)이 되었나요?",
            fontSize = 19.sp,
            lineHeight = 26.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LargeChoiceButton(
                text = "예",
                selected = bowelGasPassed == true,
                enabled = enabled,
                onClick = { onBowelGasPassedChange(true) },
                modifier = Modifier.weight(1f)
            )
            LargeChoiceButton(
                text = "아니오",
                selected = bowelGasPassed == false,
                enabled = enabled,
                onClick = { onBowelGasPassedChange(false) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun Qor15QuestionRow(
    question: Qor15Prompt,
    score: Int?,
    reverseScoring: Boolean,
    onScoreChange: (Int) -> Unit,
    incomplete: Boolean = false,
    modifier: Modifier = Modifier
) {
    IncompleteQuestionFrame(incomplete = incomplete, modifier = modifier) {
        // 한 쪽 세 문항이 스크롤 없이 들어가도록 번호 칩을 문항 글과 같은 줄에 둡니다(2026-10-07).
        QuestionTitleRow {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = HospitalBrand.NeutralChip) {
                    Text(
                        text = "${question.number}번",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = HospitalBrand.TextLabel
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = question.text,
                    fontSize = 22.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = HospitalBrand.TextStrong
                )
            }
        }
        IntegerScaleAndSlider(
            value = score,
            onValueChange = onScoreChange,
            min = 0,
            max = 10,
            leftLabel = "전혀 그렇지 않았다",
            rightLabel = "항상 그랬다",
            reverseScoring = reverseScoring
        )
    }
}

@Composable
private fun Qor15PartBox(
    title: String,
    questions: List<Qor15Prompt>,
    scoreOffset: Int,
    scores: List<Int?>,
    onScoreChange: (Int, Int) -> Unit,
    requesters: List<BringIntoViewRequester>,
    incompleteIds: Set<String> = emptySet()
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong)
        questions.forEachIndexed { localIndex, question ->
            val itemIndex = scoreOffset + localIndex
            Qor15QuestionRow(
                question = question,
                score = scores.getOrNull(itemIndex),
                reverseScoring = PatientSurveyPaging.qorItemReverseScoring(itemIndex),
                onScoreChange = { score -> onScoreChange(itemIndex, score) },
                incomplete = PromFormIncomplete.qorId(itemIndex) in incompleteIds,
                modifier = Modifier.bringIntoViewRequester(requesters[itemIndex])
            )
            if (localIndex < questions.lastIndex) {
                QuestionDivider()
            }
        }
    }
}

@Composable
private fun Qor15Part2Instruction() {
    // 2026-10-06 디자인: 파란 안내 상자 + 정보 아이콘. 문구는 바꾸지 않습니다.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = HospitalBrand.InfoBorder, shape = RoundedCornerShape(18.dp))
            .background(color = HospitalBrand.InfoBg, shape = RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(28.dp).background(HospitalBrand.Blue, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("i", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "이 장은 증상에 대한 질문입니다. 그런 증상이 전혀 없었으면 왼쪽 「전혀 그렇지 않았다」를 고르세요.",
                fontSize = 19.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Bold,
                color = HospitalBrand.Blue
            )
            Text(
                text = "예: 통증이 전혀 없었으면 → 왼쪽 「전혀 그렇지 않았다」",
                fontSize = 17.sp,
                color = HospitalBrand.ChipText
            )
            Text(
                text = "예: 통증이 계속 있었으면 → 오른쪽 「항상 그랬다」",
                fontSize = 17.sp,
                color = HospitalBrand.ChipText
            )
        }
    }
}

@Composable
internal fun Qor15PagedPage(
    pageIndex: Int,
    scores: List<Int?>,
    onScoreChange: (Int, Int) -> Unit,
    requesters: List<BringIntoViewRequester>,
    incompleteIds: Set<String> = emptySet()
) {
    val itemRange = PatientSurveyPaging.qorItemIndices(pageIndex)
    if (itemRange.isEmpty()) return
    val questions = Qor15Prompts.ALL.slice(itemRange)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (PatientSurveyPaging.isPart2IntroPage(pageIndex)) {
            Qor15Part2Instruction()
        }
        Qor15PartBox(
            title = PatientSurveyPaging.qorPageTitle(pageIndex),
            questions = questions,
            scoreOffset = itemRange.first,
            scores = scores,
            onScoreChange = onScoreChange,
            requesters = requesters,
            incompleteIds = incompleteIds
        )
    }
}

@Composable
private fun WardPromPageContent(
    formPage: Int,
    showBowelGasQuestion: Boolean,
    showDeviceUseQuestion: Boolean = false,
    deviceUseFrequency: DeviceUseFrequency? = null,
    onDeviceUseFrequency: (DeviceUseFrequency) -> Unit = {},
    showSelfEfficacyQuestion: Boolean = false,
    selfEfficacy1to5: Int? = null,
    onSelfEfficacy: (Int) -> Unit = {},
    painRest: Int?,
    onPainRest: (Int) -> Unit,
    painMove: Int?,
    onPainMove: (Int) -> Unit,
    nausea: Int?,
    onNausea: (Int) -> Unit,
    drowsiness: Int?,
    onDrowsiness: (Int) -> Unit,
    dizziness: Int?,
    onDizziness: (Int) -> Unit,
    hadVomit: Boolean?,
    onHadVomit: (Boolean) -> Unit,
    vomitTimes: Int,
    onVomitTimes: (Int) -> Unit,
    bowelGasPassed: Boolean?,
    onBowelGasPassed: (Boolean) -> Unit,
    qor15Scores: List<Int?>,
    onQor15Score: (Int, Int) -> Unit,
    highlightedIds: Set<String>,
    painRestRequester: BringIntoViewRequester,
    painMoveRequester: BringIntoViewRequester,
    nauseaRequester: BringIntoViewRequester,
    drowsinessRequester: BringIntoViewRequester,
    dizzinessRequester: BringIntoViewRequester,
    vomitRequester: BringIntoViewRequester,
    bowelGasRequester: BringIntoViewRequester,
    qor15Requesters: List<BringIntoViewRequester>
) {
    when {
        showSelfEfficacyQuestion && formPage == PromFormIncomplete.selfEfficacyPage() -> {
            SelfEfficacyBlock(
                selected = selfEfficacy1to5,
                onSelect = onSelfEfficacy,
                enabled = true,
                incomplete = PromFormIncomplete.ID_SELF_EFFICACY in highlightedIds
            )
        }
        showDeviceUseQuestion && formPage == PromFormIncomplete.deviceUsePage(showSelfEfficacyQuestion) -> {
            DeviceUseBlock(
                selected = deviceUseFrequency,
                onSelect = onDeviceUseFrequency,
                enabled = true,
                incomplete = PromFormIncomplete.ID_DEVICE_USE in highlightedIds
            )
        }
        formPage == PromFormIncomplete.painPage(showDeviceUseQuestion, showSelfEfficacyQuestion) -> {
            NrsQuestion(
                title = "안정 시 통증",
                description = "침상에 편안히 누워 있을 때의 통증 정도를 선택해 주세요.",
                value = painRest,
                onValueChange = onPainRest,
                enabled = true,
                incomplete = PromFormIncomplete.ID_PAIN_REST in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(painRestRequester)
            )
            QuestionDivider()
            NrsQuestion(
                title = "활동 시 통증",
                description = "침상에 누워 있다가 몸을 일으켜 앉을 때, 또는 몸을 일으키려 할 때의 통증 정도를 선택해 주세요.",
                value = painMove,
                onValueChange = onPainMove,
                enabled = true,
                incomplete = PromFormIncomplete.ID_PAIN_MOVE in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(painMoveRequester)
            )
            QuestionDivider()
            NrsQuestion(
                title = "메스꺼움",
                description = "속이 메스껍거나 울렁거리는 정도를 선택해 주세요.",
                value = nausea,
                onValueChange = onNausea,
                enabled = true,
                incomplete = PromFormIncomplete.ID_NAUSEA in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(nauseaRequester)
            )
        }
        formPage == PromFormIncomplete.symptomsPage(showDeviceUseQuestion, showSelfEfficacyQuestion) -> {
            NrsQuestion(
                title = "졸림",
                description = "지금 졸리거나 멍해서 깨어 있기 어려운 정도를 선택해 주세요.",
                value = drowsiness,
                onValueChange = onDrowsiness,
                enabled = true,
                incomplete = PromFormIncomplete.ID_DROWSINESS in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(drowsinessRequester)
            )
            QuestionDivider()
            NrsQuestion(
                title = "어지러움",
                description = "지금 가만히 있거나 움직일 때 어지럽거나 휘청거리는 느낌이 있습니까?",
                value = dizziness,
                onValueChange = onDizziness,
                enabled = true,
                incomplete = PromFormIncomplete.ID_DIZZINESS in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(dizzinessRequester)
            )
            QuestionDivider()
            VomitBlock(
                hadVomit = hadVomit,
                onHadVomitChange = { v ->
                    onHadVomit(v)
                    if (v) onVomitTimes(vomitTimes.coerceIn(1, 3))
                },
                timesWhenHad = vomitTimes,
                onTimesWhenHadChange = onVomitTimes,
                enabled = true,
                incomplete = PromFormIncomplete.ID_VOMIT in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(vomitRequester)
            )
        }
        formPage == PromFormIncomplete.bowelPage(showDeviceUseQuestion, showSelfEfficacyQuestion) && showBowelGasQuestion -> {
            BowelGasBlock(
                bowelGasPassed = bowelGasPassed,
                onBowelGasPassedChange = onBowelGasPassed,
                enabled = true,
                incomplete = PromFormIncomplete.ID_BOWEL_GAS in highlightedIds,
                modifier = Modifier.bringIntoViewRequester(bowelGasRequester)
            )
        }
        else -> {
            Qor15PagedPage(
                pageIndex = formPage - PromFormIncomplete.qorFirstPage(
                    showBowelGasQuestion,
                    showDeviceUseQuestion,
                    showSelfEfficacyQuestion
                ),
                scores = qor15Scores,
                onScoreChange = onQor15Score,
                requesters = qor15Requesters,
                incompleteIds = highlightedIds
            )
        }
    }
}

@Composable
private fun ActivePromForm(
    vm: MainViewModel,
    assessmentId: String,
    targetHour: Int,
    formKind: PromSurveyFormKind = PromSurveyFormKind.Postoperative,
    windowEndInclusiveEpochMs: Long? = null,
    onPreopSubmitted: () -> Unit = {},
    stickyNavigation: Boolean = false,
    showDeclineConfirm: Boolean = false,
    onShowDeclineConfirmChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var includeQor15 by remember(assessmentId) { mutableStateOf(AppConstants.includesQor15(targetHour)) }
    val isPreop = formKind == PromSurveyFormKind.PreopBaseline
    val showDeviceUseQuestion = false
    val showSelfEfficacyQuestion = isPreop
    var deviceUseFrequency by remember(assessmentId) { mutableStateOf<DeviceUseFrequency?>(null) }
    var selfEfficacy1to5 by remember(assessmentId) { mutableStateOf<Int?>(null) }
    var painRest by remember(assessmentId) { mutableStateOf<Int?>(null) }
    var painMove by remember(assessmentId) { mutableStateOf<Int?>(null) }
    var nausea by remember(assessmentId) { mutableStateOf<Int?>(null) }
    var drowsiness by remember(assessmentId) { mutableStateOf<Int?>(null) }
    var dizziness by remember(assessmentId) { mutableStateOf<Int?>(null) }
    var hadVomit by remember(assessmentId) { mutableStateOf<Boolean?>(null) }
    var vomitTimes by remember(assessmentId) { mutableIntStateOf(1) }
    var showBowelGasQuestion by remember(assessmentId, formKind) {
        mutableStateOf(!isPreop)
    }
    var bowelGasPassed by remember(assessmentId) { mutableStateOf<Boolean?>(null) }
    var qor15Scores by remember(assessmentId) { mutableStateOf(emptyQor15Scores()) }
    var validationMessage by remember(assessmentId) { mutableStateOf("") }
    var draftLoaded by remember(assessmentId) { mutableStateOf(false) }
    var formPage by remember(assessmentId) { mutableIntStateOf(0) }
    var showSubmitConfirm by remember(assessmentId) { mutableStateOf(false) }
    var submitting by remember(assessmentId) { mutableStateOf(false) }
    var showIncompleteHighlight by remember(assessmentId) { mutableStateOf(false) }
    var incompleteDialogItems by remember(assessmentId) {
        mutableStateOf<List<IncompletePromItem>>(emptyList())
    }
    var pendingFocusId by remember(assessmentId) { mutableStateOf<String?>(null) }
    val totalPages = PromFormIncomplete.totalPages(
        showBowelGasQuestion,
        includeQor15,
        showDeviceUseQuestion,
        showSelfEfficacyQuestion
    )
    val scope = rememberCoroutineScope()
    val fillClock = rememberFormActiveFillClock(assessmentId)
    val telemetry = rememberQuestionnaireTelemetryHolder(assessmentId)
    var firstAnswerRecorded by remember(assessmentId) { mutableStateOf(false) }
    val pageTopRequester = remember(assessmentId) { BringIntoViewRequester() }
    val painRestRequester = remember(assessmentId) { BringIntoViewRequester() }
    val painMoveRequester = remember(assessmentId) { BringIntoViewRequester() }
    val nauseaRequester = remember(assessmentId) { BringIntoViewRequester() }
    val drowsinessRequester = remember(assessmentId) { BringIntoViewRequester() }
    val dizzinessRequester = remember(assessmentId) { BringIntoViewRequester() }
    val vomitRequester = remember(assessmentId) { BringIntoViewRequester() }
    val bowelGasRequester = remember(assessmentId) { BringIntoViewRequester() }
    val qor15Requesters = remember(assessmentId) { List(15) { BringIntoViewRequester() } }

    fun vomitingCountForSave(): Int? =
        when (hadVomit) {
            null -> null
            false -> 0
            true -> vomitTimes.coerceIn(1, 3)
        }
    fun qor15ScoresForSave(): List<Int?>? =
        if (includeQor15) qor15Scores else null
    fun updateQor15Score(index: Int, score: Int) {
        qor15Scores = qor15Scores.toMutableList().also { scores ->
            if (index in scores.indices) scores[index] = score.coerceIn(0, 10)
        }
    }
    suspend fun persistDraft(): Boolean = if (isPreop) {
        vm.autoSavePreopProm(
            assessmentId = assessmentId,
            painRest = painRest,
            painMovement = painMove,
            nausea = nausea,
            drowsiness = drowsiness,
            dizziness = dizziness,
            vomitingCount = vomitingCountForSave(),
            vomitingAnswered = hadVomit != null,
            bowelGasPassed = false,
            bowelGasAnswered = true,
            qor15Scores = qor15ScoresForSave(),
            activeFillMs = fillClock.snapshot(),
            deviceUseFrequency = deviceUseFrequency?.code,
            selfEfficacy1to5 = selfEfficacy1to5
        )
    } else {
        vm.autoSavePatientProm(
            assessmentId = assessmentId,
            painRest = painRest,
            painMovement = painMove,
            nausea = nausea,
            drowsiness = drowsiness,
            dizziness = dizziness,
            vomitingCount = vomitingCountForSave(),
            vomitingAnswered = hadVomit != null,
            bowelGasPassed = showBowelGasQuestion && bowelGasPassed == true,
            bowelGasAnswered = !showBowelGasQuestion || bowelGasPassed != null,
            qor15Scores = qor15ScoresForSave(),
            activeFillMs = fillClock.snapshot()
        )
    }
    fun incompleteItems(): List<IncompletePromItem> = PromFormIncomplete.all(
        painRest = painRest,
        painMovement = painMove,
        nausea = nausea,
        drowsiness = drowsiness,
        dizziness = dizziness,
        hadVomit = hadVomit,
        showBowelGasQuestion = showBowelGasQuestion,
        bowelGasPassed = bowelGasPassed,
        includeQor15 = includeQor15,
        qor15Scores = qor15Scores,
        showDeviceUseQuestion = showDeviceUseQuestion,
        deviceUseFrequency = deviceUseFrequency,
        showSelfEfficacyQuestion = showSelfEfficacyQuestion,
        selfEfficacy1to5 = selfEfficacy1to5
    )

    fun requesterFor(id: String): BringIntoViewRequester? = when (id) {
        PromFormIncomplete.ID_SELF_EFFICACY -> pageTopRequester
        PromFormIncomplete.ID_DEVICE_USE -> pageTopRequester
        PromFormIncomplete.ID_PAIN_REST -> painRestRequester
        PromFormIncomplete.ID_PAIN_MOVE -> painMoveRequester
        PromFormIncomplete.ID_NAUSEA -> nauseaRequester
        PromFormIncomplete.ID_DROWSINESS -> drowsinessRequester
        PromFormIncomplete.ID_DIZZINESS -> dizzinessRequester
        PromFormIncomplete.ID_VOMIT -> vomitRequester
        PromFormIncomplete.ID_BOWEL_GAS -> bowelGasRequester
        else -> {
            val qorIndex = id.removePrefix("qor-").toIntOrNull()
            if (qorIndex != null && qorIndex in qor15Requesters.indices) {
                qor15Requesters[qorIndex]
            } else {
                null
            }
        }
    }

    fun openIncompleteDialog(items: List<IncompletePromItem>) {
        if (items.isEmpty()) return
        showIncompleteHighlight = true
        incompleteDialogItems = items
        val firstPage = items.first().page
        if (formPage != firstPage) formPage = firstPage
    }

    fun closeIncompleteDialogAndFocus() {
        val firstId = incompleteDialogItems.firstOrNull()?.id
        incompleteDialogItems = emptyList()
        if (firstId != null) pendingFocusId = firstId
    }

    LaunchedEffect(formPage, pendingFocusId, draftLoaded) {
        if (!draftLoaded) return@LaunchedEffect
        fillClock.onInteraction()
        val focusId = pendingFocusId
        if (focusId != null) {
            delay(50)
            requesterFor(focusId)?.bringIntoView()
            pendingFocusId = null
        }
    }

    LaunchedEffect(totalPages) {
        if (formPage >= totalPages) {
            formPage = (totalPages - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(assessmentId, formKind) {
        draftLoaded = false
        vm.loadPromDraft(assessmentId) { existing, shouldAskBowelGas, qor ->
            showBowelGasQuestion = !isPreop && shouldAskBowelGas
            if (qor != null) includeQor15 = qor
            if (existing != null) {
                deviceUseFrequency = if (isPreop) {
                    DeviceUseFrequency.fromCode(existing.deviceUseFrequency)
                } else {
                    null
                }
                painRest = existing.painRestNrs
                painMove = existing.painMovementNrs
                nausea = existing.nauseaScore
                drowsiness = existing.sedationScore
                dizziness = existing.dizzinessScore
                bowelGasPassed = if (shouldAskBowelGas && existing.bowelGasAnswered) existing.bowelGasPassed else null
                qor15Scores = existing.qor15ScoresOrEmpty()
                val vc = existing.vomitingCount
                if (!existing.vomitingAnswered) {
                    hadVomit = null
                    vomitTimes = 1
                } else if ((vc ?: 0) <= 0) {
                    hadVomit = false
                    vomitTimes = 1
                } else {
                    hadVomit = true
                    vomitTimes = (vc ?: 1).coerceIn(1, 3)
                }
            } else {
                deviceUseFrequency = null
                painRest = null
                painMove = null
                nausea = null
                drowsiness = null
                dizziness = null
                hadVomit = null
                vomitTimes = 1
                bowelGasPassed = null
                qor15Scores = emptyQor15Scores()
            }
            fillClock.restore(existing?.activeFillMs ?: 0L)
            fillClock.onInteraction()
            firstAnswerRecorded = existing != null && (
                existing.painRestNrs != null ||
                    existing.painMovementNrs != null ||
                    existing.nauseaScore != null ||
                    existing.deviceUseFrequency != null
                )
            vm.loadQuestionnaireTelemetry(assessmentId) { open, first ->
                telemetry.restore(open, first)
                telemetry.open()
                if (first != null) firstAnswerRecorded = true
                vm.persistQuestionnaireTelemetry(assessmentId, telemetry.state)
            }
            draftLoaded = true
        }
        if (isPreop) {
            selfEfficacy1to5 = vm.selfEfficacyForAssessment(assessmentId)
        }
    }

    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, assessmentId, draftLoaded) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE && draftLoaded) {
                scope.launch { persistDraft() }
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose {
            owner.lifecycle.removeObserver(obs)
            // 뒤로가기로 화면이 바로 닫히면 0.45초 debounce 중인 마지막 답이 사라지지 않게 합니다.
            // 제출된 시점은 저장 쪽 트랜잭션이 거절합니다.
            if (draftLoaded) vm.persistAfterScreenCloses { persistDraft() }
        }
    }

    LaunchedEffect(assessmentId, draftLoaded) {
        if (!draftLoaded) return@LaunchedEffect
        snapshotFlow {
            listOf(
                deviceUseFrequency,
                selfEfficacy1to5,
                painRest,
                painMove,
                nausea,
                drowsiness,
                dizziness,
                hadVomit,
                vomitTimes,
                showBowelGasQuestion,
                bowelGasPassed,
                qor15Scores
            )
        }
            .drop(1)
            .debounce(450)
            .distinctUntilChanged()
            .collect {
                if (!firstAnswerRecorded) {
                    val answered = painRest != null ||
                        painMove != null ||
                        nausea != null ||
                        selfEfficacy1to5 != null ||
                        deviceUseFrequency != null ||
                        qor15Scores.any { score -> score != null }
                    if (answered) {
                        telemetry.interaction(isFirstAnswer = true)
                        firstAnswerRecorded = true
                        vm.persistQuestionnaireTelemetry(assessmentId, telemetry.state)
                    }
                }
                persistDraft()
            }
    }

    LaunchedEffect(assessmentId, isPreop, windowEndInclusiveEpochMs, draftLoaded) {
        if (isPreop || !draftLoaded) return@LaunchedEffect
        val windowEnd = windowEndInclusiveEpochMs ?: return@LaunchedEffect
        val remainingMs = windowEnd - System.currentTimeMillis()
        if (remainingMs >= 0L) {
            delay(remainingMs + 1L)
        }
        persistDraft()
        showSubmitConfirm = false
        vm.refreshCurrentPatientAssessment()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (stickyNavigation) Modifier.fillMaxSize() else Modifier)
            .detectActiveFill(fillClock) {
                telemetry.interaction(isFirstAnswer = false)
            }
    ) {
    if (!draftLoaded) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp
                )
                Text(
                    text = "이전에 적은 내용을 불러오는 중이에요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        QuestionnairePageProgress(
            answeredCount = PromFormIncomplete.answeredCount(
                painRest = painRest,
                painMovement = painMove,
                nausea = nausea,
                drowsiness = drowsiness,
                dizziness = dizziness,
                hadVomit = hadVomit,
                showBowelGasQuestion = showBowelGasQuestion,
                bowelGasPassed = bowelGasPassed,
                includeQor15 = includeQor15,
                qor15Scores = qor15Scores,
                showDeviceUseQuestion = showDeviceUseQuestion,
                deviceUseFrequency = deviceUseFrequency,
                showSelfEfficacyQuestion = showSelfEfficacyQuestion,
                selfEfficacy1to5 = selfEfficacy1to5
            ),
            totalCount = PromFormIncomplete.requiredCount(
                showBowelGasQuestion,
                includeQor15,
                showDeviceUseQuestion,
                showSelfEfficacyQuestion
            ),
            currentPage = formPage,
            totalPages = totalPages,
            modifier = Modifier.bringIntoViewRequester(pageTopRequester)
        )
        if (validationMessage.isNotBlank()) {
            Text(
                text = validationMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
        }
        val highlightedIds = if (showIncompleteHighlight) {
            incompleteItems().map { it.id }.toSet()
        } else {
            emptySet()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (stickyNavigation) Modifier.weight(1f) else Modifier)
        ) {
            WardPromPageContent(
                formPage = formPage,
                showBowelGasQuestion = showBowelGasQuestion,
                showDeviceUseQuestion = showDeviceUseQuestion,
                deviceUseFrequency = deviceUseFrequency,
                onDeviceUseFrequency = { deviceUseFrequency = it },
                showSelfEfficacyQuestion = showSelfEfficacyQuestion,
                selfEfficacy1to5 = selfEfficacy1to5,
                onSelfEfficacy = { selfEfficacy1to5 = it },
                painRest = painRest,
                onPainRest = { painRest = it },
                painMove = painMove,
                onPainMove = { painMove = it },
                nausea = nausea,
                onNausea = { nausea = it },
                drowsiness = drowsiness,
                onDrowsiness = { drowsiness = it },
                dizziness = dizziness,
                onDizziness = { dizziness = it },
                hadVomit = hadVomit,
                onHadVomit = { hadVomit = it },
                vomitTimes = vomitTimes,
                onVomitTimes = { vomitTimes = it },
                bowelGasPassed = bowelGasPassed,
                onBowelGasPassed = { bowelGasPassed = it },
                qor15Scores = qor15Scores,
                onQor15Score = ::updateQor15Score,
                highlightedIds = highlightedIds,
                painRestRequester = painRestRequester,
                painMoveRequester = painMoveRequester,
                nauseaRequester = nauseaRequester,
                drowsinessRequester = drowsinessRequester,
                dizzinessRequester = dizzinessRequester,
                vomitRequester = vomitRequester,
                bowelGasRequester = bowelGasRequester,
                qor15Requesters = qor15Requesters
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (formPage > 0) {
                SecondaryOutlineButton(
                    text = "이전",
                    leadingIcon = R.drawable.ic_lucide_arrow_left,
                    onClick = {
                        formPage -= 1
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            if (formPage < totalPages - 1) {
                EmphasizedSubmitButton(
                    text = "다음",
                    trailingIcon = R.drawable.ic_lucide_arrow_right,
                    onClick = {
                        val missing = PromFormIncomplete.onPage(formPage, incompleteItems())
                        if (missing.isNotEmpty()) {
                            openIncompleteDialog(missing)
                        } else {
                            showIncompleteHighlight = false
                            validationMessage = ""
                            formPage += 1
                        }
                    },
                    modifier = Modifier.weight(1.6f)
                )
            } else {
                EmphasizedSubmitButton(
                    text = "제출하기",
                    onClick = {
                        scope.launch {
                            if (!isPreop &&
                                windowEndInclusiveEpochMs != null &&
                                System.currentTimeMillis() > windowEndInclusiveEpochMs
                            ) {
                                persistDraft()
                                vm.refreshCurrentPatientAssessment()
                                return@launch
                            }
                            val missing = incompleteItems()
                            if (missing.isNotEmpty()) {
                                openIncompleteDialog(missing)
                                return@launch
                            }
                            validationMessage = ""
                            showIncompleteHighlight = false
                            showSubmitConfirm = true
                        }
                    },
                    modifier = Modifier.weight(1.6f)
                )
            }
        }
        if (incompleteDialogItems.isNotEmpty()) {
            IncompleteAnswersDialog(
                items = incompleteDialogItems,
                onDismiss = { closeIncompleteDialogAndFocus() }
            )
        }
        if (showSubmitConfirm) {
            AlertDialog(
                onDismissRequest = { showSubmitConfirm = false },
                title = { Text("제출하면 수정할 수 없습니다") },
                text = {
                    Text("제출하면 이 설문을 다시 고칠 수 없습니다.")
                },
                confirmButton = {
                    Button(
                        enabled = !submitting,
                        onClick = {
                            if (submitting) return@Button
                            submitting = true
                            scope.launch {
                                try {
                                    persistDraft()
                                    vm.saveQuestionnaireTelemetryNow(
                                        assessmentId,
                                        telemetry.submit()
                                    )
                                    if (!isPreop &&
                                        windowEndInclusiveEpochMs != null &&
                                        System.currentTimeMillis() > windowEndInclusiveEpochMs
                                    ) {
                                        vm.refreshCurrentPatientAssessment()
                                        return@launch
                                    }
                                    if (isPreop) {
                                        if (vm.finalizePreopProm(assessmentId, fillClock.snapshot())) {
                                            onPreopSubmitted()
                                        } else {
                                            validationMessage = "제출하지 못했습니다. 잠시 후 다시 시도해 주세요."
                                        }
                                    } else {
                                        if (!vm.finalizePatientProm(assessmentId, fillClock.snapshot())) {
                                            validationMessage = "제출하지 못했습니다. 입력 창이 지났으면 의료진에게 알려 주세요."
                                        }
                                    }
                                } finally {
                                    submitting = false
                                    showSubmitConfirm = false
                                }
                            }
                        }
                    ) { Text(if (submitting) "제출 중" else "제출하기") }
                },
                dismissButton = {
                    TextButton(onClick = { showSubmitConfirm = false }) { Text("취소") }
                }
            )
        }
        if (showDeclineConfirm && TimepointDeclinePolicy.isEnabled(targetHour)) {
            AlertDialog(
                onDismissRequest = { onShowDeclineConfirmChange(false) },
                title = { Text("이번 설문만 거부") },
                text = {
                    Text(
                        "지금 열려 있는 ${AppConstants.timepointLabel(targetHour)} 설문만 거부합니다. " +
                            "이 시점은 다시 작성하지 않습니다. 연구 참여 자체를 중단하려면 의료진에게 말해 주세요."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onShowDeclineConfirmChange(false)
                            scope.launch {
                                persistDraft()
                                vm.declineCurrentTimepoint(assessmentId)
                            }
                        }
                    ) { Text("거부") }
                },
                dismissButton = {
                    TextButton(onClick = { onShowDeclineConfirmChange(false) }) { Text("취소") }
                }
            )
        }
    }
    }
}

@Composable
fun PreopPromQuestionnaireSection(
    vm: MainViewModel,
    uiState: UiState,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false
) {
    val preop = uiState.preopSurvey
    val assessmentId = preop.assessmentId

    Column(
        modifier = modifier.then(if (fillHeight) Modifier.fillMaxSize() else Modifier),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AppConstants.patientQuestionnaireTitle(AppConstants.PREOP_BASELINE_TARGET_HOUR),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (!assessmentId.isNullOrBlank() && !preop.submitted && !preop.declined && !preop.preparing) {
                DeclineThisSurveyOutlineButton(enabled = false, onClick = {})
            }
        }
        when {
            preop.preparing -> {
                LoadingState(message = "설문 정보를 준비하는 중이에요.")
            }
            preop.declined -> {
                HospitalElevatedCard {
                    SuccessBanner(message = "이번 수술 전 설문을 거부했습니다. 다른 환자는 등록번호를 새로 입력해 주세요.")
                }
            }
            preop.submitted && !assessmentId.isNullOrBlank() -> {
                HospitalElevatedCard {
                    StatusBadge(text = "제출 완료", tone = StatusTone.Success)
                    SuccessBanner(message = "설문이 정상적으로 제출되었습니다.")
                    Text(
                        text = if (
                            preop.onboardingAssistanceSaved ||
                                PatientUiInspect.isInspectId(assessmentId)
                        ) {
                            "다른 환자는 등록번호를 새로 입력해 주세요."
                        } else {
                            "바로 아래 도움 수준을 기록해 주세요."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!PatientUiInspect.isInspectId(assessmentId)) {
                    var pendingLevel by remember(preop.studyId, preop.assessmentId) {
                        mutableStateOf(preop.onboardingAssistanceLevel)
                    }
                    LaunchedEffect(preop.onboardingAssistanceLevel) {
                        pendingLevel = preop.onboardingAssistanceLevel
                    }
                    PreopOnboardingAssistanceSection(
                        selectedLevel = pendingLevel,
                        saved = preop.onboardingAssistanceSaved,
                        onSelectLevel = { pendingLevel = it },
                        onSave = {
                            val level = pendingLevel
                            if (level != null) vm.recordPreopOnboardingAssistance(level)
                        }
                    )
                }
            }
            !assessmentId.isNullOrBlank() -> {
                HospitalElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.weight(1f) else Modifier),
                    fillHeight = fillHeight
                ) {
                    ActivePromForm(
                        vm = vm,
                        assessmentId = assessmentId,
                        targetHour = AppConstants.PREOP_BASELINE_TARGET_HOUR,
                        formKind = PromSurveyFormKind.PreopBaseline,
                        onPreopSubmitted = vm::onPreopSurveySubmitted,
                        stickyNavigation = fillHeight,
                        modifier = if (fillHeight) Modifier.weight(1f) else Modifier
                    )
                }
            }
            preop.patientRegistrationNumber.trim().isNotBlank() -> {
                HospitalElevatedCard {
                    Text(
                        text = "등록번호를 확인한 뒤 위에서 「설문 시작」을 눌러 주세요.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                HospitalElevatedCard {
                    Text(
                        text = "환자등록번호를 입력하면 설문 항목이 표시됩니다.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun Qor15PreviewScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialPane: InspectPreviewPane = InspectPreviewPane.WardSurvey,
    forceAlarmTab: Boolean? = null
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var pane by remember { mutableStateOf(initialPane) }
    LaunchedEffect(forceAlarmTab, initialPane) {
        pane = when {
            forceAlarmTab == true -> InspectPreviewPane.AlarmOptions
            forceAlarmTab == false -> InspectPreviewPane.WardSurvey
            else -> initialPane
        }
    }
    var inspectKind by remember { mutableStateOf(WardInspectSurveyKind.Qor) }
    var formPage by remember { mutableIntStateOf(0) }
    var deviceUseFrequency by remember { mutableStateOf<DeviceUseFrequency?>(null) }
    var selfEfficacy1to5 by remember { mutableStateOf<Int?>(null) }
    var painRest by remember { mutableStateOf<Int?>(null) }
    var painMove by remember { mutableStateOf<Int?>(null) }
    var nausea by remember { mutableStateOf<Int?>(null) }
    var drowsiness by remember { mutableStateOf<Int?>(null) }
    var dizziness by remember { mutableStateOf<Int?>(null) }
    var hadVomit by remember { mutableStateOf<Boolean?>(null) }
    var vomitTimes by remember { mutableIntStateOf(1) }
    var qor15Scores by remember { mutableStateOf(emptyQor15Scores()) }
    var incompleteDialogItems by remember { mutableStateOf<List<IncompletePromItem>>(emptyList()) }
    var showIncompleteHighlight by remember { mutableStateOf(false) }
    var showPreviewNotice by remember { mutableStateOf(false) }
    var usability by remember { mutableStateOf(OutpatientUsabilityAnswers.EMPTY) }
    var usabilityPage by remember { mutableIntStateOf(0) }
    val showDeviceUseQuestion = false
    val showSelfEfficacyQuestion = inspectKind == WardInspectSurveyKind.Preop
    val includeQor15 = inspectKind != WardInspectSurveyKind.General
    val totalPages = PromFormIncomplete.totalPages(
        showBowelGasQuestion = false,
        includeQor15 = includeQor15,
        showDeviceUseQuestion = showDeviceUseQuestion,
        showSelfEfficacyQuestion = showSelfEfficacyQuestion
    )
    val qor15Requesters = remember { List(15) { BringIntoViewRequester() } }
    val painRestRequester = remember { BringIntoViewRequester() }
    val painMoveRequester = remember { BringIntoViewRequester() }
    val nauseaRequester = remember { BringIntoViewRequester() }
    val drowsinessRequester = remember { BringIntoViewRequester() }
    val dizzinessRequester = remember { BringIntoViewRequester() }
    val vomitRequester = remember { BringIntoViewRequester() }
    val bowelGasRequester = remember { BringIntoViewRequester() }

    fun incompleteItems(): List<IncompletePromItem> = PromFormIncomplete.all(
        painRest = painRest,
        painMovement = painMove,
        nausea = nausea,
        drowsiness = drowsiness,
        dizziness = dizziness,
        hadVomit = hadVomit,
        showBowelGasQuestion = false,
        bowelGasPassed = null,
        includeQor15 = includeQor15,
        qor15Scores = qor15Scores,
        showDeviceUseQuestion = showDeviceUseQuestion,
        deviceUseFrequency = deviceUseFrequency,
        showSelfEfficacyQuestion = showSelfEfficacyQuestion,
        selfEfficacy1to5 = selfEfficacy1to5
    )

    fun goToPage(page: Int) {
        formPage = page.coerceIn(0, totalPages - 1)
        scope.launch { scrollState.animateScrollTo(0) }
    }

    fun updateQor15Score(index: Int, score: Int) {
        qor15Scores = qor15Scores.toMutableList().also { list ->
            if (index in list.indices) list[index] = score.coerceIn(0, 10)
        }
    }

    val highlightedIds = if (showIncompleteHighlight) {
        incompleteItems().map { it.id }.toSet()
    } else {
        emptySet()
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            PatientAppHeader(
                title = "SNUBH ePROM",
                subtitle = "화면 점검 · 저장되지 않습니다"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                TabletContentContainer {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StaffAbortOutlineButton(
                            onClick = onClose,
                            text = "점검 종료"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InspectPaneChip(
                            pane = InspectPreviewPane.WardSurvey,
                            selected = pane,
                            onSelect = { pane = it },
                            modifier = Modifier.weight(1f)
                        )
                        InspectPaneChip(
                            pane = InspectPreviewPane.OutpatientUsability,
                            selected = pane,
                            onSelect = { pane = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InspectPaneChip(
                            pane = InspectPreviewPane.AlarmOptions,
                            selected = pane,
                            onSelect = { pane = it },
                            modifier = Modifier.weight(1f)
                        )
                        InspectPaneChip(
                            pane = InspectPreviewPane.AlarmScreen,
                            selected = pane,
                            onSelect = { pane = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    when (pane) {
                        InspectPreviewPane.AlarmOptions -> {
                            AlarmOptionsInspectSection(modifier = Modifier.fillMaxWidth())
                        }
                        InspectPreviewPane.AlarmScreen -> {
                            AlarmScreenInspectSection(modifier = Modifier.fillMaxWidth())
                        }
                        InspectPreviewPane.OutpatientUsability -> {
                            OutpatientUsabilityInspectSection(
                                usability = usability,
                                onUsabilityChange = { usability = it },
                                page = usabilityPage,
                                onPageChange = { usabilityPage = it }
                            )
                        }
                        InspectPreviewPane.WardSurvey -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = inspectKind == WardInspectSurveyKind.General,
                            onClick = {
                                inspectKind = WardInspectSurveyKind.General
                                goToPage(0)
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text("일반 시점", style = MaterialTheme.typography.bodyLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                        FilterChip(
                            selected = inspectKind == WardInspectSurveyKind.Qor,
                            onClick = {
                                inspectKind = WardInspectSurveyKind.Qor
                                goToPage(0)
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text("QoR 포함", style = MaterialTheme.typography.bodyLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                        FilterChip(
                            selected = inspectKind == WardInspectSurveyKind.Preop,
                            onClick = {
                                inspectKind = WardInspectSurveyKind.Preop
                                goToPage(0)
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text("수술전", style = MaterialTheme.typography.bodyLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                    QuestionnairePageProgress(
                        answeredCount = PromFormIncomplete.answeredCount(
                            painRest = painRest,
                            painMovement = painMove,
                            nausea = nausea,
                            drowsiness = drowsiness,
                            dizziness = dizziness,
                            hadVomit = hadVomit,
                            showBowelGasQuestion = false,
                            bowelGasPassed = null,
                            includeQor15 = includeQor15,
                            qor15Scores = qor15Scores,
                            showDeviceUseQuestion = showDeviceUseQuestion,
                            deviceUseFrequency = deviceUseFrequency,
                            showSelfEfficacyQuestion = showSelfEfficacyQuestion,
                            selfEfficacy1to5 = selfEfficacy1to5
                        ),
                        totalCount = PromFormIncomplete.requiredCount(
                            false,
                            includeQor15,
                            showDeviceUseQuestion,
                            showSelfEfficacyQuestion
                        ),
                        currentPage = formPage,
                        totalPages = totalPages
                    )
                    HospitalElevatedCard(
                        modifier = Modifier.staffTourTarget(StaffTourTarget.InspectSurvey)
                    ) {
                        WardPromPageContent(
                            formPage = formPage,
                            showBowelGasQuestion = false,
                            showDeviceUseQuestion = showDeviceUseQuestion,
                            deviceUseFrequency = deviceUseFrequency,
                            onDeviceUseFrequency = { deviceUseFrequency = it },
                            showSelfEfficacyQuestion = showSelfEfficacyQuestion,
                            selfEfficacy1to5 = selfEfficacy1to5,
                            onSelfEfficacy = { selfEfficacy1to5 = it },
                            painRest = painRest,
                            onPainRest = { painRest = it },
                            painMove = painMove,
                            onPainMove = { painMove = it },
                            nausea = nausea,
                            onNausea = { nausea = it },
                            drowsiness = drowsiness,
                            onDrowsiness = { drowsiness = it },
                            dizziness = dizziness,
                            onDizziness = { dizziness = it },
                            hadVomit = hadVomit,
                            onHadVomit = { hadVomit = it },
                            vomitTimes = vomitTimes,
                            onVomitTimes = { vomitTimes = it },
                            bowelGasPassed = null,
                            onBowelGasPassed = {},
                            qor15Scores = qor15Scores,
                            onQor15Score = ::updateQor15Score,
                            highlightedIds = highlightedIds,
                            painRestRequester = painRestRequester,
                            painMoveRequester = painMoveRequester,
                            nauseaRequester = nauseaRequester,
                            drowsinessRequester = drowsinessRequester,
                            dizzinessRequester = dizzinessRequester,
                            vomitRequester = vomitRequester,
                            bowelGasRequester = bowelGasRequester,
                            qor15Requesters = qor15Requesters
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (formPage > 0) {
                            SecondaryOutlineButton(
                                text = "이전",
                                leadingIcon = R.drawable.ic_lucide_arrow_left,
                                onClick = { goToPage(formPage - 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (formPage < totalPages - 1) {
                            EmphasizedSubmitButton(
                                text = "다음",
                                trailingIcon = R.drawable.ic_lucide_arrow_right,
                                onClick = {
                                    val missing = PromFormIncomplete.onPage(formPage, incompleteItems())
                                    if (missing.isNotEmpty()) {
                                        showIncompleteHighlight = true
                                        incompleteDialogItems = missing
                                    } else {
                                        showIncompleteHighlight = false
                                        goToPage(formPage + 1)
                                    }
                                },
                                modifier = Modifier.weight(1.6f)
                            )
                        } else {
                            EmphasizedSubmitButton(
                                text = "제출하기",
                                onClick = {
                                    val missing = incompleteItems()
                                    if (missing.isNotEmpty()) {
                                        showIncompleteHighlight = true
                                        incompleteDialogItems = missing
                                        goToPage(missing.first().page)
                                    } else {
                                        showPreviewNotice = true
                                    }
                                },
                                modifier = Modifier.weight(1.6f)
                            )
                        }
                    }
                    }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
    if (incompleteDialogItems.isNotEmpty()) {
        IncompleteAnswersDialog(
            items = incompleteDialogItems,
            onDismiss = {
                val firstPage = incompleteDialogItems.firstOrNull()?.page
                incompleteDialogItems = emptyList()
                if (firstPage != null) goToPage(firstPage)
            }
        )
    }
    if (showPreviewNotice) {
        AlertDialog(
            onDismissRequest = { showPreviewNotice = false },
            title = { Text("점검 화면입니다") },
            text = { Text("이 화면에서는 설문이 저장되지 않습니다.") },
            confirmButton = {
                TextButton(onClick = { showPreviewNotice = false }) { Text("확인") }
            }
        )
    }
}
