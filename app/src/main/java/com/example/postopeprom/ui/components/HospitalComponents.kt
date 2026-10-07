package com.example.postopeprom.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.R
import com.example.postopeprom.ui.theme.HospitalBrand

enum class StatusTone {
    Neutral,
    Info,
    Success,
    Warning,
    Current
}

/**
 * 환자 화면 머리말(2026-10-06 디자인). 띠 없이 밝은 바탕에 병원 이름·앱 이름을 두고,
 * 방해금지 시간은 오른쪽 달 아이콘 알약으로 보여 줍니다. [titleModifier]는 직원 진입(길게 누르기)에 씁니다.
 */
@Composable
fun PatientAppHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    quietHoursText: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(HospitalBrand.SurfaceCanvas)
            .padding(start = 40.dp, end = 40.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = subtitle, fontSize = 15.sp, color = HospitalBrand.TextMuted)
            Text(
                text = title,
                modifier = titleModifier,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = HospitalBrand.Blue
            )
        }
        if (!quietHoursText.isNullOrBlank()) {
            Surface(shape = PillShape, color = HospitalBrand.ChipBg) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_lucide_moon),
                        contentDescription = null,
                        tint = HospitalBrand.Blue,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        "방해금지 $quietHoursText",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HospitalBrand.Blue
                    )
                }
            }
        }
    }
}

@Composable
fun StaffDialogHeader(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = HospitalBrand.TextStrong)
        if (subtitle.isNotBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = HospitalBrand.TextMuted)
        }
    }
}

/** 흰 카드: 모서리 20, 연한 테두리, 그림자 없음. */
@Composable
fun HospitalElevatedCard(
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxSize() else Modifier),
        shape = MaterialTheme.shapes.large,
        color = HospitalBrand.SurfaceCard,
        border = BorderStroke(1.dp, HospitalBrand.OutlineSoft)
    ) {
        Column(
            modifier = Modifier
                .then(if (fillHeight) Modifier.fillMaxSize() else Modifier)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

/** 화면 본문 폭. 시안처럼 양옆 40dp, 최대 880dp. */
@Composable
fun TabletContentContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 880.dp)
            .padding(horizontal = 40.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

/** 상태 알약. 성공·경고·지금은 앞에 점을 둡니다(색만으로 구분하지 않게 글자도 함께). */
@Composable
fun StatusBadge(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null
) {
    val (bg, fg) = when (tone) {
        StatusTone.Neutral -> HospitalBrand.NeutralChip to HospitalBrand.TextBody
        StatusTone.Info -> HospitalBrand.ChipBg to HospitalBrand.ChipText
        StatusTone.Success -> HospitalBrand.SuccessContainer to HospitalBrand.SuccessOnContainer
        StatusTone.Warning -> HospitalBrand.DangerBg to HospitalBrand.Danger
        StatusTone.Current -> HospitalBrand.ChipBg to HospitalBrand.Blue
    }
    val dot = when (tone) {
        StatusTone.Success -> HospitalBrand.SuccessDot
        StatusTone.Warning -> HospitalBrand.DangerDot
        StatusTone.Current -> HospitalBrand.Sky
        else -> null
    }
    Surface(modifier = modifier, color = bg, shape = PillShape) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                icon != null -> Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                dot != null -> Box(Modifier.size(8.dp).background(dot, CircleShape))
            }
            Text(text = text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = fg)
        }
    }
}

/** 설문 카드 위 「1쪽 / 3쪽 · 진행 3 / 7」과 진행 막대. */
@Composable
fun QuestionnairePageProgress(
    answeredCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    currentPage: Int = 0,
    totalPages: Int = 1
) {
    if (totalCount <= 0) return
    val answered = answeredCount.coerceIn(0, totalCount)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (totalPages > 1) "${currentPage.coerceAtLeast(0) + 1}쪽 / ${totalPages}쪽" else "",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = HospitalBrand.TextLabel
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("진행 ", fontSize = 16.sp, color = HospitalBrand.TextLabel)
                Text(
                    "$answered / $totalCount",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = HospitalBrand.Blue
                )
            }
        }
        ProgressBar(fraction = answered.toFloat() / totalCount.toFloat(), height = 8.dp)
    }
}

/** 남색 진행 막대(둥근 끝). */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(PillShape)
            .background(HospitalBrand.Track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(PillShape)
                .background(HospitalBrand.Blue)
        )
    }
}

