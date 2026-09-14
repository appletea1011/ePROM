package com.example.postopeprom.data

import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PatientReminderSlotEntity
import com.example.postopeprom.data.local.entity.NotificationPreferencesEntity
import com.example.postopeprom.data.export.ExportRow
import com.example.postopeprom.data.export.ExportSchema
import com.example.postopeprom.data.export.ExportStatus
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.ActivationResult
import com.example.postopeprom.domain.ActivationStatus
import com.example.postopeprom.domain.AdminPin
import com.example.postopeprom.domain.DndPolicyChange
import com.example.postopeprom.domain.OnboardingAssistance
import com.example.postopeprom.domain.OnboardingInput
import com.example.postopeprom.domain.OnboardingValidation
import com.example.postopeprom.domain.DndPolicyHistory
import com.example.postopeprom.domain.DndWindow
import com.example.postopeprom.domain.ExportInclusion
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.MissingReasonAutoAssign
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.OutpatientVisitRules
import com.example.postopeprom.domain.PainControlSatisfaction
import com.example.postopeprom.domain.Qor15Scoring
import com.example.postopeprom.domain.SexCode
import com.example.postopeprom.domain.TimepointEvaluator
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.AssessmentSubmissionGuard
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.StudyIds
import java.util.UUID

/** 현재 빌드의 시점 프로그램과 DB 일정을 맞춘 결과 */
data class ScheduleSyncResult(
    val removedTargetHours: List<Int> = emptyList(),
    val updatedTargetHours: List<Int> = emptyList()
)

class DuplicateRegistrationException(val existingStudyId: String) : IllegalStateException(
    "이미 등록된 환자등록번호입니다 (Study ID: $existingStudyId)"
)

/** 수술 전 baseline 설문 세션 (활성 환자 잠금과 분리) */
data class PreopSurveySession(
    val studyId: String,
    val assessmentId: String,
    val patientRegistrationNumber: String,
    val patientFinalized: Boolean
)

data class HandoffCandidate(
    val studyId: String,
    val patientRegistrationNumber: String,
    val preopSubmittedAtEpochMs: Long
)

sealed class EnsurePreopResult {
    data class Ok(val session: PreopSurveySession) : EnsurePreopResult()
    data class Failed(val message: String) : EnsurePreopResult()
}

data class OutpatientVisitSession(
    val visitId: String,
    val patientRegistrationNumber: String
)

sealed class StartOutpatientVisitResult {
    data class Ok(val session: OutpatientVisitSession) : StartOutpatientVisitResult()
    data class Failed(val message: String) : StartOutpatientVisitResult()
}

