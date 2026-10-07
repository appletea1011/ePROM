package com.example.postopeprom.ui.admin

import com.example.postopeprom.ui.components.MemoCard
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

    MemoCard(
        title = StaffMemoCopy.PATIENT_COMMENT_TITLE,
        value = pxComment,
        onValueChange = { pxComment = it },
        placeholder = StaffMemoCopy.PATIENT_COMMENT_FIELD,
        hint = StaffMemoCopy.PATIENT_COMMENT_HINT,
        saveText = StaffMemoCopy.PATIENT_COMMENT_SAVE,
        onSave = { vm.recordPatientExperienceFromAdmin(studyId, pxComment, completed = true) },
        enabled = !touring
    )
}
