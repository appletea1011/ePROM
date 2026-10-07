package com.example.postopeprom.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.postopeprom.R
import com.example.postopeprom.ui.theme.HospitalBrand

/** 확인창 회색 상자의 한 줄(이름표 · 값). */
data class DialogInfoRow(val label: String, val value: String)

/**
 * 2026-10-06 디자인 확인창. 아이콘 타일, 제목, 회색 정보 상자, 본문, 같은 너비의 취소 · 확인 버튼.
 * [danger]면 경고 아이콘과 빨간 확정 버튼을 씁니다.
 */
@Composable
fun AppConfirmDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    @DrawableRes icon: Int? = if (danger) R.drawable.ic_lucide_triangle_alert else null,
    infoRows: List<DialogInfoRow> = emptyList(),
    body: AnnotatedString? = null,
    dismissText: String = "취소",
    confirmEnabled: Boolean = true,
    extraContent: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier.widthIn(max = 640.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = HospitalBrand.SurfaceCard
        ) {
            Column(modifier = Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (icon != null) {
                    IconTile(
                        icon = icon,
                        tile = if (danger) HospitalBrand.DangerBg else HospitalBrand.ChipBg,
                        tint = if (danger) HospitalBrand.Danger else HospitalBrand.Blue,
                        size = 56.dp
                    )
                }
                Text(title, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = HospitalBrand.TextStrong)
                if (infoRows.isNotEmpty()) {
                    Surface(shape = MaterialTheme.shapes.medium, color = HospitalBrand.SurfaceCanvas) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            infoRows.forEach { row ->
                                Row {
                                    Text(
                                        row.label,
                                        modifier = Modifier.width(96.dp),
                                        fontSize = 18.sp,
                                        color = HospitalBrand.TextMuted
                                    )
                                    Text(
                                        row.value,
                                        modifier = Modifier.weight(1f),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = HospitalBrand.TextStrong
                                    )
                                }
                            }
                        }
                    }
                }
                if (body != null) {
                    Text(body, fontSize = 18.sp, lineHeight = 27.sp, color = HospitalBrand.TextBody)
                }
                extraContent?.invoke()
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppButton(
                        text = dismissText,
                        onClick = onDismiss,
                        kind = AppButtonKind.Secondary,
                        modifier = Modifier.weight(1f),
                        fontSize = 18
                    )
                    AppButton(
                        text = confirmText,
                        onClick = onConfirm,
                        kind = if (danger) AppButtonKind.DangerFilled else AppButtonKind.Primary,
                        modifier = Modifier.weight(1f),
                        enabled = confirmEnabled,
                        fontSize = 18
                    )
                }
            }
        }
    }
}

/** 본문 안에서 한 구절만 빨간 굵은 글씨로(예: 「되돌릴 수 없습니다.」). */
fun dialogBodyWithWarning(before: String, warning: String, after: String = ""): AnnotatedString =
    buildAnnotatedString {
        append(before)
        withStyle(SpanStyle(color = HospitalBrand.Danger, fontWeight = FontWeight.Bold)) { append(warning) }
        append(after)
    }
