package com.example.postopeprom.ui.patient

import com.example.postopeprom.ui.theme.HospitalBrand
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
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
    // 2026-10-06 디자인: 어두운 막대, 노란 「점검 n/6」 알약, 흰 「다음」 알약.
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = HospitalBrand.InspectBar,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(10.dp), color = HospitalBrand.InspectChip) {
                Text(
                    text = "점검 ${step.ordinal + 1}/${PatientUiInspectStep.entries.size}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = HospitalBrand.InspectBar
                )
            }
            Text(
                text = step.title,
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            TextButton(onClick = onPrevious, enabled = step.previous() != null) {
                Text("‹ 이전", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = if (step.previous() != null) 1f else 0.4f))
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (step.next() != null) Color.White else Color.White.copy(alpha = 0.3f),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                TextButton(onClick = onNext, enabled = step.next() != null) {
                    Text("다음 ›", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.InspectBar)
                }
            }
            TextButton(onClick = onClose) {
                Text("종료", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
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
    PromAlarmContent(
        targetHour = targetHour,
        confirmEnabled = playing,
        onConfirm = {
            player.stop()
            playing = false
        },
        modifier = modifier
    )
}
