package com.example.postopeprom

import androidx.compose.ui.unit.dp
import com.example.postopeprom.ui.components.AppToast
import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.DatabaseProvider
import com.example.postopeprom.domain.StaffTourDestination
import com.example.postopeprom.domain.SurgeryEndDateTime
import com.example.postopeprom.notification.AlarmPermissionHelper
import com.example.postopeprom.notification.NotificationScheduler
import com.example.postopeprom.notification.PatientReminderSynchronizer
import com.example.postopeprom.notification.ScreenRotationLock
import com.example.postopeprom.ui.MainViewModel
import com.example.postopeprom.ui.MainViewModelFactory
import com.example.postopeprom.ui.UtcDatePickerMillis
import com.example.postopeprom.ui.admin.AdminDataExportTab
import com.example.postopeprom.ui.admin.AdminDeviceSetupTab
import com.example.postopeprom.ui.admin.AdminHandoffTab
import com.example.postopeprom.ui.admin.AdminLinkedPatientTab
import com.example.postopeprom.ui.admin.AdminScreenInspectTab
import com.example.postopeprom.ui.admin.TenMinuteTimePicker
import com.example.postopeprom.ui.components.LocalUnsavedChanges
import com.example.postopeprom.ui.components.UnsavedChanges
import com.example.postopeprom.ui.components.UnsavedChangesRegistry
import com.example.postopeprom.ui.patient.PatientKioskScreen
import com.example.postopeprom.ui.patient.PatientUiInspectHost
import com.example.postopeprom.ui.patient.PatientUiInspectStep
import com.example.postopeprom.ui.staff.EnrollPreopFlowScreen
import com.example.postopeprom.ui.staff.EnrollTourPhase
import com.example.postopeprom.ui.staff.LocalStaffTour
import com.example.postopeprom.ui.staff.StaffHubBackground
import com.example.postopeprom.ui.staff.OutpatientQorFlowScreen
import com.example.postopeprom.ui.staff.StaffGuideScreen
import com.example.postopeprom.ui.staff.StaffHubScreen
import com.example.postopeprom.ui.staff.StaffTourController
import com.example.postopeprom.ui.staff.StaffTourOverlay
import com.example.postopeprom.ui.staff.StaffPinScreen
import com.example.postopeprom.ui.staff.StaffScreenScaffold
import com.example.postopeprom.ui.staff.StudyDiscontinueFlowScreen
import com.example.postopeprom.ui.staff.staffMessageLooksLikeError
import com.example.postopeprom.ui.theme.PostOpTheme

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // 앱을 켜거나 돌아올 때마다 기기 자동 회전을 끄고 세로로 고정합니다(권한이 없으면 건너뜀).
        ScreenRotationLock.apply(this)
    }

    override fun onDestroy() {
        try {
            stopLockTask()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 모든 화면의 상태 표시줄 뒤가 밝은 색이라 시계·배터리 아이콘을 어둡게 그립니다(2026-10-06).
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        val db = DatabaseProvider.get(this)
        val repository = PostOpRepository(db)
        val scheduler = NotificationScheduler(this)
        val reminderSynchronizer = PatientReminderSynchronizer(this)
        setContent {
            PostOpTheme {
                MainEntryScreen(
                    viewModelFactory = MainViewModelFactory(
                        repository,
                        db,
                        scheduler,
                        reminderSynchronizer
                    )
                )
            }
        }
    }
}

/**
 * 화면 고정 중에도 상태 표시줄의 시각·배터리 등(시스템 정보 영역)이 보이도록 합니다.
 * API 34+에서 [DevicePolicyManager.setLockTaskFeatures]를 사용합니다.
 */
private fun applyLockTaskSystemStatusVisible(activity: Activity) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
    try {
        val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = dpm.activeAdmins?.find { it.packageName == activity.packageName }
        if (admin != null) {
            dpm.setLockTaskFeatures(
                admin,
                DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO or
                    DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS
            )
        }
    } catch (_: Throwable) {
    }
}

