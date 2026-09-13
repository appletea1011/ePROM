package com.example.postopeprom.ui.patient

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.notification.ReminderAlarmPlayer
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.staff.EnrollPreopFlowScreen
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.OutpatientQorFlowScreen

@Composable
fun PatientUiInspectHost(
    vm: MainViewModel,
    liveUiState: UiState,
    onClose: () -> Unit
) {
    val step = liveUiState.patientUiInspectStep
    val display = remember(
        step,
        liveUiState.preopSurvey,
        liveUiState.outpatientQor,
        liveUiState.message,
        liveUiState.inspectReminderSlotIndex,
        liveUiState.lockedStudyId,
        liveUiState.patientDndLabel
    ) {
        PatientUiInspect.displayUiState(
            live = liveUiState,
            step = step,
            reminderSlotIndex = liveUiState.inspectReminderSlotIndex
        )
    }
    val touring = LocalStaffTour.current?.session != null

    BackHandler(onBack = onClose)

    Box(modifier = Modifier.fillMaxSize()) {
        when (step) {
            PatientUiInspectStep.Enroll -> EnrollPreopFlowScreen(
                vm = vm,
                uiState = display,
                onBackToHub = onClose
            )
            PatientUiInspectStep.WardWait,
            PatientUiInspectStep.WardProm,
            PatientUiInspectStep.WardPromQor -> PatientKioskScreen(
                vm = vm,
                uiState = display,
                onRequestStaffAccess = onClose,
                onBackToHub = onClose
            )
            PatientUiInspectStep.Alarm -> PatientAlarmFullScreen(
                targetHour = PatientUiInspect.PROM_HOUR
            )
            PatientUiInspectStep.Outpatient -> OutpatientQorFlowScreen(
                vm = vm,
                uiState = display,
                onBackToHub = onClose
            )
        }
        if (!touring) {
            PatientUiInspectBar(
                step = step,
                onPrevious = {
                    step.previous()?.let(vm::setPatientUiInspectStep)
                },
                onNext = {
                    step.next()?.let(vm::setPatientUiInspectStep)
                },
                onClose = onClose,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
private fun PatientUiInspectBar(
    step: PatientUiInspectStep,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "점검 ${step.ordinal + 1}/${PatientUiInspectStep.entries.size}  ${step.title}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = onPrevious,
                enabled = step.previous() != null
            ) {
                Text("이전", color = MaterialTheme.colorScheme.inverseOnSurface)
            }
            TextButton(
                onClick = onNext,
                enabled = step.next() != null
            ) {
                Text("다음", color = MaterialTheme.colorScheme.inverseOnSurface)
            }
            TextButton(onClick = onClose) {
                Text("종료", color = MaterialTheme.colorScheme.inverseOnSurface)
            }
        }
    }
}

@Composable
private fun PatientAlarmFullScreen(
    targetHour: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = remember { ReminderAlarmPlayer(context) }
    var playing by remember { mutableStateOf(true) }
    DisposableEffect(player) {
        player.setOnStopped { playing = false }
        player.start()
        playing = true
        onDispose {
            player.release()
            playing = false
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "PROM 입력 알림",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${AppConstants.timepointLabel(targetHour)} 설문 입력이 필요합니다.",
            modifier = Modifier.padding(vertical = 28.dp),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        EmphasizedSubmitButton(
            text = "확인",
            onClick = {
                player.stop()
                playing = false
            },
            enabled = playing,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
