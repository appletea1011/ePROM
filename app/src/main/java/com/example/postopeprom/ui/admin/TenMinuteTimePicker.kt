package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.SurgeryEndDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 10분 단위 시·분 선택기. 수술 종료 시각과 방해금지 시작·종료(WP-5)에 씁니다. 값은 HHmm. */
@Composable
fun TenMinuteTimePicker(
    timeHhMm: String,
    onTimeChange: (String) -> Unit,
    modifier: Modifier = Modifier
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

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = displayText,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.wrapContentWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "시간 선택",
                    style = MaterialTheme.typography.bodyLarge
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        hour = if (hour == 0) 23 else hour - 1
                        emit(hour, minute)
                    }) {
                        Text("−", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = String.format(Locale.KOREA, "%02d시", hour),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    OutlinedButton(onClick = {
                        hour = if (hour == 23) 0 else hour + 1
                        emit(hour, minute)
                    }) {
                        Text("+", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "분 선택 (10분 단위)",
                    style = MaterialTheme.typography.bodyLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        SurgeryEndDateTime.TEN_MINUTE_STEPS.forEach { step ->
                            FilterChip(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minWidth = 1.dp, minHeight = 44.dp),
                                selected = minute == step,
                                onClick = {
                                    minute = step
                                    emit(hour, minute)
                                },
                                label = {
                                    Text(
                                        text = String.format(Locale.KOREA, "%02d", step),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
