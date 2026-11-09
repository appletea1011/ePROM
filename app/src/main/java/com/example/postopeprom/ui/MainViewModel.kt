package com.example.postopeprom.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.postopeprom.BuildConfig
import com.example.postopeprom.data.ActivationResult
import com.example.postopeprom.data.DuplicateRegistrationException
import com.example.postopeprom.data.EnsurePreopResult
import com.example.postopeprom.data.AnalysisExportSnapshot
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.StudyDiscontinuationOutcome
import com.example.postopeprom.data.StartOutpatientVisitResult
import com.example.postopeprom.data.export.AnalysisProvenance
import com.example.postopeprom.data.export.CsvExporter
import com.example.postopeprom.data.export.ExportFileWriter
import com.example.postopeprom.data.export.ExportLog
import com.example.postopeprom.data.export.ExportManifest
import com.example.postopeprom.data.export.ExportSchema
import com.example.postopeprom.data.export.JsonExporter
import com.example.postopeprom.data.export.PatientListExporter
import com.example.postopeprom.data.export.ExportNames
import com.example.postopeprom.data.export.AnalysisCatalog
import com.example.postopeprom.domain.ActivationFailureReason
import java.util.UUID
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.AdminPin
import com.example.postopeprom.domain.AssessmentProgression
import com.example.postopeprom.domain.AssessmentSnapshot
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.TimepointLane
import com.example.postopeprom.domain.DndTimeFormat
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.KoreanRelativeDateTime
import com.example.postopeprom.domain.ReminderSlotOptions
import com.example.postopeprom.domain.SurgeryEndDateTime
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.DeviceNames
import com.example.postopeprom.domain.OutpatientStudyIdRules
import com.example.postopeprom.domain.OutpatientVisitRules
import com.example.postopeprom.domain.SexCode
import com.example.postopeprom.domain.FollowUpEndStatus
import com.example.postopeprom.domain.PatientExperienceAdminContext
import com.example.postopeprom.domain.PatientExperienceCompletionStatus
import com.example.postopeprom.domain.QuestionnaireTelemetryState
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.OnboardingAssistanceLevel
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.domain.SupportInitiator
import com.example.postopeprom.domain.SupportType
import com.example.postopeprom.domain.TechnicalEventType
import com.example.postopeprom.domain.SubmittedPromReview
import com.example.postopeprom.domain.SubmittedPromReviewFormatter
import com.example.postopeprom.domain.TimepointDeclinePolicy
import com.example.postopeprom.domain.TimepointEvaluation
import com.example.postopeprom.domain.TimepointEvaluator
import com.example.postopeprom.domain.WaitScreenRefreshAction
import com.example.postopeprom.ui.layout.OutpatientStartGuard
import com.example.postopeprom.ui.layout.PreopStartGuard
import com.example.postopeprom.ui.patient.PatientUiInspect
import com.example.postopeprom.ui.patient.PatientUiInspectStep
import com.example.postopeprom.notification.NotificationScheduler
import com.example.postopeprom.notification.PatientReminderSynchronizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PatientWaitAlarmOptionUi(
    val optionIndex: Int,
    val label: String,
    val isSelected: Boolean,
    val blockedByDnd: Boolean = false
)

data class PatientWaitInfo(
    val targetHour: Int,
    val plannedEpochMs: Long,
    val windowStartEpochMs: Long,
    val windowEndInclusiveEpochMs: Long,
    val reminderSlotIndex: Int,
    /** 수술 종료 시각 기준 경과 시간 안내 */
    val elapsedSinceSurgeryLine: String,
    /** 예: 다음 설문: 수술 후 6시간 */
    val nextSurveyHeadline: String,
    /** 예: 수술 후 12시간 설문은 4월 13일 오후 6시 (오후 4시 ~ 오후 8시 입력 가능) */
    val descriptionLine: String,
    val alarmOptions: List<PatientWaitAlarmOptionUi>,
    val lastSubmittedHour: Int? = null,
    val lastSubmittedAtLabel: String? = null
)

data class CurrentPatientAssessmentUi(
    val targetHour: Int? = null,
    val assessmentId: String? = null,
    val statusDescription: String = "",
    val canEnterData: Boolean = false,
    val patientFinalized: Boolean = false,
    val waitForNextSurvey: PatientWaitInfo? = null,
    val windowEndInclusiveEpochMs: Long? = null,
    val windowStartEpochMs: Long? = null,
    val hasInProgressDraft: Boolean = false,
    val lastSubmittedHour: Int? = null,
    val lastSubmittedAtLabel: String? = null,
    val nextSurveyHour: Int? = null,
    val nextSurveyAtLabel: String? = null
)

data class TimepointProgressUi(
    val targetHour: Int,
    val lane: TimepointLane,
    val assessmentId: String? = null
)

data class AdminPatientSummary(
    val studyId: String,
    val patientRegistrationNumber: String,
    val groupName: String,
    val surgeryEndEpochMs: Long,
    val dndStartMinute: Int,
    val dndEndMinute: Int,
    val dndEnabled: Boolean,
    val staffNote: String = "",
    val preopAssessmentId: String? = null,
    val preopSubmitted: Boolean = false,
    val dischargeDatetimeEpochMs: Long? = null,
    val patientExperienceComment: String? = null,
    val activatedAtEpochMs: Long? = null,
    val hasPostoperativePatientRecord: Boolean = false
)

data class HandoffCandidateUi(
    val studyId: String,
    val patientRegistrationNumber: String,
    val preopSubmittedAtEpochMs: Long,
    val preopSubmittedLabel: String,
    val onboardingAssistanceLevel: Int? = null,
    val preopOnOtherDevice: Boolean = false
)

data class RelinkCandidateUi(
    val studyId: String,
    val patientRegistrationNumber: String,
    val surgeryEndLabel: String
)

/** 관리자「수술전 설문」탭 상태 */
data class PreopSurveyUiState(
    val patientRegistrationNumber: String = "",
    val studyId: String = "",
    val assessmentId: String? = null,
    val submitted: Boolean = false,
    val preparing: Boolean = false,
    /** 전체 화면 수술전 설문 모드 */
    val screenActive: Boolean = false,
    val declined: Boolean = false,
    val onboardingAssistanceLevel: Int? = null,
    val onboardingAssistanceSaved: Boolean = false
)

data class OutpatientQorUiState(
    val visitId: String? = null,
    val patientRegistrationNumber: String = "",
    val preparing: Boolean = false,
    val submitted: Boolean = false,
    /** 병동 Study ID(Study ID 없음이면 null). 제출 화면에 보입니다. */
    val studyId: String? = null,
    /** 이 태블릿 병동 기록과 맞지 않을 때 확인창 문구. 확인하면 그대로 시작합니다(2026-11-09). */
    val studyIdWarning: String? = null
)

data class UiState(
    val lockedStudyId: String = "",
    /** 환자 화면 우상단 표시용 방해금지 시간 (예: "23:00 ~ 07:00", 미사용이면 빈 문자열) */
    val patientDndLabel: String = "",
    /** 환자 화면 로그인 후 표시용(연구아이디와 함께 노출) */
    val patientLoggedInRegistrationNumber: String = "",
    val patientLoggedIn: Boolean = false,
    val adminPinValid: Boolean = false,
    val message: String = "",
    /** 짧은 안내(토스트). 성공 저장 등 */
    val snackbarMessage: String = "",
    val currentPatientAssessment: CurrentPatientAssessmentUi = CurrentPatientAssessmentUi(),
    val adminPatientSummary: AdminPatientSummary? = null,
    /** 관리자「데이터」탭: 병동·외래 시트. 수술전 답은 병동 시트의 수술 전 칸. */
    val adminWardExportRows: List<AdminWardExportRow> = emptyList(),
    val adminOutpatientExportRows: List<AdminOutpatientExportRow> = emptyList(),
    val adminDataExportLoading: Boolean = false,
    /** 환자 평가 목록·현재 평가를 다시 읽는 중 */
    val patientAssessmentRefreshing: Boolean = false,
    val preopSurvey: PreopSurveyUiState = PreopSurveyUiState(),
    val outpatientQor: OutpatientQorUiState = OutpatientQorUiState(),
    val qorPreviewActive: Boolean = false,
    val patientUiInspectStep: PatientUiInspectStep = PatientUiInspectStep.Enroll,
    val inspectReminderSlotIndex: Int = -1,
    val kioskLockFailed: Boolean = false,
    /** 마지막 설문 제출·마지막 창 종료로 방금 연결이 풀림. 직원 PIN 인증이나 새 연결 때 지웁니다(WP-3). */
    val patientSessionFinished: Boolean = false,
    val deviceLabel: String = "",
    val timepointProgress: List<TimepointProgressUi> = emptyList(),
    val handoffCandidates: List<HandoffCandidateUi> = emptyList(),
    val relinkCandidates: List<RelinkCandidateUi> = emptyList(),
    val adminTimepointProgress: List<TimepointProgressUi> = emptyList(),
    val sessionReady: Boolean = false,
    /** 이 기기의 마지막 보내기 성공 시각. 삭제 확인창 안내용(WP-8). */
    val lastAnalysisExportAtEpochMs: Long? = null,
    val lastLinkageExportAtEpochMs: Long? = null,
    /** 방금 연결된 환자의 Study ID를 바꿈(이전 → 새). 새 연결로 오인해 환자 화면으로 넘기지 않게 합니다. */
    val lastStudyIdRename: Pair<String, String>? = null
)

