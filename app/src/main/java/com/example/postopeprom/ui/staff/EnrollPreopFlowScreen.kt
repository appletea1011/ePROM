package com.example.postopeprom.ui.staff

import com.example.postopeprom.ui.theme.HospitalBrand
import com.example.postopeprom.R
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.OnboardingAssistance
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.admin.PreopStaffInstructionCard
import com.example.postopeprom.ui.admin.TenMinuteTimePicker
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.StaffAbortOutlineButton
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
import com.example.postopeprom.ui.patient.PatientUiInspect
import com.example.postopeprom.ui.patient.PreopAlarmPreviewSection
import com.example.postopeprom.ui.patient.PreopPromQuestionnaireSection

private enum class EnrollStep {
    Register,
    Teach,
    Survey
}

@Composable
fun EnrollPreopFlowScreen(
    vm: MainViewModel,
    uiState: UiState,
    onBackToHub: () -> Unit,
    tourPhase: EnrollTourPhase? = null
) {
    var step by remember { mutableStateOf(EnrollStep.Register) }
    var studyName by remember { mutableStateOf(StudyIds.STUDIES.first()) }
    var studySerial by remember { mutableIntStateOf(StudyIds.SERIAL_MIN) }
    var patientReg by remember { mutableStateOf("") }
    var dndStart by remember { mutableStateOf("2300") }
    var dndEnd by remember { mutableStateOf("0700") }
    var dndEnabled by remember { mutableStateOf(true) }
    var showStaffAbortConfirm by remember { mutableStateOf(false) }
    var enrolledStudyId by remember { mutableStateOf<String?>(null) }
    var showAbandonConfirm by remember { mutableStateOf(false) }
    val preop = uiState.preopSurvey
    val fillingSurvey = tourPhase == null && (
        preop.preparing ||
            (!preop.assessmentId.isNullOrBlank() && !preop.submitted && !preop.declined)
        )
    val focusManager = LocalFocusManager.current
    val stepScroll = rememberScrollState()

    LaunchedEffect(tourPhase) {
        when (tourPhase) {
            EnrollTourPhase.Register -> step = EnrollStep.Register
            EnrollTourPhase.Teach -> step = EnrollStep.Teach
            null -> { }
        }
    }

    // 단계마다 같은 스크롤 상태를 쓰므로, 단계가 바뀌면 맨 위부터 보이게 합니다.
    LaunchedEffect(step) {
        stepScroll.scrollTo(0)
    }

    LaunchedEffect(studyName) {
        vm.suggestNextStudySerial(studyName) { next ->
            studySerial = next
        }
    }

    LaunchedEffect(preop.preparing, preop.assessmentId, preop.submitted, preop.declined, tourPhase) {
        if (tourPhase != null) return@LaunchedEffect
        when {
            preop.preparing || !preop.assessmentId.isNullOrBlank() || preop.submitted || preop.declined -> {
                step = EnrollStep.Survey
            }
            step == EnrollStep.Survey -> {
                step = EnrollStep.Teach
            }
        }
    }

    fun leaveToHub() {
        vm.resetPreopSurveyForm()
        vm.closePreopSurveyScreen()
        onBackToHub()
    }

    fun abandonThenLeave() {
        val sid = enrolledStudyId?.takeIf { it.isNotBlank() }
            ?: preop.studyId.trim().takeIf { it.isNotBlank() }
        if (sid.isNullOrBlank() || preop.submitted || preop.declined || tourPhase != null) {
            leaveToHub()
            return
        }
        vm.abandonIncompleteEnrollment(sid) { leaveToHub() }
    }

    fun finishToHub() {
        val sid = enrolledStudyId?.takeIf { it.isNotBlank() }
            ?: preop.studyId.trim().takeIf { it.isNotBlank() }
        if (!sid.isNullOrBlank() && !preop.submitted && !preop.declined && tourPhase == null) {
            showAbandonConfirm = true
            return
        }
        leaveToHub()
    }

    fun startAnotherPatient() {
        vm.resetPreopSurveyForm()
        vm.closePreopSurveyScreen()
        enrolledStudyId = null
        patientReg = ""
        dndStart = "2300"
        dndEnd = "0700"
        dndEnabled = true
        step = EnrollStep.Register
        vm.suggestNextStudySerial(studyName) { next ->
            studySerial = next
        }
    }

    // 수술전 설문 제출 뒤 도움 수준을 저장하지 않았으면 이 화면을 떠나지 못하게 합니다(2026-09-29).
    var showOnboardingRequired by remember { mutableStateOf(false) }
    fun onboardingMissing(): Boolean = tourPhase == null && OnboardingAssistance.mustRecordBeforeLeaving(
        submitted = preop.submitted,
        saved = preop.onboardingAssistanceSaved,
        inspect = PatientUiInspect.isInspectId(preop.assessmentId)
    )
    fun leaveAfterOnboarding(action: () -> Unit) {
        if (onboardingMissing()) showOnboardingRequired = true else action()
    }

    // 시스템 뒤로가기도 화면 버튼과 같게: 환자가 설문을 쓰는 동안은 직원 홈으로 나가지 않고,
    // 제출·거부 뒤와 그 밖의 단계는 「직원 홈」처럼 확인을 거칩니다.
    BackHandler(enabled = tourPhase == null) {
        when {
            step != EnrollStep.Survey -> finishToHub()
            preop.submitted || preop.declined -> leaveAfterOnboarding(::finishToHub)
        }
    }

    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "환자 등록 · 설명 · 수술전 설문",
        onBackToHub = if (step == EnrollStep.Survey) null else ::finishToHub,
        fillBody = true,
        message = uiState.message,
        messageIsError = staffMessageLooksLikeError(uiState.message)
    ) {
        if (!fillingSurvey) {
            EnrollStepLabel(step = step)
        }
        when (step) {
            EnrollStep.Register -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll)
                        .staffTourTarget(StaffTourTarget.EnrollRegisterForm),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HospitalElevatedCard {
                        StudyIdPicker(
                            studyName = studyName,
                            serial = studySerial,
                            onStudyNameChange = { studyName = it },
                            onSerialChange = { studySerial = it }
                        )
                        Text("환자등록번호", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = HospitalBrand.TextLabel)
                        OutlinedTextField(
                            value = patientReg,
                            onValueChange = { patientReg = it },
                            placeholder = { Text("등록번호 입력", fontSize = 24.sp, color = HospitalBrand.TextFaint) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            textStyle = TextStyle(fontSize = 26.sp, color = HospitalBrand.TextStrong),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                    HospitalElevatedCard {
                        Text("방해금지 시간", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("방해금지 사용", fontSize = 19.sp, color = HospitalBrand.TextBody)
                            Switch(checked = dndEnabled, onCheckedChange = { dndEnabled = it })
                        }
                        HorizontalDivider(color = HospitalBrand.OutlineSoft)
                        TenMinuteTimePicker(
                            timeHhMm = dndStart,
                            onTimeChange = { dndStart = it },
                            label = "방해금지 시작"
                        )
                        HorizontalDivider(color = HospitalBrand.OutlineSoft)
                        TenMinuteTimePicker(
                            timeHhMm = dndEnd,
                            onTimeChange = { dndEnd = it },
                            label = "방해금지 종료"
                        )
                    }
                    // 2026-10-07 상태 정의: 등록번호를 넣기 전에는 누를 수 없게 흐리게 둡니다.
                    PrimaryBlueButton(
                        text = "등록하고 설명으로",
                        trailingIcon = R.drawable.ic_lucide_arrow_right,
                        enabled = tourPhase == null && patientReg.isNotBlank(),
                        onClick = {
                            focusManager.clearFocus(force = true)
                            vm.runAdminSetup(
                                studyId = StudyIds.format(studyName, studySerial),
                                patientRegistrationNumber = patientReg,
                                dndStartHhMm = dndStart,
                                dndEndHhMm = dndEnd,
                                dndEnabled = dndEnabled
                            ) {
                                enrolledStudyId = StudyIds.format(studyName, studySerial)
                                step = EnrollStep.Teach
                            }
                        }
                    )
                    SecondaryOutlineButton(
                        text = "이미 등록된 번호로 설명 시작",
                        enabled = tourPhase == null && patientReg.isNotBlank(),
                        onClick = {
                            vm.verifyEnrolledForTeach(patientReg) { studyId ->
                                enrolledStudyId = studyId.takeIf { it.isNotBlank() }
                                step = EnrollStep.Teach
                            }
                        }
                    )
                }
            }

            EnrollStep.Teach -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(stepScroll),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                PreopStaffInstructionCard(
                    modifier = Modifier.staffTourTarget(StaffTourTarget.EnrollTeachCard)
                )
                PreopAlarmPreviewSection(modifier = Modifier.fillMaxWidth())
                }
                // WP-7: 긴 안내를 끝까지 내리지 않아도 누를 수 있게 버튼은 스크롤 밖 화면 아래에 둡니다.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                PrimaryBlueButton(
                    text = "수술전 설문 시작",
                    enabled = tourPhase == null,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        val reg = patientReg.ifBlank { preop.patientRegistrationNumber }
                        vm.beginPreopFromEnrollFlow(reg)
                    },
                    modifier = Modifier.staffTourTarget(StaffTourTarget.EnrollTeachStart)
                )
                // 설명·수술전 설문을 외래 등 다른 태블릿에서 마친 환자를 이 태블릿에서 전달할 때(2026-10-06).
                // 다른 태블릿의 Study ID는 여기서 확인할 수 없어 확인창 없이 바로 기록합니다.
                SecondaryOutlineButton(
                    text = "다른 태블릿에서 설명·설문 완료",
                    enabled = tourPhase == null,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        vm.markPreopDoneOnOtherDevice(
                            patientReg.ifBlank { preop.patientRegistrationNumber }
                        ) { startAnotherPatient() }
                    }
                )
                SecondaryOutlineButton(
                    text = "등록 정보 다시 보기",
                    enabled = tourPhase == null,
                    onClick = { step = EnrollStep.Register }
                )
                }
            }

            EnrollStep.Survey -> {
                if (fillingSurvey && !preop.submitted && !preop.declined) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StaffAbortOutlineButton(onClick = { showStaffAbortConfirm = true })
                    }
                    PreopPromQuestionnaireSection(
                        vm = vm,
                        uiState = uiState,
                        fillHeight = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .fillMaxWidth()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(stepScroll),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PreopPromQuestionnaireSection(
                            vm = vm,
                            uiState = uiState,
                            fillHeight = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (preop.declined || preop.submitted) {
                            PrimaryBlueButton(
                                text = "다음 환자 등록",
                                onClick = { leaveAfterOnboarding(::startAnotherPatient) }
                            )
                            SecondaryOutlineButton(
                                text = "직원 홈",
                                onClick = { leaveAfterOnboarding(::finishToHub) }
                            )
                        }
                    }
                }
            }
        }
    }
    if (showStaffAbortConfirm) {
        AlertDialog(
            onDismissRequest = { showStaffAbortConfirm = false },
            title = { Text("설문을 종료할까요?") },
            text = {
                Text("아직 제출되지 않았습니다. 종료하면 이 등록을 취소하고 Study ID를 다시 쓸 수 있습니다. 환자가 작성 중이면 「이어서 작성」을 누르세요.")
            },
            confirmButton = {
                TextButton(onClick = { showStaffAbortConfirm = false }) { Text("이어서 작성") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStaffAbortConfirm = false
                        abandonThenLeave()
                    }
                ) { Text("종료") }
            }
        )
    }
    if (showOnboardingRequired) {
        AlertDialog(
            onDismissRequest = { showOnboardingRequired = false },
            title = { Text("도움 수준을 기록해 주세요") },
            text = {
                Text("수술전 설문 아래에서 환자에게 필요했던 도움 수준을 고르고 「도움 수준 저장」을 누른 뒤 넘어갈 수 있습니다. 기록하지 않으면 이 환자를 수술 후에 전달할 수 없습니다.")
            },
            confirmButton = {
                TextButton(onClick = { showOnboardingRequired = false }) { Text("확인") }
            }
        )
    }

    if (showAbandonConfirm) {
        AlertDialog(
            onDismissRequest = { showAbandonConfirm = false },
            title = { Text("등록을 취소할까요?") },
            text = {
                Text("수술전 설문을 제출하지 않았습니다. 취소하면 이 등록을 지우고 Study ID를 다시 쓸 수 있습니다.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAbandonConfirm = false
                        abandonThenLeave()
                    }
                ) { Text("등록 취소") }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonConfirm = false }) { Text("이어서") }
            }
        )
    }
}

@Composable
private fun EnrollStepLabel(step: EnrollStep) {
    // 2026-10-06 디자인: 1·2·3 원과 이음선. 지난 단계는 체크, 지금 단계는 남색.
    val steps = listOf("등록", "설명", "수술전 설문")
    val current = when (step) {
        EnrollStep.Register -> 0
        EnrollStep.Teach -> 1
        EnrollStep.Survey -> 2
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "${current + 1} / 3 ${steps[current]}"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, name ->
            val done = index < current
            val active = index == current
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (done || active) HospitalBrand.Blue else HospitalBrand.SurfaceCanvas)
                    .then(
                        if (done || active) Modifier
                        else Modifier.border(1.5.dp, HospitalBrand.TextFaint, CircleShape)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(
                        painterResource(R.drawable.ic_lucide_check),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        "${index + 1}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else HospitalBrand.TextLabel
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                name,
                fontSize = 19.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) HospitalBrand.Blue else HospitalBrand.TextLabel
            )
            if (index < steps.lastIndex) {
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                        .height(2.dp)
                        .background(if (done) HospitalBrand.Blue else Color(0xFFD6DBE6))
                )
            }
        }
    }
}
