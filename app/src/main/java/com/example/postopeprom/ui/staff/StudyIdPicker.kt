package com.example.postopeprom.ui.staff

import android.view.ViewGroup
import android.widget.NumberPicker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.postopeprom.domain.StudyIds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyIdPicker(
    studyName: String,
    serial: Int,
    onStudyNameChange: (String) -> Unit,
    onSerialChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var studyMenuOpen by remember { mutableStateOf(false) }
    val composed = StudyIds.format(studyName, serial)
    val noneStudy = StudyIds.isNoneStudy(studyName)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExposedDropdownMenuBox(
            expanded = studyMenuOpen,
            onExpandedChange = { studyMenuOpen = it }
        ) {
            OutlinedTextField(
                value = studyName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Study") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studyMenuOpen) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = studyMenuOpen,
                onDismissRequest = { studyMenuOpen = false }
            ) {
                StudyIds.STUDY_CHOICES.forEach { name ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onStudyNameChange(name)
                            studyMenuOpen = false
                        }
                    )
                }
            }
        }
        if (!noneStudy) {
            Text("ID", style = MaterialTheme.typography.titleMedium)
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp),
                factory = { context ->
                    NumberPicker(context).apply {
                        minValue = StudyIds.SERIAL_MIN
                        maxValue = StudyIds.SERIAL_MAX
                        displayedValues = Array(StudyIds.SERIAL_MAX - StudyIds.SERIAL_MIN + 1) { index ->
                            StudyIds.displaySerial(index + StudyIds.SERIAL_MIN)
                        }
                        wrapSelectorWheel = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setOnValueChangedListener { _, _, newVal -> onSerialChange(newVal) }
                    }
                },
                update = { picker ->
                    val clamped = serial.coerceIn(StudyIds.SERIAL_MIN, StudyIds.SERIAL_MAX)
                    if (picker.value != clamped) {
                        picker.value = clamped
                    }
                }
            )
        }
        Text(
            text = "Study ID  $composed",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        if (noneStudy) {
            Text(
                text = "해당없음은 번호를 고르지 않습니다. 구분을 위해 번호가 자동으로 붙습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
