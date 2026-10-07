package com.example.postopeprom.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.R
import com.example.postopeprom.ui.theme.HospitalBrand

/** 2026-10-06 디자인 입력칸 모서리. */
val FieldShape = RoundedCornerShape(16.dp)

/** 카드 제목(「진행 요약」, 「수술 종료」 등). */
@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong)
}

/** 입력칸 위 이름표. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = HospitalBrand.TextLabel)
}

/** 아래 작은 안내(아이콘이 있으면 앞에). */
@Composable
fun FieldNote(text: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = HospitalBrand.TextMuted,
                modifier = Modifier.padding(end = 8.dp).size(18.dp)
            )
        }
        Text(text, fontSize = 16.sp, lineHeight = 23.sp, color = HospitalBrand.TextMuted)
    }
}

/** 고칠 수 없는 값: 회색 칸 + 오른쪽 자물쇠. [locked]가 아니면 흰 테두리 칸(읽기 전용 값). */
@Composable
fun ReadOnlyField(value: String, modifier: Modifier = Modifier, locked: Boolean = false) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FieldShape,
        color = if (locked) Color(0xFFF1F3F8) else HospitalBrand.SurfaceCard,
        border = BorderStroke(1.dp, if (locked) HospitalBrand.OutlineSoft else HospitalBrand.OutlineControl)
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(value, modifier = Modifier.weight(1f), fontSize = 24.sp, color = HospitalBrand.TextStrong)
            if (locked) {
                Icon(
                    painterResource(R.drawable.ic_lucide_lock),
                    contentDescription = "잠김",
                    tint = HospitalBrand.TextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** 메모 카드: 제목, 여러 줄 입력, 개인정보 안내, 오른쪽 저장 버튼. */
@Composable
fun MemoCard(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    hint: String,
    saveText: String,
    onSave: () -> Unit,
    enabled: Boolean = true
) {
    HospitalElevatedCard {
        CardTitle(title)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, fontSize = 20.sp, color = HospitalBrand.TextFaint) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
            shape = FieldShape,
            textStyle = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, color = HospitalBrand.TextStrong),
            minLines = 3,
            enabled = enabled
        )
        FieldNote(hint, icon = R.drawable.ic_lucide_shield)
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            AppButton(
                text = saveText,
                onClick = onSave,
                kind = AppButtonKind.Primary,
                enabled = enabled,
                minHeight = 56.dp,
                fontSize = 18
            )
        }
    }
}

/** 카드 안 목록 한 줄(아이콘 · 글자 · 화살표). */
@Composable
fun CardLinkRow(text: String, @DrawableRes icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = HospitalBrand.Blue, modifier = Modifier.size(24.dp))
        Text(
            text,
            modifier = Modifier.weight(1f).padding(start = 16.dp),
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = HospitalBrand.Blue
        )
        Icon(
            painterResource(R.drawable.ic_lucide_chevron_right),
            contentDescription = null,
            tint = HospitalBrand.TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** 카드 안 연한 상자(다음 설문 안내 등). */
@Composable
fun SoftPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HospitalBrand.SurfaceCanvas)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
