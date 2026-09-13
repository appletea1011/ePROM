package com.example.postopeprom.notification

import android.content.Context
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.DatabaseProvider
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.AssessmentProgression
import com.example.postopeprom.domain.AssessmentSnapshot
import com.example.postopeprom.domain.ReminderDndAligner

/** 활성(잠금) Study ID 기준으로 다음 PROM 알람 한 건만 예약합니다. */
class PatientReminderSynchronizer(context: Context) {
    private val appContext = context.applicationContext
    private val db = DatabaseProvider.get(appContext)
    private val repository = PostOpRepository(db)
    private val scheduler = NotificationScheduler(appContext)

    suspend fun syncLockedPatient(): Boolean {
        val studyId = repository.getLockedStudyId()?.takeIf { it.isNotBlank() } ?: return false
        syncForStudy(studyId)
        return true
    }

    suspend fun syncForStudy(studyId: String) {
        val now = System.currentTimeMillis()
        val patient = repository.getPatient(studyId)
        if (patient?.isPreopOnly == true) return
        if (patient == null || patient.surgeryEndTimeEpochMs <= 0L) {
            val cancelHours = (
                repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS
                ).distinct()
            scheduler.cancelAllRemindersForStudy(studyId, cancelHours)
            return
        }
        val staleHours = repository.listTargetHoursForStudy(studyId)
            .filter { it !in AppConstants.TARGET_HOURS.toSet() }
        if (staleHours.isNotEmpty()) {
            scheduler.cancelAllRemindersForStudy(studyId, staleHours)
        }
        repository.syncAssessmentScheduleForStudy(studyId, patient.surgeryEndTimeEpochMs)
        val cancelHours = (repository.listTargetHoursForStudy(studyId) + AppConstants.TARGET_HOURS).distinct()
        scheduler.cancelAllRemindersForStudy(studyId, cancelHours)

        val allRows = db.assessmentDao().listAssessmentsForStudy(studyId)
        if (allRows.isEmpty() || allRows.all { it.patientFinalized }) return

        val nextPending = findNextPendingAssessment(studyId, now)
        val writable = pickWritableAssessment(studyId, now)
        val target = writable ?: nextPending ?: return

        if (db.patientReminderSlotDao().get(studyId, target.targetHour)?.reminderEnabled == false) {
            return
        }

        val optionCount = AppConstants.reminderOptionCount(target.targetHour).coerceAtLeast(1)
        val slot = repository.getReminderSlotIndex(studyId, target.targetHour)
            .coerceIn(0, optionCount - 1)
        val first = AppConstants.reminderOptionTriggerEpochMs(
            target.plannedTimeEpochMs,
            target.targetHour,
            slot
        )
        val windowEnd = AppConstants.windowEndInclusiveEpochMs(
            target.plannedTimeEpochMs,
            target.targetHour
        )

        val nextTrigger = when {
            first > now -> first
            now <= windowEnd && !target.patientFinalized ->
                AppConstants.nextRepeatReminderEpochMs(first, now, windowEnd)
            else -> null
        }

        if (nextTrigger != null) {
            val optionIndex = if (first > now) {
                slot
            } else {
                NotificationScheduler.REPEAT_CHAIN_OPTION_INDEX
            }
            val trigger = effectiveTriggerEpochMs(nextTrigger, now, windowEnd)
                ?.let { dndAdjustedTrigger(it, patient, windowEnd) }
            if (trigger != null) {
                scheduler.scheduleAssessmentReminderAt(
                    studyId = studyId,
                    targetHour = target.targetHour,
                    optionIndex = optionIndex,
                    triggerAtEpochMs = trigger
                )
            }
        }

        val finalReminder = AppConstants.finalReminderEpochMs(
            target.plannedTimeEpochMs,
            target.targetHour
        )
        if (finalReminder > now && !target.patientFinalized) {
            val trigger = effectiveTriggerEpochMs(finalReminder, now, windowEnd) ?: finalReminder
            val inDnd = patient?.isDndEnabled == true &&
                ReminderDndAligner.isInDndAt(
                    trigger,
                    patient.dndStartMinuteOfDay,
                    patient.dndEndMinuteOfDay
                )
            if (!inDnd) {
                scheduler.scheduleAssessmentReminderAt(
                    studyId = studyId,
                    targetHour = target.targetHour,
                    optionIndex = NotificationScheduler.FINAL_REMINDER_OPTION_INDEX,
                    triggerAtEpochMs = trigger
                )
            }
        }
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
        return if (resumeAt <= windowEnd) resumeAt else null
    }

    /** 과거 시각으로 잡힌 알람은 즉시 울리지 않는 기기가 있어, 창 안이면 몇 초 뒤로 당깁니다. */
    private fun effectiveTriggerEpochMs(
        requested: Long,
        now: Long,
        windowEnd: Long
    ): Long? {
        if (now > windowEnd) return null
        if (requested > now) return requested
        return (now + MIN_SCHEDULE_LEAD_MS).coerceAtMost(windowEnd)
    }

    companion object {
        private const val MIN_SCHEDULE_LEAD_MS = 3_000L
    }

    private suspend fun pickWritableAssessment(studyId: String, now: Long): AssessmentEntity? {
        val rows = db.assessmentDao().listAssessmentsForStudy(studyId)
        val picked = AssessmentProgression.pickWritable(rows.map { it.toSnapshot() }, now)
            ?: return null
        return rows.firstOrNull { it.targetHour == picked.targetHour }
    }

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
}
