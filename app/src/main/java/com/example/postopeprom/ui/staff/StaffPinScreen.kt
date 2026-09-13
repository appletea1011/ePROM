package com.example.postopeprom.ui.staff

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.postopeprom.BuildConfig
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.StaffDialogHeader

@Composable
fun StaffPinScreen(
    pin: String,
    onPinChange: (String) -> Unit,
    message: String,
    onAuthenticate: () -> Unit,
    onCancel: (() -> Unit)?
) {
    StaffScreenScaffold(
        title = "SNUBH ePROM",
        subtitle = "직원 인증 · v${BuildConfig.VERSION_NAME}",
        message = message,
        messageIsError = staffMessageLooksLikeError(message)
    ) {
        StaffDialogHeader(title = "직원 비밀번호")
        OutlinedTextField(
            value = pin,
            onValueChange = onPinChange,
            label = { Text("비밀번호") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
        PrimaryBlueButton(
            text = "인증하기",
            onClick = onAuthenticate
        )
        if (onCancel != null) {
            SecondaryOutlineButton(
                text = "환자 화면으로",
                onClick = onCancel
            )
        }
    }
}
