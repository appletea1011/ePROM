package com.example.postopeprom.ui.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.PatientWaitInfo
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
import com.example.postopeprom.ui.components.SuccessBanner

@Composable
fun PatientWaitSurveyCard(
    wait: PatientWaitInfo,
    onReminderSlotSelected: (optionIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    bannerText: String? = null
) {
    val hasDndBlocked = wait.alarmOptions.any { it.blockedByDnd }
    HospitalElevatedCard(
        modifier = modifier.staffTourTarget(StaffTourTarget.InspectAlarm)
    ) {
        StatusBadge(text = "대기 중", tone = StatusTone.Info)
        if (!bannerText.isNullOrBlank()) {
            Text(
                text = bannerText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (wait.lastSubmittedHour != null || !wait.lastSubmittedAtLabel.isNullOrBlank()) {
            SuccessBanner(message = "설문이 정상적으로 제출되었습니다.")
            Text(
                text = buildString {
                    wait.lastSubmittedHour?.let {
                        append(AppConstants.patientQuestionnaireTitle(it))
                        append(" 작성이 끝났습니다.")
                    }
                    wait.lastSubmittedAtLabel?.let {
                        if (isNotEmpty()) append("\n")
                        append("제출 시각: ")
                        append(it)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = "다음 설문까지 기다려 주세요",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = wait.elapsedSinceSurgeryLine,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = wait.nextSurveyHeadline,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = wait.descriptionLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "알람 받을 시각",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "알람을 받을 시간을 선택해주세요. 그때부터 설문을 마칠 때까지 ${AppConstants.alarmRepeatIntervalDescription()}마다 알려드립니다.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hasDndBlocked) {
            Text(
                text = "수면·방해금지 시간으로 표시된 시각은 고를 수 없습니다.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            wait.alarmOptions.forEach { opt ->
                val blocked = opt.blockedByDnd
                SelectableChoiceRow(
                    title = opt.label,
                    selected = opt.isSelected,
                    enabled = !blocked,
                    caption = if (blocked) "수면·방해금지 시간이라 고를 수 없습니다." else null,
                    onClick = {
                        if (!blocked) onReminderSlotSelected(opt.optionIndex)
                    }
                )
            }
        }
    }
}
