package com.example.postopeprom.notification

import android.content.Context
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.DatabaseProvider
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.AssessmentSnapshot
import com.example.postopeprom.domain.NotificationLifecycleType
import com.example.postopeprom.domain.PlannedReminderKind
import com.example.postopeprom.domain.ReminderDndAligner
import com.example.postopeprom.domain.ReminderProgressionPlanner

/** 활성(잠금) Study ID 기준으로 다음 PROM 알람 한 건만 예약합니다. */
class PatientReminderSynchronizer internal constructor(
    context: Context,
    private val db: AppDatabase,
    private val currentTimeMillis: () -> Long
) {
    constructor(context: Context) : this(context, DatabaseProvider.get(context.applicationContext), System::currentTimeMillis)
    private val appContext = context.applicationContext
    private val repository = PostOpRepository(db)
    private val scheduler = NotificationScheduler(appContext)

    suspend fun syncLockedPatient(): Boolean {
        val studyId = repository.getLockedStudyId()?.takeIf { it.isNotBlank() } ?: return false
        return syncForStudy(studyId)
    }

    suspend fun syncForStudy(studyId: String): Boolean {
        val now = currentTimeMillis()
        val patient = repository.getPatient(studyId)
        if (patient?.isPreopOnly == true) return true
        if (patient == null || patient.isWithdrawn || patient.surgeryEndTimeEpochMs <= 0L ||
            repository.getLockedStudyId() != studyId
        ) {
            val cancelHours = (
                repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS
                ).distinct()
            scheduler.cancelAllRemindersForStudy(studyId, cancelHours)
            return true
        }
        if (repository.isObservationFinished(studyId, now)) {
            repository.releasePatientLockIfObservationFinished(now, studyId)
            scheduler.cancelAllRemindersForStudy(studyId, (repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS).distinct())
            return true
        }
        val staleHours = repository.listTargetHoursForStudy(studyId)
            .filter { !AppConstants.isScheduleHour(it) }
        if (staleHours.isNotEmpty()) {
            scheduler.cancelAllRemindersForStudy(studyId, staleHours)
        }
        repository.syncAssessmentScheduleForStudy(studyId, patient.surgeryEndTimeEpochMs, now)
        val cancelHours = (repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS).distinct()
        scheduler.cancelAllRemindersForStudy(studyId, cancelHours)

        // 마지막 정규 제출 전에는 알림을 껐거나 DND여도 창 종료 시 연결을 해제합니다.
        // 72h를 받지 못했으면 72h 창 끝에 깨어나 80h 보충 행을 만들고, 해제를 80h 창 끝으로 늦춥니다(2026-11-17).
        val lastHour = AppConstants.TARGET_HOURS.maxOrNull() ?: return true
        val releaseAt = repository.observationReleaseAtEpochMs(studyId, now) ?: return true
        val expiryScheduled = scheduler.schedulePatientSessionExpiry(studyId, lastHour, releaseAt)
        if (!expiryScheduled) {
            db.assessmentDao().getByStudyAndHour(studyId, lastHour)?.let {
                repository.logExactAlarmUnavailable(it.assessmentId, releaseAt)
            }
        }

        val allRows = db.assessmentDao().listAssessmentsForStudy(studyId)
        if (allRows.isEmpty() || allRows.all { it.patientFinalized }) return expiryScheduled

        val snapshots = allRows.map { it.toSnapshot() }
        val slotByHour = snapshots.map { it.targetHour }.distinct().associateWith { hour ->
            repository.getReminderSlotIndex(studyId, hour)
        }
        val plan = ReminderProgressionPlanner.plan(now, snapshots) { hour ->
            slotByHour[hour] ?: AppConstants.defaultReminderOptionIndex(hour)
        }
        for (alarm in plan.alarms) {
            val row = allRows.firstOrNull { it.targetHour == alarm.targetHour } ?: continue
            if (db.patientReminderSlotDao().get(studyId, alarm.targetHour)?.reminderEnabled == false) {
                continue
            }
            val windowEnd = AppConstants.windowEndInclusiveEpochMs(
                row.plannedTimeEpochMs,
                row.targetHour
            )
            if (alarm.kind == PlannedReminderKind.WindowExpired) {
                val scheduled = scheduler.scheduleAssessmentReminderAt(
                    studyId = studyId,
                    targetHour = alarm.targetHour,
                    optionIndex = NotificationScheduler.WINDOW_EXPIRED_OPTION_INDEX,
                    triggerAtEpochMs = alarm.triggerAtEpochMs
                )
                if (!scheduled) {
                    repository.logExactAlarmUnavailable(row.assessmentId, alarm.triggerAtEpochMs)
                    return false
                }
                if (sameDecisionLogged(
                        row.assessmentId,
                        alarm.triggerAtEpochMs,
                        NotificationLifecycleType.Intended.code,
                        alarm.triggerAtEpochMs
                    )
                ) {
                    continue
                }
                repository.logNotificationLifecycle(
                    assessmentId = row.assessmentId,
                    studyId = studyId,
                    targetHour = alarm.targetHour,
                    legacyStatus = "window_expired_scheduled",
                    eventType = NotificationLifecycleType.Intended.code,
                    intendedTimestampEpochMs = alarm.triggerAtEpochMs,
                    osScheduledTimestampEpochMs = alarm.triggerAtEpochMs,
                    actualFiredOrPostedEpochMs = null,
                    eventRecordedEpochMs = now,
                    suppressed = false,
                    suppressionReason = null,
                    rescheduledDestinationEpochMs = null,
                    sourceEventId = null,
                    dndEnabledSnapshot = patient.isDndEnabled,
                    dndStartSnapshot = patient.dndStartMinuteOfDay,
                    dndEndSnapshot = patient.dndEndMinuteOfDay,
                    windowStartEpochMs = AppConstants.windowStartEpochMs(
                        row.plannedTimeEpochMs,
                        row.targetHour
                    ),
                    windowEndEpochMs = windowEnd,
                    appVersion = null
                )
                continue
            }
            val adjusted = if (alarm.kind == PlannedReminderKind.Final) {
                val inDnd = patient.isDndEnabled &&
                    ReminderDndAligner.isInDndAt(
                        alarm.triggerAtEpochMs,
                        patient.dndStartMinuteOfDay,
                        patient.dndEndMinuteOfDay
                    )
                if (inDnd) null else alarm.triggerAtEpochMs
            } else {
                dndAdjustedTrigger(alarm.triggerAtEpochMs, patient, windowEnd)
            }
            if (adjusted == null && alarm.kind != PlannedReminderKind.Final &&
                !sameDecisionLogged(
                    row.assessmentId,
                    alarm.triggerAtEpochMs,
                    NotificationLifecycleType.DndPreDrop.code,
                    null
                )
            ) {
                logDndPreDecision(row.assessmentId, patient, alarm.triggerAtEpochMs, null, windowEnd, now)
            }
            if (adjusted != null) {
                val scheduled = scheduler.scheduleAssessmentReminderAt(
                    studyId = studyId,
                    targetHour = alarm.targetHour,
                    optionIndex = alarm.optionIndex,
                    triggerAtEpochMs = adjusted
                )
                if (!scheduled) {
                    repository.logExactAlarmUnavailable(row.assessmentId, adjusted)
                    return false
                }
                if (sameDecisionLogged(
                        row.assessmentId,
                        alarm.triggerAtEpochMs,
                        NotificationLifecycleType.Scheduled.code,
                        adjusted
                    )
                ) {
                    continue
                }
                if (adjusted != alarm.triggerAtEpochMs) {
                    logDndPreDecision(row.assessmentId, patient, alarm.triggerAtEpochMs, adjusted, windowEnd, now)
                }
                repository.logNotificationLifecycle(
                    assessmentId = row.assessmentId,
                    studyId = studyId,
                    targetHour = alarm.targetHour,
                    legacyStatus = "scheduled",
                    eventType = NotificationLifecycleType.Scheduled.code,
                    intendedTimestampEpochMs = alarm.triggerAtEpochMs,
                    osScheduledTimestampEpochMs = adjusted,
                    actualFiredOrPostedEpochMs = null,
                    eventRecordedEpochMs = now,
                    suppressed = false,
                    suppressionReason = null,
                    rescheduledDestinationEpochMs = if (adjusted != alarm.triggerAtEpochMs) adjusted else null,
                    sourceEventId = null,
                    dndEnabledSnapshot = patient.isDndEnabled,
                    dndStartSnapshot = patient.dndStartMinuteOfDay,
                    dndEndSnapshot = patient.dndEndMinuteOfDay,
                    windowStartEpochMs = AppConstants.windowStartEpochMs(
                        row.plannedTimeEpochMs,
                        row.targetHour
                    ),
                    windowEndEpochMs = windowEnd,
                    appVersion = null
                )
            }
        }
        return expiryScheduled
    }

    /**
     * 방해금지 시간 안에 걸리는 트리거는 방해금지 종료 시각으로 옮깁니다.
     * 발화 시점의 [ReminderFireGate][com.example.postopeprom.domain.ReminderFireGate]가
     * 최종 안전망이지만, 여기서 미리 맞추면 금지 시간 중 불필요한 발화·억제 로그를 줄입니다.
     * 금지 종료가 입력 창 밖이면 예약하지 않습니다(null).
     */
    private fun dndAdjustedTrigger(
        trigger: Long,
        patient: PatientEntity?,
        windowEnd: Long
    ): Long? {
        if (patient?.isDndEnabled != true) return trigger
        if (!ReminderDndAligner.isInDndAt(trigger, patient.dndStartMinuteOfDay, patient.dndEndMinuteOfDay)) {
            return trigger
        }
        val resumeAt = ReminderDndAligner.nextDndEndEpochMs(trigger, patient.dndEndMinuteOfDay)
        return resumeAt.takeIf { it <= windowEnd }
    }

    /** resumeAt이 null이면 창 안에 DND가 끝나지 않아 예약을 버린 것(dnd_pre_drop)입니다. */
    private suspend fun logDndPreDecision(
        assessmentId: String,
        patient: PatientEntity,
        trigger: Long,
        resumeAt: Long?,
        windowEnd: Long,
        now: Long
    ) {
        val type = if (resumeAt != null) {
            NotificationLifecycleType.DndPreShift
        } else {
            NotificationLifecycleType.DndPreDrop
        }
        repository.logNotificationLifecycle(
            assessmentId = assessmentId,
            studyId = patient.studyId,
            targetHour = null,
            legacyStatus = type.code,
            eventType = type.code,
            intendedTimestampEpochMs = trigger,
            osScheduledTimestampEpochMs = resumeAt,
            actualFiredOrPostedEpochMs = null,
            eventRecordedEpochMs = now,
            suppressed = true,
            suppressionReason = type.code,
            rescheduledDestinationEpochMs = resumeAt,
            sourceEventId = null,
            dndEnabledSnapshot = true,
            dndStartSnapshot = patient.dndStartMinuteOfDay,
            dndEndSnapshot = patient.dndEndMinuteOfDay,
            windowStartEpochMs = null,
            windowEndEpochMs = windowEnd
        )
    }

    /**
     * 화면 복귀·재부팅마다 같은 알람을 다시 등록해도 기록은 결정이 바뀔 때만 남깁니다.
     * 같은 목표 알람(intended)의 마지막 예약 결정과 종류·OS 예약 시각이 같으면 true입니다.
     * dnd_pre_shift는 항상 뒤따르는 scheduled 행으로 판단합니다.
     */
    private suspend fun sameDecisionLogged(
        assessmentId: String,
        intendedAt: Long,
        eventType: String,
        osScheduledAt: Long?
    ): Boolean {
        val last = db.notificationJobDao().getByAssessmentId(assessmentId)
            .filter { it.intendedTimestampEpochMs == intendedAt && it.eventType in DECISION_EVENT_TYPES }
            .maxByOrNull { it.eventRecordedTimestampEpochMs ?: 0L }
            ?: return false
        return last.eventType == eventType && last.osScheduledTimestampEpochMs == osScheduledAt
    }

    private companion object {
        val DECISION_EVENT_TYPES = setOf(
            NotificationLifecycleType.Intended.code,
            NotificationLifecycleType.Scheduled.code,
            NotificationLifecycleType.DndPreDrop.code
        )
    }

    /** 과거 시각으로 잡힌 알람은 즉시 울리지 않는 기기가 있어, 창 안이면 몇 초 뒤로 당깁니다. */
    private fun AssessmentEntity.toSnapshot(): AssessmentSnapshot = AssessmentSnapshot(
        targetHour = targetHour,
        plannedTimeEpochMs = plannedTimeEpochMs,
        patientFinalized = patientFinalized,
        actualTimeEpochMs = actualTimeEpochMs,
        firstSubmittedAtEpochMs = firstSubmittedAtEpochMs,
        missingReason = missingReason
    )
}
