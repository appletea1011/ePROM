package com.example.postopeprom.ui.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.notification.ReminderAlarmPlayer
import com.example.postopeprom.ui.components.EmphasizedSubmitButton
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.SecondaryOutlineButton

@Composable
fun AlarmScreenInspectSection(
    modifier: Modifier = Modifier,
    demoTargetHour: Int = 8
) {
    val context = LocalContext.current
    val player = remember { ReminderAlarmPlayer(context) }
    var playing by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        player.setOnStopped { playing = false }
        player.start()
        playing = true
        onDispose {
            player.release()
            playing = false
        }
    }

    HospitalElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "PROM 입력 알림",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${AppConstants.timepointLabel(demoTargetHour)} 설문 입력이 필요합니다.",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (playing) {
                    "환자 알람과 같은 소리·안내 음성이 납니다. 「확인」을 누르면 멈춥니다."
                } else {
                    "소리가 멈춘 상태입니다. 「다시 듣기」로 환자 알람을 다시 확인할 수 있습니다."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            EmphasizedSubmitButton(
                text = "확인",
                onClick = {
                    player.stop()
                    playing = false
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = playing
            )
            SecondaryOutlineButton(
                text = "다시 듣기",
                onClick = {
                    player.start()
                    playing = true
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !playing
            )
        }
    }
}
