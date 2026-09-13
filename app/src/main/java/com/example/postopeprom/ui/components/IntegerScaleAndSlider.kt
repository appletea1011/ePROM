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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.ui.theme.HospitalBrand
import kotlin.math.roundToInt

/**
 * QoR-15K · NRS와 같은 숫자칸 + 가로 막대.
 * [min]~[max] 정수만 고르며, 아직 고르지 않았으면 막대는 비어 있습니다.
 */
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
    val accent = HospitalBrand.Sky
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntegerNumberGrid(
            selectedScore = value,
            min = min,
            max = max,
            reverseScoring = reverseScoring,
            selectedColor = accent,
            enabled = enabled,
            onScoreChange = onValueChange
        )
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
                .then(
                    if (reverseScoring) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier
                ),
            colors = SliderDefaults.colors(
                thumbColor = if (value == null) Color.Transparent else accent,
                activeTrackColor = if (value == null) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    accent
                },
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun IntegerNumberGrid(
    selectedScore: Int?,
    min: Int,
    max: Int,
    reverseScoring: Boolean,
    selectedColor: Color,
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            positions.forEach { position ->
                val score = scoreAt(position)
                val selected = selectedScore == score
                val shape = MaterialTheme.shapes.small
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(shape)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) selectedColor else MaterialTheme.colorScheme.outline,
                            shape = shape
                        )
                        .background(if (selected) selectedColor else MaterialTheme.colorScheme.surface)
                        .semantics { this.selected = selected }
                        .clickable(enabled = enabled, role = Role.RadioButton) {
                            onScoreChange(score)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$score",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) HospitalBrand.Blue else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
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
