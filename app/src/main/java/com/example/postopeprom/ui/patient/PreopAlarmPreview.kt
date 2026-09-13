package com.example.postopeprom.ui.patient

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.KoreanRelativeDateTime
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.PatientWaitInfo
import com.example.postopeprom.ui.buildPatientWaitAlarmOptions
import java.time.ZoneId
import java.util.Calendar
import java.util.concurrent.TimeUnit

internal fun buildDemoPatientWaitInfo(
    targetHour: Int = 8,
    elapsedHours: Long = 5L,
    nowMs: Long = System.currentTimeMillis(),
    plannedEpochMs: Long? = null,
    isDndEnabled: Boolean = false,
    dndStartMinuteOfDay: Int = 23 * 60,
    dndEndMinuteOfDay: Int = 7 * 60
): PatientWaitInfo {
    val hourMs = TimeUnit.HOURS.toMillis(1)
    val surgeryEnd = nowMs - elapsedHours * hourMs
    val planned = plannedEpochMs
        ?: (surgeryEnd + AppConstants.targetOffsetMillis(targetHour))
    val windowStart = AppConstants.windowStartEpochMs(planned, targetHour)
    val windowEnd = AppConstants.windowEndInclusiveEpochMs(planned, targetHour)
    val preferred = AppConstants.defaultReminderOptionIndex(targetHour)
    val zoneId = ZoneId.systemDefault()
    val nowMs = System.currentTimeMillis()

    fun formatKorean(epochMs: Long): String =
        KoreanRelativeDateTime.formatDateTime(epochMs, nowMs, zoneId)

    val (selected, alarmOptions) = buildPatientWaitAlarmOptions(
        plannedTimeEpochMs = planned,
        targetHour = targetHour,
        preferredIndex = preferred,
        isDndEnabled = isDndEnabled,
        dndStartMinuteOfDay = dndStartMinuteOfDay,
        dndEndMinuteOfDay = dndEndMinuteOfDay,
        formatLabel = ::formatKorean
    )

    return PatientWaitInfo(
        targetHour = targetHour,
        plannedEpochMs = planned,
        windowStartEpochMs = windowStart,
        windowEndInclusiveEpochMs = windowEnd,
        reminderSlotIndex = selected,
        elapsedSinceSurgeryLine = "수술 종료 후 약 ${elapsedHours}시간 경과",
        nextSurveyHeadline = "다음 설문: ${AppConstants.timepointLabel(targetHour)}",
        descriptionLine = "${formatKorean(windowStart)} ~ ${formatKorean(windowEnd)}에 입력 가능.",
        alarmOptions = alarmOptions
    )
}

private fun inspectPlannedEpochMs(hourOfDay: Int, minute: Int): Long =
    Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

@Composable
private fun DemoAlarmWaitCard(
    targetHour: Int,
    elapsedHours: Long,
    modifier: Modifier = Modifier,
    bannerText: String? = null,
    plannedEpochMs: Long? = null,
    isDndEnabled: Boolean = false
) {
    val demoBase = remember(targetHour, elapsedHours, plannedEpochMs, isDndEnabled) {
        buildDemoPatientWaitInfo(
            targetHour = targetHour,
            elapsedHours = elapsedHours,
            plannedEpochMs = plannedEpochMs,
            isDndEnabled = isDndEnabled
        )
    }
    var selectedSlot by remember(demoBase.targetHour, elapsedHours, plannedEpochMs, isDndEnabled) {
        mutableIntStateOf(demoBase.reminderSlotIndex)
    }
    val demoWait = remember(demoBase, selectedSlot) {
        demoBase.copy(
            reminderSlotIndex = selectedSlot,
            alarmOptions = demoBase.alarmOptions.map { opt ->
                opt.copy(isSelected = opt.optionIndex == selectedSlot)
            }
        )
    }
    PatientWaitSurveyCard(
        wait = demoWait,
        onReminderSlotSelected = { idx ->
            val blocked = demoBase.alarmOptions.any { it.optionIndex == idx && it.blockedByDnd }
            if (!blocked) selectedSlot = idx
        },
        bannerText = bannerText,
        modifier = modifier
    )
}

/** 수술전 설명용: 수술 후 8시간 시점 대기·알람 선택 예시 */
@Composable
fun PreopAlarmPreviewSection(modifier: Modifier = Modifier) {
    val plannedForDndDemo = remember { inspectPlannedEpochMs(23, 30) }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "다음 설문 대기 · 알람 선택 (예시)",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "입원 후 설문 창이 열리기 전, 아래와 같은 대기 화면에서 입력 가능 시간과 첫 알림 시각을 확인·선택합니다. 아래 보기는 설명용이며 실제 알람은 울리지 않습니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        DemoAlarmWaitCard(
            targetHour = 8,
            elapsedHours = 5L,
            bannerText = "설명용 예시 (수술 후 8시간 시점)"
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "수면·방해금지 시간에 해당하는 시각은 선택할 수 없다고 안내됩니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        DemoAlarmWaitCard(
            targetHour = 8,
            elapsedHours = 5L,
            plannedEpochMs = plannedForDndDemo,
            isDndEnabled = true,
            bannerText = "설명용 예시 (방해금지 시간에 걸리는 경우)"
        )
    }
}

/** 직원 점검용: ±1시간·±2시간 선택지와 방해금지로 막힌 칸을 봅니다. */
@Composable
fun AlarmOptionsInspectSection(modifier: Modifier = Modifier) {
    val plannedForDndDemo = remember { inspectPlannedEpochMs(23, 30) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .staffTourTarget(StaffTourTarget.InspectAlarm)
    ) {
        DemoAlarmWaitCard(
            targetHour = 4,
            elapsedHours = 3L,
            plannedEpochMs = plannedForDndDemo,
            isDndEnabled = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        DemoAlarmWaitCard(
            targetHour = 48,
            elapsedHours = 46L,
            plannedEpochMs = plannedForDndDemo,
            isDndEnabled = true
        )
    }
}
