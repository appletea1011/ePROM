package com.example.postopeprom.ui.staff

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StaffGuideId
import com.example.postopeprom.domain.StaffGuides
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.StaffDialogHeader

@Composable
fun StaffGuideScreen(
    onBackToHub: () -> Unit,
    onStartTour: (StaffGuideId) -> Unit
) {
    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "설명서",
        onBackToHub = onBackToHub
    ) {
        StaffDialogHeader(title = "어떤 과정을 볼까요?")
        StaffGuides.all.forEach { guide ->
            HospitalElevatedCard(
                modifier = Modifier
                    .heightIn(min = 88.dp)
                    .clickable { onStartTour(guide.id) }
            ) {
                Text(
                    guide.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    guide.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
