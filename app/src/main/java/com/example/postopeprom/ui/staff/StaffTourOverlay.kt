package com.example.postopeprom.ui.staff

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StaffGuideStep
import com.example.postopeprom.domain.StaffGuides
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.QuietTextButton
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.theme.HospitalBrand

@Composable
fun StaffTourOverlay(
    controller: StaffTourController,
    onExit: () -> Unit,
    onPrepareStep: (StaffGuideStep) -> Unit
) {
    val session = controller.session ?: return
    val guide = StaffGuides.byId(session.guideId)
    val step = guide.steps.getOrNull(session.stepIndex) ?: return
    val holeInWindow = controller.targetBounds[step.target]
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val pad = with(density) { 10.dp.toPx() }
    val hole = holeInWindow?.let { windowRect ->
        Rect(
            left = windowRect.left - overlayOrigin.x - pad,
            top = windowRect.top - overlayOrigin.y - pad,
            right = windowRect.right - overlayOrigin.x + pad,
            bottom = windowRect.bottom - overlayOrigin.y + pad
        )
    }
    val absorbClicks = remember { MutableInteractionSource() }

    fun goToIndex(index: Int) {
        val upcoming = guide.steps.getOrNull(index) ?: return
        onPrepareStep(upcoming)
        if (index > session.stepIndex) controller.next()
        else if (index < session.stepIndex) controller.prev()
    }

    BackHandler { onExit() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.positionInWindow() }
    ) {
        val scrim = Color.Black.copy(alpha = 0.62f)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            val holeRect = hole
            if (holeRect == null) {
                drawRect(scrim)
            } else {
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            holeRect,
                            CornerRadius(16.dp.toPx(), 16.dp.toPx())
                        )
                    )
                }
                clipPath(path, clipOp = ClipOp.Difference) {
                    drawRect(scrim)
                }
                drawRoundRect(
                    color = HospitalBrand.Sky,
                    topLeft = Offset(holeRect.left, holeRect.top),
                    size = Size(holeRect.width, holeRect.height),
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = absorbClicks,
                    indication = null,
                    onClick = {}
                )
        )

        val need = with(density) { 280.dp.toPx() }
        val edge = with(density) { 20.dp.toPx() }
        val maxH = constraints.maxHeight.toFloat()
        val (alignment, slotPadding) = when {
            hole != null && hole.bottom + need <= maxH - edge -> {
                Alignment.TopCenter to Modifier.padding(
                    top = with(density) { (hole.bottom + 12f).toDp() },
                    start = 20.dp,
                    end = 20.dp,
                    bottom = 20.dp
                )
            }
            hole != null && hole.top >= need + edge -> {
                Alignment.BottomCenter to Modifier.padding(
                    bottom = with(density) { (maxH - hole.top + 12f).toDp() },
                    start = 20.dp,
                    end = 20.dp,
                    top = 20.dp
                )
            }
            else -> {
                Alignment.BottomCenter to Modifier.padding(20.dp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(slotPadding),
            contentAlignment = alignment
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .heightIn(max = with(density) { (maxH * 0.5f).toDp() })
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${guide.title}  ${session.stepIndex + 1}단계 / ${guide.steps.size}단계",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = step.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!controller.isFirst) {
                            SecondaryOutlineButton(
                                text = "이전",
                                onClick = { goToIndex(session.stepIndex - 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        PrimaryBlueButton(
                            text = if (controller.isLast) "완료" else "다음",
                            onClick = {
                                if (controller.isLast) {
                                    onExit()
                                } else {
                                    goToIndex(session.stepIndex + 1)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    QuietTextButton(
                        text = "설명 종료",
                        onClick = onExit
                    )
                }
            }
        }
    }
}
