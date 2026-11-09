package com.example.postopeprom.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.postopeprom.data.export.ExportNames
import com.example.postopeprom.domain.DeviceNames
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.ExportBeforeDelete
import com.example.postopeprom.domain.KoreanRelativeDateTime
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.ui.AdminDataCell
import com.example.postopeprom.ui.AdminDataExportOverview
import com.example.postopeprom.ui.AdminOutpatientExportRow
import com.example.postopeprom.ui.AdminWardExportRow
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.staffTourTarget

private sealed class PendingPinAction {
    data object ExportBoth : PendingPinAction()
    data object ExportAnalysis : PendingPinAction()
    data object ExportLinkage : PendingPinAction()
    data object DeleteAll : PendingPinAction()
    data class DeleteStudy(val studyId: String) : PendingPinAction()
    data class DeleteOutpatient(val visitId: String) : PendingPinAction()
}

private sealed class PendingRowDelete {
    data class Study(val studyId: String, val kindLabel: String) : PendingRowDelete()
    data class Outpatient(val visitId: String, val registration: String) : PendingRowDelete()
}

@Composable
fun AdminDataExportTab(vm: MainViewModel, uiState: UiState) {
    val context = LocalContext.current
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    var rowPendingDelete by remember { mutableStateOf<PendingRowDelete?>(null) }
    var missingReasonCell by remember { mutableStateOf<AdminDataCell?>(null) }
    var pendingPinAction by remember { mutableStateOf<PendingPinAction?>(null) }
    var pinInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        vm.refreshAdminDataExportOverview()
        vm.refreshExportLog(context)
    }
    // WP-8: 삭제 확인창마다 이 기기의 마지막 보내기 시각을 붙입니다.
    val exportNote = ExportBeforeDelete.note(
        analysisAt = uiState.lastAnalysisExportAtEpochMs,
        linkageAt = uiState.lastLinkageExportAtEpochMs,
        format = { KoreanRelativeDateTime.formatDateTime(it) }
    )
    @Composable
    fun ExportNoteText() {
        Text(
            exportNote.text,
            color = if (exportNote.warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val touring = LocalStaffTour.current?.session != null
    Column(modifier = Modifier.staffTourTarget(StaffTourTarget.DataTable)) {
        if (uiState.adminDataExportLoading) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.padding(16.dp))
            }
        } else {
            WardExportSheet(
                rows = uiState.adminWardExportRows,
                touring = touring,
                onDelete = { row ->
                    rowPendingDelete = PendingRowDelete.Study(row.studyId, "병동 설문 데이터")
                },
                onMissingReason = { cell -> missingReasonCell = cell }
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutpatientExportSheet(
                rows = uiState.adminOutpatientExportRows,
                touring = touring,
                onDelete = { row ->
                    rowPendingDelete = PendingRowDelete.Outpatient(
                        visitId = row.visitId,
                        registration = row.patientRegistrationNumber
                    )
                }
            )
        }

        // 기기 이름을 고르지 않았으면 파일 이름에 빈 칸·예전 이름이 들어갑니다(2026-11-09). 보내기는 막지 않습니다.
        if (!DeviceNames.isChosen(uiState.deviceLabel)) {
            Spacer(modifier = Modifier.height(16.dp))
            MessageBanner(
                message = "기기 설정에서 기기 이름(패드1~패드6)을 먼저 고르세요. 지금은 파일 이름에 「" +
                    ExportNames.deviceTag(uiState.deviceLabel) + "」로 들어갑니다.",
                isError = true
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        PrimaryBlueButton(
            text = "분석 폴더 + 목록 한 번에 보내기",
            enabled = !touring,
            onClick = {
                pinInput = ""
                pendingPinAction = PendingPinAction.ExportBoth
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                pinInput = ""
                pendingPinAction = PendingPinAction.ExportAnalysis
            },
            enabled = !touring,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("분석 폴더만 보내기 (JSON + 환자별 파일)")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                pinInput = ""
                pendingPinAction = PendingPinAction.ExportLinkage
            },
            enabled = !touring,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("목록만 보내기 (등록번호 포함)")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showDeleteAllConfirm = true },
            enabled = !touring,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Text("전체 연구 데이터 일괄 삭제 (기기 비우기)")
        }
    }

    val pending = rowPendingDelete
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { rowPendingDelete = null },
            title = { Text("데이터 삭제 확인") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when (pending) {
                            is PendingRowDelete.Study ->
                                "${pending.kindLabel} · 연구ID ${pending.studyId} 를 삭제하시겠습니까?\n" +
                                    "연결된 평가·응답이 모두 지워지며 복구할 수 없습니다."
                            is PendingRowDelete.Outpatient ->
                                "수술 후 외래 설문 · 등록번호 ${pending.registration} 를 삭제하시겠습니까?\n" +
                                    "이 방문 기록이 지워지며 복구할 수 없습니다."
                        }
                    )
                    ExportNoteText()
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = when (pending) {
                            is PendingRowDelete.Study -> PendingPinAction.DeleteStudy(pending.studyId)
                            is PendingRowDelete.Outpatient -> PendingPinAction.DeleteOutpatient(pending.visitId)
                        }
                        rowPendingDelete = null
                        pinInput = ""
                        pendingPinAction = action
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("삭제") }
            },
            dismissButton = {
                TextButton(onClick = { rowPendingDelete = null }) { Text("취소") }
            }
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("기기 데이터 삭제") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "PC에 CSV·JSON을 저장했는지 확인했나요? 삭제하면 이 태블릿의 모든 병동·수술 전 설문·수술 후 외래 설문·평가·응답이 지워지며 복구할 수 없습니다."
                    )
                    ExportNoteText()
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllConfirm = false
                        pinInput = ""
                        pendingPinAction = PendingPinAction.DeleteAll
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("삭제") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) { Text("취소") }
            }
        )
    }

    val pinAction = pendingPinAction
    if (pinAction != null) {
        AlertDialog(
            onDismissRequest = { pendingPinAction = null },
            title = { Text("관리자 PIN 재확인") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when (pinAction) {
                            PendingPinAction.ExportBoth ->
                                "분석 폴더(병동·외래 환자별 파일)와 목록을 다운로드에 저장합니다. 등록번호는 목록에만 있으니 둘을 따로 보관하세요."
                            PendingPinAction.ExportAnalysis ->
                                "분석 폴더(병동·외래 환자별 파일)를 다운로드에 저장합니다. 환자등록번호는 포함되지 않습니다."
                            PendingPinAction.ExportLinkage ->
                                "목록에는 등록번호가 있습니다. 분석 폴더와 따로 보관하고 분석·AI에 넣지 마세요."
                            PendingPinAction.DeleteAll -> "기기 데이터를 지우려면 PIN을 다시 입력하세요."
                            is PendingPinAction.DeleteStudy -> "이 연구 데이터를 지우려면 PIN을 다시 입력하세요."
                            is PendingPinAction.DeleteOutpatient -> "이 외래 설문을 지우려면 PIN을 다시 입력하세요."
                        }
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        label = { Text("관리자 PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pin = pinInput
                        pendingPinAction = null
                        pinInput = ""
                        when (pinAction) {
                            PendingPinAction.ExportBoth -> vm.exportBothBundles(context, pin)
                            PendingPinAction.ExportAnalysis -> vm.exportAllStudyDataAsCsv(context, pin)
                            PendingPinAction.ExportLinkage -> vm.exportRestrictedLinkage(context, pin)
                            PendingPinAction.DeleteAll -> vm.deleteAllLocalStudyDataAfterTransfer(pin)
                            is PendingPinAction.DeleteStudy ->
                                vm.deleteStudyDataByStudyId(pinAction.studyId, pin)
                            is PendingPinAction.DeleteOutpatient ->
                                vm.deleteOutpatientVisitById(pinAction.visitId, pin)
                        }
                    }
                ) { Text("확인") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPinAction = null }) { Text("취소") }
            }
        )
    }

    val reasonCell = missingReasonCell
    if (reasonCell != null && reasonCell.assessmentId != null) {
        AlertDialog(
            onDismissRequest = { missingReasonCell = null },
            title = { Text("미제출 이유") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("퇴원·기타만 연구진이 입력합니다. 거절은 환자 화면의 거부 버튼으로 기록됩니다.")
                    val current = MissingReason.fromCode(reasonCell.missingReason)
                    if (current != null && current !in MissingReason.staffEntered) {
                        Text("지금 자동 기록: ${current.labelKo}. 퇴원·기타로 바꿀 수 있습니다.")
                    }
                    MissingReason.staffEntered.forEach { reason ->
                        TextButton(
                            onClick = {
                                vm.setMissingReason(reasonCell.assessmentId, reason.code)
                                missingReasonCell = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reason.labelKo,
                                fontWeight = if (current == reason) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { missingReasonCell = null }) { Text("닫기") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vm.setMissingReason(reasonCell.assessmentId, null)
                        missingReasonCell = null
                    }
                ) { Text("이유 지우기") }
            }
        )
    }
}