private enum class AppPage {
    Loading,
    Pin,
    Hub,
    EnrollFlow,
    Handoff,
    LinkedPatient,
    Discontinue,
    Patient,
    Data,
    Inspect,
    Device,
    OutpatientQor,
    Guide
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainEntryScreen(viewModelFactory: MainViewModelFactory) {
    val vm: MainViewModel = viewModel(factory = viewModelFactory)
    val uiState by vm.uiState.collectAsState()
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            if (!granted) {
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        val opened = when {
            AlarmPermissionHelper.needsExactAlarmPermission(context) ->
                AlarmPermissionHelper.openExactAlarmSettings(context)
            AlarmPermissionHelper.needsFullScreenIntentPermission(context) ->
                AlarmPermissionHelper.openFullScreenIntentSettings(context)
            AlarmPermissionHelper.needsBatteryOptimizationExemption(context) ->
                AlarmPermissionHelper.requestBatteryOptimizationExemption(context)
            else -> true
        }
        if (!opened) {
            Toast.makeText(
                context,
                "이 기기에서 알람 설정 화면을 열 수 없습니다. 기기 설정에서 권한을 확인해 주세요.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.reschedulePatientRemindersIfLocked()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activity = context as? Activity
    var page by remember { mutableStateOf(AppPage.Loading) }
    var adminPin by remember { mutableStateOf("") }
    var lastLockedStudyId by remember { mutableStateOf("") }
    var surgeryDate by remember { mutableStateOf(SurgeryEndDateTime.todayIso()) }
    var surgeryTime by remember { mutableStateOf(SurgeryEndDateTime.nowDefaultHhmm()) }
    var showSurgeryDatePicker by remember { mutableStateOf(false) }
    val tourController = remember { StaffTourController() }

    var pinFromPatient by remember { mutableStateOf(false) }
    val unsavedChanges = remember { UnsavedChangesRegistry() }
    var pendingLeave by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun leaveToHub() {
        vm.clearMessage()
        pinFromPatient = false
        page = AppPage.Hub
    }

    /** 저장하지 않은 입력이 있으면 먼저 저장할지 묻습니다. */
    fun goToHub() {
        if (unsavedChanges.isEmpty() || tourController.session != null) {
            leaveToHub()
        } else {
            pendingLeave = ::leaveToHub
        }
    }

    fun enterPatientPage() {
        vm.revokeAdminPinSession()
        vm.clearMessage()
        pinFromPatient = false
        page = AppPage.Patient
    }

    /**
     * 환자 화면에서 직원 화면으로는 연결 여부와 관계없이 PIN을 거칩니다.
     * 72시간 자동 해제 직후처럼 연결이 풀린 환자 화면에서도 환자가 직원 홈에 들어가지 못하게 합니다.
     */
    fun requestStaffPinFromPatient() {
        adminPin = ""
        vm.clearMessage()
        pinFromPatient = true
        page = AppPage.Pin
    }

    fun exitStaffTour() {
        vm.closeQorPreview()
        vm.resetPreopSurveyForm()
        vm.closePreopSurveyScreen()
        vm.resetOutpatientForm()
        vm.clearMessage()
        tourController.stop()
        page = AppPage.Guide
    }

    fun applyStaffTourDestination(dest: StaffTourDestination) {
        when (dest) {
            StaffTourDestination.Hub -> {
                vm.closeQorPreview()
                page = AppPage.Hub
            }
            StaffTourDestination.EnrollRegister,
            StaffTourDestination.EnrollTeach -> {
                vm.closeQorPreview()
                if (page != AppPage.EnrollFlow) {
                    vm.resetPreopSurveyForm()
                    vm.closePreopSurveyScreen()
                }
                page = AppPage.EnrollFlow
            }
            StaffTourDestination.Handoff -> {
                vm.closeQorPreview()
                page = AppPage.Handoff
            }
            StaffTourDestination.LinkedPatient -> {
                vm.closeQorPreview()
                page = AppPage.LinkedPatient
            }
            StaffTourDestination.Inspect -> {
                vm.closeQorPreview()
                page = AppPage.Inspect
            }
            StaffTourDestination.InspectPreviewSurvey -> {
                page = AppPage.Inspect
                vm.startPatientUiInspect(PatientUiInspectStep.WardPromQor)
            }
            StaffTourDestination.InspectPreviewAlarm -> {
                page = AppPage.Inspect
                vm.startPatientUiInspect(PatientUiInspectStep.WardWait)
            }
            StaffTourDestination.Data -> {
                vm.closeQorPreview()
                vm.refreshAdminDataExportOverview()
                page = AppPage.Data
            }
            StaffTourDestination.Device -> {
                vm.closeQorPreview()
                page = AppPage.Device
            }
            StaffTourDestination.OutpatientRegister -> {
                vm.closeQorPreview()
                vm.resetOutpatientForm()
                page = AppPage.OutpatientQor
            }
        }
    }

    LaunchedEffect(tourController.session) {
        val dest = tourController.currentStep?.destination ?: return@LaunchedEffect
        applyStaffTourDestination(dest)
    }

    LaunchedEffect(uiState.sessionReady) {
        if (!uiState.sessionReady) return@LaunchedEffect
        if (page == AppPage.Loading) {
            lastLockedStudyId = uiState.lockedStudyId
            page = if (uiState.lockedStudyId.isNotBlank()) AppPage.Patient else AppPage.Pin
        }
    }

    LaunchedEffect(uiState.lockedStudyId, page) {
        val id = uiState.lockedStudyId
        // 같은 환자의 Study ID만 바뀐 경우는 새 연결이 아니므로 직원 화면에 그대로 둡니다.
        val renamedSamePatient = uiState.lastStudyIdRename == (lastLockedStudyId to id)
        if (id.isNotBlank() &&
            id != lastLockedStudyId &&
            !renamedSamePatient &&
            tourController.session == null &&
            (page == AppPage.Handoff || page == AppPage.LinkedPatient)
        ) {
            enterPatientPage()
        }
        lastLockedStudyId = id
    }

    LaunchedEffect(page) {
        if (page == AppPage.Handoff) {
            surgeryDate = SurgeryEndDateTime.todayIso()
            surgeryTime = SurgeryEndDateTime.nowDefaultHhmm()
            vm.refreshHandoffCandidates()
        }
    }

    LaunchedEffect(uiState.lockedStudyId, page) {
        val act = activity ?: return@LaunchedEffect
        val am = act.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val wantPatientKiosk = uiState.lockedStudyId.isNotBlank() && page == AppPage.Patient
        try {
            val isLocked = am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
            if (wantPatientKiosk) {
                if (!isLocked) {
                    act.startLockTask()
                }
                applyLockTaskSystemStatusVisible(act)
                vm.reportKioskLockFailed(false)
            } else {
                if (isLocked) {
                    act.stopLockTask()
                }
            }
        } catch (_: SecurityException) {
            if (wantPatientKiosk) vm.reportKioskLockFailed(true)
        } catch (_: IllegalStateException) {
            if (wantPatientKiosk) vm.reportKioskLockFailed(true)
        }
    }

    val locked = uiState.lockedStudyId.isNotBlank()
    BackHandler(enabled = tourController.session == null && page != AppPage.Loading && page != AppPage.Hub) {
        when (page) {
            AppPage.Patient -> requestStaffPinFromPatient()
            AppPage.Pin -> if (locked || pinFromPatient) enterPatientPage()
            AppPage.Hub -> { }
            AppPage.Loading -> { }
            else -> goToHub()
        }
    }

    if (showSurgeryDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = UtcDatePickerMillis.fromIsoDate(surgeryDate),
            yearRange = UtcDatePickerMillis.YEAR_RANGE
        )
        DatePickerDialog(
            onDismissRequest = { showSurgeryDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            UtcDatePickerMillis.toIsoDate(millis)?.let { iso ->
                                surgeryDate = iso
                            }
                        }
                        showSurgeryDatePicker = false
                    }
                ) { Text("선택") }
            },
            dismissButton = {
                TextButton(onClick = { showSurgeryDatePicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    pendingLeave?.let { leave ->
        AlertDialog(
            onDismissRequest = { pendingLeave = null },
            title = { Text("저장하지 않은 변경") },
            text = { Text(UnsavedChanges.prompt(unsavedChanges.pendingLabels())) },
            confirmButton = {
                TextButton(onClick = {
                    pendingLeave = null
                    if (unsavedChanges.saveAll()) leave()
                }) { Text("저장") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingLeave = null }) { Text("취소") }
                    TextButton(onClick = {
                        pendingLeave = null
                        leave()
                    }) { Text("저장하지 않음") }
                }
            }
        )
    }

    Scaffold(
        containerColor = if (page == AppPage.Hub) StaffHubBackground else MaterialTheme.colorScheme.background
    ) { padding ->
        CompositionLocalProvider(
            LocalStaffTour provides tourController,
            LocalUnsavedChanges provides unsavedChanges
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (page) {
                AppPage.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                AppPage.Pin -> StaffPinScreen(
                    pin = adminPin,
                    onPinChange = { adminPin = it },
                    message = uiState.message,
                    onAuthenticate = {
                        if (vm.verifyAdminPin(adminPin)) {
                            adminPin = ""
                            goToHub()
                        }
                    },
                    onCancel = if (locked || pinFromPatient) {
                        { enterPatientPage() }
                    } else {
                        null
                    }
                )

                AppPage.Hub -> StaffHubScreen(
                    uiState = uiState,
                    onEnrollFlow = {
                        vm.resetPreopSurveyForm()
                        vm.clearMessage()
                        page = AppPage.EnrollFlow
                    },
                    onHandoff = { page = AppPage.Handoff },
                    onLinkedPatient = { page = AppPage.LinkedPatient },
                    onDiscontinue = { page = AppPage.Discontinue },
                    onPatientScreen = { enterPatientPage() },
                    onOutpatientQor = {
                        vm.resetOutpatientForm()
                        vm.clearMessage()
                        page = AppPage.OutpatientQor
                    },
                    onData = {
                        vm.refreshAdminDataExportOverview()
                        page = AppPage.Data
                    },
                    onInspect = { page = AppPage.Inspect },
                    onDevice = { page = AppPage.Device },
                    onGuide = { page = AppPage.Guide }
                )

                AppPage.EnrollFlow -> EnrollPreopFlowScreen(
                    vm = vm,
                    uiState = uiState,
                    onBackToHub = ::goToHub,
                    tourPhase = when (tourController.currentStep?.destination) {
                        StaffTourDestination.EnrollRegister -> EnrollTourPhase.Register
                        StaffTourDestination.EnrollTeach -> EnrollTourPhase.Teach
                        else -> null
                    }
                )

                AppPage.OutpatientQor -> OutpatientQorFlowScreen(
                    vm = vm,
                    uiState = uiState,
                    onBackToHub = ::goToHub
                )

                AppPage.Handoff -> StaffScreenScaffold(
                    title = "SNUBH ePROM",
                    subtitle = "수술 종료 · 전달",
                    onBackToHub = ::goToHub,
                    message = uiState.message,
                    messageIsError = staffMessageLooksLikeError(uiState.message)
                ) {
                    AdminHandoffTab(
                        vm = vm,
                        uiState = uiState,
                        surgeryDate = surgeryDate,
                        surgeryTime = surgeryTime,
                        surgeryDateField = {
                            Box {
                                OutlinedTextField(
                                    value = surgeryDate,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("수술 종료 날짜") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable { showSurgeryDatePicker = true }
                                )
                            }
                        },
                        surgeryTimeField = {
                            TenMinuteTimePicker(
                                timeHhMm = surgeryTime,
                                onTimeChange = { surgeryTime = it }
                            )
                        }
                    )
                }

                AppPage.LinkedPatient -> StaffScreenScaffold(
                    title = "SNUBH ePROM",
                    subtitle = "연결된 환자",
                    onBackToHub = ::goToHub,
                    message = uiState.message,
                    messageIsError = staffMessageLooksLikeError(uiState.message)
                ) {
                    AdminLinkedPatientTab(vm = vm, uiState = uiState)
                }

                AppPage.Discontinue -> StudyDiscontinueFlowScreen(
                    vm = vm,
                    uiState = uiState,
                    onBackToHub = ::goToHub
                )

                AppPage.Patient -> PatientKioskScreen(
                    vm = vm,
                    uiState = uiState,
                    onRequestStaffAccess = ::requestStaffPinFromPatient,
                    onBackToHub = ::requestStaffPinFromPatient
                )

                AppPage.Data -> StaffScreenScaffold(
                    title = "SNUBH ePROM",
                    subtitle = "데이터 보내기",
                    onBackToHub = ::goToHub,
                    message = uiState.message,
                    messageIsError = staffMessageLooksLikeError(uiState.message)
                ) {
                    AdminDataExportTab(vm = vm, uiState = uiState)
                }

                AppPage.Inspect -> StaffScreenScaffold(
                    title = "SNUBH ePROM",
                    subtitle = "화면 점검",
                    onBackToHub = ::goToHub,
                    message = uiState.message,
                    messageIsError = staffMessageLooksLikeError(uiState.message)
                ) {
                    AdminScreenInspectTab(
                        onStartPatientUiInspect = {
                            vm.startPatientUiInspect(PatientUiInspectStep.Enroll)
                        }
                    )
                }

                AppPage.Device -> StaffScreenScaffold(
                    title = "SNUBH ePROM",
                    subtitle = "기기 설정",
                    onBackToHub = ::goToHub,
                    message = uiState.message,
                    messageIsError = staffMessageLooksLikeError(uiState.message)
                ) {
                    AdminDeviceSetupTab(vm = vm, uiState = uiState)
                }

                AppPage.Guide -> StaffGuideScreen(
                    onBackToHub = ::goToHub,
                    onStartTour = { id ->
                        tourController.start(id)
                        tourController.currentStep?.destination?.let { applyStaffTourDestination(it) }
                    }
                )
            }
            if (uiState.qorPreviewActive) {
                PatientUiInspectHost(
                    vm = vm,
                    liveUiState = uiState,
                    onClose = {
                        if (tourController.session != null) {
                            exitStaffTour()
                        } else {
                            vm.closeQorPreview()
                        }
                    }
                )
            }
            StaffTourOverlay(
                controller = tourController,
                onExit = { exitStaffTour() },
                onPrepareStep = { applyStaffTourDestination(it.destination) }
            )
            // 2026-10-06 디자인: 가벼운 확인은 화면 아래 가운데 검은 띠로 잠깐 보여 줍니다(시스템 Toast 대신).
            // 일부 메시지는 상태에서 지워지지 않으므로, 예전 Toast처럼 새 메시지마다 2.8초만 보여 줍니다.
            var toastText by remember { mutableStateOf("") }
            LaunchedEffect(uiState.snackbarMessage) {
                if (uiState.snackbarMessage.isNotBlank()) toastText = uiState.snackbarMessage
            }
            // 숨기는 타이머는 보이는 글자에 묶습니다. 메시지에 묶으면 ViewModel이 2.8초 뒤 메시지를 지울 때
            // 타이머가 함께 취소되어 알림이 남습니다.
            LaunchedEffect(toastText) {
                if (toastText.isNotBlank()) {
                    delay(2800)
                    toastText = ""
                }
            }
            if (toastText.isNotBlank()) {
                AppToast(
                    message = toastText,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 40.dp, end = 40.dp, bottom = 40.dp)
                )
            }
        }
        }
    }
}
