package com.example.postopeprom.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.DndTimeFormat
import com.example.postopeprom.domain.StaffTourTarget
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
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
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
    var staffNote by remember { mutableStateOf("") }
    var dischargeDate by remember { mutableStateOf("") }
    var dischargeTime by remember { mutableStateOf("") }
    var showDischargeDatePicker by remember { mutableStateOf(false) }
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
        summary?.staffNote,
        summary?.dischargeDatetimeEpochMs
    ) {
        val cur = summary
        if (cur == null) {
            return@LaunchedEffect
        }
        linkedDndStart = DndTimeFormat.minuteOfDayToCompact(cur.dndStartMinute)
        linkedDndEnd = DndTimeFormat.minuteOfDayToCompact(cur.dndEndMinute)
        linkedDndEnabled = cur.dndEnabled
        editSurgeryDate = SurgeryEndDateTime.epochMillisToLocalDateString(cur.surgeryEndEpochMs)
        editSurgeryTime = SurgeryEndDateTime.epochMillisToLocalHhmm(cur.surgeryEndEpochMs)
        staffNote = cur.staffNote
        dischargeDate = cur.dischargeDatetimeEpochMs?.let {
            SurgeryEndDateTime.epochMillisToLocalDateString(it)
        }.orEmpty()
        dischargeTime = cur.dischargeDatetimeEpochMs?.let {
            SurgeryEndDateTime.epochMillisToLocalHhmm(it)
        }.orEmpty()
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

    if (showDischargeDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = UtcDatePickerMillis.fromIsoDate(dischargeDate)
                ?: UtcDatePickerMillis.fromIsoDate(editSurgeryDate),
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
            Text(
                "연결된 환자가 없습니다.",
                style = MaterialTheme.typography.bodyMedium
            )
            if (uiState.relinkCandidates.isNotEmpty()) {
                HorizontalDivider()
                Text("이미 전달한 환자 다시 연결", style = MaterialTheme.typography.titleMedium)
                uiState.relinkCandidates.forEach { candidate ->
                    HospitalElevatedCard {
                        Text(
                            "Study ID ${candidate.studyId} · ${candidate.patientRegistrationNumber}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "수술 종료 ${candidate.surgeryEndLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            StatusBadge(text = "연결됨", tone = StatusTone.Success)
            OutlinedTextField(
                value = summary.studyId,
                onValueChange = {},
                readOnly = true,
                label = { Text("Study ID") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = summary.patientRegistrationNumber,
                onValueChange = {},
                readOnly = true,
                label = { Text("환자등록번호") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            if (progress.isNotEmpty() || summary.preopSubmitted) {
                Text("진행 요약", style = MaterialTheme.typography.titleMedium)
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
                    TextButton(
                        onClick = { if (!touring) openSubmittedReview(summary.preopAssessmentId) }
                    ) {
                        Text("수술 전 baseline 제출 내용 보기")
                    }
                }
            }
            HorizontalDivider()
            Text("수술 종료", style = MaterialTheme.typography.titleMedium)
            Box {
                OutlinedTextField(
                    value = editSurgeryDate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("수술 종료 날짜") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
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
            SurgeryEndTenMinuteTimePicker(
                timeHhMm = editSurgeryTime,
                onTimeChange = { editSurgeryTime = it }
            )
            PrimaryBlueButton(
                text = "수술 종료 시각 저장",
                enabled = !touring,
                onClick = { vm.updateSurgeryEndFromAdmin(editSurgeryDate, editSurgeryTime) }
            )
            Text("실제 퇴원 시각", style = MaterialTheme.typography.titleMedium)
            Text(
                "퇴원 시각은 관찰 종료일 수 있으며 ePROM 중단 실패가 아닙니다. 기존 시점 행은 삭제하지 않습니다.",
                style = MaterialTheme.typography.bodySmall,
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
                        .then(
                            if (touring) Modifier else Modifier.clickable {
                                showDischargeDatePicker = true
                            }
                        )
                )
            }
            SurgeryEndTenMinuteTimePicker(
                timeHhMm = dischargeTime,
                onTimeChange = { dischargeTime = it }
            )
            PrimaryBlueButton(
                text = "퇴원 시각 저장",
                enabled = !touring,
                onClick = {
                    val epoch = SurgeryEndDateTime.parseEpochMillis(dischargeDate, dischargeTime)
                    if (epoch != null) {
                        vm.recordDischargeFromAdmin(summary.studyId, epoch)
                    }
                }
            )
            AdminFeasibilityLogSection(
                studyId = summary.studyId,
                touring = touring,
                initialPxComment = summary.patientExperienceComment,
                vm = vm
            )
            Text("방해금지 시간", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("방해금지 사용", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = linkedDndEnabled,
                    onCheckedChange = { linkedDndEnabled = it },
                    enabled = !touring
                )
            }
            OutlinedTextField(
                value = linkedDndStart,
                onValueChange = { linkedDndStart = it },
                label = { Text("방해금지 시작") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = !touring
            )
            OutlinedTextField(
                value = linkedDndEnd,
                onValueChange = { linkedDndEnd = it },
                label = { Text("방해금지 종료") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = !touring
            )
            PrimaryBlueButton(
                text = "방해금지 시간 저장",
                enabled = !touring,
                onClick = {
                    val sid = summary.studyId
                    vm.updateDndFromCompactHhMm(
                        studyId = sid,
                        startHhMm = linkedDndStart,
                        endHhMm = linkedDndEnd,
                        enabled = linkedDndEnabled
                    )
                }
            )
            Text("연구진 메모", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = staffNote,
                onValueChange = { staffNote = it },
                label = { Text("메모") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                enabled = !touring
            )
            PrimaryBlueButton(
                text = "메모 저장",
                enabled = !touring,
                onClick = { vm.saveStaffNote(staffNote) }
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = { showDeactivateConfirm = true },
                enabled = !touring,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("활성 대상 해제")
            }
            Text(
                "이 버튼은 연결만 풀고, 같은 환자를 다시 연결할 수 있습니다. 연구를 끝내려면 직원 홈의 「연구 중단」을 쓰세요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
