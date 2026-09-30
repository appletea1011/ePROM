package com.example.postopeprom.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.TimepointLane
import com.example.postopeprom.ui.TimepointProgressUi
import com.example.postopeprom.ui.theme.HospitalBrand
import kotlinx.coroutines.delay

@Composable
fun TimepointProgressStrip(
    items: List<TimepointProgressUi>,
    modifier: Modifier = Modifier,
    onCompletedClick: ((TimepointProgressUi) -> Unit)? = null
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { item ->
                val current = item.lane == TimepointLane.Current
                val completedClickable =
                    onCompletedClick != null && item.lane == TimepointLane.Completed
                val statusWord = when (item.lane) {
                    TimepointLane.Completed -> "제출됨"
                    TimepointLane.Current -> "지금"
                    TimepointLane.Upcoming -> "대기"
                    TimepointLane.Missed, TimepointLane.Declined -> "미제출"
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (completedClickable) {
                                Modifier.clickable(
                                    role = Role.Button,
                                    onClick = { onCompletedClick?.invoke(item) }
                                )
                            } else {
                                Modifier
                            }
                        )
                        .semantics {
                            contentDescription =
                                "${AppConstants.timepointLabel(item.targetHour)} $statusWord" +
                                    if (completedClickable) " 눌러서 제출 내용 보기" else ""
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 1.dp)
                            .height(if (current) 12.dp else 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .then(
                                if (current) {
                                    Modifier.border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.secondary,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .background(laneColor(item.lane))
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = AppConstants.timepointShortLabel(item.targetHour).removeSuffix("h"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    if (current) {
                        Text(
                            text = "지금",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    } else if (completedClickable) {
                        Text(
                            text = "보기",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendSwatch(color = laneColor(TimepointLane.Completed), label = "제출됨")
            LegendSwatch(color = laneColor(TimepointLane.Current), label = "지금")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendSwatch(color = laneColor(TimepointLane.Upcoming), label = "대기")
            LegendSwatch(color = laneColor(TimepointLane.Missed), label = "미제출")
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun laneColor(lane: TimepointLane) = when (lane) {
    TimepointLane.Completed -> MaterialTheme.colorScheme.primary
    TimepointLane.Current -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    TimepointLane.Upcoming -> MaterialTheme.colorScheme.surfaceVariant
    // 테두리 대비 개선과 별개로 미제출 칸 채움색은 예전 값을 유지합니다.
    TimepointLane.Missed, TimepointLane.Declined ->
        HospitalBrand.OutlineSoft.copy(alpha = 0.85f)
}

@Composable
fun WindowRemainingChip(
    windowEndInclusiveEpochMs: Long,
    windowStartEpochMs: Long? = null,
    modifier: Modifier = Modifier
) {
    var remainingMs by remember(windowEndInclusiveEpochMs) {
        mutableStateOf(windowEndInclusiveEpochMs - System.currentTimeMillis())
    }
    LaunchedEffect(windowEndInclusiveEpochMs) {
        while (true) {
            remainingMs = windowEndInclusiveEpochMs - System.currentTimeMillis()
            delay(15_000)
        }
    }
    val fraction = if (windowStartEpochMs != null) {
        val total = (windowEndInclusiveEpochMs - windowStartEpochMs).coerceAtLeast(1L)
        val elapsed = System.currentTimeMillis() - windowStartEpochMs
        (elapsed.toFloat() / total.toFloat()).coerceIn(0.04f, 1f)
    } else {
        0f
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(
            text = "남은 시간",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = formatRemaining(remainingMs),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (windowStartEpochMs != null) {
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

internal fun formatRemaining(remainingMs: Long): String {
    if (remainingMs <= 0L) return "곧 종료"
    val minutes = ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) "${hours}시간 ${mins}분" else "${minutes}분"
}
