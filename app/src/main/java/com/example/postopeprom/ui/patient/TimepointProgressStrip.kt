package com.example.postopeprom.ui.patient

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.TimepointLane
import com.example.postopeprom.ui.TimepointProgressUi
import com.example.postopeprom.ui.theme.HospitalBrand
import kotlinx.coroutines.delay

private val SegmentShape = RoundedCornerShape(100.dp)
private val ChipShape = RoundedCornerShape(8.dp)

/** 미제출 칸의 빗금 색. */
private val HatchLine = Color(0xFFB9C0CF)

/**
 * 12시점 진행 막대(2026-10-06 디자인). 제출됨 남색, 지금 파랑, 대기 회색, 미제출 빗금.
 * 지금 시점 아래에는 「지금」, 누를 수 있는 제출 시점 아래에는 「보기」 알약을 둡니다.
 */
@Composable
fun TimepointProgressStrip(
    items: List<TimepointProgressUi>,
    modifier: Modifier = Modifier,
    onCompletedClick: ((TimepointProgressUi) -> Unit)? = null
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top
        ) {
            items.forEach { item ->
                val current = item.lane == TimepointLane.Current
                val completed = item.lane == TimepointLane.Completed
                val completedClickable = onCompletedClick != null && completed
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
                                Modifier.clickable(role = Role.Button, onClick = { onCompletedClick?.invoke(item) })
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
                    LaneSegment(item.lane, Modifier.fillMaxWidth().height(12.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = AppConstants.timepointShortLabel(item.targetHour).removeSuffix("h"),
                        fontSize = 20.sp,
                        fontWeight = if (current || completed) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            current -> HospitalBrand.Sky
                            completed -> HospitalBrand.Blue
                            else -> HospitalBrand.TextMuted
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    if (current) {
                        Spacer(Modifier.height(6.dp))
                        LaneChip("지금", HospitalBrand.Sky, Color.White)
                    } else if (completedClickable) {
                        Spacer(Modifier.height(6.dp))
                        LaneChip("보기", HospitalBrand.ChipBg, HospitalBrand.Blue)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendSwatch(TimepointLane.Completed, "제출됨")
            LegendSwatch(TimepointLane.Current, "지금")
            LegendSwatch(TimepointLane.Upcoming, "대기")
            LegendSwatch(TimepointLane.Missed, "미제출")
        }
    }
}

@Composable
private fun LaneChip(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier.clip(ChipShape).background(bg).padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable
private fun LaneSegment(lane: TimepointLane, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = SegmentShape) {
    when (lane) {
        TimepointLane.Missed, TimepointLane.Declined -> Box(
            modifier = modifier.clip(shape).background(HospitalBrand.Track)
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val step = 6.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(
                        HatchLine,
                        Offset(x, size.height),
                        Offset(x + size.height, 0f),
                        strokeWidth = 2.dp.toPx()
                    )
                    x += step
                }
            }
        }
        else -> Box(modifier = modifier.clip(shape).background(laneColor(lane)))
    }
}

@Composable
private fun LegendSwatch(lane: TimepointLane, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LaneSegment(lane, Modifier.size(18.dp), RoundedCornerShape(4.dp))
        Text(text = label, fontSize = 18.sp, color = HospitalBrand.TextBody)
    }
}

private fun laneColor(lane: TimepointLane) = when (lane) {
    TimepointLane.Completed -> HospitalBrand.Blue
    TimepointLane.Current -> HospitalBrand.Sky
    TimepointLane.Upcoming -> HospitalBrand.Track
    TimepointLane.Missed, TimepointLane.Declined -> HospitalBrand.Track
}

/** 설문 오른쪽 위 「남은 시간」: 큰 숫자와 남은 비율 막대. */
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
    Column(modifier = modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = "남은 시간", fontSize = 17.sp, color = HospitalBrand.TextMuted)
        Text(
            text = formatRemaining(remainingMs),
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            color = HospitalBrand.Blue
        )
        if (windowStartEpochMs != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(156.dp)
                    .height(6.dp)
                    .clip(SegmentShape)
                    .background(HospitalBrand.Track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(6.dp)
                        .clip(SegmentShape)
                        .background(HospitalBrand.Blue)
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
