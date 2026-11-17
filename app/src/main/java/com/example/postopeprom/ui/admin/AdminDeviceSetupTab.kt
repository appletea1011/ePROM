package com.example.postopeprom.ui.admin

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.postopeprom.domain.StaffTourTarget
import com.example.postopeprom.notification.AlarmPermissionHelper
import com.example.postopeprom.notification.ScreenRotationLock
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.UiState
import com.example.postopeprom.ui.staff.staffTourTarget
import com.example.postopeprom.ui.components.PrimaryBlueButton
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.components.TrackUnsavedChange
import com.example.postopeprom.R
import com.example.postopeprom.domain.DeviceNames
import com.example.postopeprom.ui.components.AppConfirmDialog
import com.example.postopeprom.ui.components.QuietTextButton
import com.example.postopeprom.ui.components.SelectableChoiceRow
import com.example.postopeprom.ui.theme.HospitalBrand
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString

/**
 * 기기 최초 셋업용 권한 점검 탭.
 * 모든 항목이 "허용됨"이면 이후 추가 설정 없이 알람이 안정적으로 동작합니다.
 */
@Composable
fun AdminDeviceSetupTab(vm: MainViewModel, uiState: UiState) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    // 설정 화면에서 돌아온 뒤 상태를 다시 읽기 위한 갱신 트리거 (ON_RESUME 자동 + 버튼 수동)
    var refreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val items = remember(refreshTick, focusManager) {
        fun openSettings(open: () -> Boolean) {
            focusManager.clearFocus(force = true)
            val opened = open()
            if (!opened) {
                Toast.makeText(
                    context,
                    "이 기기에서 해당 설정 화면을 열 수 없습니다. 태블릿 설정 > 앱에서 SNUBH ePROM 권한을 확인해 주세요.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        runCatching {
            listOf(
                PermissionItem(
                    label = "알림 표시",
                    granted = AlarmPermissionHelper.canPostNotifications(context),
                    onRequest = { openSettings { AlarmPermissionHelper.openAppNotificationSettings(context) } }
                ),
                PermissionItem(
                    label = "정확한 알람 예약",
                    granted = !AlarmPermissionHelper.needsExactAlarmPermission(context),
                    onRequest = { openSettings { AlarmPermissionHelper.openExactAlarmSettings(context) } }
                ),
                PermissionItem(
                    label = "전체 화면 알림",
                    granted = !AlarmPermissionHelper.needsFullScreenIntentPermission(context),
                    onRequest = { openSettings { AlarmPermissionHelper.openFullScreenIntentSettings(context) } }
                ),
                PermissionItem(
                    label = "배터리 최적화 제외",
                    granted = !AlarmPermissionHelper.needsBatteryOptimizationExemption(context),
                    onRequest = {
                        openSettings { AlarmPermissionHelper.requestBatteryOptimizationExemption(context) }
                    }
                ),
                // 허용하면 앱을 켤 때마다 자동 회전을 끄고 세로로 고정합니다(2026-09-30).
                PermissionItem(
                    label = "화면 세로 고정 (시스템 설정 수정)",
                    granted = ScreenRotationLock.canApply(context),
                    onRequest = { openSettings { ScreenRotationLock.openPermissionSettings(context) } }
                )
            )
        }.getOrDefault(emptyList())
    }
    val allGranted = items.all { it.granted }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier.staffTourTarget(StaffTourTarget.DevicePermissions),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        items.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(item.label, style = MaterialTheme.typography.bodyLarge)
                if (item.granted) {
                    Text(
                        "허용됨",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    TextButton(onClick = item.onRequest) {
                        Text("설정하기")
                    }
                }
            }
        }
        if (allGranted) {
            Text(
                "모든 권한이 허용되어 있습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        SecondaryOutlineButton(
            text = "상태 다시 확인",
            onClick = { refreshTick++ }
        )
        }
        HorizontalDivider()
        DeviceOpsSettings(
            vm = vm,
            uiState = uiState,
            modifier = Modifier.staffTourTarget(StaffTourTarget.DeviceSecurity)
        )
    }
}

