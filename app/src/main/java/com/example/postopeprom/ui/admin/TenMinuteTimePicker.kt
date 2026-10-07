package com.example.postopeprom.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.domain.SurgeryEndDateTime
import com.example.postopeprom.ui.theme.HospitalBrand
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PickerShape = RoundedCornerShape(14.dp)

/**
 * 10분 단위 시·분 선택기. 수술 종료 시각과 방해금지 시작·종료(WP-5)에 씁니다. 값은 HHmm.
 * [label]을 주면 2026-10-06 디자인처럼 이름표 왼쪽 · 고른 시각 오른쪽 한 줄로 보여 줍니다.
 */
@Composable
fun TenMinuteTimePicker(
    timeHhMm: String,
    onTimeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val snapped = remember(timeHhMm) { SurgeryEndDateTime.snapHhmmToTenMinuteStep(timeHhMm) }
    val initial = remember(snapped) {
        SurgeryEndDateTime.parseHhmmToLocalTime(snapped) ?: SurgeryEndDateTime.roundToTenMinutes(LocalTime.now())
    }
    var hour by remember(snapped) { mutableIntStateOf(initial.hour) }
    var minute by remember(snapped) { mutableIntStateOf(initial.minute) }

    fun emit(h: Int, m: Int) {
        onTimeChange(SurgeryEndDateTime.formatHhmm(LocalTime.of(h, m)))
    }

    val displayFmt = remember {
        DateTimeFormatter.ofPattern("a h시 mm분", Locale.KOREA)
    }
    val displayText = remember(hour, minute) {
        displayFmt.format(LocalTime.of(hour, minute))
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (label != null) {
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HospitalBrand.TextLabel
                )
            }
            Text(
                text = displayText,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = HospitalBrand.Blue
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "시간 선택", fontSize = 16.sp, color = HospitalBrand.TextMuted)
                Row(
                    modifier = Modifier
                        .width(196.dp)
                        .height(64.dp)
                        .clip(PickerShape)
                        .border(1.dp, HospitalBrand.OutlineControl, PickerShape)
                        .background(HospitalBrand.SurfaceCard),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepperKey("−") {
                        hour = if (hour == 0) 23 else hour - 1
                        emit(hour, minute)
                    }
                    Text(
                        text = String.format(Locale.KOREA, "%02d시", hour),
                        modifier = Modifier.weight(1f),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = HospitalBrand.TextStrong,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    StepperKey("+") {
                        hour = if (hour == 23) 0 else hour + 1
                        emit(hour, minute)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "분 선택 (10분 단위)", fontSize = 16.sp, color = HospitalBrand.TextMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SurgeryEndDateTime.TEN_MINUTE_STEPS.forEach { step ->
                        val selected = minute == step
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(PickerShape)
                                .background(if (selected) HospitalBrand.Blue else HospitalBrand.SurfaceCard)
                                .then(
                                    if (selected) Modifier
                                    else Modifier.border(1.dp, HospitalBrand.OutlineControl, PickerShape)
                                )
                                .semantics { this.selected = selected }
                                .clickable(role = Role.RadioButton) {
                                    minute = step
                                    emit(hour, minute)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = String.format(Locale.KOREA, "%02d", step),
                                fontSize = 22.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) androidx.compose.ui.graphics.Color.White else HospitalBrand.TextStrong,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperKey(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 28.sp, color = HospitalBrand.Blue)
    }
}
