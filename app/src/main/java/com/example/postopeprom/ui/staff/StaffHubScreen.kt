package com.example.postopeprom.ui.staff

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.BuildConfig
import com.example.postopeprom.R
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.components.MessageBanner
import com.example.postopeprom.ui.components.StatusBadge
import com.example.postopeprom.ui.components.StatusTone
import com.example.postopeprom.ui.theme.HospitalBrand

/** 직원 홈 바탕. 상태 표시줄·아래 막대도 같은 색이 되게 앱 뼈대(Scaffold)가 씁니다. */
internal val StaffHubBackground = HospitalBrand.SurfaceCanvas

/** 2026-10-06 직원 홈 디자인. 다른 직원 화면으로 넓힐 때 이 값을 공통 테마로 옮깁니다. */
private object HubStyle {
    val Background = StaffHubBackground
    val Card = Color.White
    val CardBorder = HospitalBrand.OutlineSoft
    val Divider = Color(0xFFECEEF3)
    val Title = HospitalBrand.TextStrong
    val Muted = HospitalBrand.TextMuted
    val Chevron = Color(0xFF9CA3AF)
    val Navy = HospitalBrand.Blue
    val ChipBg = HospitalBrand.ChipBg
    val WardTile = Color(0xFFE9EDF8)
    val WardIcon = HospitalBrand.ChipText
    val StopTile = HospitalBrand.DangerBg
    val StopIcon = HospitalBrand.Danger
    val ToolTile = Color(0xFFEAECF1)
    val ToolIcon = Color(0xFF4B5563)
    val ToolTitle = Color(0xFF2B2F37)
    val CardShape = RoundedCornerShape(20.dp)
    val TileShape = RoundedCornerShape(12.dp)
    val PillShape = RoundedCornerShape(100.dp)
}

private enum class HubTone { Ward, Stop, Tool }

@Composable
fun StaffHubScreen(
    uiState: UiState,
    onEnrollFlow: () -> Unit,
    onHandoff: () -> Unit,
    onLinkedPatient: () -> Unit,
    onDiscontinue: () -> Unit,
    onPatientScreen: () -> Unit,
    onOutpatientQor: () -> Unit,
    onData: () -> Unit,
    onInspect: () -> Unit,
    onDevice: () -> Unit,
    onGuide: () -> Unit
) {
    val waiting = uiState.handoffCandidates.size
    val locked = uiState.lockedStudyId.isNotBlank()
    val touring = LocalStaffTour.current?.session != null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HubStyle.Background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 880.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 40.dp, end = 40.dp, top = 26.dp, bottom = 32.dp)
        ) {
            HubHeader(onGuide = onGuide, guideEnabled = !touring)
            Spacer(Modifier.height(30.dp))
            Text(
                "무엇을 할까요?",
                fontSize = 34.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.Bold,
                color = HubStyle.Title
            )
            if (uiState.message.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                MessageBanner(message = uiState.message, isError = staffMessageLooksLikeError(uiState.message))
            }
            HubSection("병동") {
                HubRow(
                    title = "환자 등록 · 설명 · 수술전 설문",
                    icon = R.drawable.ic_lucide_user_plus,
                    tone = HubTone.Ward,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubEnroll),
                    onClick = onEnrollFlow,
                    first = true
                )
                HubRow(
                    title = "수술 종료 · 전달",
                    icon = R.drawable.ic_lucide_circle_check_big,
                    tone = HubTone.Ward,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubHandoff),
                    badge = if (waiting > 0) "${waiting}명 대기" else null,
                    badgeFilled = true,
                    onClick = onHandoff
                )
                HubRow(
                    title = "연결된 환자",
                    icon = R.drawable.ic_lucide_users,
                    tone = HubTone.Ward,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubLinked),
                    badge = if (locked) "연결됨 ${uiState.lockedStudyId}" else null,
                    onClick = onLinkedPatient
                )
                HubRow(
                    title = "연구 중단",
                    icon = R.drawable.ic_lucide_ban,
                    tone = HubTone.Stop,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubDiscontinue),
                    onClick = onDiscontinue
                )
                HubRow(
                    title = "환자 화면",
                    icon = R.drawable.ic_lucide_tablet,
                    tone = HubTone.Ward,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubPatient),
                    onClick = onPatientScreen
                )
            }
            HubSection("외래") {
                HubRow(
                    title = "수술 후 외래 설문",
                    icon = R.drawable.ic_lucide_clipboard_list,
                    tone = HubTone.Ward,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubOutpatient),
                    onClick = onOutpatientQor,
                    first = true
                )
            }
            HubSection("앱 · 연구 도구") {
                HubRow(
                    title = "데이터 보내기",
                    icon = R.drawable.ic_lucide_send_horizontal,
                    tone = HubTone.Tool,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubData),
                    onClick = onData,
                    first = true
                )
                HubRow(
                    title = "화면 점검",
                    icon = R.drawable.ic_lucide_eye,
                    tone = HubTone.Tool,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubInspect),
                    onClick = onInspect
                )
                HubRow(
                    title = "기기 설정",
                    icon = R.drawable.ic_lucide_settings,
                    tone = HubTone.Tool,
                    modifier = Modifier.staffTourTarget(StaffTourTarget.HubDevice),
                    onClick = onDevice
                )
            }
        }
    }
}