class PostOpRepository(private val db: AppDatabase) {
    suspend fun getLockedStudyId(): String? {
        val s = db.sessionDao().getAppSession() ?: return null
        if (!s.isPatientLocked) return null
        return s.lockedStudyId?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun getPatient(studyId: String): PatientEntity? =
        db.patientDao().getByStudyId(studyId)

    /**
     * 수술 전 환자 등록. 수술 종료 시각·알람·세션 잠금은 하지 않습니다.
     */
    suspend fun enrollPatient(
        studyId: String,
        patientRegistrationNumber: String,
        nowMs: Long,
        isDndEnabled: Boolean,
        dndStartMinuteOfDay: Int,
        dndEndMinuteOfDay: Int
    ) {
        val sid = studyId.trim()
        val reg = patientRegistrationNumber.trim()
        val dup = db.patientDao().findPostopByRegistrationNumber(reg)
        if (dup != null && dup.studyId != sid) {
            throw DuplicateRegistrationException(dup.studyId)
        }
        val existing = db.patientDao().getByStudyId(sid)
        val studyName = StudyIds.parse(sid)?.study
        db.patientDao().upsert(
            PatientEntity(
                studyId = sid,
                patientRegistrationNumber = reg,
                surgeryEndTimeEpochMs = existing?.surgeryEndTimeEpochMs ?: 0L,
                groupName = existing?.groupName?.takeIf { it.isNotBlank() && it != "A" }
                    ?: studyName
                    ?: "A",
                createdAtEpochMs = existing?.createdAtEpochMs ?: nowMs,
                isDndEnabled = isDndEnabled,
                dndStartMinuteOfDay = dndStartMinuteOfDay,
                dndEndMinuteOfDay = dndEndMinuteOfDay,
                // P0-3: 최초 DND 설정을 baseline으로 보존합니다(이미 있으면 유지).
                dndInitialEnabled = existing?.dndInitialEnabled ?: isDndEnabled,
                dndInitialStartMinuteOfDay = existing?.dndInitialStartMinuteOfDay ?: dndStartMinuteOfDay,
                dndInitialEndMinuteOfDay = existing?.dndInitialEndMinuteOfDay ?: dndEndMinuteOfDay,
                dndInitialRecordedAtEpochMs = existing?.dndInitialRecordedAtEpochMs ?: nowMs,
                isPreopOnly = false,
                staffNote = existing?.staffNote.orEmpty(),
                isWithdrawn = false
            )
        )
        ensurePreopBaselineAssessment(sid, nowMs)
    }

    suspend fun nextSerialForStudy(studyName: String): Int {
        val used = db.patientDao().listAll()
            .mapNotNull { StudyIds.parse(it.studyId) }
            .filter { it.study.equals(studyName.trim(), ignoreCase = true) }
            .map { it.serial }
            .toSet()
        return (StudyIds.SERIAL_MIN..StudyIds.SERIAL_MAX).firstOrNull { it !in used }
            ?: StudyIds.SERIAL_MIN
    }

    /**
     * 현재 빌드의 [AppConstants.TARGET_HOURS]·[AppConstants.targetOffsetMillis]에 맞게
     * 평가 일정·알람 슬롯을 재구성합니다. 릴리스→디버그 전환 등으로 DB에 남은
     * 구 시점(예: 2·6·12시간)과 잘못된 planned_time을 정리합니다.
     */
    suspend fun syncAssessmentScheduleForStudy(
        studyId: String,
        surgeryEndEpochMs: Long
    ): ScheduleSyncResult {
        val patient = db.patientDao().getByStudyId(studyId)
        if (patient?.isPreopOnly == true) return ScheduleSyncResult()
        // P0-1: not_activated candidate에게는 postoperative schedule/alarm을 만들지 않는다.
        // (legacy/null·activated는 기존 동작 유지)
        if (patient?.t0ActivationStatus == ActivationStatus.NOT_ACTIVATED) return ScheduleSyncResult()
        if (surgeryEndEpochMs <= 0L) return ScheduleSyncResult()

        val programHours = AppConstants.TARGET_HOURS
        val programSet = programHours.toSet()
        val existing = db.assessmentDao().listAssessmentsForStudy(studyId)
        val removedTargetHours = mutableListOf<Int>()
        val updatedTargetHours = mutableListOf<Int>()
        val deletableAssessmentIds = mutableListOf<String>()

        for (assessment in existing) {
            if (assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) continue
            if (assessment.targetHour in programSet) continue
            val hasResponse = db.promResponseDao().getByAssessmentId(assessment.assessmentId) != null
            if (AssessmentSubmissionGuard.isProtected(assessment, hasResponse)) continue
            removedTargetHours.add(assessment.targetHour)
            deletableAssessmentIds.add(assessment.assessmentId)
        }
        for (assessmentId in deletableAssessmentIds) {
            db.notificationJobDao().deleteByAssessmentId(assessmentId)
            db.promResponseDao().deleteByAssessmentId(assessmentId)
            db.assessmentDao().deleteByAssessmentId(assessmentId)
        }
        db.patientReminderSlotDao().deleteByStudyIdExceptHours(studyId, programHours)

        val retainedByHour = db.assessmentDao().listAssessmentsForStudy(studyId)
            .filter { it.targetHour in programSet }
            .associateBy { it.targetHour }

        for (hour in programHours) {
            val planned = surgeryEndEpochMs + AppConstants.targetOffsetMillis(hour)
            val prev = retainedByHour[hour]
            if (prev == null) {
                db.assessmentDao().upsertAll(
                    listOf(
                        AssessmentEntity(
                            assessmentId = "$studyId-$hour",
                            studyId = studyId,
                            targetHour = hour,
                            plannedTimeEpochMs = planned,
                            status = AssessmentStatus.PENDING
                        )
                    )
                )
                updatedTargetHours.add(hour)
            } else {
                val hasResponse = db.promResponseDao().getByAssessmentId(prev.assessmentId) != null
                val protected = AssessmentSubmissionGuard.isProtected(prev, hasResponse)
                if (!protected && prev.plannedTimeEpochMs != planned) {
                    db.assessmentDao().update(prev.copy(plannedTimeEpochMs = planned))
                    updatedTargetHours.add(hour)
                }
            }
            if (db.patientReminderSlotDao().get(studyId, hour) == null) {
                val defaultIndex = AppConstants.defaultReminderOptionIndex(hour)
                db.patientReminderSlotDao().upsert(
                    PatientReminderSlotEntity(
                        studyId = studyId,
                        targetHour = hour,
                        slotIndex = defaultIndex,
                        reminderEnabled = true,
                        confirmedTriggerEpochMs = AppConstants.reminderOptionTriggerEpochMs(
                            planned,
                            hour,
                            defaultIndex
                        )
                    )
                )
            } else {
                val slot = db.patientReminderSlotDao().get(studyId, hour)
                if (slot != null && !slot.selectionLocked) {
                    db.patientReminderSlotDao().upsert(
                        slot.copy(
                            confirmedTriggerEpochMs = AppConstants.reminderOptionTriggerEpochMs(
                                planned,
                                hour,
                                slot.slotIndex
                            )
                        )
                    )
                }
            }
        }

        return ScheduleSyncResult(
            removedTargetHours = removedTargetHours.distinct(),
            updatedTargetHours = updatedTargetHours.distinct()
        )
    }

    suspend fun listTargetHoursForStudy(studyId: String): List<Int> =
        db.assessmentDao().listAssessmentsForStudy(studyId).map { it.targetHour }.distinct()

    /**
     * P1-1: onboarding/self-efficacy 입력을 저장합니다(T0 activation 전). 검증 실패 시
     * 저장하지 않고 [OnboardingValidation.Invalid]를 반환합니다.
     */
    suspend fun saveOnboarding(
        studyId: String,
        selfEfficacy1to5: Int?,
        assistanceLevel: Int?,
        additionalInstructionCount: Int?,
        onboardingDurationSec: Int?,
        nowMs: Long
    ): OnboardingValidation {
        val patient = db.patientDao().getByStudyId(studyId.trim())
            ?: return OnboardingValidation.Invalid("unknown study")
        val validation = OnboardingInput.validate(
            selfEfficacy1to5, assistanceLevel, additionalInstructionCount, onboardingDurationSec
        )
        if (validation is OnboardingValidation.Invalid) return validation
        db.patientDao().upsert(
            patient.copy(
                selfEfficacy1to5 = selfEfficacy1to5,
                onboardingAssistanceLevel = assistanceLevel,
                additionalInstructionCount = additionalInstructionCount,
                onboardingDurationSec = onboardingDurationSec,
                onboardingRecordedAtEpochMs = nowMs
            )
        )
        return OnboardingValidation.Ok
    }

    /**
     * P0-1: T0를 확정하고 activation한다. onboarding level 4면 차단하고 record는 삭제하지 않는다.
     * activation 성공 시에만 12개 postoperative assessment/alarm을 생성한다.
     */
    suspend fun activatePatient(
        studyId: String,
        t0EpochMs: Long,
        nowMs: Long
    ): ActivationResult {
        val sid = studyId.trim()
        val patient = db.patientDao().getByStudyId(sid)
            ?: return ActivationResult.Invalid("unknown study")
        if (t0EpochMs <= 0L) return ActivationResult.Invalid("invalid T0")
        if (OnboardingAssistance.blocksActivation(patient.onboardingAssistanceLevel)) {
            return ActivationResult.Blocked(ActivationFailureReason.UnableIndependentUseAfterOnboarding)
        }
        db.patientDao().upsert(
            patient.copy(
                surgeryEndTimeEpochMs = t0EpochMs,
                t0ActivationStatus = ActivationStatus.ACTIVATED,
                t0ActivationAtEpochMs = nowMs,
                activationScreenFailure = false,
                activationFailureReason = null,
                activationFailureOtherText = null
            )
        )
        syncAssessmentScheduleForStudy(sid, t0EpochMs)
        return ActivationResult.Activated
    }

    /**
     * P0-1: activation하지 않음(상호배타적 결정). preop/screening record는 보존하고
     * postoperative schedule/alarm은 만들지 않으며 alarm resync도 하지 않는다.
     */
    suspend fun markNotActivated(
        studyId: String,
        failureReason: ActivationFailureReason,
        otherText: String?,
        nowMs: Long
    ) {
        val patient = db.patientDao().getByStudyId(studyId.trim()) ?: return
        db.patientDao().upsert(
            patient.copy(
                t0ActivationStatus = ActivationStatus.NOT_ACTIVATED,
                t0ActivationAtEpochMs = nowMs,
                activationScreenFailure = true,
                activationFailureReason = failureReason.code,
                activationFailureOtherText =
                    if (failureReason == ActivationFailureReason.Other) otherText?.takeIf { it.isNotBlank() } else null
            )
        )
    }

    suspend fun updateSurgeryEndForStudy(studyId: String, newSurgeryEndEpochMs: Long) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        db.patientDao().upsert(patient.copy(surgeryEndTimeEpochMs = newSurgeryEndEpochMs))
        syncAssessmentScheduleForStudy(studyId, newSurgeryEndEpochMs)
    }

