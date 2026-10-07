package com.example.postopeprom.ui.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.example.postopeprom.R
import com.example.postopeprom.ui.components.SoftPanel
import com.example.postopeprom.ui.theme.HospitalBrand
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
        StatusBadge(text = "대기 중", tone = StatusTone.Info, icon = R.drawable.ic_lucide_hourglass)
        if (!bannerText.isNullOrBlank()) {
            Text(text = bannerText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HospitalBrand.TextStrong)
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
                fontSize = 18.sp,
                color = HospitalBrand.TextBody
            )
        }
        Text(
            text = "다음 설문까지 기다려 주세요",
            fontSize = 34.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = HospitalBrand.TextStrong
        )
        Text(text = wait.elapsedSinceSurgeryLine, fontSize = 20.sp, color = HospitalBrand.TextBody)
        // 2026-10-06 디자인: 다음 설문과 입력 가능 시간을 연한 상자에 묶습니다.
        SoftPanel {
            val headline = wait.nextSurveyHeadline
            val prefix = "다음 설문: "
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (headline.startsWith(prefix)) {
                    Text("다음 설문", fontSize = 18.sp, color = HospitalBrand.TextMuted)
                    Spacer(Modifier.width(14.dp))
                    Text(headline.removePrefix(prefix), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.Blue)
                } else {
                    Text(headline, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.Blue)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_lucide_clock),
                    contentDescription = null,
                    tint = HospitalBrand.Blue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(text = wait.descriptionLine, fontSize = 20.sp, color = HospitalBrand.TextBody)
            }
        }
        HorizontalDivider(color = HospitalBrand.OutlineSoft, modifier = Modifier.padding(vertical = 4.dp))
        Text(text = "알람 받을 시각", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong)
        Text(
            text = "알람을 받을 시간을 선택해주세요. 그때부터 설문을 마칠 때까지 ${AppConstants.alarmRepeatIntervalDescription()}마다 알려드립니다.",
            fontSize = 18.sp,
            lineHeight = 26.sp,
            color = HospitalBrand.TextMuted
        )
        if (hasDndBlocked) {
            Text(
                text = "수면·방해금지 시간으로 표시된 시각은 고를 수 없습니다.",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = HospitalBrand.TextBody
            )
        }
        // 한 줄에 하나씩(2026-10-07 사용자 요청).
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
