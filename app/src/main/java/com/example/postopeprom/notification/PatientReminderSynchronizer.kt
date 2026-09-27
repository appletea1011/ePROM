package com.example.postopeprom.notification

import android.content.Context
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.DatabaseProvider
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.AssessmentSnapshot
import com.example.postopeprom.domain.FinalAssessmentWindow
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
            .filter { it !in AppConstants.TARGET_HOURS.toSet() }
        if (staleHours.isNotEmpty()) {
            scheduler.cancelAllRemindersForStudy(studyId, staleHours)
        }
        repository.syncAssessmentScheduleForStudy(studyId, patient.surgeryEndTimeEpochMs)
        val cancelHours = (repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS).distinct()
        scheduler.cancelAllRemindersForStudy(studyId, cancelHours)

        // 마지막 정규 제출 전에는 알림을 껐거나 DND여도 창 종료 시 연결을 해제합니다.
        val lastHour = AppConstants.TARGET_HOURS.maxOrNull() ?: return true
        val releaseAt = FinalAssessmentWindow.releaseAtEpochMs(patient.surgeryEndTimeEpochMs) ?: return true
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
                dndAdjustedTrigger(alarm.triggerAtEpochMs, patient, windowEnd, row.assessmentId)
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
    private suspend fun dndAdjustedTrigger(
        trigger: Long,
        patient: PatientEntity?,
        windowEnd: Long,
        assessmentId: String
    ): Long? {
        if (patient?.isDndEnabled != true) return trigger
        if (!ReminderDndAligner.isInDndAt(trigger, patient.dndStartMinuteOfDay, patient.dndEndMinuteOfDay)) {
            return trigger
        }
        val resumeAt = ReminderDndAligner.nextDndEndEpochMs(trigger, patient.dndEndMinuteOfDay)
        val now = System.currentTimeMillis()
        return if (resumeAt <= windowEnd) {
            repository.logNotificationLifecycle(
                assessmentId = assessmentId,
                studyId = patient.studyId,
                targetHour = null,
                legacyStatus = "dnd_pre_shift",
                eventType = NotificationLifecycleType.DndPreShift.code,
                intendedTimestampEpochMs = trigger,
                osScheduledTimestampEpochMs = resumeAt,
                actualFiredOrPostedEpochMs = null,
                eventRecordedEpochMs = now,
                suppressed = true,
                suppressionReason = "dnd_pre_shift",
                rescheduledDestinationEpochMs = resumeAt,
                sourceEventId = null,
                dndEnabledSnapshot = true,
                dndStartSnapshot = patient.dndStartMinuteOfDay,
                dndEndSnapshot = patient.dndEndMinuteOfDay,
                windowStartEpochMs = null,
                windowEndEpochMs = windowEnd
            )
            resumeAt
        } else {
            repository.logNotificationLifecycle(
                assessmentId = assessmentId,
                studyId = patient.studyId,
                targetHour = null,
                legacyStatus = "dnd_pre_drop",
                eventType = NotificationLifecycleType.DndPreDrop.code,
                intendedTimestampEpochMs = trigger,
                osScheduledTimestampEpochMs = null,
                actualFiredOrPostedEpochMs = null,
                eventRecordedEpochMs = now,
                suppressed = true,
                suppressionReason = "dnd_pre_drop",
                rescheduledDestinationEpochMs = null,
                sourceEventId = null,
                dndEnabledSnapshot = true,
                dndStartSnapshot = patient.dndStartMinuteOfDay,
                dndEndSnapshot = patient.dndEndMinuteOfDay,
                windowStartEpochMs = null,
                windowEndEpochMs = windowEnd
            )
            null
        }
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
