package com.example.postopeprom.ui.patient

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.ui.components.PatientAppHeader
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.TabletContentContainer

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PatientKioskScreen(
    vm: MainViewModel,
    uiState: UiState,
    onRequestStaffAccess: () -> Unit,
    onBackToHub: () -> Unit
) {
    val scrollState = rememberScrollState()
    val fillingForm = uiState.patientLoggedIn &&
        uiState.currentPatientAssessment.canEnterData
    val locked = uiState.lockedStudyId.isNotBlank()
    val lockOuterScroll = fillingForm || uiState.patientLoggedIn

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PatientAppHeader(
            title = "SNUBH ePROM",
            subtitle = "분당서울대학교병원",
            titleModifier = Modifier.combinedClickable(
                onClick = {},
                onLongClick = onRequestStaffAccess
            ),
            quietHoursText = uiState.patientDndLabel.takeIf { it.isNotBlank() }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (lockOuterScroll) Modifier else Modifier.verticalScroll(scrollState))
        ) {
            TabletContentContainer(
                modifier = if (lockOuterScroll) Modifier.fillMaxSize() else Modifier
            ) {
                if (fillingForm) {
                    if (uiState.kioskLockFailed) {
                        MessageBanner(
                            message = "화면 고정이 켜지지 않았습니다. 태블릿 설정에서 이 앱을 고정 허용 목록에 넣어야 합니다.",
                            isError = true
                        )
                    }
                    PatientPromQuestionnaireSection(
                        vm = vm,
                        uiState = uiState,
                        stickyLayout = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    if (uiState.kioskLockFailed) {
                        MessageBanner(
                            message = "화면 고정이 켜지지 않았습니다. 태블릿 설정에서 이 앱을 고정 허용 목록에 넣어야 합니다.",
                            isError = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    when {
                        uiState.lockedStudyId.isBlank() -> {
                            HospitalElevatedCard {
                                val waiting = uiState.handoffCandidates.size
                                if (waiting > 0) {
                                    Text(
                                        text = "의료진 보관 중",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "수술전 설문을 마친 환자가 ${waiting}명 있습니다. 직원 홈 → 수술 종료 · 전달에서 종료 시각을 넣은 뒤 해당 환자에게 넘기세요.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = "아직 준비 중이에요",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "의료진이 이 기기에서 먼저 환자 정보를 등록하면 이어서 작성할 수 있어요.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        else -> {
                            PatientPromQuestionnaireSection(
                                vm = vm,
                                uiState = uiState,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (uiState.message.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MessageBanner(
                            message = uiState.message,
                            isError = uiState.message.contains("일치하지") ||
                                uiState.message.contains("없습니다") ||
                                uiState.message.contains("오류") ||
                                uiState.message.contains("설정되지")
                        )
                    }
                    if (!locked) {
                        SecondaryOutlineButton(
                            text = "직원 홈",
                            onClick = onBackToHub,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
