package com.example.postopeprom.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.ui.components.PatientAppHeader
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.StaffAbortOutlineButton
import com.example.postopeprom.ui.components.TabletContentContainer

/** 환자 본 설문 화면과 동일한 레이아웃의 수술 전 baseline 전체 화면 */
@Composable
fun PreopSurveyScreen(
    vm: MainViewModel,
    uiState: UiState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val preop = uiState.preopSurvey
    val fillingSurvey = preop.preparing ||
        (!preop.assessmentId.isNullOrBlank() && !preop.submitted && !preop.declined)
    var showStaffAbortConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(fillingSurvey) {
        if (fillingSurvey) {
            scrollState.scrollTo(0)
        }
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
                subtitle = "분당서울대학교병원 · 수술 전 설문"
            )
            if (fillingSurvey) {
                TabletContentContainer(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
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
                            .fillMaxWidth()
                    )
                    if (uiState.message.isNotBlank()) {
                        MessageBanner(
                            message = uiState.message,
                            isError = uiState.message.contains("오류") ||
                                uiState.message.contains("확인")
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                ) {
                    TabletContentContainer {
                        Text(
                            text = "수술 전 설문",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "먼저 아래 알람 예시를 확인한 뒤, 병동 관리에서 이미 등록한 환자 등록번호를 입력해 설문을 시작하세요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PreopAlarmPreviewSection(modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(16.dp))
                        HospitalElevatedCard {
                            Text(
                                text = "환자 정보",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            OutlinedTextField(
                                value = preop.patientRegistrationNumber,
                                onValueChange = vm::onPreopRegistrationNumberChanged,
                                label = { Text("환자 등록번호") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            PrimaryBlueButton(
                                text = "설문 시작",
                                onClick = vm::confirmPreopRegistrationNumber,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (preop.declined || preop.submitted) {
                            Spacer(modifier = Modifier.height(16.dp))
                            PreopPromQuestionnaireSection(
                                vm = vm,
                                uiState = uiState,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (uiState.message.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            MessageBanner(
                                message = uiState.message,
                                isError = uiState.message.contains("오류") ||
                                    uiState.message.contains("확인")
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        SecondaryOutlineButton(
                            text = "설문 종료 (의료진)",
                            onClick = onClose,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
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
                Text("아직 제출되지 않았습니다. 종료하면 이 작성 화면으로 돌아올 수 없습니다. 환자가 작성 중이면 「이어서 작성」을 누르세요.")
            },
            confirmButton = {
                TextButton(onClick = { showStaffAbortConfirm = false }) { Text("이어서 작성") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStaffAbortConfirm = false
                        onClose()
                    }
                ) { Text("종료") }
            }
        )
    }
}
