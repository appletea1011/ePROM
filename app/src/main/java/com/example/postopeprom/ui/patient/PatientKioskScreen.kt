package com.example.postopeprom.ui.patient

import com.example.postopeprom.ui.components.StaffHomeTextButton
import com.example.postopeprom.ui.theme.HospitalBrand
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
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
import com.example.postopeprom.domain.PatientIdleCopy
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.ui.components.PatientAppHeader
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.TabletContentContainer
import com.example.postopeprom.ui.staff.staffMessageLooksLikeError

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
                                val copy = PatientIdleCopy.forUnlocked(
                                    sessionJustFinished = uiState.patientSessionFinished,
                                    waitingHandoffCount = uiState.handoffCandidates.size
                                )
                                Text(
                                    text = copy.title,
                                    fontSize = 30.sp,
                                    lineHeight = 38.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HospitalBrand.TextStrong
                                )
                                Text(
                                    text = copy.body,
                                    fontSize = 20.sp,
                                    lineHeight = 30.sp,
                                    color = HospitalBrand.TextBody
                                )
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
                            isError = staffMessageLooksLikeError(uiState.message)
                        )
                    }
                    if (!locked) {
                        StaffHomeTextButton(onClick = onBackToHub)
                    }
                }
            }
        }
    }
}