@Composable
private fun WardExportSheet(
    rows: List<AdminWardExportRow>,
    touring: Boolean,
    onDelete: (AdminWardExportRow) -> Unit,
    onMissingReason: (AdminDataCell) -> Unit
) {
    SheetTitle("병동 설문 데이터", rows.size)
    if (rows.isEmpty()) {
        SheetEmpty("병동 설문 데이터가 없습니다.")
        return
    }
    val hScroll = rememberScrollState()
    Row(modifier = Modifier.horizontalScroll(hScroll)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                TableHeaderCell("연구번호", 120.dp)
                TableHeaderCell("환자등록번호", 110.dp)
                TableHeaderCell("상태", 120.dp)
                TableHeaderCell("수술종료", 140.dp)
                AdminDataExportOverview.wardTimepointHours.forEach { hour ->
                    TableHeaderCell(AppConstants.timepointShortLabel(hour), 72.dp)
                }
                TableHeaderCell("삭제", 72.dp)
            }
            HorizontalDivider()
            rows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TableBodyCell(row.studyId, 120.dp)
                    TableBodyCell(row.patientRegistrationNumber, 110.dp)
                    TableBodyCell(row.statusLabel, 120.dp)
                    TableBodyCell(row.surgeryEndLabel, 140.dp)
                    row.cells.forEach { cell ->
                        TableBodyCell(
                            text = cell.label,
                            width = 72.dp,
                            onClick = if (cell.canRecordMissingReason) {
                                { onMissingReason(cell) }
                            } else {
                                null
                            }
                        )
                    }
                    DeleteCell(enabled = !touring, onClick = { onDelete(row) })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun OutpatientExportSheet(
    rows: List<AdminOutpatientExportRow>,
    touring: Boolean,
    onDelete: (AdminOutpatientExportRow) -> Unit
) {
    SheetTitle("수술 후 외래 설문 데이터", rows.size)
    if (rows.isEmpty()) {
        SheetEmpty("수술 후 외래 설문 데이터가 없습니다.")
        return
    }
    val hScroll = rememberScrollState()
    Row(modifier = Modifier.horizontalScroll(hScroll)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                TableHeaderCell("Study ID", 130.dp)
                TableHeaderCell("환자등록번호", 110.dp)
                TableHeaderCell("나이", 56.dp)
                TableHeaderCell("성별", 56.dp)
                TableHeaderCell("시행일", 100.dp)
                TableHeaderCell("상태", 56.dp)
                TableHeaderCell("QoR 총점", 80.dp)
                TableHeaderCell("통증만족", 80.dp)
                TableHeaderCell("부담", 56.dp)
                TableHeaderCell("제출시각", 140.dp)
                TableHeaderCell("삭제", 72.dp)
            }
            HorizontalDivider()
            rows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TableBodyCell(row.studyIdLabel, 130.dp)
                    TableBodyCell(row.patientRegistrationNumber, 110.dp)
                    TableBodyCell(row.ageLabel, 56.dp)
                    TableBodyCell(row.sexLabel, 56.dp)
                    TableBodyCell(row.administeredOnLabel, 100.dp)
                    TableBodyCell(row.statusLabel, 56.dp)
                    TableBodyCell(row.qor15TotalLabel, 80.dp)
                    TableBodyCell(row.painSatisfactionLabel, 80.dp)
                    TableBodyCell(row.burdenLabel, 56.dp)
                    TableBodyCell(row.submittedAtLabel, 140.dp)
                    DeleteCell(enabled = !touring, onClick = { onDelete(row) })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, count: Int) {
    Text(
        "$title  ${count}건",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    )
}

@Composable
private fun SheetEmpty(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun DeleteCell(enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(72.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.error
        )
    ) {
        Text("삭제", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TableHeaderCell(text: String, width: Dp) {
    Surface(
        modifier = Modifier
            .width(width)
            .padding(2.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TableBodyCell(
    text: String,
    width: Dp,
    onClick: (() -> Unit)? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .width(width)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 44.dp)
            .padding(horizontal = 6.dp, vertical = 10.dp)
    )
}
