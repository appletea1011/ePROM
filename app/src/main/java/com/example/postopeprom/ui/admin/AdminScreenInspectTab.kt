package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.staffTourTarget

@Composable
fun AdminScreenInspectTab(
    onStartPatientUiInspect: () -> Unit
) {
    val touring = LocalStaffTour.current?.session != null
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "등록부터 외래까지 실제 환자 화면과 같은 화면으로 순서대로 봅니다. 알람 화면도 그 안에 있습니다. 위에 점검 막대만 있고, 고른 값은 저장되지 않습니다.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PrimaryBlueButton(
            text = "환자 화면 순차 점검",
            enabled = !touring,
            onClick = onStartPatientUiInspect,
            modifier = Modifier
                .fillMaxWidth()
                .staffTourTarget(StaffTourTarget.InspectStart)
        )
    }
}
