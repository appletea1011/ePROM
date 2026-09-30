package com.example.postopeprom.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.postopeprom.domain.StaffMemoCopy
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.TrackUnsavedChange

@Composable
fun AdminFeasibilityLogSection(
    studyId: String,
    touring: Boolean,
    initialPxComment: String?,
    vm: MainViewModel
) {
    var pxComment by remember(studyId, initialPxComment) {
        mutableStateOf(initialPxComment.orEmpty())
    }

    if (!touring) {
        TrackUnsavedChange(
            key = "linked.px",
            order = 3,
            label = StaffMemoCopy.PATIENT_COMMENT_TITLE,
            dirty = pxComment != initialPxComment.orEmpty()
        ) {
            vm.recordPatientExperienceFromAdmin(studyId, pxComment, completed = true)
            true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(StaffMemoCopy.PATIENT_COMMENT_TITLE, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = pxComment,
            onValueChange = { pxComment = it },
            label = { Text(StaffMemoCopy.PATIENT_COMMENT_FIELD) },
            supportingText = { Text(StaffMemoCopy.PATIENT_COMMENT_HINT) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            enabled = !touring
        )
        PrimaryBlueButton(
            text = StaffMemoCopy.PATIENT_COMMENT_SAVE,
            enabled = !touring,
            onClick = { vm.recordPatientExperienceFromAdmin(studyId, pxComment, completed = true) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
