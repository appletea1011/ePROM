package com.example.postopeprom.ui.admin

import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.ReadOnlyField
import com.example.postopeprom.ui.components.MemoCard
import com.example.postopeprom.ui.components.FieldNote
import com.example.postopeprom.ui.components.FieldLabel
import com.example.postopeprom.ui.components.EmptyStateCard
import com.example.postopeprom.ui.components.CardTitle
import com.example.postopeprom.ui.components.CardLinkRow
import com.example.postopeprom.ui.components.AppButtonKind
import com.example.postopeprom.ui.components.AppButton
import com.example.postopeprom.ui.theme.HospitalBrand
import com.example.postopeprom.R
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.example.postopeprom.domain.DndTimeFormat
import com.example.postopeprom.domain.KoreanRelativeDateTime
import com.example.postopeprom.domain.T0ActivationRules
import com.example.postopeprom.domain.StaffMemoCopy
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.domain.SubmittedPromReview
import com.example.postopeprom.domain.SurgeryEndDateTime
import com.example.postopeprom.domain.TimepointLane
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.ui.AdminPatientSummary
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.TimepointProgressUi
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.UtcDatePickerMillis
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.StudyIdPicker
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
import com.example.postopeprom.ui.components.TrackUnsavedChange
import com.example.postopeprom.ui.patient.TimepointProgressStrip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLinkedPatientTab(vm: MainViewModel, uiState: UiState) {
    var linkedDndStart by remember { mutableStateOf("2300") }
    var linkedDndEnd by remember { mutableStateOf("0700") }
    var linkedDndEnabled by remember { mutableStateOf(false) }
    var showDeactivateConfirm by remember { mutableStateOf(false) }
    var editSurgeryDate by remember { mutableStateOf("") }
    var editSurgeryTime by remember { mutableStateOf("") }
    var showEditSurgeryDatePicker by remember { mutableStateOf(false) }
    var pendingSurgeryEnd by remember { mutableStateOf<Long?>(null) }
    var showStudyIdEditor by remember { mutableStateOf(false) }
    var editStudyName by remember { mutableStateOf(StudyIds.STUDIES.first()) }
    var editStudySerial by remember { mutableIntStateOf(StudyIds.SERIAL_MIN) }
    var pendingStudyId by remember { mutableStateOf<String?>(null) }
    var staffNote by remember { mutableStateOf("") }
    var reviewAssessmentId by remember { mutableStateOf<String?>(null) }
    var reviewLoading by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf<SubmittedPromReview?>(null) }
    val touring = LocalStaffTour.current?.session != null
    val tourDemo = remember { tourLinkedPatientDemo() }
    val summary = if (touring) tourDemo.summary else uiState.adminPatientSummary
    val progress = if (touring) tourDemo.progress else uiState.adminTimepointProgress

    fun openSubmittedReview(assessmentId: String?) {
        val id = assessmentId?.trim().orEmpty()
        if (id.isEmpty()) return
        reviewAssessmentId = id
        review = null
        reviewLoading = true
        vm.loadSubmittedTimepointReview(id) { loaded ->
            if (reviewAssessmentId == id) {
                review = loaded
                reviewLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { vm.refreshAdminPatientSummary() }

    LaunchedEffect(
        summary?.studyId,
        summary?.dndStartMinute,
        summary?.dndEndMinute,
        summary?.dndEnabled,
        summary?.staffNote
    ) {
        val cur = summary
        if (cur == null) {
            return@LaunchedEffect
        }
        linkedDndStart = DndTimeFormat.minuteOfDayToPickerHhmm(cur.dndStartMinute)
        linkedDndEnd = DndTimeFormat.minuteOfDayToPickerHhmm(cur.dndEndMinute)
        linkedDndEnabled = cur.dndEnabled
        editSurgeryDate = SurgeryEndDateTime.epochMillisToLocalDateString(cur.surgeryEndEpochMs)
        editSurgeryTime = SurgeryEndDateTime.epochMillisToLocalHhmm(cur.surgeryEndEpochMs)
        staffNote = cur.staffNote
    }

    if (showDeactivateConfirm && summary != null) {
        AlertDialog(
            onDismissRequest = { showDeactivateConfirm = false },
            title = { Text("활성 대상 해제") },
            text = {
                Text(
                    "Study ID ${summary.studyId} 활성 상태를 해제합니다. " +
                        "예약된 PROM 알람이 모두 취소되며, 환자 데이터는 기기에 남습니다. " +
                        "같은 환자에게 다시 넘기려면 이 화면의 「이미 전달한 환자」 목록에서 고르세요."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeactivateConfirm = false
                        vm.deactivateActivePatient()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("해제") }
            },
            dismissButton = {
                TextButton(onClick = { showDeactivateConfirm = false }) { Text("취소") }
            }
        )
    }

    val newT0 = pendingSurgeryEnd
    if (newT0 != null && summary != null) {
        // T0를 바꾸면 이후 창이 모두 옮겨지므로 이전·새 값을 보여 주고 한 번 더 확인합니다(WP-2).
        val now = System.currentTimeMillis()
        val problem = T0ActivationRules.surgeryEndChangeLockedProblem(
            summary.surgeryEndEpochMs,
            summary.activatedAtEpochMs,
            summary.hasPostoperativePatientRecord,
            now
        ) ?: T0ActivationRules.timingProblem(newT0, now)
        val locksAfterSave = T0ActivationRules.surgeryEndChangeLockedProblem(
            newT0,
            summary.activatedAtEpochMs,
            summary.hasPostoperativePatientRecord,
            now
        ) != null
        AlertDialog(
            onDismissRequest = { pendingSurgeryEnd = null },
            title = { Text("수술 종료 시각을 바꿀까요?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("이전  ${KoreanRelativeDateTime.formatDateTime(summary.surgeryEndEpochMs, now)}")
                    Text(
                        "새 값  ${KoreanRelativeDateTime.formatDateTime(newT0, now)} · " +
                            T0ActivationRules.offsetFromNow(newT0, now),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (problem != null) {
                        Text(problem, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(
                            "모든 수술후 시점의 입력 창과 알람을 새 시각 기준으로 다시 계산합니다. 변경 기록이 남습니다.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (locksAfterSave) {
                            Text(
                                "새 시각으로는 첫 설문 입력 창이 이미 열려 있어, 저장하면 다시 고칠 수 없습니다.",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = problem == null,
                    onClick = {
                        pendingSurgeryEnd = null
                        vm.updateSurgeryEndFromAdmin(editSurgeryDate, editSurgeryTime)
                    }
                ) { Text("변경") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSurgeryEnd = null }) { Text("취소") }
            }
        )
    }

    if (showStudyIdEditor && summary != null) {
        AlertDialog(
            onDismissRequest = { showStudyIdEditor = false },
            title = { Text("Study ID 수정") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StudyIdPicker(
                        studyName = editStudyName,
                        serial = editStudySerial,
                        onStudyNameChange = { name ->
                            editStudyName = name
                            vm.suggestNextStudySerial(name) { next -> editStudySerial = next }
                        },
                        onSerialChange = { editStudySerial = it }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showStudyIdEditor = false
                    val candidate = StudyIds.format(editStudyName, editStudySerial)
                    if (candidate != summary.studyId) pendingStudyId = candidate
                }) { Text("다음") }
            },
            dismissButton = {
                TextButton(onClick = { showStudyIdEditor = false }) { Text("취소") }
            }
        )
    }

    val newStudyId = pendingStudyId
    if (newStudyId != null && summary != null) {
        val oldGroup = StudyIds.parse(summary.studyId)?.study ?: summary.groupName
        val newGroup = StudyIds.parse(newStudyId)?.study.orEmpty()
        AlertDialog(
            onDismissRequest = { pendingStudyId = null },
            title = { Text("Study ID를 바꿀까요?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("이전  ${summary.studyId}")
                    Text("새 값  $newStudyId", fontWeight = FontWeight.SemiBold)
                    if (oldGroup != newGroup) {
                        Text(
                            "연구가 $oldGroup 에서 $newGroup 로 바뀝니다. 분석 파일의 group_name도 바뀝니다.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        "이 환자의 모든 기록이 새 ID로 옮겨지고 변경 기록이 남습니다. 옛 ID는 새 환자 등록에 다시 쓸 수 있습니다.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingStudyId = null
                    vm.changeStudyIdFromAdmin(newStudyId)
                }) { Text("변경") }
            },
            dismissButton = {
                TextButton(onClick = { pendingStudyId = null }) { Text("취소") }
            }
        )
    }

    if (reviewAssessmentId != null) {
        SubmittedTimepointReviewDialog(
            loading = reviewLoading,
            review = review,
            onDismiss = {
                reviewAssessmentId = null
                review = null
                reviewLoading = false
            }
        )
    }

    if (showEditSurgeryDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = UtcDatePickerMillis.fromIsoDate(editSurgeryDate),
            yearRange = UtcDatePickerMillis.YEAR_RANGE
        )
        DatePickerDialog(
            onDismissRequest = { showEditSurgeryDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            UtcDatePickerMillis.toIsoDate(millis)?.let { iso ->
                                editSurgeryDate = iso
                            }
                        }
                        showEditSurgeryDatePicker = false
                    }
                ) { Text("선택") }
            },
            dismissButton = {
                TextButton(onClick = { showEditSurgeryDatePicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(
        modifier = Modifier.staffTourTarget(StaffTourTarget.LinkedBody),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (touring) {
            Text(
                text = "설명용 예시입니다. 실제로 저장하거나 해제하지 않습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (summary == null) {
            EmptyStateCard(
                title = "연결된 환자가 없습니다",
                body = "「수술 종료 · 전달」에서 활성화하면 이곳에 표시됩니다.",
                icon = R.drawable.ic_lucide_users
            )
            if (uiState.relinkCandidates.isNotEmpty()) {
                CardTitle("이미 전달한 환자 다시 연결", modifier = Modifier.padding(top = 8.dp))
                uiState.relinkCandidates.forEach { candidate ->
                    HospitalElevatedCard {
                        Text(
                            "Study ID ${candidate.studyId} · ${candidate.patientRegistrationNumber}",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HospitalBrand.TextStrong
                        )
                        FieldNote("수술 종료 ${candidate.surgeryEndLabel}")
                        PrimaryBlueButton(
                            text = "이 환자에게 다시 연결",
                            enabled = !touring,
                            onClick = { vm.relockPatient(candidate.studyId) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            // 2026-10-01: Study ID(연구 이름 포함)는 수술 종료 시각처럼 첫 설문 창이 열리기 전까지만 고칩니다.
            val studyIdLock = if (touring) null else {
                T0ActivationRules.changeLockedProblem(
                    summary.surgeryEndEpochMs,
                    System.currentTimeMillis(),
                    "Study ID를"
                )
            }
            HospitalElevatedCard {
                StatusBadge(text = "연결됨", tone = StatusTone.Success)
                FieldLabel("Study ID")
                ReadOnlyField(value = summary.studyId, locked = studyIdLock != null)
                if (studyIdLock != null) FieldNote(studyIdLock)
                if (studyIdLock == null && !touring) {
                    SecondaryOutlineButton(
                        text = "Study ID 수정",
                        onClick = {
                            val parts = StudyIds.parse(summary.studyId)
                            editStudyName = parts?.study ?: StudyIds.STUDIES.first()
                            editStudySerial = parts?.serial ?: StudyIds.SERIAL_MIN
                            showStudyIdEditor = true
                        }
                    )
                }
                FieldLabel("환자등록번호")
                ReadOnlyField(value = summary.patientRegistrationNumber)
            }
            if (progress.isNotEmpty() || summary.preopSubmitted) {
                HospitalElevatedCard {
                    CardTitle("진행 요약")
                    if (progress.isNotEmpty()) {
                        TimepointProgressStrip(
                            items = progress,
                            onCompletedClick = if (touring) {
                                null
                            } else {
                                { item -> openSubmittedReview(item.assessmentId) }
                            }
                        )
                    }
                    if (summary.preopSubmitted) {
                        HorizontalDivider(color = HospitalBrand.OutlineSoft)
                        CardLinkRow(
                            text = "수술 전 baseline 제출 내용 보기",
                            icon = R.drawable.ic_lucide_file_text,
                            onClick = { if (!touring) openSubmittedReview(summary.preopAssessmentId) }
                        )
                    }
                }
            }
            val renderNow = System.currentTimeMillis()
            val surgeryEndLock = if (touring) null else {
                T0ActivationRules.surgeryEndChangeLockedProblem(
                    summary.surgeryEndEpochMs,
                    summary.activatedAtEpochMs,
                    summary.hasPostoperativePatientRecord,
                    renderNow
                )
            }
            HospitalElevatedCard {
                CardTitle("수술 종료")
                if (surgeryEndLock != null) {
                    FieldLabel("수술 종료 시각")
                    ReadOnlyField(
                        value = KoreanRelativeDateTime.formatDateTime(summary.surgeryEndEpochMs, renderNow),
                        locked = true
                    )
                    FieldNote(surgeryEndLock)
                } else {
                    FieldLabel("수술 종료 날짜")
                    Box {
                        ReadOnlyField(value = editSurgeryDate)
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .then(
                                    if (touring) Modifier else Modifier.clickable {
                                        showEditSurgeryDatePicker = true
                                    }
                                )
                        )
                    }
                    TenMinuteTimePicker(
                        timeHhMm = editSurgeryTime,
                        onTimeChange = { editSurgeryTime = it },
                        label = "수술 종료 시각"
                    )
                    PrimaryBlueButton(
                        text = "수술 종료 시각 저장",
                        enabled = !touring,
                        onClick = {
                            val parsed = SurgeryEndDateTime.parseEpochMillis(editSurgeryDate, editSurgeryTime)
                            when {
                                parsed == null -> vm.updateSurgeryEndFromAdmin(editSurgeryDate, editSurgeryTime)
                                parsed != summary.surgeryEndEpochMs -> pendingSurgeryEnd = parsed
                            }
                        }
                    )
                    if (summary.surgeryEndEpochMs > 0L) {
                        val firstWindowAt = T0ActivationRules.firstWindowOpensAtEpochMs(summary.surgeryEndEpochMs)
                        val editableUntil = T0ActivationRules.surgeryEndEditableUntilEpochMs(
                            summary.surgeryEndEpochMs,
                            summary.activatedAtEpochMs
                        )
                        FieldNote(
                            if (editableUntil > firstWindowAt) {
                                "입력 실수를 고칠 수 있게 활성화 후 30분인 " +
                                    KoreanRelativeDateTime.formatDateTime(editableUntil, renderNow) +
                                    " 전까지 고칠 수 있습니다. 환자가 설문에 응답하면 바로 잠깁니다."
                            } else {
                                "첫 설문 입력 창이 열리는 " +
                                    KoreanRelativeDateTime.formatDateTime(firstWindowAt, renderNow) +
                                    " 전까지만 고칠 수 있습니다."
                            }
                        )
                    }
                }
            }
            if (!touring) {
                // 저장 버튼을 누르지 않고 나가려 하면 저장할지 묻습니다(2026-09-29).
                val editedT0 = SurgeryEndDateTime.parseEpochMillis(editSurgeryDate, editSurgeryTime)
                TrackUnsavedChange(
                    key = "linked.t0",
                    order = 1,
                    label = "수술 종료 시각",
                    dirty = surgeryEndLock == null && editedT0 != null && editedT0 != summary.surgeryEndEpochMs
                ) {
                    // T0는 이전·새 값 확인창을 거쳐야 하므로 확인창을 열고 화면에 남습니다.
                    pendingSurgeryEnd = SurgeryEndDateTime.parseEpochMillis(editSurgeryDate, editSurgeryTime)
                    false
                }
                TrackUnsavedChange(
                    key = "linked.note",
                    order = 2,
                    label = StaffMemoCopy.STAFF_NOTE_TITLE,
                    dirty = staffNote != summary.staffNote
                ) {
                    vm.saveStaffNote(staffNote)
                    true
                }
                TrackUnsavedChange(
                    key = "linked.dnd",
                    order = 4,
                    label = "방해금지 시간",
                    dirty = linkedDndEnabled != summary.dndEnabled ||
                        linkedDndStart != DndTimeFormat.minuteOfDayToPickerHhmm(summary.dndStartMinute) ||
                        linkedDndEnd != DndTimeFormat.minuteOfDayToPickerHhmm(summary.dndEndMinute)
                ) {
                    vm.updateDndFromCompactHhMm(summary.studyId, linkedDndStart, linkedDndEnd, linkedDndEnabled)
                    true
                }
            }
            MemoCard(
                title = StaffMemoCopy.STAFF_NOTE_TITLE,
                value = staffNote,
                onValueChange = { staffNote = it },
                placeholder = StaffMemoCopy.STAFF_NOTE_FIELD,
                hint = StaffMemoCopy.STAFF_NOTE_HINT,
                saveText = "특이사항 저장",
                onSave = { vm.saveStaffNote(staffNote) },
                enabled = !touring
            )
            AdminFeasibilityLogSection(
                studyId = summary.studyId,
                touring = touring,
                initialPxComment = summary.patientExperienceComment,
                vm = vm
            )
            HospitalElevatedCard {
                CardTitle("방해금지 시간")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("방해금지 사용", fontSize = 19.sp, color = HospitalBrand.TextBody)
                    Switch(
                        checked = linkedDndEnabled,
                        onCheckedChange = { linkedDndEnabled = it },
                        enabled = !touring
                    )
                }
                HorizontalDivider(color = HospitalBrand.OutlineSoft)
                TenMinuteTimePicker(
                    timeHhMm = linkedDndStart,
                    onTimeChange = { linkedDndStart = it },
                    label = "방해금지 시작"
                )
                HorizontalDivider(color = HospitalBrand.OutlineSoft)
                TenMinuteTimePicker(
                    timeHhMm = linkedDndEnd,
                    onTimeChange = { linkedDndEnd = it },
                    label = "방해금지 종료"
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    AppButton(
                        text = "방해금지 시간 저장",
                        kind = AppButtonKind.Primary,
                        enabled = !touring,
                        minHeight = 56.dp,
                        fontSize = 18,
                        onClick = {
                            vm.updateDndFromCompactHhMm(
                                studyId = summary.studyId,
                                startHhMm = linkedDndStart,
                                endHhMm = linkedDndEnd,
                                enabled = linkedDndEnabled
                            )
                        }
                    )
                }
            }
            HospitalElevatedCard {
                AppButton(
                    text = "활성 대상 해제",
                    onClick = { showDeactivateConfirm = true },
                    kind = AppButtonKind.Danger,
                    enabled = !touring,
                    modifier = Modifier.fillMaxWidth()
                )
                FieldNote("이 버튼은 연결만 풀고, 같은 환자를 다시 연결할 수 있습니다. 연구를 끝내려면 직원 홈의 「연구 중단」을 쓰세요.")
            }
        }
    }
}

private data class TourLinkedPatientDemo(
    val summary: AdminPatientSummary,
    val progress: List<TimepointProgressUi>
)

private fun tourLinkedPatientDemo(): TourLinkedPatientDemo {
    val surgeryEnd = SurgeryEndDateTime.parseEpochMillis(
        SurgeryEndDateTime.todayIso(),
        "0900"
    ) ?: System.currentTimeMillis()
    val progress = AppConstants.TARGET_HOURS.mapIndexed { index, hour ->
        val lane = when {
            index <= 1 -> TimepointLane.Completed
            index == 2 -> TimepointLane.Current
            else -> TimepointLane.Upcoming
        }
        TimepointProgressUi(
            targetHour = hour,
            lane = lane,
            assessmentId = if (lane == TimepointLane.Completed) "demo-$hour" else null
        )
    }
    return TourLinkedPatientDemo(
        summary = AdminPatientSummary(
            studyId = "Welpass-001",
            patientRegistrationNumber = "12345678",
            groupName = "Welpass",
            surgeryEndEpochMs = surgeryEnd,
            dndStartMinute = 23 * 60,
            dndEndMinute = 7 * 60,
            dndEnabled = true,
            staffNote = "설명용 예시입니다.",
            preopAssessmentId = "demo-preop",
            preopSubmitted = true
        ),
        progress = progress
    )
}
