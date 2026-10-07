package com.example.postopeprom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.ui.theme.HospitalBrand
import kotlin.math.roundToInt

private val CellShape = RoundedCornerShape(16.dp)

/**
 * QoR-15K · NRS와 같은 숫자칸 + 가로 막대.
 * [min]~[max] 정수만 고르며, 아직 고르지 않았으면 막대는 비어 있습니다.
 * 2026-10-06 디자인: 고른 칸은 남색 바탕 흰 숫자, 막대 손잡이는 흰 원에 남색 테두리.
 * 설문은 스크롤 없이 한 화면에 들어가야 하므로(2026-10-07) 칸·막대 높이를 낮게 둡니다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegerScaleAndSlider(
    value: Int?,
    onValueChange: (Int) -> Unit,
    min: Int,
    max: Int,
    leftLabel: String,
    rightLabel: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reverseScoring: Boolean = false
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        IntegerNumberGrid(
            selectedScore = value,
            min = min,
            max = max,
            reverseScoring = reverseScoring,
            enabled = enabled,
            onScoreChange = onValueChange
        )
        val colors = SliderDefaults.colors(
            thumbColor = HospitalBrand.Blue,
            activeTrackColor = if (value == null) HospitalBrand.Track else HospitalBrand.Blue,
            inactiveTrackColor = HospitalBrand.Track,
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent
        )
        // 막대 둘레의 48dp 최소 터치 높이를 없애 문항 높이를 줄입니다(숫자칸이 주된 입력).
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Slider(
                value = (value ?: min).toFloat(),
                onValueChange = { raw ->
                    onValueChange(raw.roundToInt().coerceIn(min, max))
                },
                valueRange = min.toFloat()..max.toFloat(),
                steps = (max - min - 1).coerceAtLeast(0),
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .then(
                        if (reverseScoring) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier
                    ),
                colors = colors,
                // 시안처럼 손잡이 둘레 틈과 끝 점 없이 이어진 얇은 막대.
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        modifier = Modifier.height(8.dp),
                        enabled = enabled,
                        colors = colors,
                        drawStopIndicator = null,
                        thumbTrackGapSize = 0.dp
                    )
                },
                thumb = {
                    if (value != null) {
                        Box(
                            Modifier
                                .size(26.dp)
                                .shadow(2.dp, CircleShape)
                                .background(Color.White, CircleShape)
                                .border(3.dp, HospitalBrand.Blue, CircleShape)
                        )
                    } else {
                        Box(Modifier.size(26.dp))
                    }
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = leftLabel, fontSize = 17.sp, color = HospitalBrand.TextMuted)
            Text(text = rightLabel, fontSize = 17.sp, color = HospitalBrand.TextMuted)
        }
    }
}

@Composable
private fun IntegerNumberGrid(
    selectedScore: Int?,
    min: Int,
    max: Int,
    reverseScoring: Boolean,
    enabled: Boolean,
    onScoreChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val span = max - min
    fun scoreAt(position: Int): Int =
        if (reverseScoring) max - position else min + position

    @Composable
    fun Cells(positions: IntRange, rowModifier: Modifier = Modifier) {
        Row(
            modifier = rowModifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            positions.forEach { position ->
                val score = scoreAt(position)
                val selected = selectedScore == score
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .then(if (selected) Modifier.shadow(4.dp, CellShape) else Modifier)
                        .clip(CellShape)
                        .background(if (selected) HospitalBrand.Blue else HospitalBrand.SurfaceCard)
                        .then(
                            if (selected) Modifier
                            else Modifier.border(1.dp, HospitalBrand.OutlineControl, CellShape)
                        )
                        .semantics { this.selected = selected }
                        .clickable(enabled = enabled, role = Role.RadioButton) {
                            onScoreChange(score)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$score",
                        fontSize = 24.sp,
                        color = if (selected) Color.White else HospitalBrand.TextStrong,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (span + 1 > 6 && maxWidth < 480.dp) {
            val mid = span / 2
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Cells(0..mid)
                Cells((mid + 1)..span)
            }
        } else {
            Cells(0..span)
        }
    }
}