@Composable
private fun HubHeader(onGuide: () -> Unit, guideEnabled: Boolean) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("분당서울대학교병원", fontSize = 15.sp, color = HubStyle.Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SNUBH ePROM",
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = HubStyle.Navy
                )
                Spacer(Modifier.width(12.dp))
                Surface(shape = HubStyle.PillShape, color = HubStyle.ChipBg) {
                    Text(
                        "직원 홈",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HubStyle.Navy
                    )
                }
            }
        }
        Text("v${BuildConfig.VERSION_NAME}", fontSize = 16.sp, color = HubStyle.Muted)
        Spacer(Modifier.width(16.dp))
        Surface(
            shape = HubStyle.PillShape,
            color = HubStyle.Card,
            border = BorderStroke(1.dp, HubStyle.CardBorder),
            modifier = Modifier.clickable(enabled = guideEnabled, onClick = onGuide)
        ) {
            Row(
                modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.ic_lucide_book_open),
                    contentDescription = null,
                    tint = HubStyle.Navy,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text("설명서", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = HubStyle.Title)
            }
        }
    }
}

@Composable
private fun HubSection(label: String, rows: @Composable () -> Unit) {
    Spacer(Modifier.height(24.dp))
    Text(
        label,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = HubStyle.Muted
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = HubStyle.CardShape,
        color = HubStyle.Card,
        border = BorderStroke(1.dp, HubStyle.CardBorder)
    ) {
        Column { rows() }
    }
}

@Composable
private fun HubRow(
    title: String,
    @DrawableRes icon: Int,
    tone: HubTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeFilled: Boolean = false,
    /** 묶음의 첫 줄은 위 구분선을 그리지 않습니다. */
    first: Boolean = false
) {
    val touring = LocalStaffTour.current?.session != null
    val (tileColor, iconColor) = when (tone) {
        HubTone.Ward -> HubStyle.WardTile to HubStyle.WardIcon
        HubTone.Stop -> HubStyle.StopTile to HubStyle.StopIcon
        HubTone.Tool -> HubStyle.ToolTile to HubStyle.ToolIcon
    }
    val isTool = tone == HubTone.Tool
    Column {
        if (!first) {
            // 구분선은 아이콘 오른쪽 글자 시작점부터 그립니다.
            Box(
                Modifier
                    .padding(start = 82.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(HubStyle.Divider)
            )
        }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = if (isTool) 68.dp else 76.dp)
                .clickable(enabled = !touring, onClick = onClick)
                .padding(start = 20.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(tileColor, HubStyle.TileShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(18.dp))
            Text(
                title,
                modifier = Modifier.weight(1f),
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = if (isTool) FontWeight.Medium else FontWeight.SemiBold,
                color = if (isTool) HubStyle.ToolTitle else HubStyle.Title
            )
            if (!badge.isNullOrBlank()) {
                // 시안: 대기 인원은 빨간 점 알약, 연결됨은 초록 점 알약.
                StatusBadge(text = badge, tone = if (badgeFilled) StatusTone.Warning else StatusTone.Success)
                Spacer(Modifier.width(12.dp))
            }
            Icon(
                painterResource(R.drawable.ic_lucide_chevron_right),
                contentDescription = null,
                tint = HubStyle.Chevron,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
