package com.example.postopeprom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.postopeprom.R
import com.example.postopeprom.domain.IncompletePromItem
import com.example.postopeprom.ui.theme.HospitalBrand

private val FrameShape = RoundedCornerShape(18.dp)

/** 지금 그리는 문항이 응답하지 않은 문항인지. [QuestionTitleRow]가 제목 줄 오른쪽에 안내를 붙일 때 씁니다. */
val LocalQuestionIncomplete = staticCompositionLocalOf { false }

/**
 * 응답하지 않은 문항 칸: 빨간 테두리 + 옅은 빨강 바탕(2026-10-06 디자인).
 * 설문은 스크롤 없이 한 화면에 맞추므로(2026-10-07) 안쪽 여백을 작게 하고,
 * 「! 이 문항을 선택해 주세요」는 따로 줄을 만들지 않고 [QuestionTitleRow] 오른쪽에 둡니다.
 */
@Composable
fun IncompleteQuestionFrame(
    incomplete: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    CompositionLocalProvider(LocalQuestionIncomplete provides incomplete) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (incomplete) {
                        Modifier
                            .border(width = 2.dp, color = HospitalBrand.DangerDot, shape = FrameShape)
                            .background(color = HospitalBrand.ErrorFrameBg, shape = FrameShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    } else {
                        Modifier
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

/** 문항 제목 줄. 응답하지 않은 문항이면 오른쪽에 「! 이 문항을 선택해 주세요」를 붙입니다. */
@Composable
fun QuestionTitleRow(modifier: Modifier = Modifier, title: @Composable () -> Unit) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) { title() }
        if (LocalQuestionIncomplete.current) {
            Spacer(Modifier.width(12.dp))
            Icon(
                painterResource(R.drawable.ic_lucide_circle_alert),
                contentDescription = null,
                tint = HospitalBrand.DangerDot,
                modifier = Modifier.padding(end = 6.dp).size(20.dp)
            )
            Text(
                text = "이 문항을 선택해 주세요",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = HospitalBrand.Danger
            )
        }
    }
}

@Composable
fun IncompleteAnswersDialog(
    items: List<IncompletePromItem>,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = HospitalBrand.SurfaceCard
        ) {
            Column(modifier = Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                IconTile(
                    icon = R.drawable.ic_lucide_circle_alert,
                    tile = HospitalBrand.DangerBg,
                    tint = HospitalBrand.Danger,
                    size = 56.dp
                )
                Text("응답하지 않은 문항이 있습니다.", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong)
                Text("아래 문항을 선택한 뒤 다시 눌러 주세요.", fontSize = 19.sp, color = HospitalBrand.TextBody)
                items.forEach { item ->
                    Text(
                        text = "· ${item.label}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HospitalBrand.TextStrong
                    )
                }
                AppButton(
                    text = "해당 문항으로 이동",
                    onClick = onDismiss,
                    kind = AppButtonKind.Primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