class MainViewModel(
    private val repository: PostOpRepository,
    private val db: AppDatabase,
    private val scheduler: NotificationScheduler,
    private val reminderSynchronizer: PatientReminderSynchronizer
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val timepointEvaluator = TimepointEvaluator()
    private var preopPrepareJob: Job? = null
    private var outpatientStartJob: Job? = null
    private var cachedPinHash: String = AdminPin.hash(AdminPin.DEFAULT_PIN)
    private val dateFmt = SimpleDateFormat("M/d HH:mm", Locale.KOREA)
    private var inspectBackupPreop: PreopSurveyUiState? = null
    private var inspectBackupOutpatient: OutpatientQorUiState? = null
    private var inspectBackupMessage: String? = null

    private fun inspectSessionActive(): Boolean = _uiState.value.qorPreviewActive

    init {
        viewModelScope.launch {
            db.sessionDao().observeSession().collect { session ->
                val sid = _uiState.value.lockedStudyId.takeIf { it.isNotBlank() } ?: return@collect
                if (session?.isPatientLocked == true) return@collect
                if (repository.isObservationFinished(sid, System.currentTimeMillis()) &&
                    _uiState.value.lockedStudyId == sid && repository.getLockedStudyId() == null
                ) {
                    clearCompletedPatientSessionUi()
                    refreshHandoffCandidatesInternal()
                }
            }
        }
        viewModelScope.launch {
            repository.ensureAdminPinHash().also { cachedPinHash = it }
            val label = repository.getDeviceLabel()
            if (releaseLockIfObservationFinished()) {
                _uiState.value = _uiState.value.copy(deviceLabel = label, sessionReady = true)
                refreshHandoffCandidatesInternal()
                return@launch
            }
            val id = repository.getLockedStudyId()
            if (!id.isNullOrBlank()) {
                val patient = repository.getPatient(id)
                _uiState.value = _uiState.value.copy(
                    lockedStudyId = id,
                    patientLoggedIn = patient != null,
                    patientLoggedInRegistrationNumber = patient?.patientRegistrationNumber.orEmpty(),
                    patientDndLabel = dndLabelOf(
                        patient?.isDndEnabled == true,
                        patient?.dndStartMinuteOfDay ?: 0,
                        patient?.dndEndMinuteOfDay ?: 0
                    ),
                    deviceLabel = label
                )
                reconcileStudySchedule(id)
            } else {
                _uiState.value = _uiState.value.copy(deviceLabel = label)
            }
            refreshHandoffCandidatesInternal()
            _uiState.value = _uiState.value.copy(sessionReady = true)
        }
    }

    /**
     * 환자 화면 우상단 표시용 방해금지 시간 문자열. 미사용이면 빈 문자열.
     * 시작==종료는 DndPolicy상 빈 구간(억제 없음)이므로 표시하지 않습니다.
     */
    private fun dndLabelOf(enabled: Boolean, startMinute: Int, endMinute: Int): String =
        if (enabled && startMinute != endMinute) {
            DndTimeFormat.minuteOfDayToDisplay(startMinute) +
                " ~ " +
                DndTimeFormat.minuteOfDayToDisplay(endMinute)
        } else {
            ""
        }

    private suspend fun applyLockedPatientKioskState(studyId: String, patient: PatientEntity?) {
        _uiState.value = _uiState.value.copy(
            lockedStudyId = studyId,
            patientSessionFinished = false,
            patientDndLabel = dndLabelOf(
                patient?.isDndEnabled == true,
                patient?.dndStartMinuteOfDay ?: 0,
                patient?.dndEndMinuteOfDay ?: 0
            ),
            patientLoggedIn = patient != null,
            patientLoggedInRegistrationNumber = patient?.patientRegistrationNumber.orEmpty(),
            message = "",
            currentPatientAssessment = CurrentPatientAssessmentUi()
        )
        if (patient != null) {
            refreshCurrentPatientAssessmentInternal()
        }
    }

    private fun formatTime(epochMs: Long): String = dateFmt.format(Date(epochMs))

    private fun List<Int?>?.qorScoreAt(index: Int): Int? = this?.getOrNull(index)?.coerceIn(0, 10)

    private fun formatKoreanDateTime(epochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String =
        KoreanRelativeDateTime.formatDateTime(epochMs, nowEpochMs)

    private fun formatElapsedSinceSurgery(surgeryEndEpochMs: Long, nowEpochMs: Long): String {
        if (surgeryEndEpochMs <= 0L) {
            return "수술 종료 시각이 아직 등록되지 않았습니다."
        }
        if (nowEpochMs < surgeryEndEpochMs) {
            return "수술 종료 시각이 아직 도래하지 않았습니다."
        }
        val d = nowEpochMs - surgeryEndEpochMs
        if (AppConstants.USE_DEBUG_SHORT_TIMEPOINTS) {
            val totalMinutes = d / 60_000L
            return "수술 종료 후 약 ${totalMinutes}분 경과"
        }
        val hours = d / 3_600_000L
        val mins = (d % 3_600_000L) / 60_000L
        return when {
            hours > 0L && mins > 0L -> "수술 종료 후 약 ${hours}시간 ${mins}분 경과"
            hours > 0L -> "수술 종료 후 약 ${hours}시간 경과"
            else -> "수술 종료 후 약 ${mins}분 경과"
        }
    }

    private fun showTransientToast(text: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(snackbarMessage = text)
            delay(2800)
            _uiState.value = _uiState.value.copy(snackbarMessage = "")
        }
    }

    private suspend fun cancelRemindersForStudy(studyId: String) {
        val hours = (repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS).distinct()
        scheduler.cancelAllRemindersForStudy(studyId, hours)
    }

    /** DB 일정을 현재 빌드 프로그램에 맞추고 알람을 다시 등록합니다. */
    private suspend fun reconcileStudySchedule(studyId: String) {
        val patient = repository.getPatient(studyId) ?: return
        if (patient.surgeryEndTimeEpochMs <= 0L) return
        cancelRemindersForStudy(studyId)
        repository.syncAssessmentScheduleForStudy(studyId, patient.surgeryEndTimeEpochMs)
        syncPatientReminderAlarms(studyId)
    }

    /** 화면 갱신 시 DB 일정만 점검합니다. 변경이 있을 때만 알람을 다시 등록합니다. */
    private suspend fun ensureStudyScheduleCurrent(studyId: String) {
        val patient = repository.getPatient(studyId) ?: return
        if (patient.surgeryEndTimeEpochMs <= 0L) return
        val staleHours = repository.listTargetHoursForStudy(studyId)
            .filter { it !in AppConstants.TARGET_HOURS.toSet() }
        if (staleHours.isNotEmpty()) {
            scheduler.cancelAllRemindersForStudy(studyId, staleHours)
        }
        val result = repository.syncAssessmentScheduleForStudy(studyId, patient.surgeryEndTimeEpochMs)
        if (result.removedTargetHours.isNotEmpty() || result.updatedTargetHours.isNotEmpty()) {
            syncPatientReminderAlarms(studyId)
        }
    }

    private suspend fun cancelAllPatientReminders() {
        repository.listAllPatientsOrdered().forEach { p ->
            cancelRemindersForStudy(p.studyId)
        }
    }

    private suspend fun syncPatientReminderAlarms(studyId: String) {
        if (!reminderSynchronizer.syncForStudy(studyId)) {
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "정확한 알람을 예약하지 못했습니다. 의료진에게 알려 주세요."
            )
        }
    }

    /** 마지막 정규 제출 또는 마지막 입력 창 종료 시 PIN 없이 연결만 해제합니다. */
    private suspend fun releaseLockIfObservationFinished(): Boolean {
        val sid = repository.getLockedStudyId()?.takeIf { it.isNotBlank() } ?: return false
        if (!repository.releasePatientLockIfObservationFinished(System.currentTimeMillis(), sid)) return false
        cancelRemindersForStudy(sid)
        clearCompletedPatientSessionUi()
        refreshHandoffCandidatesInternal()
        return true
    }

    private fun clearCompletedPatientSessionUi() {
        _uiState.value = _uiState.value.copy(
            lockedStudyId = "",
            patientDndLabel = "",
            patientLoggedIn = false,
            patientLoggedInRegistrationNumber = "",
            adminPatientSummary = null,
            adminTimepointProgress = emptyList(),
            currentPatientAssessment = CurrentPatientAssessmentUi(),
            patientAssessmentRefreshing = false,
            timepointProgress = emptyList(),
            patientSessionFinished = true,
            message = "",
            snackbarMessage = "설문이 종료되어 연결이 해제되었습니다."
        )
    }

    /** 화면 복귀·권한 허용 후 등 — 활성 대상 알람을 OS에 다시 등록합니다. */
    fun reschedulePatientRemindersIfLocked() {
        viewModelScope.launch {
            if (releaseLockIfObservationFinished()) return@launch
            val sid = repository.getLockedStudyId()?.takeIf { it.isNotBlank() } ?: return@launch
            syncPatientReminderAlarms(sid)
        }
    }

    /** 활성(잠금) 대상 해제 — 예약된 PROM 알람을 모두 취소합니다. */
    fun deactivateActivePatient() {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val sid = repository.getLockedStudyId()
            if (sid.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(message = "현재 활성화된 대상자가 없습니다.")
                return@launch
            }
            try {
                cancelAllPatientReminders()
                repository.clearActivePatientSession()
                _uiState.value = _uiState.value.copy(
                    lockedStudyId = "",
                    patientDndLabel = "",
                    patientLoggedIn = false,
                    patientLoggedInRegistrationNumber = "",
                    adminPatientSummary = null,
                    adminTimepointProgress = emptyList(),
                    currentPatientAssessment = CurrentPatientAssessmentUi(),
                    message = "",
                    snackbarMessage = "활성 대상이 해제되었습니다. 알람이 모두 취소되었습니다."
                )
                refreshHandoffCandidatesInternal()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "활성 해제 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun prepareDischargeQorRescue(studyId: String, onHour: (Int?) -> Unit) {
        viewModelScope.launch {
            val locked = repository.getLockedStudyId()
            if (studyId == locked && releaseLockIfObservationFinished()) {
                onHour(null)
                return@launch
            }
            val hour = if (studyId.isBlank()) {
                null
            } else {
                repository.findDischargeQorRescueHour(studyId, System.currentTimeMillis())
            }
            onHour(hour)
        }
    }

    /**
     * 연구 중단. 연결된 환자이거나, 연결되지 않은 활성 환자(「활성 대상 해제」 뒤, WP-6)입니다.
     */
    fun discontinueStudyFromStaff(
        studyId: String,
        reason: StudyDiscontinuationReason,
        rescueTargetHour: Int? = null,
        rescueScores: List<Int>? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val locked = repository.getLockedStudyId()
            val sid = studyId.trim()
            if (sid.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "중단할 환자를 고르세요.")
                return@launch
            }
            if (sid != locked) {
                discontinueUnlinkedStudy(sid, reason, rescueTargetHour, rescueScores, onDone)
                return@launch
            }
            try {
                val now = System.currentTimeMillis()
                val outcome = repository.confirmStudyDiscontinuation(
                    studyId = sid,
                    reason = reason,
                    withdrawnAtEpochMs = now,
                    rescueTargetHour = rescueTargetHour,
                    rescueScores = rescueScores
                )
                when (outcome) {
                    is StudyDiscontinuationOutcome.RescueNotSaved -> {
                        _uiState.value = _uiState.value.copy(message = outcome.message)
                        return@launch
                    }
                    StudyDiscontinuationOutcome.PatientNotFound -> {
                        _uiState.value = _uiState.value.copy(message = "해당 환자를 찾을 수 없습니다.")
                        return@launch
                    }
                    StudyDiscontinuationOutcome.ObservationFinished -> {
                        cancelRemindersForStudy(sid)
                        clearCompletedPatientSessionUi()
                        // 직원이 들고 있는 상태이므로 환자용 종료 안내는 띄우지 않습니다.
                        _uiState.value = _uiState.value.copy(patientSessionFinished = false)
                        onDone()
                        return@launch
                    }
                    StudyDiscontinuationOutcome.Completed -> Unit
                }
                cancelAllPatientReminders()
                _uiState.value = _uiState.value.copy(
                    lockedStudyId = "",
                    patientDndLabel = "",
                    patientLoggedIn = false,
                    patientLoggedInRegistrationNumber = "",
                    adminPatientSummary = null,
                    adminTimepointProgress = emptyList(),
                    currentPatientAssessment = CurrentPatientAssessmentUi(),
                    message = "",
                    snackbarMessage = "연구가 중단되었습니다. 연결이 해제되었습니다."
                )
                refreshHandoffCandidatesInternal()
                refreshAdminPatientSummary()
                refreshAdminDataExportOverview()
                onDone()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "연구 중단 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    /** 연결되지 않은 환자는 알람이 이미 없고 연결 상태도 바꾸지 않습니다. */
    private suspend fun discontinueUnlinkedStudy(
        sid: String,
        reason: StudyDiscontinuationReason,
        rescueTargetHour: Int?,
        rescueScores: List<Int>?,
        onDone: () -> Unit
    ) {
        try {
            val outcome = repository.confirmStudyDiscontinuation(
                studyId = sid,
                reason = reason,
                withdrawnAtEpochMs = System.currentTimeMillis(),
                rescueTargetHour = rescueTargetHour,
                rescueScores = rescueScores
            )
            when (outcome) {
                is StudyDiscontinuationOutcome.RescueNotSaved -> {
                    _uiState.value = _uiState.value.copy(message = outcome.message)
                    return
                }
                StudyDiscontinuationOutcome.PatientNotFound -> {
                    _uiState.value = _uiState.value.copy(message = "해당 환자를 찾을 수 없습니다.")
                    return
                }
                StudyDiscontinuationOutcome.ObservationFinished ->
                    _uiState.value = _uiState.value.copy(
                        message = "",
                        snackbarMessage = "이 환자는 이미 모든 설문 창이 끝나 중단하지 않았습니다."
                    )
                StudyDiscontinuationOutcome.Completed ->
                    _uiState.value = _uiState.value.copy(
                        message = "",
                        snackbarMessage = "연구가 중단되었습니다."
                    )
            }
            cancelRemindersForStudy(sid)
            refreshAdminPatientSummary()
            refreshAdminDataExportOverview()
            onDone()
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                message = "연구 중단 실패: ${e.message ?: e.javaClass.simpleName}"
            )
        }
    }

    fun refreshAdminDataExportOverview() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(adminDataExportLoading = true)
            try {
                val now = System.currentTimeMillis()
                repository.applyAutomaticMissingReasonsForAll(now)
                val patients = repository.listAllPatientsOrdered()
                val assessmentsByStudyId = patients.associate { patient ->
                    patient.studyId to db.assessmentDao().listAssessmentsForStudy(patient.studyId)
                }
                val sheets = AdminDataExportOverview.build(
                    patients = patients,
                    assessmentsByStudyId = assessmentsByStudyId,
                    outpatientVisits = repository.listOutpatientVisitsForAdmin(),
                    nowEpochMs = now
                )
                _uiState.value = _uiState.value.copy(
                    adminWardExportRows = sheets.wardRows,
                    adminOutpatientExportRows = sheets.outpatientRows,
                    adminDataExportLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    adminDataExportLoading = false,
                    message = "데이터 목록 로드 오류: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun exportAllStudyDataAsCsv(context: Context, pin: String) {
        viewModelScope.launch {
            if (!verifyAdminPinInternal(pin)) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            try {
                val hint = writeAnalysisBundle(context)
                _uiState.value = _uiState.value.copy(
                    message = "",
                    snackbarMessage = "분석 폴더 저장됨 — $hint. 목록(등록번호)은 별도 버튼으로 보내세요."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "데이터 보내기 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
            refreshExportLog(context)
        }
    }

    /** WP-8: PIN 한 번으로 분석 폴더와 목록(등록번호)을 차례로 저장합니다. 둘은 따로 보관합니다. */
    fun exportBothBundles(context: Context, pin: String) {
        viewModelScope.launch {
            if (!verifyAdminPinInternal(pin)) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            try {
                val analysisHint = writeAnalysisBundle(context)
                val linkageHint = try {
                    writeLinkageBundle(context)
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(
                        message = "분석 폴더는 저장했지만 목록 보내기 실패: ${e.message ?: e.javaClass.simpleName}"
                    )
                    refreshExportLog(context)
                    return@launch
                }
                _uiState.value = _uiState.value.copy(
                    message = "",
                    snackbarMessage = "분석 폴더($analysisHint)와 목록($linkageHint)을 저장했습니다. 둘을 분리해 보관하세요."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "데이터 보내기 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
            refreshExportLog(context)
        }
    }

    /** 삭제 확인창 안내용 마지막 보내기 시각을 다시 읽습니다. */
    fun refreshExportLog(context: Context) {
        _uiState.value = _uiState.value.copy(
            lastAnalysisExportAtEpochMs = ExportLog.analysisAt(context),
            lastLinkageExportAtEpochMs = ExportLog.linkageAt(context)
        )
    }

    private suspend fun writeAnalysisBundle(context: Context): String {
        val snapshot = repository.loadAnalysisExportSnapshot(BuildConfig.VERSION_NAME)
        val exportId = "ANL-${UUID.randomUUID()}"
        val generatedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())
        val provenance = AnalysisProvenance(
            exportId = exportId,
            generatedAt = generatedAt,
            timezone = java.time.ZoneId.systemDefault().id,
            appVersion = BuildConfig.VERSION_NAME
        )
        val json = JsonExporter(appVersion = BuildConfig.VERSION_NAME).export(
            snapshot.rows,
            snapshot.outpatientVisits,
            snapshot.deviceLabel,
            snapshot.side,
            provenance
        )
        val written = writeAnalysisExport(context, snapshot, json)
        ExportLog.recordAnalysis(context, System.currentTimeMillis())
        return written.hint
    }

    fun exportRestrictedLinkage(context: Context, pin: String) {
        viewModelScope.launch {
            if (!verifyAdminPinInternal(pin)) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            try {
                val hint = writeLinkageBundle(context)
                _uiState.value = _uiState.value.copy(
                    message = "",
                    snackbarMessage = "목록 저장됨 — $hint. 분석 폴더와 분리해 보관하세요."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "목록 보내기 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
            refreshExportLog(context)
        }
    }

    /**
     * 목록(제한 파일, export_version 19): 이 태블릿의 Study ID 1개 = 1줄 + 등록번호. 분석 폴더 밖 다운로드에 따로 둡니다.
     */
    private suspend fun writeLinkageBundle(context: Context): String {
        val exportId = "LIST-${UUID.randomUUID()}"
        val now = Date()
        val generatedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(now)
        val snapshot = repository.loadPatientListExportSnapshot(BuildConfig.VERSION_NAME)
        val csv = PatientListExporter().export(
            patients = snapshot.patients,
            rows = snapshot.rows,
            outpatientVisits = snapshot.outpatientVisits,
            deviceLabel = snapshot.deviceLabel,
            exportedAt = generatedAt
        )
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        val tag = ExportNames.deviceTag(snapshot.deviceLabel)
        val csvName = ExportNames.listFileName(tag, ts)
        val manifestName = ExportNames.listManifestName(tag, ts)
        val csvBytes = csv.toByteArray(Charsets.UTF_8)
        val manifest = ExportManifest.json(
            exportId = exportId,
            packageKind = AnalysisCatalog.PACKAGE_LIST,
            generatedAt = generatedAt,
            schemaVersion = ExportSchema.VERSION,
            appVersion = BuildConfig.VERSION_NAME,
            files = listOf(
                com.example.postopeprom.data.export.ExportManifestFile(
                    filename = csvName,
                    byteLength = csvBytes.size,
                    sha256 = ExportManifest.sha256(csvBytes)
                )
            )
        )
        val written = ExportFileWriter.writeNamedTexts(
            context.applicationContext,
            mapOf(csvName to csv, manifestName to manifest)
        )
        ExportLog.recordLinkage(context, System.currentTimeMillis())
        return written.hint
    }

    /**
     * 분석 폴더(export_version 19): 다운로드/ePROM_<기기이름>_<시각>/ 아래 README·JSON과
     * 병동/<study_id>_<기기이름>.csv(환자 1명), 외래/<study_id>_<시행일>_<기기이름>.csv(방문 1건).
     */
    private fun writeAnalysisExport(
        context: Context,
        snapshot: AnalysisExportSnapshot,
        json: String
    ): ExportFileWriter.WrittenFiles {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val tag = ExportNames.deviceTag(snapshot.deviceLabel)
        val folder = ExportNames.analysisFolder(tag, ts)
        val csv = CsvExporter()
        val files = linkedMapOf(
            "$folder/ePROM_ANALYSIS_${ts}_README.md" to ExportSchema.analystReadme(),
            "$folder/ePROM_ANALYSIS_${ts}.json" to json
        )
        csv.exportWardPatientFiles(snapshot.rows, tag).forEach { (path, body) -> files["$folder/$path"] = body }
        csv.exportOutpatientVisitFiles(snapshot.outpatientVisits, tag).forEach { (path, body) ->
            files["$folder/$path"] = body
        }
        return ExportFileWriter.writeNamedTexts(context.applicationContext, files)
    }

    /** 전달 화면에서 빠진 도움 수준을 기록합니다(WP-4). 저장 뒤 전달 대기 목록을 다시 읽습니다. */
    fun recordOnboardingFromAdmin(
        studyId: String,
        level: Int
    ) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            when (val result = repository.recordOnboarding(
                studyId,
                level,
                System.currentTimeMillis()
            )) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    refreshHandoffCandidatesInternal()
                    _uiState.value = _uiState.value.copy(message = "")
                    showTransientToast(onboardingSavedMessage(level))
                }
            }
        }
    }

    fun doNotActivateHandoff(
        studyId: String,
        reason: ActivationFailureReason,
        otherText: String?
    ) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            when (val result = repository.doNotActivatePostoperative(
                studyId,
                reason,
                otherText,
                System.currentTimeMillis()
            )) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    refreshHandoffCandidatesInternal()
                    refreshAdminPatientSummary()
                    showTransientToast("활성화하지 않음으로 기록했습니다. 수술전 자료는 유지됩니다.")
                }
            }
        }
    }

    fun recordDischargeFromAdmin(studyId: String, epochMs: Long) {
        viewModelScope.launch {
            when (val result = repository.recordDischargeDatetime(studyId, epochMs)) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    refreshAdminPatientSummary()
                    showTransientToast("퇴원 시각을 저장했습니다.")
                }
            }
        }
    }

    /** 화면이 닫혀도 끝까지 저장합니다. 화면 scope는 닫히는 순간 취소됩니다. */
    fun persistAfterScreenCloses(save: suspend () -> Unit) {
        viewModelScope.launch { save() }
    }

    fun persistQuestionnaireTelemetry(assessmentId: String, state: QuestionnaireTelemetryState) {
        viewModelScope.launch {
            repository.saveQuestionnaireTelemetry(assessmentId, state)
        }
    }

    suspend fun saveQuestionnaireTelemetryNow(
        assessmentId: String,
        state: QuestionnaireTelemetryState
    ) {
        if (PatientUiInspect.isInspectId(assessmentId)) return
        repository.saveQuestionnaireTelemetry(assessmentId, state)
    }

    fun recordFollowUpFromAdmin(
        studyId: String,
        status: FollowUpEndStatus,
        detailReason: String?,
        isTemporary: Boolean
    ) {
        viewModelScope.launch {
            when (
                val result = repository.recordFollowUpEvent(
                    studyId = studyId,
                    status = status,
                    eventDatetimeEpochMs = System.currentTimeMillis(),
                    initiator = "investigator",
                    primaryReason = status.code,
                    detailReason = detailReason,
                    isTemporary = isTemporary,
                    interruptionStartEpochMs = if (isTemporary) System.currentTimeMillis() else null,
                    interruptionEndEpochMs = null,
                    resumptionDatetimeEpochMs = null,
                    resolved = !isTemporary,
                    affectedAssessmentId = null,
                    freeText = null
                )
            ) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> showTransientToast("추적 종료를 기록했습니다.")
            }
        }
    }

    fun recordRoutineVisitFromAdmin(studyId: String, durationSec: Int, checklist: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            when (
                val result = repository.recordRoutineVisit(
                    studyId = studyId,
                    visitDatetimeEpochMs = now,
                    startEpochMs = now,
                    endEpochMs = now + durationSec * 1000L,
                    durationSec = durationSec,
                    checklistActivities = checklist
                )
            ) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> showTransientToast("정기 방문을 기록했습니다.")
            }
        }
    }

    fun recordSupportFromAdmin(
        studyId: String,
        initiator: SupportInitiator,
        type: SupportType,
        action: String,
        promptingOccurred: Boolean,
        promptingDeviation: Boolean
    ) {
        viewModelScope.launch {
            when (
                val result = repository.recordUnscheduledSupport(
                    studyId = studyId,
                    datetimeEpochMs = System.currentTimeMillis(),
                    durationSec = null,
                    initiator = initiator.code,
                    type = type.code,
                    action = action,
                    resolved = true,
                    affectedAssessmentId = null,
                    completedInWindowAfterRestore = null,
                    promptingOccurred = promptingOccurred,
                    promptingProtocolDeviation = promptingDeviation
                )
            ) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> showTransientToast("비정기 지원을 기록했습니다.")
            }
        }
    }

    fun recordTechnicalFromAdmin(studyId: String, type: TechnicalEventType, note: String) {
        viewModelScope.launch {
            repository.recordTechnicalEvent(
                studyId = studyId,
                deviceId = repository.getDeviceLabel().ifBlank { null },
                eventDatetimeEpochMs = System.currentTimeMillis(),
                affectedFunction = null,
                affectedAssessmentId = null,
                type = type.code,
                resolved = true,
                restorationOrReplacement = note.ifBlank { null },
                permanentDataLoss = false,
                primaryOutcomeImpact = false,
                appVersion = BuildConfig.VERSION_NAME,
                materialChange = false
            )
            showTransientToast("기술 이벤트를 기록했습니다.")
        }
    }

    fun recordPatientExperienceFromAdmin(studyId: String, comment: String, completed: Boolean) {
        viewModelScope.launch {
            when (
                val result = repository.recordPatientExperience(
                    studyId = studyId,
                    comment = comment,
                    completionStatus = if (completed) {
                        PatientExperienceCompletionStatus.Completed
                    } else {
                        PatientExperienceCompletionStatus.NotCompleted
                    },
                    noncompletionReason = if (completed) null else "admin_not_completed",
                    adminContext = PatientExperienceAdminContext.PlannedCompletion,
                    nowMs = System.currentTimeMillis()
                )
            ) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    refreshAdminPatientSummary()
                    showTransientToast("환자 구두의견을 저장했습니다.")
                }
            }
        }
    }

    fun deleteAllLocalStudyDataAfterTransfer(pin: String) {
        viewModelScope.launch {
            if (!verifyAdminPinInternal(pin)) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            try {
                cancelAllPatientReminders()
                repository.deleteAllStudyPayloadAndClearSessionLock()
                val newLocked = repository.getLockedStudyId().orEmpty()
                _uiState.value = _uiState.value.copy(
                    lockedStudyId = newLocked,
                    patientDndLabel = "",
                    patientLoggedIn = false,
                    patientLoggedInRegistrationNumber = "",
                    adminPatientSummary = null,
                    adminWardExportRows = emptyList(),
                    adminOutpatientExportRows = emptyList(),
                    currentPatientAssessment = CurrentPatientAssessmentUi(),
                    preopSurvey = PreopSurveyUiState(),
                    outpatientQor = OutpatientQorUiState(),
                    message = "",
                    snackbarMessage = "기기에 저장된 연구 데이터가 삭제되었습니다."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "데이터 삭제 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun abandonIncompleteEnrollment(studyId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val sid = studyId.trim()
            if (sid.isNotBlank()) {
                cancelRemindersForStudy(sid)
                repository.abandonIncompleteEnrollment(sid)
            }
            onDone()
        }
    }

    fun deleteStudyDataByStudyId(studyId: String, pin: String) {
        viewModelScope.launch {
            if (!verifyAdminPinInternal(pin)) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            val sid = studyId.trim()
            if (sid.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "삭제할 Study ID를 입력해 주세요.")
                return@launch
            }
            try {
                if (repository.getPatient(sid) == null) {
                    _uiState.value = _uiState.value.copy(message = "해당 Study ID 환자를 찾을 수 없습니다.")
                    return@launch
                }
                cancelRemindersForStudy(sid)
                val deleted = repository.deleteStudyPayloadAndClearSessionLockIfNeeded(sid)
                if (!deleted) {
                    _uiState.value = _uiState.value.copy(message = "해당 Study ID 환자를 찾을 수 없습니다.")
                    return@launch
                }
                val newLocked = repository.getLockedStudyId().orEmpty()
                _uiState.value = _uiState.value.copy(
                    lockedStudyId = newLocked,
                    patientDndLabel = if (newLocked.isBlank()) "" else _uiState.value.patientDndLabel,
                    patientLoggedIn = if (newLocked.isBlank()) false else _uiState.value.patientLoggedIn,
                    patientLoggedInRegistrationNumber = if (newLocked.isBlank()) "" else _uiState.value.patientLoggedInRegistrationNumber,
                    adminPatientSummary = null,
                    currentPatientAssessment = if (newLocked.isBlank()) {
                        CurrentPatientAssessmentUi()
                    } else {
                        _uiState.value.currentPatientAssessment
                    },
                    message = "",
                    snackbarMessage = "Study ID $sid 데이터가 삭제되었습니다."
                )
                refreshAdminDataExportOverview()
                refreshAdminPatientSummary()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "Study ID 삭제 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun deleteOutpatientVisitById(visitId: String, pin: String) {
        viewModelScope.launch {
            if (!verifyAdminPinInternal(pin)) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            val id = visitId.trim()
            if (id.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "삭제할 외래 설문을 찾을 수 없습니다.")
                return@launch
            }
            try {
                val deleted = repository.deleteOutpatientVisitById(id)
                if (!deleted) {
                    _uiState.value = _uiState.value.copy(message = "해당 외래 설문을 찾을 수 없습니다.")
                    return@launch
                }
                val current = _uiState.value.outpatientQor
                _uiState.value = _uiState.value.copy(
                    outpatientQor = if (current.visitId == id) OutpatientQorUiState() else current,
                    message = "",
                    snackbarMessage = "수술 후 외래 설문이 삭제되었습니다."
                )
                refreshAdminDataExportOverview()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "외래 설문 삭제 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun refreshAdminPatientSummary() {
        viewModelScope.launch {
            val sid = repository.getLockedStudyId()
            val relink = repository.listRelinkCandidates(sid).map { p ->
                RelinkCandidateUi(
                    studyId = p.studyId,
                    patientRegistrationNumber = p.patientRegistrationNumber,
                    surgeryEndLabel = if (p.surgeryEndTimeEpochMs > 0L) {
                        formatKoreanDateTime(p.surgeryEndTimeEpochMs)
                    } else {
                        "종료 시각 없음"
                    }
                )
            }
            if (sid.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(
                    adminPatientSummary = null,
                    adminTimepointProgress = emptyList(),
                    relinkCandidates = relink
                )
                return@launch
            }
            val patient = repository.getPatient(sid)
            if (patient == null) {
                _uiState.value = _uiState.value.copy(
                    adminPatientSummary = null,
                    adminTimepointProgress = emptyList(),
                    relinkCandidates = relink
                )
                return@launch
            }
            val now = System.currentTimeMillis()
            val allRows = db.assessmentDao().listAssessmentsForStudy(sid)
            val writableHour = pickWritableAssessment(sid, now)?.targetHour
            val preop = allRows.find { it.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR }
            _uiState.value = _uiState.value.copy(
                adminPatientSummary = AdminPatientSummary(
                    studyId = sid,
                    patientRegistrationNumber = patient.patientRegistrationNumber,
                    groupName = patient.groupName,
                    surgeryEndEpochMs = patient.surgeryEndTimeEpochMs,
                    dndStartMinute = patient.dndStartMinuteOfDay,
                    dndEndMinute = patient.dndEndMinuteOfDay,
                    dndEnabled = patient.isDndEnabled,
                    staffNote = patient.staffNote,
                    preopAssessmentId = preop?.assessmentId,
                    preopSubmitted = preop?.patientFinalized == true,
                    dischargeDatetimeEpochMs = patient.dischargeDatetimeEpochMs,
                    patientExperienceComment = patient.patientExperienceComment,
                    activatedAtEpochMs = patient.t0ActivationDatetimeEpochMs,
                    hasPostoperativePatientRecord = repository.hasPostoperativePatientRecord(sid)
                ),
                adminTimepointProgress = if (patient.surgeryEndTimeEpochMs > 0L) {
                    timepointProgressUi(allRows, now, writableHour)
                } else {
                    emptyList()
                },
                relinkCandidates = relink
            )
        }
    }

    fun refreshCurrentPatientAssessment() {
        if (inspectSessionActive()) return
        viewModelScope.launch {
            if (_uiState.value.currentPatientAssessment.waitForNextSurvey != null) {
                refreshWaitScreenOrOpenSurveyInternal()
            } else {
                refreshCurrentPatientAssessmentInternal()
            }
        }
    }

    /** 대기 화면: 경과 시간·알람 옵션만 갱신. 다음 설문 창이 열리면 전체 전환. */
    private suspend fun refreshWaitScreenOrOpenSurveyInternal() {
        val sid = _uiState.value.lockedStudyId
        if (sid.isBlank() || !_uiState.value.patientLoggedIn) {
            refreshCurrentPatientAssessmentInternal()
            return
        }
        val wait = _uiState.value.currentPatientAssessment.waitForNextSurvey ?: run {
            refreshCurrentPatientAssessmentInternal()
            return
        }
        val now = System.currentTimeMillis()
        val assessment = db.assessmentDao().getByStudyAndHour(sid, wait.targetHour)
            ?: run {
                refreshCurrentPatientAssessmentInternal()
                return
            }
        if (assessment.patientFinalized || assessment.actualTimeEpochMs != null) {
            refreshCurrentPatientAssessmentInternal()
            return
        }
        val ev = timepointEvaluator.evaluate(
            nowEpochMs = now,
            plannedTimeEpochMs = assessment.plannedTimeEpochMs,
            targetHour = assessment.targetHour,
            completedAtEpochMs = assessment.actualTimeEpochMs,
            firstSubmittedAtEpochMs = assessment.firstSubmittedAtEpochMs
        )
        // ACTIVE뿐 아니라 MISSED(창 종료·방해금지 중 미제출 등)도 전체 재선택해야
        // 다음 PENDING/ACTIVE 설문으로 넘어갑니다.
        if (AssessmentProgression.waitScreenRefreshAction(ev.status) ==
            WaitScreenRefreshAction.FullRefresh
        ) {
            refreshCurrentPatientAssessmentInternal()
            return
        }
        _uiState.value = _uiState.value.copy(
            currentPatientAssessment = buildWaitForNextSurveyUi(sid, assessment, now)
        )
    }

    private suspend fun refreshCurrentPatientAssessmentInternal() {
        val sid = _uiState.value.lockedStudyId
        val logged = _uiState.value.patientLoggedIn
        if (sid.isBlank() || !logged) {
            _uiState.value = _uiState.value.copy(
                currentPatientAssessment = CurrentPatientAssessmentUi(),
                patientAssessmentRefreshing = false,
                timepointProgress = emptyList()
            )
            return
        }
        if (releaseLockIfObservationFinished()) return
        _uiState.value = _uiState.value.copy(patientAssessmentRefreshing = true)
        try {
            val now = System.currentTimeMillis()
            val patient = repository.getPatient(sid)
            if (patient == null) {
                _uiState.value = _uiState.value.copy(
                    currentPatientAssessment = CurrentPatientAssessmentUi(
                        statusDescription = "환자 정보를 찾을 수 없습니다."
                    )
                )
                return
            }
            val surgeryEnd = patient.surgeryEndTimeEpochMs
            if (surgeryEnd <= 0L) {
                _uiState.value = _uiState.value.copy(
                    currentPatientAssessment = CurrentPatientAssessmentUi(
                        statusDescription = "수술 종료 시각이 아직 등록되지 않았습니다."
                    )
                )
                return
            }
            if (now < surgeryEnd) {
                _uiState.value = _uiState.value.copy(
                    currentPatientAssessment = CurrentPatientAssessmentUi(
                        statusDescription = "수술 종료 시간 전입니다."
                    )
                )
                return
            }

            repository.applyAutomaticMissingReasons(sid, now)
            val allRows = db.assessmentDao().listAssessmentsForStudy(sid)
            fun lastSubmitted(): Pair<Int, Long>? {
                return allRows.mapNotNull { a ->
                    if (!a.patientFinalized) return@mapNotNull null
                    val at = a.actualTimeEpochMs ?: a.firstSubmittedAtEpochMs ?: 0L
                    if (at <= 0L) null else a.targetHour to at
                }.maxByOrNull { it.second }
            }
            fun withTimeline(assessment: CurrentPatientAssessmentUi): CurrentPatientAssessmentUi {
                val last = lastSubmitted()
                val wait = assessment.waitForNextSurvey
                val nextHour = wait?.targetHour
                val nextLabel = wait?.let {
                    KoreanRelativeDateTime.formatDateTimeRange(
                        it.windowStartEpochMs,
                        it.windowEndInclusiveEpochMs,
                        now
                    )
                }
                val waitWithLast = wait?.copy(
                    lastSubmittedHour = last?.first,
                    lastSubmittedAtLabel = last?.let { KoreanRelativeDateTime.formatDateTime(it.second, now) }
                )
                return assessment.copy(
                    waitForNextSurvey = waitWithLast,
                    lastSubmittedHour = last?.first,
                    lastSubmittedAtLabel = last?.let { KoreanRelativeDateTime.formatDateTime(it.second, now) },
                    nextSurveyHour = nextHour,
                    nextSurveyAtLabel = nextLabel
                )
            }
            fun emit(assessment: CurrentPatientAssessmentUi, writableHour: Int?) {
                _uiState.value = _uiState.value.copy(
                    currentPatientAssessment = withTimeline(assessment),
                    timepointProgress = timepointProgressUi(allRows, now, writableHour)
                )
            }
            val lastProgramHour = AppConstants.TARGET_HOURS.last()
            val lastProgramAssessment = allRows.find { it.targetHour == lastProgramHour }
            if (lastProgramAssessment != null) {
                val lastWindowEnd = AppConstants.windowEndInclusiveEpochMs(
                    lastProgramAssessment.plannedTimeEpochMs,
                    lastProgramHour
                )
                if (lastProgramAssessment.patientFinalized || now > lastWindowEnd) {
                    emit(
                        CurrentPatientAssessmentUi(
                            statusDescription = "설문이 종료되었습니다. 감사합니다."
                        ),
                        writableHour = null
                    )
                    return
                }
            }

            if (allRows.isEmpty()) {
                emit(
                    CurrentPatientAssessmentUi(
                        statusDescription = "평가 일정이 등록되어 있지 않습니다. 관리자에게 문의하세요."
                    ),
                    writableHour = null
                )
                return
            }

            val allFinalized = allRows.isNotEmpty() && allRows.all { it.patientFinalized }
            val nextPending = findNextPendingAssessment(sid, now)
            val picked = pickWritableAssessment(sid, now)
            if (picked == null) {
                if (allFinalized) {
                    emit(
                        CurrentPatientAssessmentUi(
                            statusDescription = "설문이 종료되었습니다. 감사합니다."
                        ),
                        writableHour = null
                    )
                } else if (nextPending != null) {
                    emit(
                        buildWaitForNextSurveyUi(sid, nextPending, now),
                        writableHour = nextPending.targetHour
                    )
                } else {
                    emit(
                        CurrentPatientAssessmentUi(
                            statusDescription = "설문이 종료되었습니다. 감사합니다."
                        ),
                        writableHour = null
                    )
                }
                return
            }
            val ev = timepointEvaluator.evaluate(
                nowEpochMs = now,
                plannedTimeEpochMs = picked.plannedTimeEpochMs,
                targetHour = picked.targetHour,
                completedAtEpochMs = picked.actualTimeEpochMs,
                firstSubmittedAtEpochMs = picked.firstSubmittedAtEpochMs
            )
            val ws = AppConstants.windowStartEpochMs(picked.plannedTimeEpochMs, picked.targetHour)
            val we = AppConstants.windowEndInclusiveEpochMs(picked.plannedTimeEpochMs, picked.targetHour)
            val desc = when (ev.status) {
                AssessmentStatus.PENDING ->
                    "예정 · ${formatTime(ws)}~${formatTime(we)}까지 작성 (목표 ${formatTime(picked.plannedTimeEpochMs)})"
                AssessmentStatus.ACTIVE -> "작성 가능 · 목표: ${formatTime(picked.plannedTimeEpochMs)}"
                AssessmentStatus.MISSED -> "기한이 지났습니다. 다음 설문을 기다려 주세요."
                AssessmentStatus.COMPLETED ->
                    if (picked.patientFinalized) "제출 완료" else "제출 처리 중"
            }
            val canEnter = !picked.patientFinalized &&
                !picked.preDischargeQorRescue &&
                picked.missingReason.isNullOrBlank() &&
                ev.status == AssessmentStatus.ACTIVE
            val draft = db.promResponseDao().getByAssessmentId(picked.assessmentId)
            emit(
                CurrentPatientAssessmentUi(
                    targetHour = picked.targetHour,
                    assessmentId = picked.assessmentId,
                    statusDescription = desc,
                    canEnterData = canEnter,
                    patientFinalized = picked.patientFinalized,
                    waitForNextSurvey = null,
                    windowEndInclusiveEpochMs = we,
                    windowStartEpochMs = ws,
                    hasInProgressDraft = draft?.hasStartedAnswers() == true
                ),
                writableHour = picked.targetHour
            )
        } finally {
            _uiState.value = _uiState.value.copy(patientAssessmentRefreshing = false)
        }
    }

    private fun timepointProgressUi(
        rows: List<AssessmentEntity>,
        now: Long,
        writableHour: Int?
    ): List<TimepointProgressUi> {
        val byHour = rows.associateBy { it.targetHour }
        return AppConstants.TARGET_HOURS.map { hour ->
            val a = byHour[hour]
            val lane = if (a == null) {
                TimepointLane.Upcoming
            } else {
                AssessmentProgression.lane(a.toSnapshot(), now, writableHour)
            }
            TimepointProgressUi(
                targetHour = hour,
                lane = lane,
                assessmentId = a?.assessmentId
            )
        }
    }

    private suspend fun buildWaitForNextSurveyUi(
        studyId: String,
        next: AssessmentEntity,
        now: Long
    ): CurrentPatientAssessmentUi {
        val patient = repository.getPatient(studyId)
        val surgeryEnd = patient?.surgeryEndTimeEpochMs ?: 0L
        val ws = AppConstants.windowStartEpochMs(next.plannedTimeEpochMs, next.targetHour)
        val we = AppConstants.windowEndInclusiveEpochMs(next.plannedTimeEpochMs, next.targetHour)
        val preferred = repository.getReminderSlotIndex(studyId, next.targetHour)
        val (slot, alarmOpts) = buildPatientWaitAlarmOptions(
            plannedTimeEpochMs = next.plannedTimeEpochMs,
            targetHour = next.targetHour,
            preferredIndex = preferred,
            isDndEnabled = patient?.isDndEnabled == true,
            dndStartMinuteOfDay = patient?.dndStartMinuteOfDay ?: 0,
            dndEndMinuteOfDay = patient?.dndEndMinuteOfDay ?: 0,
            formatLabel = ::formatKoreanDateTime
        )
        if (slot != preferred) {
            repository.upsertReminderSlot(studyId, next.targetHour, slot)
            syncPatientReminderAlarms(studyId)
        }
        val elapsed = formatElapsedSinceSurgery(surgeryEnd, now)
        val headline = "다음 설문: ${AppConstants.timepointLabel(next.targetHour)}"
        val desc = "${KoreanRelativeDateTime.formatDateTimeRange(ws, we, now)}에 입력 가능."
        return CurrentPatientAssessmentUi(
            targetHour = next.targetHour,
            assessmentId = null,
            statusDescription = "",
            canEnterData = false,
            patientFinalized = false,
            waitForNextSurvey = PatientWaitInfo(
                targetHour = next.targetHour,
                plannedEpochMs = next.plannedTimeEpochMs,
                windowStartEpochMs = ws,
                windowEndInclusiveEpochMs = we,
                reminderSlotIndex = slot,
                elapsedSinceSurgeryLine = elapsed,
                nextSurveyHeadline = headline,
                descriptionLine = desc,
                alarmOptions = alarmOpts
            )
        )
    }

    private suspend fun pickWritableAssessment(studyId: String, now: Long): AssessmentEntity? {
        val rows = db.assessmentDao().listAssessmentsForStudy(studyId)
        val picked = AssessmentProgression.pickWritable(rows.map { it.toSnapshot() }, now)
            ?: return null
        return rows.firstOrNull { it.targetHour == picked.targetHour }
    }

    /** 아직 창이 열리지 않은(PENDING) 설문 중, 입력 창이 가장 빨리 시작하는 항목 */
    private suspend fun findNextPendingAssessment(studyId: String, now: Long): AssessmentEntity? {
        val rows = db.assessmentDao().listAssessmentsForStudy(studyId)
        val next = AssessmentProgression.findNextPending(rows.map { it.toSnapshot() }, now)
            ?: return null
        return rows.firstOrNull { it.targetHour == next.targetHour }
    }

    private fun AssessmentEntity.toSnapshot(): AssessmentSnapshot = AssessmentSnapshot(
        targetHour = targetHour,
        plannedTimeEpochMs = plannedTimeEpochMs,
        patientFinalized = patientFinalized,
        actualTimeEpochMs = actualTimeEpochMs,
        firstSubmittedAtEpochMs = firstSubmittedAtEpochMs,
        missingReason = missingReason
    )

    fun loadSubmittedTimepointReview(
        assessmentId: String,
        onLoaded: (SubmittedPromReview?) -> Unit
    ) {
        viewModelScope.launch {
            val id = assessmentId.trim()
            if (id.isBlank()) {
                onLoaded(null)
                return@launch
            }
            val assessment = db.assessmentDao().getById(id)
            val response = db.promResponseDao().getByAssessmentId(id)
            if (assessment == null ||
                response == null ||
                response.isDraft ||
                (!assessment.patientFinalized && assessment.firstSubmittedAtEpochMs == null)
            ) {
                onLoaded(null)
                return@launch
            }
            val submittedAt = response.submittedAtEpochMs.takeIf { it > 0L }
                ?: assessment.firstSubmittedAtEpochMs
                ?: assessment.actualTimeEpochMs
            onLoaded(
                SubmittedPromReviewFormatter.build(
                    targetHour = assessment.targetHour,
                    submittedAtEpochMs = submittedAt,
                    response = response,
                    nowEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun loadPromDraft(assessmentId: String, onLoaded: (PromResponseEntity?, Boolean) -> Unit) {
        if (PatientUiInspect.isInspectId(assessmentId)) {
            val askBowelGas = assessmentId == PatientUiInspect.WARD_QOR_ASSESSMENT_ID
            onLoaded(null, askBowelGas)
            return
        }
        viewModelScope.launch {
            val assessment = db.assessmentDao().getById(assessmentId)
            val shouldAskBowelGas = assessment?.let {
                !db.promResponseDao().hasPriorBowelGasPassed(it.studyId, it.targetHour)
            } ?: true
            var existing = db.promResponseDao().getByAssessmentId(assessmentId)
            if (assessment != null && !assessment.patientFinalized) {
                val now = System.currentTimeMillis()
                if (existing == null) {
                    existing = PromResponseEntity(
                        assessmentId = assessmentId,
                        freeText = null,
                        submittedAtEpochMs = 0L,
                        isDraft = true,
                        formOpenedAtEpochMs = now
                    )
                    db.promResponseDao().upsert(existing)
                } else if (existing.formOpenedAtEpochMs == null) {
                    existing = existing.copy(formOpenedAtEpochMs = now)
                    db.promResponseDao().upsert(existing)
                }
            }
            onLoaded(existing, shouldAskBowelGas)
        }
    }

    fun loadQuestionnaireTelemetry(
        assessmentId: String,
        onLoaded: (openEpochMs: Long?, firstResponseEpochMs: Long?) -> Unit
    ) {
        if (PatientUiInspect.isInspectId(assessmentId)) {
            onLoaded(null, null)
            return
        }
        viewModelScope.launch {
            val a = db.assessmentDao().getById(assessmentId)
            onLoaded(a?.questionnaireOpenDatetimeEpochMs, a?.firstResponseDatetimeEpochMs)
        }
    }

    fun markFormOpened(assessmentId: String) {
        if (PatientUiInspect.isInspectId(assessmentId)) return
        viewModelScope.launch {
            val a = db.assessmentDao().getById(assessmentId) ?: return@launch
            if (a.patientFinalized) return@launch
            val now = System.currentTimeMillis()
            val existing = db.promResponseDao().getByAssessmentId(assessmentId)
            if (existing == null) {
                db.promResponseDao().upsert(
                    PromResponseEntity(
                        assessmentId = assessmentId,
                        freeText = null,
                        submittedAtEpochMs = 0L,
                        isDraft = true,
                        formOpenedAtEpochMs = now
                    )
                )
            } else if (existing.formOpenedAtEpochMs == null) {
                db.promResponseDao().upsert(existing.copy(formOpenedAtEpochMs = now))
            }
        }
    }

    suspend fun autoSavePatientProm(
        assessmentId: String,
        painRest: Int?,
        painMovement: Int?,
        nausea: Int?,
        drowsiness: Int?,
        dizziness: Int?,
        vomitingCount: Int?,
        vomitingAnswered: Boolean,
        bowelGasPassed: Boolean,
        bowelGasAnswered: Boolean,
        qor15Scores: List<Int?>? = null,
        activeFillMs: Long? = null
    ): Boolean {
        if (PatientUiInspect.isInspectId(assessmentId)) return true
        val a = db.assessmentDao().getById(assessmentId) ?: return false
        if (a.patientFinalized || a.preDischargeQorRescue) return false
        return upsertPromResponseEntity(
            assessmentId = assessmentId,
            painRest = painRest,
            painMovement = painMovement,
            nausea = nausea,
            drowsiness = drowsiness,
            dizziness = dizziness,
            vomitingCount = vomitingCount,
            vomitingAnswered = vomitingAnswered,
            bowelGasPassed = bowelGasPassed,
            bowelGasAnswered = bowelGasAnswered,
            qor15Scores = qor15Scores,
            asDraft = true,
            activeFillMs = activeFillMs
        )
    }

    private suspend fun upsertPromResponseEntity(
        assessmentId: String,
        painRest: Int?,
        painMovement: Int?,
        nausea: Int?,
        drowsiness: Int?,
        dizziness: Int?,
        vomitingCount: Int?,
        vomitingAnswered: Boolean,
        bowelGasPassed: Boolean,
        bowelGasAnswered: Boolean,
        qor15Scores: List<Int?>?,
        asDraft: Boolean,
        activeFillMs: Long? = null,
        deviceUseFrequency: String? = null
    ): Boolean {
        val assessment = db.assessmentDao().getById(assessmentId)
        if (assessment?.preDischargeQorRescue == true) return false
        val now = System.currentTimeMillis()
        val vc = vomitingCount?.coerceIn(0, 3)
        val existing = db.promResponseDao().getByAssessmentId(assessmentId)
        val entity = if (existing == null) {
            PromResponseEntity(
                assessmentId = assessmentId,
                painRestNrs = painRest?.coerceIn(0, 10),
                painMovementNrs = painMovement?.coerceIn(0, 10),
                nauseaScore = nausea?.coerceIn(0, 10),
                vomitingCount = vc,
                vomitingAnswered = vomitingAnswered,
                bowelGasPassed = bowelGasPassed,
                bowelGasAnswered = bowelGasAnswered,
                dizzinessScore = dizziness?.coerceIn(0, 10),
                sedationScore = drowsiness?.coerceIn(0, 10),
                satisfactionScore = 0,
                freeText = null,
                submittedAtEpochMs = 0L,
                updatedAtEpochMs = now,
                qor15Breathing = qor15Scores.qorScoreAt(0),
                qor15Eating = qor15Scores.qorScoreAt(1),
                qor15Resting = qor15Scores.qorScoreAt(2),
                qor15Sleeping = qor15Scores.qorScoreAt(3),
                qor15Hygiene = qor15Scores.qorScoreAt(4),
                qor15Communication = qor15Scores.qorScoreAt(5),
                qor15Support = qor15Scores.qorScoreAt(6),
                qor15Work = qor15Scores.qorScoreAt(7),
                qor15EmotionControl = qor15Scores.qorScoreAt(8),
                qor15Happiness = qor15Scores.qorScoreAt(9),
                qor15ModeratePain = qor15Scores.qorScoreAt(10),
                qor15SeverePain = qor15Scores.qorScoreAt(11),
                qor15NauseaVomiting = qor15Scores.qorScoreAt(12),
                qor15Anxiety = qor15Scores.qorScoreAt(13),
                qor15Sadness = qor15Scores.qorScoreAt(14),
                isDraft = asDraft,
                formOpenedAtEpochMs = now,
                activeFillMs = activeFillMs,
                deviceUseFrequency = deviceUseFrequency
            )
        } else {
            existing.copy(
                painRestNrs = painRest?.coerceIn(0, 10),
                painMovementNrs = painMovement?.coerceIn(0, 10),
                nauseaScore = nausea?.coerceIn(0, 10),
                vomitingCount = vc,
                vomitingAnswered = vomitingAnswered,
                bowelGasPassed = bowelGasPassed,
                bowelGasAnswered = bowelGasAnswered,
                dizzinessScore = dizziness?.coerceIn(0, 10),
                sedationScore = drowsiness?.coerceIn(0, 10),
                freeText = existing.freeText,
                submittedAtEpochMs = if (asDraft) existing.submittedAtEpochMs else now,
                updatedAtEpochMs = now,
                qor15Breathing = qor15Scores.qorScoreAt(0),
                qor15Eating = qor15Scores.qorScoreAt(1),
                qor15Resting = qor15Scores.qorScoreAt(2),
                qor15Sleeping = qor15Scores.qorScoreAt(3),
                qor15Hygiene = qor15Scores.qorScoreAt(4),
                qor15Communication = qor15Scores.qorScoreAt(5),
                qor15Support = qor15Scores.qorScoreAt(6),
                qor15Work = qor15Scores.qorScoreAt(7),
                qor15EmotionControl = qor15Scores.qorScoreAt(8),
                qor15Happiness = qor15Scores.qorScoreAt(9),
                qor15ModeratePain = qor15Scores.qorScoreAt(10),
                qor15SeverePain = qor15Scores.qorScoreAt(11),
                qor15NauseaVomiting = qor15Scores.qorScoreAt(12),
                qor15Anxiety = qor15Scores.qorScoreAt(13),
                qor15Sadness = qor15Scores.qorScoreAt(14),
                isDraft = asDraft,
                formOpenedAtEpochMs = existing.formOpenedAtEpochMs ?: now,
                activeFillMs = activeFillMs ?: existing.activeFillMs,
                deviceUseFrequency = deviceUseFrequency ?: existing.deviceUseFrequency
            )
        }
        val saved = repository.savePromResponseIfStillOpen(entity)
        if (!saved) return false
        if (asDraft) {
            val started = entity.hasStartedAnswers()
            val cur = _uiState.value.currentPatientAssessment
            if (cur.assessmentId == assessmentId && cur.hasInProgressDraft != started) {
                _uiState.value = _uiState.value.copy(
                    currentPatientAssessment = cur.copy(hasInProgressDraft = started)
                )
            }
        }
        return true
    }

    suspend fun finalizePatientProm(assessmentId: String, activeFillMs: Long? = null): Boolean {
        if (PatientUiInspect.isInspectId(assessmentId)) {
            showTransientToast("점검 화면에서는 저장하지 않습니다.")
            return true
        }
        val a = db.assessmentDao().getById(assessmentId) ?: return false
        if (a.patientFinalized) return true
        if (a.preDischargeQorRescue) {
            _uiState.value = _uiState.value.copy(
                message = "퇴원 전 구제 수집이 있어 이 시점은 다시 제출할 수 없습니다."
            )
            return false
        }
        val sid = a.studyId
        val now = System.currentTimeMillis()
        val current = pickWritableAssessment(sid, now)
        if (current?.assessmentId != assessmentId) {
            _uiState.value = _uiState.value.copy(
                message = "지금은 이 설문을 제출할 수 없습니다. 입력 창이 지났을 수 있습니다. 의료진에게 알려 주세요."
            )
            return false
        }

        val evBefore = timepointEvaluator.evaluate(
            nowEpochMs = now,
            plannedTimeEpochMs = a.plannedTimeEpochMs,
            targetHour = a.targetHour,
            completedAtEpochMs = a.actualTimeEpochMs,
            firstSubmittedAtEpochMs = a.firstSubmittedAtEpochMs
        )
        if (evBefore.status != AssessmentStatus.ACTIVE) {
            _uiState.value = _uiState.value.copy(
                message = "입력 창이 끝나 제출할 수 없습니다. 의료진에게 알려 주세요."
            )
            return false
        }

        val existingProm = db.promResponseDao().getByAssessmentId(assessmentId)
        if (existingProm == null) {
            _uiState.value = _uiState.value.copy(
                message = "저장된 답이 없습니다. 문항을 고른 뒤 다시 제출해 주세요."
            )
            return false
        }
        val committed = repository.commitFinalProm(
            assessmentId = assessmentId,
            nowMs = now,
            activeFillMs = activeFillMs
        )
        if (!committed) {
            _uiState.value = _uiState.value.copy(message = "설문을 저장하지 못했습니다. 다시 제출해 주세요.")
            return false
        }
        scheduler.cancelAllReminderOptionsForHour(sid, a.targetHour)
        syncPatientReminderAlarms(sid)
        if (repository.isObservationFinished(sid, now) && repository.getLockedStudyId() == null) {
            clearCompletedPatientSessionUi()
        }
        _uiState.value = _uiState.value.copy(message = "")
        refreshCurrentPatientAssessmentInternal()
        return true
    }

    suspend fun declineCurrentTimepoint(assessmentId: String): Boolean {
        if (PatientUiInspect.isInspectId(assessmentId)) {
            showTransientToast("점검 화면에서는 저장하지 않습니다.")
            return true
        }
        val a = db.assessmentDao().getById(assessmentId) ?: return false
        if (a.patientFinalized) return true
        if (!TimepointDeclinePolicy.isEnabled(a.targetHour) || repository.isPreopAssessment(assessmentId)) {
            return false
        }
        repository.setMissingReason(assessmentId, MissingReason.REFUSED.code)
        scheduler.cancelAllReminderOptionsForHour(a.studyId, a.targetHour)
        syncPatientReminderAlarms(a.studyId)
        refreshCurrentPatientAssessmentInternal()
        _uiState.value = _uiState.value.copy(snackbarMessage = "이번 설문을 거부했습니다.")
        return true
    }

    fun setPatientReminderSlot(targetHour: Int, slotIndex: Int) {
        if (inspectSessionActive()) {
            _uiState.value = _uiState.value.copy(inspectReminderSlotIndex = slotIndex)
            return
        }
        viewModelScope.launch {
            val sid = _uiState.value.lockedStudyId
            if (sid.isBlank()) return@launch
            val assessment = db.assessmentDao().getByStudyAndHour(sid, targetHour) ?: return@launch
            val patient = repository.getPatient(sid)
            val trigger = AppConstants.reminderOptionTriggerEpochMs(
                assessment.plannedTimeEpochMs,
                targetHour,
                slotIndex
            )
            if (ReminderSlotOptions.isBlockedByDnd(
                    triggerEpochMs = trigger,
                    isDndEnabled = patient?.isDndEnabled == true,
                    dndStartMinuteOfDay = patient?.dndStartMinuteOfDay ?: 0,
                    dndEndMinuteOfDay = patient?.dndEndMinuteOfDay ?: 0
                )
            ) {
                return@launch
            }
            repository.upsertReminderSlot(sid, targetHour, slotIndex)
            logReminderSlotSelection(sid, targetHour)
            syncPatientReminderAlarms(sid)
            val cur = _uiState.value.currentPatientAssessment
            val wait = cur.waitForNextSurvey
            if (wait != null && wait.targetHour == targetHour) {
                val maxIdx = (AppConstants.reminderOptionCount(targetHour) - 1).coerceAtLeast(0)
                val idx = slotIndex.coerceIn(0, maxIdx)
                _uiState.value = _uiState.value.copy(
                    currentPatientAssessment = cur.copy(
                        waitForNextSurvey = wait.copy(
                            reminderSlotIndex = idx,
                            alarmOptions = wait.alarmOptions.map { opt ->
                                opt.copy(isSelected = opt.optionIndex == idx)
                            }
                        )
                    )
                )
                return@launch
            }
            refreshCurrentPatientAssessmentInternal()
        }
    }

    /** 환자가 선택한 첫 알림 시각(슬롯)을 알람 이벤트 로그에 남깁니다. */
    private suspend fun logReminderSlotSelection(studyId: String, targetHour: Int) {
        val assessment = db.assessmentDao().getByStudyAndHour(studyId, targetHour) ?: return
        val idx = repository.getReminderSlotIndex(studyId, targetHour)
        val chosenTrigger = AppConstants.reminderOptionTriggerEpochMs(
            assessment.plannedTimeEpochMs,
            targetHour,
            idx
        )
        repository.logNotificationEvent(
            assessmentId = assessment.assessmentId,
            scheduledAtEpochMs = chosenTrigger,
            firedAtEpochMs = System.currentTimeMillis(),
            status = NotificationJobEntity.STATUS_SLOT_SELECTED
        )
    }

    fun verifyAdminPin(pin: String): Boolean {
        val valid = AdminPin.matches(pin, cachedPinHash)
        _uiState.value = _uiState.value.copy(
            adminPinValid = valid,
            patientSessionFinished = _uiState.value.patientSessionFinished && !valid,
            message = if (valid) "" else "PIN이 올바르지 않습니다."
        )
        return valid
    }

    private suspend fun verifyAdminPinInternal(pin: String): Boolean {
        cachedPinHash = repository.ensureAdminPinHash()
        val valid = AdminPin.matches(pin, cachedPinHash)
        if (valid) {
            _uiState.value = _uiState.value.copy(adminPinValid = true, patientSessionFinished = false, message = "")
        }
        return valid
    }

    fun changeAdminPin(currentPin: String, newPin: String, confirmPin: String) {
        viewModelScope.launch {
            cachedPinHash = repository.ensureAdminPinHash()
            if (!AdminPin.matches(currentPin, cachedPinHash)) {
                _uiState.value = _uiState.value.copy(message = "현재 PIN이 올바르지 않습니다.")
                return@launch
            }
            val trimmed = newPin.trim()
            if (trimmed.length < 4) {
                _uiState.value = _uiState.value.copy(message = "새 PIN은 숫자 4자리 이상이어야 합니다.")
                return@launch
            }
            if (trimmed != confirmPin.trim()) {
                _uiState.value = _uiState.value.copy(message = "새 PIN 확인이 일치하지 않습니다.")
                return@launch
            }
            repository.setAdminPin(trimmed)
            cachedPinHash = AdminPin.hash(trimmed)
            showTransientToast("관리자 PIN이 변경되었습니다.")
            _uiState.value = _uiState.value.copy(message = "")
        }
    }

    /**
     * 기기 이름을 목록(패드1~패드6)에서 고릅니다(2026-11-09). 이미 고른 이름을 바꿀 때만 관리자 PIN이 필요합니다.
     */
    fun chooseDeviceLabel(label: String, pin: String?) {
        viewModelScope.launch {
            val next = label.trim()
            if (!DeviceNames.isChosen(next)) {
                _uiState.value = _uiState.value.copy(message = "기기 이름을 목록에서 고르세요.")
                return@launch
            }
            val current = _uiState.value.deviceLabel
            if (DeviceNames.needsPinToChange(current, next) && (pin == null || !verifyAdminPinInternal(pin))) {
                _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
                return@launch
            }
            repository.setDeviceLabel(next)
            _uiState.value = _uiState.value.copy(deviceLabel = next, message = "")
            showTransientToast("기기 이름을 $next(으)로 정했습니다.")
        }
    }

    /** 기기 이름 바꾸기 전에 관리자 PIN만 확인합니다. */
    fun checkAdminPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = verifyAdminPinInternal(pin)
            if (!ok) _uiState.value = _uiState.value.copy(message = "PIN이 올바르지 않습니다.")
            onResult(ok)
        }
    }

    fun setMissingReason(assessmentId: String, reasonCode: String?) {
        viewModelScope.launch {
            val a = db.assessmentDao().getById(assessmentId) ?: return@launch
            repository.setMissingReason(assessmentId, reasonCode)
            if (!reasonCode.isNullOrBlank()) {
                scheduler.cancelAllReminderOptionsForHour(a.studyId, a.targetHour)
            }
            syncPatientReminderAlarms(a.studyId)
            refreshAdminDataExportOverview()
            if (_uiState.value.lockedStudyId == a.studyId && _uiState.value.patientLoggedIn) {
                refreshCurrentPatientAssessmentInternal()
            }
        }
    }

    /** 연결된 환자의 Study ID를 바꿉니다(2026-10-01). 옛 ID 알람을 지우고 새 ID로 다시 예약합니다. */
    fun changeStudyIdFromAdmin(newStudyId: String) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val oldId = _uiState.value.lockedStudyId
            if (oldId.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "활성 환자가 없습니다.")
                return@launch
            }
            val newId = newStudyId.trim()
            try {
                val result = repository.changeStudyId(oldId, newId, System.currentTimeMillis())
                if (result is ActivationResult.Failed) {
                    _uiState.value = _uiState.value.copy(message = result.message)
                    return@launch
                }
                if (newId == oldId) return@launch
                cancelRemindersForStudy(oldId)
                _uiState.value = _uiState.value.copy(
                    lockedStudyId = newId,
                    lastStudyIdRename = oldId to newId,
                    message = ""
                )
                syncPatientReminderAlarms(newId)
                refreshAdminPatientSummary()
                refreshAdminDataExportOverview()
                showTransientToast("Study ID를 $newId 로 바꿨습니다.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "Study ID 변경 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun updateSurgeryEndFromAdmin(dateYyyyMmDd: String, timeHhMm: String) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val sid = _uiState.value.lockedStudyId
            if (sid.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "활성 환자가 없습니다.")
                return@launch
            }
            val epoch = SurgeryEndDateTime.parseEpochMillis(dateYyyyMmDd, timeHhMm)
            if (epoch == null) {
                _uiState.value = _uiState.value.copy(message = "수술 종료 일시를 확인해 주세요.")
                return@launch
            }
            try {
                val result = repository.updateSurgeryEndForStudy(sid, epoch, System.currentTimeMillis())
                if (result is ActivationResult.Failed) {
                    _uiState.value = _uiState.value.copy(message = result.message)
                    return@launch
                }
                cancelRemindersForStudy(sid)
                syncPatientReminderAlarms(sid)
                refreshAdminPatientSummary()
                refreshCurrentPatientAssessmentInternal()
                showTransientToast("수술 종료 시각을 저장하고 일정을 다시 계산했습니다.")
                _uiState.value = _uiState.value.copy(message = "")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "수술 종료 시각 저장 실패: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun reportKioskLockFailed(failed: Boolean) {
        if (_uiState.value.kioskLockFailed != failed) {
            _uiState.value = _uiState.value.copy(kioskLockFailed = failed)
        }
    }

    fun revokeAdminPinSession() {
        _uiState.value = _uiState.value.copy(adminPinValid = false)
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = "")
    }

    fun onPreopRegistrationNumberChanged(input: String) {
        preopPrepareJob?.cancel()
        _uiState.value = _uiState.value.copy(
            preopSurvey = _uiState.value.preopSurvey.copy(
                patientRegistrationNumber = input,
                assessmentId = null,
                submitted = false,
                preparing = false
            ),
            message = ""
        )
    }

    fun confirmPreopRegistrationNumber() {
        val reg = _uiState.value.preopSurvey.patientRegistrationNumber.trim()
        val screenActive = _uiState.value.preopSurvey.screenActive
        val current = _uiState.value.preopSurvey
        if (reg.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "환자등록번호를 입력해 주세요.")
            return
        }
        if (PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = reg,
                preparing = current.preparing,
                prepareJobActive = preopPrepareJob?.isActive == true,
                assessmentId = current.assessmentId,
                submitted = current.submitted,
                declined = current.declined,
                currentRegistration = current.patientRegistrationNumber
            )
        ) {
            return
        }
        if (inspectSessionActive()) {
            _uiState.value = _uiState.value.copy(
                preopSurvey = PreopSurveyUiState(
                    patientRegistrationNumber = reg,
                    assessmentId = PatientUiInspect.PREOP_ASSESSMENT_ID,
                    preparing = false,
                    screenActive = screenActive
                ),
                message = ""
            )
            return
        }
        preopPrepareJob?.cancel()
        preopPrepareJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                preopSurvey = _uiState.value.preopSurvey.copy(
                    patientRegistrationNumber = reg,
                    preparing = true
                )
            )
            try {
                when (val result = repository.ensurePreopSurveySession(reg, System.currentTimeMillis())) {
                    is EnsurePreopResult.Ok -> {
                        val session = result.session
                        val existingLevel = repository.getPatient(session.studyId)
                            ?.onboardingAssistanceLevel
                        _uiState.value = _uiState.value.copy(
                            preopSurvey = PreopSurveyUiState(
                                patientRegistrationNumber = session.patientRegistrationNumber,
                                studyId = session.studyId,
                                assessmentId = session.assessmentId,
                                submitted = session.patientFinalized,
                                preparing = false,
                                screenActive = screenActive,
                                onboardingAssistanceLevel = existingLevel,
                                onboardingAssistanceSaved = existingLevel != null
                            ),
                            message = ""
                        )
                    }
                    is EnsurePreopResult.Failed -> {
                        _uiState.value = _uiState.value.copy(
                            preopSurvey = _uiState.value.preopSurvey.copy(preparing = false),
                            message = result.message
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    preopSurvey = _uiState.value.preopSurvey.copy(preparing = false),
                    message = "수술전 설문 준비 오류: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun startQorPreview() {
        startPatientUiInspect(PatientUiInspectStep.Enroll)
    }

    fun startPatientUiInspect(step: PatientUiInspectStep = PatientUiInspectStep.Enroll) {
        preopPrepareJob?.cancel()
        outpatientStartJob?.cancel()
        if (!inspectSessionActive()) {
            inspectBackupPreop = _uiState.value.preopSurvey
            inspectBackupOutpatient = _uiState.value.outpatientQor
            inspectBackupMessage = _uiState.value.message
        }
        _uiState.value = _uiState.value.copy(
            qorPreviewActive = true,
            patientUiInspectStep = step,
            inspectReminderSlotIndex = -1,
            preopSurvey = if (step == PatientUiInspectStep.Enroll) {
                PreopSurveyUiState()
            } else {
                _uiState.value.preopSurvey
            },
            outpatientQor = if (step == PatientUiInspectStep.Outpatient) {
                OutpatientQorUiState()
            } else {
                _uiState.value.outpatientQor
            },
            message = ""
        )
    }

    fun setPatientUiInspectStep(step: PatientUiInspectStep) {
        if (!inspectSessionActive()) {
            startPatientUiInspect(step)
            return
        }
        _uiState.value = _uiState.value.copy(
            patientUiInspectStep = step,
            preopSurvey = if (step == PatientUiInspectStep.Enroll) {
                PreopSurveyUiState()
            } else {
                _uiState.value.preopSurvey
            },
            outpatientQor = if (step == PatientUiInspectStep.Outpatient) {
                OutpatientQorUiState()
            } else {
                _uiState.value.outpatientQor
            },
            message = ""
        )
    }

    fun closeQorPreview() {
        val preop = inspectBackupPreop ?: PreopSurveyUiState()
        val outpatient = inspectBackupOutpatient ?: OutpatientQorUiState()
        val message = inspectBackupMessage.orEmpty()
        inspectBackupPreop = null
        inspectBackupOutpatient = null
        inspectBackupMessage = null
        preopPrepareJob?.cancel()
        outpatientStartJob?.cancel()
        _uiState.value = _uiState.value.copy(
            qorPreviewActive = false,
            patientUiInspectStep = PatientUiInspectStep.Enroll,
            inspectReminderSlotIndex = -1,
            preopSurvey = preop,
            outpatientQor = outpatient,
            message = message
        )
    }

    fun startPreopSurveyScreen() {
        preopPrepareJob?.cancel()
        _uiState.value = _uiState.value.copy(
            preopSurvey = PreopSurveyUiState(screenActive = true),
            qorPreviewActive = false,
            message = ""
        )
    }

    /** 등록 플로우에서 방금 쓴 등록번호로 수술전 설문을 엽니다. */
    fun beginPreopFromEnrollFlow(registrationNumber: String) {
        val reg = registrationNumber.trim()
        val current = _uiState.value.preopSurvey
        if (reg.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "환자등록번호를 입력해 주세요.")
            return
        }
        if (PreopStartGuard.shouldIgnoreStart(
                requestedRegistration = reg,
                preparing = current.preparing,
                prepareJobActive = preopPrepareJob?.isActive == true,
                assessmentId = current.assessmentId,
                submitted = current.submitted,
                declined = current.declined,
                currentRegistration = current.patientRegistrationNumber
            )
        ) {
            return
        }
        if (inspectSessionActive()) {
            _uiState.value = _uiState.value.copy(
                preopSurvey = PreopSurveyUiState(
                    patientRegistrationNumber = reg,
                    assessmentId = PatientUiInspect.PREOP_ASSESSMENT_ID,
                    preparing = false,
                    screenActive = current.screenActive
                ),
                message = ""
            )
            return
        }
        preopPrepareJob?.cancel()
        _uiState.value = _uiState.value.copy(
            preopSurvey = PreopSurveyUiState(
                patientRegistrationNumber = reg,
                preparing = true,
                screenActive = current.screenActive
            ),
            message = ""
        )
        confirmPreopRegistrationNumber()
    }

    /** 병동 태블릿: 다른 태블릿에서 설명·수술전 설문을 마친 환자를 전달 목록에 올립니다(2026-10-06). */
    fun markPreopDoneOnOtherDevice(registrationNumber: String, onOk: () -> Unit) {
        val reg = registrationNumber.trim()
        if (reg.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "환자등록번호를 입력해 주세요.")
            return
        }
        if (inspectSessionActive()) return
        viewModelScope.launch {
            when (val result = repository.markPreopDoneOnOtherDevice(reg, System.currentTimeMillis())) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    refreshHandoffCandidatesInternal()
                    showTransientToast("다른 태블릿 완료로 기록했습니다. 「수술 종료 · 전달」 목록에서 전달하세요.")
                    _uiState.value = _uiState.value.copy(message = "")
                    onOk()
                }
            }
        }
    }

    /** 외래 태블릿: 전달 목록의 「드랍 · 다른 태블릿에서 진행」. 자료는 남기고 목록에서만 뺍니다(2026-10-06). */
    fun markContinuedOnOtherDevice(studyId: String) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            when (val result = repository.markContinuedOnOtherDevice(studyId, System.currentTimeMillis())) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    refreshHandoffCandidatesInternal()
                    showTransientToast("다른 태블릿에서 진행으로 기록했습니다. 이 태블릿의 자료는 유지됩니다.")
                }
            }
        }
    }

    fun verifyEnrolledForTeach(registrationNumber: String, onOk: (studyId: String) -> Unit) {
        val reg = registrationNumber.trim()
        if (reg.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "환자등록번호를 입력해 주세요.")
            return
        }
        if (inspectSessionActive()) {
            _uiState.value = _uiState.value.copy(
                preopSurvey = PreopSurveyUiState(patientRegistrationNumber = reg),
                message = ""
            )
            onOk("")
            return
        }
        viewModelScope.launch {
            when (val result = repository.ensurePreopSurveySession(reg, System.currentTimeMillis())) {
                is EnsurePreopResult.Ok -> {
                    _uiState.value = _uiState.value.copy(
                        preopSurvey = PreopSurveyUiState(
                            patientRegistrationNumber = result.session.patientRegistrationNumber
                        ),
                        message = ""
                    )
                    onOk(result.session.studyId)
                }
                is EnsurePreopResult.Failed -> {
                    _uiState.value = _uiState.value.copy(message = result.message)
                }
            }
        }
    }

    fun closePreopSurveyScreen() {
        preopPrepareJob?.cancel()
        _uiState.value = _uiState.value.copy(
            preopSurvey = PreopSurveyUiState(),
            message = ""
        )
    }

    fun resetPreopSurveyForm() {
        preopPrepareJob?.cancel()
        val screenActive = _uiState.value.preopSurvey.screenActive
        _uiState.value = _uiState.value.copy(
            preopSurvey = PreopSurveyUiState(screenActive = screenActive),
            message = ""
        )
    }

    fun startOutpatientVisit(
        registrationNumber: String,
        ageYearsRaw: String,
        sexCode: String?,
        administeredOnIsoDate: String,
        studyName: String,
        studySerial: Int,
        mismatchConfirmed: Boolean = false
    ) {
        val current = _uiState.value.outpatientQor
        if (OutpatientStartGuard.shouldIgnoreStart(
                requestedRegistration = registrationNumber,
                preparing = current.preparing,
                prepareJobActive = outpatientStartJob?.isActive == true,
                visitId = current.visitId,
                submitted = current.submitted,
                currentRegistration = current.patientRegistrationNumber
            )
        ) {
            return
        }
        val reg = OutpatientVisitRules.normalizeRegistration(registrationNumber)
        if (reg == null) {
            _uiState.value = _uiState.value.copy(message = "환자등록번호를 입력해 주세요.")
            return
        }
        val age = OutpatientVisitRules.parseAgeYears(ageYearsRaw)
        if (age == null) {
            _uiState.value = _uiState.value.copy(message = "나이를 1–120 사이로 입력해 주세요.")
            return
        }
        if (SexCode.fromCode(sexCode) == null) {
            _uiState.value = _uiState.value.copy(message = "성별을 선택해 주세요.")
            return
        }
        val administeredOn = OutpatientVisitRules.administeredOnEpochMs(administeredOnIsoDate)
        if (administeredOn == null) {
            _uiState.value = _uiState.value.copy(message = "시행일을 확인해 주세요.")
            return
        }
        OutpatientStudyIdRules.choiceProblem(studyName)?.let { problem ->
            _uiState.value = _uiState.value.copy(message = problem)
            return
        }
        val studyId = OutpatientStudyIdRules.resolve(studyName, studySerial)
        if (inspectSessionActive()) {
            _uiState.value = _uiState.value.copy(
                outpatientQor = OutpatientQorUiState(
                    visitId = PatientUiInspect.OUTPATIENT_VISIT_ID,
                    patientRegistrationNumber = reg,
                    preparing = false
                ),
                message = ""
            )
            return
        }
        outpatientStartJob?.cancel()
        _uiState.value = _uiState.value.copy(
            outpatientQor = OutpatientQorUiState(
                patientRegistrationNumber = reg,
                preparing = true
            ),
            message = ""
        )
        outpatientStartJob = viewModelScope.launch {
            try {
                when (
                    val result = repository.startOutpatientVisit(
                        registrationNumber = reg,
                        ageYears = age,
                        sexCode = sexCode.orEmpty(),
                        administeredOnEpochMs = administeredOn,
                        nowMs = System.currentTimeMillis(),
                        studyId = studyId,
                        mismatchConfirmed = mismatchConfirmed
                    )
                ) {
                    is StartOutpatientVisitResult.Ok -> {
                        _uiState.value = _uiState.value.copy(
                            outpatientQor = OutpatientQorUiState(
                                visitId = result.session.visitId,
                                patientRegistrationNumber = result.session.patientRegistrationNumber,
                                preparing = false,
                                studyId = studyId
                            ),
                            message = ""
                        )
                    }
                    is StartOutpatientVisitResult.Failed -> {
                        _uiState.value = _uiState.value.copy(
                            outpatientQor = OutpatientQorUiState(),
                            message = result.message
                        )
                    }
                    is StartOutpatientVisitResult.NeedsConfirmation -> {
                        _uiState.value = _uiState.value.copy(
                            outpatientQor = OutpatientQorUiState(studyIdWarning = result.message),
                            message = ""
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    outpatientQor = OutpatientQorUiState(),
                    message = "외래 설문 준비 오류: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    /** 외래 Study ID 확인창을 닫습니다(시작하지 않음). */
    fun dismissOutpatientStudyIdWarning() {
        _uiState.value = _uiState.value.copy(
            outpatientQor = _uiState.value.outpatientQor.copy(studyIdWarning = null)
        )
    }

    /** 등록번호로 이 태블릿 병동 Study ID를 찾습니다. 없으면 null. */
    suspend fun suggestWardStudyId(registrationNumber: String): String? =
        if (inspectSessionActive()) null else repository.suggestWardStudyId(registrationNumber)

    fun resetOutpatientForm() {
        outpatientStartJob?.cancel()
        _uiState.value = _uiState.value.copy(
            outpatientQor = OutpatientQorUiState(),
            message = ""
        )
    }

    suspend fun autoSaveOutpatientVisit(
        visitId: String,
        qor15Scores: List<Int?>,
        painControlSatisfaction7: Int?,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY,
        activeFillMs: Long? = null
    ): Boolean {
        if (PatientUiInspect.isInspectId(visitId)) return true
        return repository.saveOutpatientVisitDraft(
            visitId = visitId,
            qor15Scores = qor15Scores,
            painControlSatisfaction7 = painControlSatisfaction7,
            nowMs = System.currentTimeMillis(),
            usability = usability,
            activeFillMs = activeFillMs
        )
    }

    fun submitOutpatientVisit(
        visitId: String,
        qor15Scores: List<Int?>,
        painControlSatisfaction7: Int?,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY,
        activeFillMs: Long? = null
    ) {
        if (PatientUiInspect.isInspectId(visitId)) {
            val current = _uiState.value.outpatientQor
            _uiState.value = _uiState.value.copy(
                outpatientQor = current.copy(submitted = true, preparing = false),
                snackbarMessage = "점검 화면에서는 저장하지 않습니다.",
                message = ""
            )
            return
        }
        viewModelScope.launch {
            val ok = repository.finalizeOutpatientVisit(
                visitId = visitId,
                qor15Scores = qor15Scores,
                painControlSatisfaction7 = painControlSatisfaction7,
                nowMs = System.currentTimeMillis(),
                usability = usability,
                activeFillMs = activeFillMs
            )
            if (ok) {
                val current = _uiState.value.outpatientQor
                _uiState.value = _uiState.value.copy(
                    outpatientQor = current.copy(submitted = true, preparing = false),
                    snackbarMessage = "외래 QoR-15K가 저장되었습니다.",
                    message = ""
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    message = "응답하지 않은 문항이 있습니다."
                )
            }
        }
    }

    fun onPreopSurveySubmitted() {
        val pre = _uiState.value.preopSurvey
        _uiState.value = _uiState.value.copy(
            preopSurvey = pre.copy(submitted = true, preparing = false),
            snackbarMessage = if (inspectSessionActive()) {
                "점검 화면에서는 저장하지 않습니다."
            } else {
                "수술 전 설문이 저장되었습니다. 바로 아래 도움 수준을 기록해 주세요."
            }
        )
        if (!inspectSessionActive()) {
            refreshHandoffCandidates()
        }
    }

    fun recordPreopOnboardingAssistance(level: Int) {
        val pre = _uiState.value.preopSurvey
        val studyId = pre.studyId.trim()
        if (inspectSessionActive() || PatientUiInspect.isInspectId(pre.assessmentId)) {
            _uiState.value = _uiState.value.copy(
                preopSurvey = pre.copy(
                    onboardingAssistanceLevel = level,
                    onboardingAssistanceSaved = true
                )
            )
            return
        }
        if (studyId.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "환자를 찾을 수 없습니다.")
            return
        }
        viewModelScope.launch {
            when (
                val result = repository.recordOnboarding(
                    studyId,
                    level,
                    System.currentTimeMillis()
                )
            ) {
                is ActivationResult.Failed ->
                    _uiState.value = _uiState.value.copy(message = result.message)
                ActivationResult.Ok -> {
                    val cur = _uiState.value.preopSurvey
                    _uiState.value = _uiState.value.copy(
                        preopSurvey = cur.copy(
                            onboardingAssistanceLevel = level,
                            onboardingAssistanceSaved = true
                        ),
                        message = "",
                        snackbarMessage = onboardingSavedMessage(level)
                    )
                    if (OnboardingAssistanceLevel.blocksActivation(level)) refreshHandoffCandidatesInternal()
                }
            }
        }
    }

    private fun onboardingSavedMessage(level: Int): String =
        if (OnboardingAssistanceLevel.blocksActivation(level)) {
            "도움 수준 4를 저장하고 활성화하지 않음(온보딩 후 독립 사용 불가)으로 기록했습니다."
        } else {
            "도움 수준을 저장했습니다."
        }

    suspend fun autoSavePreopProm(
        assessmentId: String,
        painRest: Int?,
        painMovement: Int?,
        nausea: Int?,
        drowsiness: Int?,
        dizziness: Int?,
        vomitingCount: Int?,
        vomitingAnswered: Boolean,
        bowelGasPassed: Boolean,
        bowelGasAnswered: Boolean,
        qor15Scores: List<Int?>?,
        activeFillMs: Long? = null,
        deviceUseFrequency: String? = null,
        selfEfficacy1to5: Int? = null
    ): Boolean {
        if (PatientUiInspect.isInspectId(assessmentId)) return true
        if (!repository.isPreopAssessment(assessmentId)) return false
        val a = db.assessmentDao().getById(assessmentId) ?: return false
        if (a.patientFinalized) return false
        return upsertPromResponseEntity(
            assessmentId = assessmentId,
            painRest = painRest,
            painMovement = painMovement,
            nausea = nausea,
            drowsiness = drowsiness,
            dizziness = dizziness,
            vomitingCount = vomitingCount,
            vomitingAnswered = vomitingAnswered,
            bowelGasPassed = bowelGasPassed,
            bowelGasAnswered = bowelGasAnswered,
            qor15Scores = qor15Scores,
            asDraft = true,
            activeFillMs = activeFillMs,
            deviceUseFrequency = deviceUseFrequency
        ).also { saved ->
            if (saved && selfEfficacy1to5 != null) {
                val sid = db.assessmentDao().getById(assessmentId)?.studyId
                if (!sid.isNullOrBlank()) {
                    repository.recordSelfEfficacy(sid, selfEfficacy1to5, System.currentTimeMillis())
                }
            }
        }
    }

    suspend fun selfEfficacyForAssessment(assessmentId: String): Int? {
        val sid = db.assessmentDao().getById(assessmentId)?.studyId ?: return null
        return repository.getPatient(sid)?.digitalSelfEfficacy1to5
    }

    suspend fun finalizePreopProm(assessmentId: String, activeFillMs: Long? = null): Boolean {
        if (PatientUiInspect.isInspectId(assessmentId)) return true
        if (!repository.isPreopAssessment(assessmentId)) return false
        val a = db.assessmentDao().getById(assessmentId) ?: return false
        if (a.patientFinalized) return true
        val now = System.currentTimeMillis()
        val existingProm = db.promResponseDao().getByAssessmentId(assessmentId) ?: return false
        val committed = repository.commitFinalProm(
            assessmentId = assessmentId,
            nowMs = now,
            activeFillMs = activeFillMs
        )
        return committed
    }

    fun submitPatientRegistrationNumber(input: String) {
        viewModelScope.launch {
            val studyId = repository.getLockedStudyId()
            if (studyId.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(
                    message = "잠긴 세션이 없습니다. 관리자에게 문의하세요."
                )
                return@launch
            }
            val patient = repository.getPatient(studyId)
            if (patient == null) {
                _uiState.value = _uiState.value.copy(message = "환자 정보를 찾을 수 없습니다.")
                return@launch
            }
            val expected = patient.patientRegistrationNumber.trim()
            if (expected.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    message = "등록번호가 아직 설정되지 않았습니다. 관리자에게 문의하세요."
                )
                return@launch
            }
            if (expected == input.trim()) {
                _uiState.value = _uiState.value.copy(
                    patientLoggedIn = true,
                    patientLoggedInRegistrationNumber = input.trim(),
                    message = ""
                )
                refreshCurrentPatientAssessmentInternal()
            } else {
                _uiState.value = _uiState.value.copy(message = "환자등록번호가 일치하지 않습니다.")
            }
        }
    }

    fun suggestNextStudySerial(studyName: String, onResult: (Int) -> Unit) {
        viewModelScope.launch {
            onResult(repository.nextSerialForStudy(studyName))
        }
    }

    fun runAdminSetup(
        studyId: String,
        patientRegistrationNumber: String,
        dndStartHhMm: String,
        dndEndHhMm: String,
        dndEnabled: Boolean = true,
        onFinished: () -> Unit = {}
    ) {
        val sid = studyId.trim()
        val reg = patientRegistrationNumber.trim()
        if (sid.isBlank() || StudyIds.parse(sid) == null) {
            _uiState.value = _uiState.value.copy(message = "Study를 선택해 주세요.")
            return
        }
        if (reg.isBlank()) {
            _uiState.value = _uiState.value.copy(message = "환자등록번호를 입력해 주세요.")
            return
        }
        if (inspectSessionActive()) {
            val dndS = DndTimeFormat.parseCompactToMinuteOfDay(dndStartHhMm.trim())
            val dndE = DndTimeFormat.parseCompactToMinuteOfDay(dndEndHhMm.trim())
            if (dndS == null || dndE == null) {
                _uiState.value = _uiState.value.copy(
                    message = "방해금지 시간 형식을 확인해 주세요. 시·분 네 자리(예: 2300, 0700)."
                )
                return
            }
            _uiState.value = _uiState.value.copy(
                preopSurvey = PreopSurveyUiState(patientRegistrationNumber = reg),
                message = ""
            )
            onFinished()
            return
        }
        viewModelScope.launch {
            try {
                if (repository.getPatient(sid) != null) {
                    _uiState.value = _uiState.value.copy(
                        message = "이미 등록된 Study ID입니다. 다른 번호를 고르거나, 「이미 등록된 번호로 설명 시작」을 사용하세요."
                    )
                    return@launch
                }
                val dndS = DndTimeFormat.parseCompactToMinuteOfDay(dndStartHhMm.trim())
                val dndE = DndTimeFormat.parseCompactToMinuteOfDay(dndEndHhMm.trim())
                if (dndS == null || dndE == null) {
                    _uiState.value = _uiState.value.copy(
                        message = "방해금지 시간 형식을 확인해 주세요. 시·분 네 자리(예: 2300, 0700)."
                    )
                    return@launch
                }
                val now = System.currentTimeMillis()
                repository.enrollPatient(
                    studyId = sid,
                    patientRegistrationNumber = reg,
                    nowMs = now,
                    isDndEnabled = dndEnabled,
                    dndStartMinuteOfDay = dndS,
                    dndEndMinuteOfDay = dndE
                )
                _uiState.value = _uiState.value.copy(message = "")
                showTransientToast("등록했습니다. 이어서 화면 설명과 수술전 설문을 진행하세요.")
                refreshHandoffCandidatesInternal()
                refreshAdminPatientSummary()
                onFinished()
            } catch (e: DuplicateRegistrationException) {
                _uiState.value = _uiState.value.copy(message = e.message ?: "이미 등록된 환자등록번호입니다.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "처리 중 오류: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun refreshHandoffCandidates() {
        viewModelScope.launch { refreshHandoffCandidatesInternal() }
    }

    private suspend fun refreshHandoffCandidatesInternal() {
        val items = repository.listHandoffCandidates().map { c ->
            HandoffCandidateUi(
                studyId = c.studyId,
                patientRegistrationNumber = c.patientRegistrationNumber,
                preopSubmittedAtEpochMs = c.preopSubmittedAtEpochMs,
                preopSubmittedLabel = if (c.preopSubmittedAtEpochMs > 0L) {
                    formatKoreanDateTime(c.preopSubmittedAtEpochMs)
                } else {
                    "제출됨"
                },
                onboardingAssistanceLevel = c.onboardingAssistanceLevel,
                preopOnOtherDevice = c.preopOnOtherDevice
            )
        }
        _uiState.value = _uiState.value.copy(handoffCandidates = items)
    }

    fun confirmHandoff(
        studyId: String,
        surgeryDateYyyyMmDd: String,
        surgeryTimeHhMm: String,
        onboardingLevel: Int? = null
    ) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val epoch = SurgeryEndDateTime.parseEpochMillis(surgeryDateYyyyMmDd, surgeryTimeHhMm)
            if (epoch == null) {
                _uiState.value = _uiState.value.copy(message = "수술 종료 일시를 확인해 주세요.")
                return@launch
            }
            try {
                val sid = studyId.trim()
                if (onboardingLevel != null) {
                    when (
                        val onboard = repository.recordOnboarding(
                            sid,
                            onboardingLevel,
                            System.currentTimeMillis()
                        )
                    ) {
                        is ActivationResult.Failed -> {
                            _uiState.value = _uiState.value.copy(message = onboard.message)
                            return@launch
                        }
                        ActivationResult.Ok -> Unit
                    }
                }
                val previousLocked = repository.getLockedStudyId()
                if (!previousLocked.isNullOrBlank() && previousLocked != sid) {
                    cancelRemindersForStudy(previousLocked)
                }
                when (val result = repository.activatePostoperative(sid, epoch, System.currentTimeMillis())) {
                    is ActivationResult.Failed -> {
                        _uiState.value = _uiState.value.copy(message = result.message)
                        return@launch
                    }
                    ActivationResult.Ok -> Unit
                }
                repository.lockPatientSession(sid, System.currentTimeMillis())
                cancelRemindersForStudy(sid)
                val patient = repository.getPatient(sid)
                applyLockedPatientKioskState(sid, patient)
                syncPatientReminderAlarms(sid)
                refreshHandoffCandidatesInternal()
                refreshAdminPatientSummary()
                showTransientToast("활성화했습니다. 태블릿을 환자에게 전달하세요.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "전달 처리 오류: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun relockPatient(studyId: String) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val sid = studyId.trim()
            val patient = repository.getPatient(sid)
            if (patient == null || patient.surgeryEndTimeEpochMs <= 0L || patient.isWithdrawn) {
                _uiState.value = _uiState.value.copy(message = "다시 연결할 수 없는 환자입니다.")
                return@launch
            }
            try {
                val previousLocked = repository.getLockedStudyId()
                if (!previousLocked.isNullOrBlank() && previousLocked != sid) {
                    cancelRemindersForStudy(previousLocked)
                }
                repository.lockPatientSession(sid, System.currentTimeMillis())
                cancelRemindersForStudy(sid)
                applyLockedPatientKioskState(sid, patient)
                syncPatientReminderAlarms(sid)
                refreshHandoffCandidatesInternal()
                refreshAdminPatientSummary()
                showTransientToast("이 환자에게 다시 연결했습니다. 태블릿을 전달하세요.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    message = "다시 연결 오류: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    fun withdrawHandoffCandidate(studyId: String) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            repository.withdrawPatient(studyId)
            refreshHandoffCandidatesInternal()
            showTransientToast("대기 목록에서 제외했습니다.")
        }
    }

    fun saveStaffNote(note: String) {
        viewModelScope.launch {
            val sid = _uiState.value.lockedStudyId
            if (sid.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "활성 환자가 없습니다.")
                return@launch
            }
            repository.updateStaffNote(sid, note)
            refreshAdminPatientSummary()
            showTransientToast("특이사항을 저장했습니다.")
        }
    }

    fun updateDndFromCompactHhMm(studyId: String, startHhMm: String, endHhMm: String, enabled: Boolean) {
        viewModelScope.launch {
            if (!_uiState.value.adminPinValid) {
                _uiState.value = _uiState.value.copy(message = "관리자 PIN 인증이 필요합니다.")
                return@launch
            }
            val sid = studyId.trim()
            if (sid.isBlank()) {
                _uiState.value = _uiState.value.copy(message = "Study ID를 입력해 주세요.")
                return@launch
            }
            if (repository.getPatient(sid) == null) {
                _uiState.value = _uiState.value.copy(
                    message = "해당 Study ID 환자가 등록되어 있지 않습니다. 먼저 환자 등록으로 등록해 주세요."
                )
                return@launch
            }
            val start = DndTimeFormat.parseCompactToMinuteOfDay(startHhMm)
            val end = DndTimeFormat.parseCompactToMinuteOfDay(endHhMm)
            if (start == null || end == null) {
                _uiState.value = _uiState.value.copy(
                    message = "방해금지 시간 형식을 확인해 주세요. 시·분 순서 네 자리(예: 1530 = 오후 3시 30분, 0600 = 오전 6시)."
                )
                return@launch
            }
            repository.updatePatientDnd(
                studyId = sid,
                changedBy = "admin",
                reason = "daily_visit_adjustment",
                startMinute = start,
                endMinute = end,
                enabled = enabled,
                nowMs = System.currentTimeMillis()
            )
            if (sid == _uiState.value.lockedStudyId) {
                refreshCurrentPatientAssessmentInternal()
            }
            syncPatientReminderAlarms(sid)
            _uiState.value = _uiState.value.copy(
                message = "",
                patientDndLabel = if (sid == _uiState.value.lockedStudyId) {
                    dndLabelOf(enabled, start, end)
                } else {
                    _uiState.value.patientDndLabel
                }
            )
            showTransientToast("방해금지 시간 저장 완료")
            refreshAdminPatientSummary()
        }
    }
}

class MainViewModelFactory(
    private val repository: PostOpRepository,
    private val db: AppDatabase,
    private val scheduler: NotificationScheduler,
    private val reminderSynchronizer: PatientReminderSynchronizer
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return MainViewModel(repository, db, scheduler, reminderSynchronizer) as T
    }
}