/** 동그라미 선택지 칸(드랍 사유·알람 시각). 고르면 남색 두꺼운 테두리 + 옅은 파랑 바탕. */
@Composable
fun SelectableChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    caption: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val border = when {
        selected -> HospitalBrand.Blue
        else -> HospitalBrand.OutlineControl
    }
    val bg = when {
        selected -> HospitalBrand.SkyPale
        !enabled -> HospitalBrand.SurfaceCanvas
        pressed -> HospitalBrand.SkyPale
        else -> HospitalBrand.SurfaceCard
    }
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .border(width = if (selected) 2.dp else 1.dp, color = border, shape = shape)
            .background(bg)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        RadioMark(selected = selected, enabled = enabled)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> HospitalBrand.TextFaint
                    selected -> HospitalBrand.TextStrong
                    else -> HospitalBrand.TextBody
                }
            )
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    color = if (enabled) HospitalBrand.TextMuted else HospitalBrand.TextFaint
                )
            }
        }
    }
}

@Composable
private fun RadioMark(selected: Boolean, enabled: Boolean) {
    val ring = when {
        selected -> HospitalBrand.Blue
        !enabled -> HospitalBrand.OutlineControl
        else -> Color(0xFF8F96A6)
    }
    Box(
        modifier = Modifier
            .size(26.dp)
            .border(width = 2.dp, color = ring, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(Modifier.size(13.dp).clip(CircleShape).background(HospitalBrand.Blue))
        }
    }
}

@Composable
fun LoadingState(
    message: String,
    modifier: Modifier = Modifier
) {
    HospitalElevatedCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = HospitalBrand.Blue,
                strokeWidth = 3.dp
            )
            Text(text = message, style = MaterialTheme.typography.bodyLarge, color = HospitalBrand.TextBody)
        }
    }
}

/** 빈 화면 카드: 아이콘 + 무엇이 없는지 + 언제 생기는지, 필요할 때만 버튼 1개. */
@Composable
fun EmptyStateCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_lucide_inbox,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = HospitalBrand.SurfaceCard,
        border = BorderStroke(1.dp, HospitalBrand.OutlineSoft)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconTile(icon = icon, tile = HospitalBrand.ChipBg, tint = HospitalBrand.Blue, size = 56.dp)
            Spacer(Modifier.height(4.dp))
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong, textAlign = TextAlign.Center)
            Text(body, fontSize = 17.sp, color = HospitalBrand.TextMuted, textAlign = TextAlign.Center)
            if (action != null) {
                Spacer(modifier = Modifier.height(8.dp))
                action()
            }
        }
    }
}

/** 둥근 네모 안 아이콘(직원 홈 메뉴, 확인창, 빈 화면). */
@Composable
fun IconTile(
    @DrawableRes icon: Int,
    tile: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Box(
        modifier = modifier.size(size).background(tile, RoundedTile),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(size / 2))
    }
}

/**
 * 메시지 띠. 성공은 초록 + 체크, 오류는 빨강 + 느낌표(색만으로 구분하지 않음).
 * [onDismiss]가 있으면 오른쪽에 닫기 버튼을 둡니다.
 */
@Composable
fun MessageBanner(
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    if (message.isBlank()) return
    val bg = if (isError) HospitalBrand.DangerBg else HospitalBrand.SuccessContainer
    val border = if (isError) Color(0xFFF5C2BD) else HospitalBrand.SuccessBorder
    val fg = if (isError) HospitalBrand.Danger else HospitalBrand.SuccessOnContainer
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                painterResource(if (isError) R.drawable.ic_lucide_circle_alert else R.drawable.ic_lucide_circle_check),
                contentDescription = null,
                tint = if (isError) HospitalBrand.DangerDot else HospitalBrand.SuccessDot,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                fontSize = 18.sp,
                lineHeight = 26.sp,
                fontWeight = if (isError) FontWeight.SemiBold else FontWeight.Medium,
                color = fg
            )
            if (onDismiss != null) {
                Icon(
                    painterResource(R.drawable.ic_lucide_x),
                    contentDescription = "닫기",
                    tint = fg,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(3.dp)
                )
            }
        }
    }
}

@Composable
fun SuccessBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    MessageBanner(message = message, isError = false, modifier = modifier)
}

