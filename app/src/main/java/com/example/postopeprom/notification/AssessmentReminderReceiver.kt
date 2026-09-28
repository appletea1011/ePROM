package com.example.postopeprom.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.postopeprom.data.PostOpRepository
import com.example.postopeprom.data.local.DatabaseProvider
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.ReminderFireDecision
import com.example.postopeprom.domain.ReminderFireGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AssessmentReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val studyId = intent.getStringExtra(EXTRA_STUDY_ID) ?: return
        val targetHour = intent.getIntExtra(EXTRA_TARGET_HOUR, -1)
        val optionIndex = intent.getIntExtra(EXTRA_OPTION_INDEX, 0)
        val scheduledAt = intent.getLongExtra(EXTRA_TRIGGER_AT, -1L)
        if (targetHour <= 0) return

        val wakeLock = ReminderDelivery.acquireWakeLock(context.applicationContext)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleReminder(context.applicationContext, studyId, targetHour, optionIndex, scheduledAt)
            } finally {
                ReminderDelivery.releaseWakeLock(wakeLock)
                pendingResult.finish()
            }
        }
    }

    internal suspend fun handleReminder(
        appContext: Context,
        studyId: String,
        targetHour: Int,
        optionIndex: Int,
        scheduledAtEpochMs: Long,
        db: AppDatabase = DatabaseProvider.get(appContext),
        nowMs: Long = System.currentTimeMillis()
    ) {
        val repository = PostOpRepository(db)
        val lockedId = repository.getLockedStudyId()
        if (lockedId != studyId) return

        if (optionIndex == NotificationScheduler.SESSION_EXPIRED_OPTION_INDEX) {
            PatientReminderSynchronizer(appContext, db) { nowMs }.syncForStudy(studyId)
            return
        }

        val assessment = db.assessmentDao().getByStudyAndHour(studyId, targetHour) ?: return
        // 이 시점 설문을 제출(확정)했으면 소리·반복을 모두 멈춥니다.
        if (assessment.patientFinalized) return

        val firedAt = nowMs
        if (optionIndex == NotificationScheduler.WINDOW_EXPIRED_OPTION_INDEX) {
            repository.logNotificationEvent(
                assessment.assessmentId, scheduledAtEpochMs, firedAt,
                NotificationJobEntity.STATUS_DROPPED_EXPIRED
            )
            PatientReminderSynchronizer(appContext).syncForStudy(studyId)
            return
        }
        val windowEnd = AppConstants.windowEndInclusiveEpochMs(
            assessment.plannedTimeEpochMs,
            assessment.targetHour
        )

        // 방해금지 시간 게이트: 발화 시점 기준으로 소리를 억제하고, 창 안이면 종료 시각으로 재예약.
        val patient = db.patientDao().getByStudyId(studyId)
        val scheduledAt = if (scheduledAtEpochMs > 0L) scheduledAtEpochMs else firedAt
        when (val decision = ReminderFireGate.decide(
            firedAtEpochMs = firedAt,
            windowEndInclusiveEpochMs = windowEnd,
            isDndEnabled = patient?.isDndEnabled == true,
            dndStartMinuteOfDay = patient?.dndStartMinuteOfDay ?: 0,
            dndEndMinuteOfDay = patient?.dndEndMinuteOfDay ?: 0,
            resumeAfterDnd = optionIndex != NotificationScheduler.FINAL_REMINDER_OPTION_INDEX
        )) {
            ReminderFireDecision.DropExpired -> {
                repository.logNotificationEvent(
                    assessment.assessmentId, scheduledAt, firedAt,
                    NotificationJobEntity.STATUS_DROPPED_EXPIRED
                )
                PatientReminderSynchronizer(appContext).syncForStudy(studyId)
                return
            }
            ReminderFireDecision.SuppressDrop -> {
                repository.logNotificationEvent(
                    assessment.assessmentId, scheduledAt, firedAt,
                    NotificationJobEntity.STATUS_SUPPRESSED_DROPPED
                )
                return
            }
            is ReminderFireDecision.SuppressAndResume -> {
                repository.logNotificationEvent(
                    assessment.assessmentId, scheduledAt, firedAt,
                    NotificationJobEntity.STATUS_SUPPRESSED_BY_DND
                )
                val scheduled = NotificationScheduler(appContext).scheduleAssessmentReminderAt(
                    studyId = studyId,
                    targetHour = targetHour,
                    optionIndex = optionIndex,
                    triggerAtEpochMs = decision.resumeAtEpochMs
                )
                if (!scheduled) repository.logExactAlarmUnavailable(assessment.assessmentId, decision.resumeAtEpochMs)
                return
            }
            ReminderFireDecision.Show -> Unit
        }

        when (ReminderDelivery.showAlarm(appContext, studyId, targetHour, optionIndex, firedAt)) {
            AlarmPresentation.Shown -> repository.logNotificationEvent(
                assessment.assessmentId, scheduledAt, firedAt,
                NotificationJobEntity.STATUS_SHOWN
            )
            AlarmPresentation.Failed -> repository.logNotificationEvent(
                assessment.assessmentId, scheduledAt, firedAt,
                NotificationJobEntity.STATUS_DELIVERY_FAILED
            )
            AlarmPresentation.SkippedDuplicate -> Unit
        }

        if (optionIndex == NotificationScheduler.FINAL_REMINDER_OPTION_INDEX) return

        // 제출될 때까지 30분마다 반복. 입력 가능 시간이 끝나면 더 이상 예약하지 않습니다.

        val nextRepeat = AppConstants.nextChainedRepeatEpochMs(
            lastFiredEpochMs = firedAt,
            windowEndInclusiveEpochMs = windowEnd,
            intervalMinutes = AppConstants.REMINDER_INTERVAL_MINUTES
        ) ?: return

        val chainTrigger = (nextRepeat).let { t ->
            if (t <= firedAt) firedAt + AppConstants.REMINDER_INTERVAL_MINUTES * 60_000L else t
        }
        val scheduled = NotificationScheduler(appContext).scheduleAssessmentReminderAt(
            studyId = studyId,
            targetHour = targetHour,
            optionIndex = NotificationScheduler.REPEAT_CHAIN_OPTION_INDEX,
            triggerAtEpochMs = chainTrigger
        )
        if (!scheduled) repository.logExactAlarmUnavailable(assessment.assessmentId, chainTrigger)
    }

    companion object {
        const val EXTRA_STUDY_ID = "extra_study_id"
        const val EXTRA_TARGET_HOUR = "extra_target_hour"
        const val EXTRA_OPTION_INDEX = "extra_option_index"
        const val EXTRA_TRIGGER_AT = "extra_trigger_at"
        const val CHANNEL_ID = "eprom_reminders"
    }
}
