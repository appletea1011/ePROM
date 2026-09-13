package com.example.postopeprom.ui.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.staff.GlobalBurdenPage
import com.example.postopeprom.ui.staff.UsabilityLikertPage

@Composable
fun InspectPaneChip(
    pane: InspectPreviewPane,
    selected: InspectPreviewPane,
    onSelect: (InspectPreviewPane) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected == pane,
        onClick = { onSelect(pane) },
        modifier = modifier,
        label = { Text(pane.label, style = MaterialTheme.typography.bodyLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
fun OutpatientUsabilityInspectSection(
    usability: OutpatientUsabilityAnswers,
    onUsabilityChange: (OutpatientUsabilityAnswers) -> Unit,
    page: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safePage = page.coerceIn(0, InspectUsabilityPreview.PAGE_COUNT - 1)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (0 until InspectUsabilityPreview.PAGE_COUNT).forEach { index ->
                FilterChip(
                    selected = safePage == index,
                    onClick = { onPageChange(index) },
                    modifier = Modifier.weight(1f),
                    label = {
                        Text(
                            InspectUsabilityPreview.chipLabel(index),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
        HospitalElevatedCard(modifier = Modifier.fillMaxWidth()) {
            when (safePage) {
                InspectUsabilityPreview.PAGE_BURDEN -> {
                    GlobalBurdenPage(
                        value = usability.burden0to10,
                        onValueChange = { onUsabilityChange(usability.withBurden(it)) },
                        incomplete = false
                    )
                }
                else -> {
                    UsabilityLikertPage(
                        pageOffset = safePage - 1,
                        scores = usability.paddedLikert(),
                        onScoreChange = { index, score ->
                            onUsabilityChange(usability.withLikert(index, score))
                        },
                        incompleteIds = emptySet(),
                        numberItems = true
                    )
                }
            }
        }
        Text(
            text = "점검용입니다. 고른 값은 저장되지 않습니다. 사용성 ${OutpatientUsability.LIKERT_COUNT}문항은 1–${OutpatientUsability.LIKERT_COUNT}번으로 표시됩니다.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
