package com.example.postopeprom.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.R
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.ui.components.AppButton
import com.example.postopeprom.ui.components.AppButtonKind
import com.example.postopeprom.ui.theme.HospitalBrand

/**
 * 전체 화면 알람(2026-10-06 디자인): 남색 바탕, 원 두 겹 안의 종, 흰 제목, 흰 「확인」 버튼.
 * 실제 알람([com.example.postopeprom.notification.ReminderAlarmActivity])과 화면 점검이 같이 씁니다.
 */
@Composable
fun PromAlarmContent(
    targetHour: Int,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    extraLine: String? = null
) {
    Box(
        modifier = modifier.fillMaxSize().background(HospitalBrand.Blue),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(164.dp).background(Color.White.copy(alpha = 0.06f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(124.dp).background(Color.White.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_lucide_bell_ring),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
            Spacer(Modifier.height(36.dp))
            Text(
                text = "PROM 입력 알림",
                fontSize = 42.sp,
                lineHeight = 50.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "${AppConstants.timepointLabel(targetHour)} 설문 입력이 필요합니다.",
                fontSize = 24.sp,
                lineHeight = 32.sp,
                color = Color.White.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
            if (!extraLine.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(extraLine, fontSize = 18.sp, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(40.dp))
            AppButton(
                text = "확인",
                onClick = onConfirm,
                kind = AppButtonKind.Secondary,
                enabled = confirmEnabled,
                minHeight = 76.dp,
                fontSize = 24,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
