package com.example.postopeprom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.IncompletePromItem

@Composable
fun IncompleteQuestionFrame(
    incomplete: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (incomplete) {
                    Modifier
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.error,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .background(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp)
                } else {
                    Modifier
                }
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = {
            if (incomplete) {
                Text(
                    text = "이 문항을 선택해 주세요",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            content()
        }
    )
}

@Composable
fun IncompleteAnswersDialog(
    items: List<IncompletePromItem>,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("응답하지 않은 문항이 있습니다.") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("아래 문항을 선택한 뒤 다시 눌러 주세요.")
                items.forEach { item ->
                    Text(
                        text = "· ${item.label}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("해당 문항으로 이동")
            }
        }
    )
}
