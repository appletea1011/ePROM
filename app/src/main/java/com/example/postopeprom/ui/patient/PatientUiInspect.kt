package com.example.postopeprom.ui.patient

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.TimepointLane
import com.example.postopeprom.ui.CurrentPatientAssessmentUi
import com.example.postopeprom.ui.TimepointProgressUi
import com.example.postopeprom.ui.UiState

enum class PatientUiInspectStep(val title: String) {
    Enroll("환자 등록 · 수술전"),
    WardWait("병동 대기 · 알람 선택"),
    WardProm("병동 설문 · 8시간"),
    WardPromQor("병동 설문 · QoR"),
    Alarm("알람 화면"),
    Outpatient("수술 후 외래");

    fun previous(): PatientUiInspectStep? =
        entries.getOrNull(ordinal - 1)

    fun next(): PatientUiInspectStep? =
        entries.getOrNull(ordinal + 1)

    companion object {
        fun fromOrdinal(value: Int): PatientUiInspectStep =
            entries.getOrElse(value) { Enroll }
    }
}

object PatientUiInspect {
    const val ID_PREFIX = "inspect-"
    const val PREOP_ASSESSMENT_ID = "inspect-preop"
    const val WARD_PROM_ASSESSMENT_ID = "inspect-ward-8"
    const val WARD_QOR_ASSESSMENT_ID = "inspect-ward-qor"
    const val OUTPATIENT_VISIT_ID = "inspect-outpatient"
    const val LOCK_STUDY_ID = "inspect-lock"
    const val WAIT_HOUR = 4
    const val PROM_HOUR = 8
    const val QOR_HOUR = 24
    const val DND_LABEL = "23:00 ~ 07:00"

    fun isInspectId(id: String?): Boolean =
        !id.isNullOrBlank() && id.startsWith(ID_PREFIX)

    fun displayUiState(
        live: UiState,
        step: PatientUiInspectStep,
        reminderSlotIndex: Int,
        nowMs: Long = System.currentTimeMillis()
    ): UiState = when (step) {
        PatientUiInspectStep.Enroll,
        PatientUiInspectStep.Outpatient,
        PatientUiInspectStep.Alarm -> live.copy(
            kioskLockFailed = false,
            qorPreviewActive = true
        )
        PatientUiInspectStep.WardWait -> wardDisplay(
            live = live,
            assessment = CurrentPatientAssessmentUi(
                targetHour = WAIT_HOUR,
                canEnterData = false,
                waitForNextSurvey = waitInfo(reminderSlotIndex)
            ),
            fillingHour = WAIT_HOUR,
            filling = false
        )
        PatientUiInspectStep.WardProm -> wardDisplay(
            live = live,
            assessment = fillingAssessment(WARD_PROM_ASSESSMENT_ID, PROM_HOUR, nowMs),
            fillingHour = PROM_HOUR,
            filling = true
        )
        PatientUiInspectStep.WardPromQor -> wardDisplay(
            live = live,
            assessment = fillingAssessment(WARD_QOR_ASSESSMENT_ID, QOR_HOUR, nowMs),
            fillingHour = QOR_HOUR,
            filling = true
        )
    }

    private fun wardDisplay(
        live: UiState,
        assessment: CurrentPatientAssessmentUi,
        fillingHour: Int,
        filling: Boolean
    ): UiState = live.copy(
        lockedStudyId = live.lockedStudyId.ifBlank { LOCK_STUDY_ID },
        patientLoggedIn = true,
        patientDndLabel = live.patientDndLabel.ifBlank { DND_LABEL },
        kioskLockFailed = false,
        currentPatientAssessment = assessment,
        timepointProgress = progress(fillingHour, filling),
        qorPreviewActive = true,
        message = ""
    )

    private fun fillingAssessment(
        assessmentId: String,
        targetHour: Int,
        nowMs: Long
    ): CurrentPatientAssessmentUi {
        val hourMs = 60L * 60L * 1000L
        return CurrentPatientAssessmentUi(
            targetHour = targetHour,
            assessmentId = assessmentId,
            canEnterData = true,
            hasInProgressDraft = true,
            windowStartEpochMs = nowMs - hourMs / 2,
            windowEndInclusiveEpochMs = nowMs + hourMs
        )
    }

    private fun waitInfo(slotIndex: Int) = buildDemoPatientWaitInfo(
        targetHour = WAIT_HOUR,
        elapsedHours = 3,
        isDndEnabled = true
    ).let { base ->
        if (slotIndex < 0) return@let base
        val allowed = base.alarmOptions.any { it.optionIndex == slotIndex && !it.blockedByDnd }
        if (!allowed) return@let base
        base.copy(
            reminderSlotIndex = slotIndex,
            alarmOptions = base.alarmOptions.map { opt ->
                opt.copy(isSelected = opt.optionIndex == slotIndex)
            }
        )
    }

    private fun progress(currentHour: Int, filling: Boolean): List<TimepointProgressUi> =
        AppConstants.TARGET_HOURS.map { hour ->
            TimepointProgressUi(
                targetHour = hour,
                lane = when {
                    hour < currentHour -> TimepointLane.Completed
                    hour == currentHour && filling -> TimepointLane.Current
                    else -> TimepointLane.Upcoming
                }
            )
        }
}