    suspend fun lockPatientSession(studyId: String, nowMs: Long) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        if (patient.isWithdrawn) return
        if (patient.surgeryEndTimeEpochMs > 0L) {
            syncAssessmentScheduleForStudy(studyId, patient.surgeryEndTimeEpochMs)
        }
        val cur = db.sessionDao().getAppSession() ?: AppSessionEntity()
        db.sessionDao().upsertAppSession(
            cur.copy(
                id = 1,
                lockedStudyId = studyId,
                isPatientLocked = true,
                lastAdminAuthAtEpochMs = nowMs
            )
        )
    }

    /** 환자 데이터는 유지하고, 이 기기의 활성(잠금) 대상만 해제합니다. */
    suspend fun clearActivePatientSession() {
        val cur = db.sessionDao().getAppSession() ?: return
        db.sessionDao().upsertAppSession(
            cur.copy(
                lockedStudyId = null,
                isPatientLocked = false
            )
        )
    }

    suspend fun updatePatientDnd(
        studyId: String,
        changedBy: String,
        reason: String,
        startMinute: Int,
        endMinute: Int,
        enabled: Boolean,
        nowMs: Long
    ) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        db.patientDao().upsert(
            patient.copy(
                isDndEnabled = enabled,
                dndStartMinuteOfDay = startMinute,
                dndEndMinuteOfDay = endMinute,
                // legacy 환자(initial 미기록)라면 변경 직전 값을 baseline으로 채웁니다.
                // 값을 발명하지 않고 실제 이전 상태를 initial로 보존합니다.
                dndInitialEnabled = patient.dndInitialEnabled ?: patient.isDndEnabled,
                dndInitialStartMinuteOfDay = patient.dndInitialStartMinuteOfDay ?: patient.dndStartMinuteOfDay,
                dndInitialEndMinuteOfDay = patient.dndInitialEndMinuteOfDay ?: patient.dndEndMinuteOfDay,
                dndInitialRecordedAtEpochMs = patient.dndInitialRecordedAtEpochMs ?: patient.createdAtEpochMs
            )
        )
        // P0-3: append-only. 실제 이전 값을 기록하며 previous를 null로 저장하지 않습니다.
        db.sessionDao().insertPolicyHistory(
            NotificationPolicyHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                studyId = studyId,
                changedAtEpochMs = nowMs,
                changedBy = changedBy,
                prevEnabled = patient.isDndEnabled,
                prevDndStartMinuteOfDay = patient.dndStartMinuteOfDay,
                prevDndEndMinuteOfDay = patient.dndEndMinuteOfDay,
                newEnabled = enabled,
                newDndStartMinuteOfDay = startMinute,
                newDndEndMinuteOfDay = endMinute,
                reason = reason
            )
        )
    }

    /**
     * P0-3: initial DND + append-only history로 [atEpochMs] 시점의 effective DND 정책을
     * 재구성합니다. initial이 legacy(unknown)이고 적용 가능한 변경이 없으면 null입니다.
     */
    suspend fun effectiveDndAt(studyId: String, atEpochMs: Long): DndWindow? {
        val patient = db.patientDao().getByStudyId(studyId) ?: return null
        val initial = if (patient.dndInitialEnabled != null &&
            patient.dndInitialStartMinuteOfDay != null &&
            patient.dndInitialEndMinuteOfDay != null
        ) {
            DndWindow(
                startMinuteOfDay = patient.dndInitialStartMinuteOfDay,
                endMinuteOfDay = patient.dndInitialEndMinuteOfDay,
                enabled = patient.dndInitialEnabled
            )
        } else {
            null
        }
        val changes = db.sessionDao().getPolicyHistoryForStudy(studyId).mapNotNull { h ->
            val start = h.newDndStartMinuteOfDay
            val end = h.newDndEndMinuteOfDay
            if (start == null || end == null) {
                null
            } else {
                DndPolicyChange(
                    changedAtEpochMs = h.changedAtEpochMs,
                    // legacy 행은 enabled를 몰라 true(구버전은 활성일 때만 window 저장)로 봅니다.
                    enabled = h.newEnabled ?: true,
                    startMinuteOfDay = start,
                    endMinuteOfDay = end
                )
            }
        }
        return DndPolicyHistory.effectiveAt(initial, changes, atEpochMs)
    }

    /** 알람 이벤트 로그 한 건 기록 (발화·억제·슬롯 선택 등, append-only) */
    suspend fun logNotificationEvent(
        assessmentId: String,
        scheduledAtEpochMs: Long,
        firedAtEpochMs: Long?,
        status: String
    ) {
        db.notificationJobDao().upsert(
            NotificationJobEntity(
                jobId = UUID.randomUUID().toString(),
                assessmentId = assessmentId,
                scheduledAtEpochMs = scheduledAtEpochMs,
                firedAtEpochMs = firedAtEpochMs,
                status = status
            )
        )
        if (status == NotificationJobEntity.STATUS_SHOWN) {
            val assessment = db.assessmentDao().getById(assessmentId) ?: return
            lockReminderSlotSelection(assessment.studyId, assessment.targetHour)
        }
    }

    suspend fun lockReminderSlotSelection(studyId: String, targetHour: Int) {
        val slot = db.patientReminderSlotDao().get(studyId, targetHour) ?: return
        if (slot.selectionLocked) return
        db.patientReminderSlotDao().upsert(slot.copy(selectionLocked = true))
    }

    suspend fun upsertReminderSlot(studyId: String, targetHour: Int, slotIndex: Int) {
        val maxIdx = (AppConstants.reminderOptionCount(targetHour) - 1).coerceAtLeast(0)
        val idx = slotIndex.coerceIn(0, maxIdx)
        val existing = db.patientReminderSlotDao().get(studyId, targetHour)
        if (existing?.selectionLocked == true) return
        val assessment = db.assessmentDao().getByStudyAndHour(studyId, targetHour)
        val trigger = if (assessment != null && assessment.plannedTimeEpochMs > 0L) {
            AppConstants.reminderOptionTriggerEpochMs(
                assessment.plannedTimeEpochMs,
                targetHour,
                idx
            )
        } else {
            existing?.confirmedTriggerEpochMs ?: 0L
        }
        db.patientReminderSlotDao().upsert(
            PatientReminderSlotEntity(
                studyId = studyId,
                targetHour = targetHour,
                slotIndex = idx,
                reminderEnabled = true,
                confirmedTriggerEpochMs = trigger,
                selectionLocked = false
            )
        )
    }

    suspend fun getReminderSlotIndex(studyId: String, targetHour: Int): Int {
        val raw = db.patientReminderSlotDao().get(studyId, targetHour)?.slotIndex
            ?: AppConstants.defaultReminderOptionIndex(targetHour)
        val maxIdx = (AppConstants.reminderOptionCount(targetHour) - 1).coerceAtLeast(0)
        return raw.coerceIn(0, maxIdx)
    }

    suspend fun listAllPatientsOrdered(): List<PatientEntity> =
        db.patientDao().listAll()

    suspend fun applyAutomaticMissingReasonsForAll(nowEpochMs: Long = System.currentTimeMillis()) {
        for (patient in listAllPatientsOrdered()) {
            applyAutomaticMissingReasons(patient.studyId, nowEpochMs)
        }
    }

    /**
     * 창이 지났고 이유가 비어 있으며, 입력 창의 절반 이상이 방해금지와 겹치면
     * [MissingReason.QUIET_HOURS]를 자동으로 넣습니다. 거절·퇴원·기타는 덮어쓰지 않습니다.
     */
    suspend fun applyAutomaticMissingReasons(
        studyId: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        if (patient.isPreopOnly) return
        if (patient.surgeryEndTimeEpochMs <= 0L) return
        val evaluator = TimepointEvaluator()
        for (a in db.assessmentDao().listAssessmentsForStudy(studyId)) {
            if (a.patientFinalized) continue
            if (a.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) continue
            if (!a.missingReason.isNullOrBlank()) continue
            val status = evaluator.evaluate(
                nowEpochMs = nowEpochMs,
                plannedTimeEpochMs = a.plannedTimeEpochMs,
                targetHour = a.targetHour,
                completedAtEpochMs = a.actualTimeEpochMs,
                firstSubmittedAtEpochMs = a.firstSubmittedAtEpochMs
            ).status
            if (status != AssessmentStatus.MISSED) continue
            val windowStart = AppConstants.windowStartEpochMs(a.plannedTimeEpochMs, a.targetHour)
            val windowEnd = AppConstants.windowEndInclusiveEpochMs(a.plannedTimeEpochMs, a.targetHour)
            if (
                MissingReasonAutoAssign.shouldAssignQuietHours(
                    windowStartEpochMs = windowStart,
                    windowEndInclusiveEpochMs = windowEnd,
                    quietHoursEnabled = patient.isDndEnabled,
                    startMinuteOfDay = patient.dndStartMinuteOfDay,
                    endMinuteOfDay = patient.dndEndMinuteOfDay
                )
            ) {
                db.assessmentDao().update(a.copy(missingReason = MissingReason.QUIET_HOURS.code))
            }
        }
    }

    suspend fun buildExportRows(appVersion: String): List<ExportRow> {
        val now = System.currentTimeMillis()
        applyAutomaticMissingReasonsForAll(now)
        val deviceLabel = getDeviceLabel()
        val rows = mutableListOf<ExportRow>()
        for (patient in listAllPatientsOrdered()) {
            for (a in db.assessmentDao().listAssessmentsForStudy(patient.studyId)) {
                val stored = db.promResponseDao().getByAssessmentId(a.assessmentId)
                val response = stored?.takeIf {
                    ExportInclusion.includePromResponse(a.patientFinalized, it.isDraft)
                }
                if (ExportInclusion.dropUnsubmittedPreop(
                        patient.isPreopOnly,
                        a.patientFinalized,
                        a.firstSubmittedAtEpochMs,
                        a.missingReason
                    )
                ) {
                    continue
                }
                val closed = a.patientFinalized
                val hasAlarm = a.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR
                val slot = if (hasAlarm) {
                    db.patientReminderSlotDao().get(patient.studyId, a.targetHour)
                } else {
                    null
                }
                val events = db.notificationJobDao().getByAssessmentId(a.assessmentId)
                val shownTimes = events
                    .filter { it.status == NotificationJobEntity.STATUS_SHOWN }
                    .mapNotNull { it.firedAtEpochMs }
                val patientChoseOrLockedSlot = events.any {
                    it.status == NotificationJobEntity.STATUS_SLOT_SELECTED
                } || slot?.selectionLocked == true
                val selectedAlarm = when {
                    !hasAlarm -> null
                    !patientChoseOrLockedSlot -> null
                    slot != null && slot.confirmedTriggerEpochMs > 0L -> slot.confirmedTriggerEpochMs
                    else -> null
                }
                val missingReason = MissingReason.canonicalCode(a.missingReason) ?: a.missingReason

                rows.add(
                    ExportRow(
                        patient = patient,
                        assessment = a,
                        response = response,
                        editableWindowClosed = closed,
                        selectedAlarmEpochMs = selectedAlarm,
                        submittedBeforeAlarm = ExportSchema.submittedBeforeAlarm(
                            selectedAlarmEpochMs = selectedAlarm,
                            submittedAtEpochMs = response?.submittedAtEpochMs
                        ),
                        alarmShownCount = shownTimes.size,
                        alarmSuppressedDndCount = events.count {
                            it.status == NotificationJobEntity.STATUS_SUPPRESSED_BY_DND ||
                                it.status == NotificationJobEntity.STATUS_SUPPRESSED_DROPPED
                        },
                        surgeryEndEpochMs = patient.surgeryEndTimeEpochMs.takeIf { it > 0L },
                        deviceLabel = deviceLabel,
                        appVersion = appVersion,
                        missingReason = missingReason,
                        formOpenedAtEpochMs = stored?.formOpenedAtEpochMs,
                        timeToCompleteSec = response?.timeToCompleteSec,
                        activeFillSec = FormTelemetry.activeFillSec(stored?.activeFillMs),
                        qor15Total = response?.let { Qor15Scoring.total(it) },
                        status = ExportStatus.of(patient, a, now)
                    )
                )
            }
        }
        return rows.sortedWith(
            compareBy(
                { it.patient.patientRegistrationNumber },
                { if (it.patient.isPreopOnly) 0 else 1 },
                { it.assessment.targetHour }
            )
        )
    }

    /** 알람 취소는 호출 측(스케줄러)에서 먼저 처리한 뒤 호출하세요. */
    suspend fun deleteAllStudyPayloadAndClearSessionLock() {
        db.outpatientQorVisitDao().deleteAll()
        db.notificationJobDao().deleteAll()
        db.patientReminderSlotDao().deleteAll()
        db.patientDao().deleteAll()
        val cur = db.sessionDao().getAppSession() ?: AppSessionEntity()
        db.sessionDao().upsertAppSession(
            cur.copy(
                lockedStudyId = null,
                isPatientLocked = false,
                lastAdminAuthAtEpochMs = cur.lastAdminAuthAtEpochMs
            )
        )
    }

    /** 알람 취소는 호출 측(스케줄러)에서 먼저 처리한 뒤 호출하세요. */
    suspend fun deleteStudyPayloadAndClearSessionLockIfNeeded(studyId: String): Boolean {
        val sid = studyId.trim()
        if (sid.isBlank()) return false
        if (db.patientDao().getByStudyId(sid) == null) return false

        val assessments = db.assessmentDao().listAssessmentsForStudy(sid)
        assessments.forEach { assessment ->
            db.notificationJobDao().deleteByAssessmentId(assessment.assessmentId)
        }
        db.patientReminderSlotDao().deleteByStudyId(sid)
        db.assessmentDao().deleteByStudyId(sid)
        db.patientDao().deleteByStudyId(sid)

        val cur = db.sessionDao().getAppSession()
        if (cur?.isPatientLocked == true && cur.lockedStudyId == sid) {
            db.sessionDao().upsertAppSession(
                cur.copy(
                    lockedStudyId = null,
                    isPatientLocked = false
                )
            )
        }
        return true
    }

    suspend fun updateStaffNote(studyId: String, note: String) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        db.patientDao().upsert(patient.copy(staffNote = note.trim()))
    }

    suspend fun withdrawPatient(studyId: String) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        db.patientDao().upsert(patient.copy(isWithdrawn = true))
    }

    /**
     * 연구 중단: 사유·시각·중단 설문을 남기고, 미제출 수술 후 시점에 이유를 채운 뒤
     * 이 기기의 활성 연결을 해제합니다. 알람 취소는 호출 측에서 먼저 합니다.
     */
    /**
     * P0-6: 실제 퇴원 시각을 기록합니다. withdrawal/discontinuation 시각과 별개이며
     * 기존 assessment row를 삭제하지 않습니다. null이면 미기록(퇴원 안 함/미상).
     */
    suspend fun setDischargeDatetime(studyId: String, dischargeAtEpochMs: Long?) {
        val patient = db.patientDao().getByStudyId(studyId.trim()) ?: return
        db.patientDao().upsert(patient.copy(dischargeAtEpochMs = dischargeAtEpochMs))
    }

    suspend fun discontinueStudy(
        studyId: String,
        reason: StudyDiscontinuationReason,
        withdrawnAtEpochMs: Long,
        exitSurveyRefused: Boolean,
        usability: OutpatientUsabilityAnswers
    ): Boolean {
        val sid = studyId.trim()
        val patient = db.patientDao().getByStudyId(sid) ?: return false
        val storedUsability = if (exitSurveyRefused) OutpatientUsabilityAnswers.EMPTY else usability
        db.patientDao().upsert(
            patient.withExitUsability(storedUsability).copy(
                isWithdrawn = true,
                withdrawalReasonCode = reason.code,
                withdrawnAtEpochMs = withdrawnAtEpochMs,
                exitSurveyRefused = exitSurveyRefused
            )
        )
        val remainingReason = reason.remainingMissingReason.code
        db.assessmentDao().listAssessmentsForStudy(sid).forEach { assessment ->
            if (assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) return@forEach
            if (assessment.patientFinalized) return@forEach
            if (!assessment.missingReason.isNullOrBlank()) return@forEach
            db.assessmentDao().update(
                assessment.copy(
                    missingReason = remainingReason,
                    status = AssessmentStatus.MISSED
                )
            )
        }
        val cur = db.sessionDao().getAppSession()
        if (cur?.isPatientLocked == true && cur.lockedStudyId == sid) {
            db.sessionDao().upsertAppSession(
                cur.copy(
                    lockedStudyId = null,
                    isPatientLocked = false
                )
            )
        }
        return true
    }

    suspend fun listRelinkCandidates(exceptStudyId: String?): List<PatientEntity> {
        val skip = exceptStudyId?.trim().orEmpty()
        return db.patientDao().listAll()
            .filter { patient ->
                !patient.isPreopOnly &&
                    !patient.isWithdrawn &&
                    patient.surgeryEndTimeEpochMs > 0L &&
                    patient.studyId != skip
            }
            .sortedByDescending { it.surgeryEndTimeEpochMs }
    }

    suspend fun listHandoffCandidates(): List<HandoffCandidate> {
        val refused = MissingReason.REFUSED.code
        return db.patientDao().listAll()
            .filter { patient ->
                !patient.isPreopOnly &&
                    !patient.isWithdrawn &&
                    patient.surgeryEndTimeEpochMs <= 0L
            }
            .mapNotNull { patient ->
                val preop = db.assessmentDao().getByStudyAndHour(
                    patient.studyId,
                    AppConstants.PREOP_BASELINE_TARGET_HOUR
                ) ?: return@mapNotNull null
                if (!preop.patientFinalized) return@mapNotNull null
                if (preop.missingReason == refused) return@mapNotNull null
                HandoffCandidate(
                    studyId = patient.studyId,
                    patientRegistrationNumber = patient.patientRegistrationNumber,
                    preopSubmittedAtEpochMs = preop.firstSubmittedAtEpochMs ?: 0L
                )
            }
            .sortedByDescending { it.preopSubmittedAtEpochMs }
    }

    private suspend fun ensurePreopBaselineAssessment(studyId: String, nowMs: Long) {
        val existing = db.assessmentDao().getByStudyAndHour(
            studyId,
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        )
        if (existing != null) return
        db.assessmentDao().upsertAll(
            listOf(
                AssessmentEntity(
                    assessmentId = "$studyId-${AppConstants.PREOP_BASELINE_TARGET_HOUR}",
                    studyId = studyId,
                    targetHour = AppConstants.PREOP_BASELINE_TARGET_HOUR,
                    plannedTimeEpochMs = nowMs,
                    status = AssessmentStatus.ACTIVE
                )
            )
        )
    }

    /**
     * 이미 등록된 환자의 수술전 baseline 세션을 엽니다. 임시 PREOP- 환자는 만들지 않습니다.
     */
    suspend fun ensurePreopSurveySession(
        patientRegistrationNumber: String,
        nowMs: Long
    ): EnsurePreopResult {
        val reg = patientRegistrationNumber.trim()
        if (reg.isBlank()) {
            return EnsurePreopResult.Failed("환자등록번호를 입력해 주세요.")
        }
        val enrolled = db.patientDao().findPostopByRegistrationNumber(reg)
        val legacyOpen = db.patientDao().findOpenPreopByRegistrationNumber(reg)
        val patient = enrolled ?: legacyOpen
            ?: return EnsurePreopResult.Failed("먼저 병동 관리에서 환자를 등록해 주세요.")
        if (patient.isWithdrawn) {
            return EnsurePreopResult.Failed("중도 탈락 처리된 환자입니다.")
        }
        ensurePreopBaselineAssessment(patient.studyId, nowMs)
        val assessment = db.assessmentDao().getByStudyAndHour(
            patient.studyId,
            AppConstants.PREOP_BASELINE_TARGET_HOUR
        ) ?: return EnsurePreopResult.Failed("수술전 설문을 준비하지 못했습니다.")
        return EnsurePreopResult.Ok(
            PreopSurveySession(
                studyId = patient.studyId,
                assessmentId = assessment.assessmentId,
                patientRegistrationNumber = patient.patientRegistrationNumber,
                patientFinalized = assessment.patientFinalized
            )
        )
    }

    suspend fun isPreopAssessment(assessmentId: String): Boolean {
        val a = db.assessmentDao().getById(assessmentId) ?: return false
        if (a.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) return true
        return db.patientDao().getByStudyId(a.studyId)?.isPreopOnly == true
    }

    suspend fun setMissingReason(assessmentId: String, reasonCode: String?) {
        val a = db.assessmentDao().getById(assessmentId) ?: return
        if (a.patientFinalized) return
        val stored = reasonCode?.let { MissingReason.canonicalCode(it) ?: it }
        db.assessmentDao().update(a.copy(missingReason = stored))
    }

    suspend fun startOutpatientVisit(
        registrationNumber: String,
        ageYears: Int,
        sexCode: String,
        administeredOnEpochMs: Long,
        nowMs: Long
    ): StartOutpatientVisitResult {
        val reg = OutpatientVisitRules.normalizeRegistration(registrationNumber)
            ?: return StartOutpatientVisitResult.Failed("환자등록번호를 입력해 주세요.")
        if (ageYears !in OutpatientVisitRules.AGE_MIN..OutpatientVisitRules.AGE_MAX) {
            return StartOutpatientVisitResult.Failed("나이를 1–120 사이로 입력해 주세요.")
        }
        val sex = SexCode.fromCode(sexCode)
            ?: return StartOutpatientVisitResult.Failed("성별을 선택해 주세요.")
        if (administeredOnEpochMs <= 0L) {
            return StartOutpatientVisitResult.Failed("시행일을 확인해 주세요.")
        }
        val visit = OutpatientQorVisitEntity(
            visitId = UUID.randomUUID().toString(),
            patientRegistrationNumber = reg,
            ageYears = ageYears,
            sexCode = sex.code,
            administeredOnEpochMs = administeredOnEpochMs,
            createdAtEpochMs = nowMs,
            isDraft = true,
            submittedAtEpochMs = 0L,
            formOpenedAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        db.outpatientQorVisitDao().upsert(visit)
        return StartOutpatientVisitResult.Ok(
            OutpatientVisitSession(visitId = visit.visitId, patientRegistrationNumber = reg)
        )
    }

    suspend fun saveOutpatientVisitDraft(
        visitId: String,
        qor15Scores: List<Int?>,
        painControlSatisfaction7: Int?,
        nowMs: Long,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY,
        activeFillMs: Long? = null
    ): Boolean {
        val visit = db.outpatientQorVisitDao().getById(visitId) ?: return false
        if (!visit.isDraft) return false
        db.outpatientQorVisitDao().upsert(
            visit.withQor15Scores(qor15Scores).withUsability(usability).copy(
                painControlSatisfaction7 = painControlSatisfaction7,
                updatedAtEpochMs = nowMs,
                activeFillMs = activeFillMs ?: visit.activeFillMs
            )
        )
        return true
    }

    suspend fun finalizeOutpatientVisit(
        visitId: String,
        qor15Scores: List<Int?>,
        painControlSatisfaction7: Int?,
        nowMs: Long,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY,
        activeFillMs: Long? = null
    ): Boolean {
        val visit = db.outpatientQorVisitDao().getById(visitId) ?: return false
        if (!visit.isDraft) return true
        if (Qor15Scoring.total(qor15Scores) == null) return false
        if (!PainControlSatisfaction.isValid(painControlSatisfaction7)) return false
        if (!OutpatientUsability.isComplete(usability)) return false
        val filledMs = activeFillMs ?: visit.activeFillMs
        db.outpatientQorVisitDao().upsert(
            visit.withQor15Scores(qor15Scores).withUsability(usability).copy(
                painControlSatisfaction7 = painControlSatisfaction7,
                isDraft = false,
                submittedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                timeToCompleteSec = FormTelemetry.timeToCompleteSec(visit.formOpenedAtEpochMs, nowMs),
                activeFillMs = filledMs
            )
        )
        return true
    }

    suspend fun listSubmittedOutpatientVisits(): List<OutpatientQorVisitEntity> =
        db.outpatientQorVisitDao().listSubmitted()
            .filter { ExportInclusion.includeOutpatientVisit(it.isDraft) }

    suspend fun listOutpatientVisitsForAdmin(): List<OutpatientQorVisitEntity> =
        db.outpatientQorVisitDao().listAllForAdmin()

    suspend fun countSubmittedOutpatientVisits(): Int =
        db.outpatientQorVisitDao().countSubmitted()

    suspend fun deleteOutpatientVisitById(visitId: String): Boolean {
        val id = visitId.trim()
        if (id.isBlank()) return false
        if (db.outpatientQorVisitDao().getById(id) == null) return false
        db.outpatientQorVisitDao().deleteByVisitId(id)
        return true
    }

    suspend fun getDeviceLabel(): String =
        db.sessionDao().getPreferencesOnce()?.deviceLabel.orEmpty()

    suspend fun setDeviceLabel(label: String) {
        val cur = db.sessionDao().getPreferencesOnce() ?: NotificationPreferencesEntity()
        db.sessionDao().upsertPreferences(cur.copy(deviceLabel = label.trim()))
    }

    suspend fun ensureAdminPinHash(): String {
        val cur = db.sessionDao().getAppSession() ?: AppSessionEntity()
        val hash = cur.adminPinHash?.takeIf { it.isNotBlank() } ?: AdminPin.hash(AdminPin.DEFAULT_PIN)
        if (cur.adminPinHash.isNullOrBlank()) {
            db.sessionDao().upsertAppSession(cur.copy(id = 1, adminPinHash = hash))
        }
        return hash
    }

    suspend fun setAdminPin(newPin: String) {
        val cur = db.sessionDao().getAppSession() ?: AppSessionEntity()
        db.sessionDao().upsertAppSession(
            cur.copy(id = 1, adminPinHash = AdminPin.hash(newPin.trim()))
        )
    }
}