/** 화면 아래 가운데에 잠깐 뜨는 검은 안내 띠(가벼운 확인용). */
@Composable
fun AppToast(message: String, modifier: Modifier = Modifier) {
    // Surface는 뒤쪽 터치를 막으므로 Box로 그립니다(알림이 떠 있어도 아래 버튼을 누를 수 있게).
    Box(
        modifier = modifier
            .shadow(6.dp, PillShape)
            .background(Color(0xFF1F2433), PillShape)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painterResource(R.drawable.ic_lucide_circle_check),
                contentDescription = null,
                tint = HospitalBrand.SuccessDot,
                modifier = Modifier.size(22.dp)
            )
            Text(message, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}

/** 버튼 모양 종류. 눌림은 배경을 한 단계 진하게, 비활성은 회색(누를 수 없음). */
enum class AppButtonKind { Primary, Secondary, Text, Danger, DangerFilled }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    kind: AppButtonKind,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
    @DrawableRes trailingIcon: Int? = null,
    minHeight: Dp = 60.dp,
    fontSize: Int = 19,
    shape: Shape = MaterialTheme.shapes.medium
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val (bg, fg, border) = when (kind) {
        AppButtonKind.Primary -> when {
            !enabled -> Triple(HospitalBrand.Track, Color(0xFF9AA1B0), null)
            pressed -> Triple(HospitalBrand.BluePressed, Color.White, null)
            else -> Triple(HospitalBrand.Blue, Color.White, null)
        }
        AppButtonKind.Secondary -> when {
            !enabled -> Triple(HospitalBrand.SurfaceCanvas, HospitalBrand.TextFaint, HospitalBrand.OutlineSoft)
            pressed -> Triple(HospitalBrand.SkyPale, HospitalBrand.Blue, Color(0xFFB8C3E0))
            else -> Triple(HospitalBrand.SurfaceCard, HospitalBrand.Blue, HospitalBrand.OutlineControl)
        }
        AppButtonKind.Text -> when {
            !enabled -> Triple(Color.Transparent, HospitalBrand.TextFaint, null)
            pressed -> Triple(HospitalBrand.ChipBg, HospitalBrand.Blue, null)
            else -> Triple(Color.Transparent, HospitalBrand.Blue, null)
        }
        AppButtonKind.Danger -> when {
            !enabled -> Triple(Color(0xFFFDF7F6), Color(0xFFE3A39C), Color(0xFFF6DCD9))
            pressed -> Triple(HospitalBrand.DangerBg, HospitalBrand.Danger, Color(0xFFEFA59C))
            else -> Triple(HospitalBrand.SurfaceCard, HospitalBrand.Danger, Color(0xFFF1B5AF))
        }
        AppButtonKind.DangerFilled -> when {
            !enabled -> Triple(Color(0xFFF3DCDA), Color(0xFFD99A93), null)
            pressed -> Triple(HospitalBrand.DangerPressed, Color.White, null)
            else -> Triple(HospitalBrand.Danger, Color.White, null)
        }
    }
    Row(
        modifier = modifier
            .heightIn(min = minHeight)
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(painterResource(leadingIcon), contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text,
            fontSize = fontSize.sp,
            lineHeight = (fontSize + 7).sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            textAlign = TextAlign.Center
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(10.dp))
            Icon(painterResource(trailingIcon), contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun PrimaryBlueButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes trailingIcon: Int? = null
) {
    AppButton(
        text = text,
        onClick = onClick,
        kind = AppButtonKind.Primary,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        trailingIcon = trailingIcon
    )
}

@Composable
fun SecondaryOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null
) {
    AppButton(
        text = text,
        onClick = onClick,
        kind = AppButtonKind.Secondary,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        leadingIcon = leadingIcon,
        fontSize = 18
    )
}

/** 글자 버튼(직원 홈·닫기). [destructive]면 빨강. */
@Composable
fun QuietTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    @DrawableRes leadingIcon: Int? = null
) {
    AppButton(
        text = text,
        onClick = onClick,
        kind = if (destructive) AppButtonKind.Danger else AppButtonKind.Text,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        leadingIcon = leadingIcon,
        minHeight = 52.dp,
        fontSize = 18
    )
}

/** 「직원 홈」 글자 버튼(집 아이콘). */
@Composable
fun StaffHomeTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AppButton(
            text = "직원 홈",
            onClick = onClick,
            kind = AppButtonKind.Text,
            enabled = enabled,
            leadingIcon = R.drawable.ic_lucide_house,
            minHeight = 52.dp,
            fontSize = 19
        )
    }
}

@Composable
fun DeclineThisSurveyOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "이번 설문만 거부",
    enabled: Boolean = true
) {
    AppButton(
        text = text,
        onClick = onClick,
        kind = AppButtonKind.Danger,
        modifier = modifier,
        enabled = enabled,
        minHeight = 52.dp,
        fontSize = 18
    )
}

@Composable
fun StaffAbortOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "의료진 종료"
) {
    AppButton(
        text = text,
        onClick = onClick,
        kind = AppButtonKind.Secondary,
        modifier = modifier,
        minHeight = 52.dp,
        fontSize = 17
    )
}

@Composable
fun EmphasizedSubmitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes trailingIcon: Int? = null
) {
    AppButton(
        text = text,
        onClick = onClick,
        kind = AppButtonKind.Primary,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        trailingIcon = trailingIcon,
        minHeight = 64.dp,
        fontSize = 20
    )
}

@Composable
fun CenteredBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
        content = content
    )
}

private val PillShape = androidx.compose.foundation.shape.RoundedCornerShape(100.dp)
private val RoundedTile = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