@Composable
private fun DeviceOpsSettings(
    vm: MainViewModel,
    uiState: UiState,
    modifier: Modifier = Modifier
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("기기·보안", style = MaterialTheme.typography.titleMedium)
    DeviceNamePicker(vm = vm, current = uiState.deviceLabel)
    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
    Text("관리자 PIN 변경", style = MaterialTheme.typography.titleSmall)
    OutlinedTextField(
        value = currentPin,
        onValueChange = { currentPin = it },
        label = { Text("현재 PIN") },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = newPin,
        onValueChange = { newPin = it },
        label = { Text("새 PIN (4자리 이상)") },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = confirmPin,
        onValueChange = { confirmPin = it },
        label = { Text("새 PIN 확인") },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    PrimaryBlueButton(
        text = "PIN 변경",
        onClick = {
            vm.changeAdminPin(currentPin, newPin, confirmPin)
        }
    )
    }
}

private data class PermissionItem(
    val label: String,
    val granted: Boolean,
    val onRequest: () -> Unit
)

/**
 * 기기 이름: 패드1~패드6 중에서 고르고 잠급니다(2026-11-09).
 * 처음(빈 칸·예전 직접 입력 이름)에는 바로 고르고, 이미 고른 이름은 관리자 PIN을 다시 넣어야 바꿉니다.
 */
@Composable
private fun DeviceNamePicker(vm: MainViewModel, current: String) {
    val chosen = DeviceNames.isChosen(current)
    var editing by remember(current) { mutableStateOf(!chosen) }
    var verifiedPin by remember(current) { mutableStateOf<String?>(null) }
    var askPin by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }

    Text("기기 이름", style = MaterialTheme.typography.titleSmall)
    if (!editing) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(current, style = MaterialTheme.typography.headlineSmall)
            Icon(
                painterResource(R.drawable.ic_lucide_lock),
                contentDescription = "잠김",
                tint = HospitalBrand.TextMuted,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            "보내기 폴더·파일 이름과 파일 안 device_label 칸에 들어갑니다. 바꾸려면 관리자 PIN이 필요합니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SecondaryOutlineButton(
            text = "기기 이름 바꾸기",
            onClick = {
                pinInput = ""
                askPin = true
            }
        )
    } else {
        Text(
            when {
                chosen -> "새 이름을 고르세요. 지금: $current"
                current.isNotBlank() -> "예전에 직접 입력한 이름(「$current」) 대신 패드 번호를 고르세요."
                else -> "이 태블릿의 패드 번호를 고르세요. 태블릿마다 다르게 고릅니다."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DeviceNames.CHOICES.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { name ->
                    SelectableChoiceRow(
                        title = name,
                        selected = name == current,
                        onClick = { if (name != current) pending = name },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (chosen) {
            QuietTextButton(text = "그대로 두기", onClick = { editing = false; verifiedPin = null })
        }
    }

    if (askPin) {
        AppConfirmDialog(
            title = "관리자 PIN 확인",
            confirmText = "확인",
            onConfirm = {
                val pin = pinInput
                vm.checkAdminPin(pin) { ok ->
                    if (ok) {
                        verifiedPin = pin
                        editing = true
                    }
                }
                askPin = false
            },
            onDismiss = { askPin = false },
            body = AnnotatedString("기기 이름을 바꾸려면 관리자 PIN을 다시 입력하세요."),
            confirmEnabled = pinInput.isNotBlank(),
            extraContent = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it },
                    label = { Text("관리자 PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    pending?.let { next ->
        AppConfirmDialog(
            title = "기기 이름을 ${next}(으)로 정할까요?",
            confirmText = "정하기",
            onConfirm = {
                vm.chooseDeviceLabel(next, verifiedPin)
                pending = null
                editing = false
                verifiedPin = null
            },
            onDismiss = { pending = null },
            body = AnnotatedString(
                "보내기 폴더·파일 이름과 파일 안 device_label 칸에 들어갑니다. 정한 뒤에는 잠기고, 바꾸려면 관리자 PIN이 필요합니다. " +
                    "이미 보낸 파일의 이름은 바뀌지 않습니다."
            )
        )
    }
}
