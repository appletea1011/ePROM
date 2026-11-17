package com.example.postopeprom.data

import androidx.room.withTransaction
import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.AppSessionEntity
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.IssuedStudyIdEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PatientReminderSlotEntity
import com.example.postopeprom.data.local.entity.StudyIdHistoryEntity
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity
import com.example.postopeprom.data.local.entity.NotificationPreferencesEntity
import com.example.postopeprom.data.export.AnalysisSideDatasets
import com.example.postopeprom.data.export.ExportRow
import com.example.postopeprom.data.export.ExportSchema
import com.example.postopeprom.data.export.ExportStatus
import com.example.postopeprom.domain.AdminPin
import com.example.postopeprom.domain.DndChangeEpisodes
import com.example.postopeprom.domain.DischargeDayQorRescue
import com.example.postopeprom.domain.ExportInclusion
import com.example.postopeprom.domain.FinalAssessmentWindow
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.OutpatientUsabilityAnswers
import com.example.postopeprom.domain.OutpatientStudyIdRules
import com.example.postopeprom.domain.OutpatientVisitRules
import com.example.postopeprom.domain.PainControlSatisfaction
import com.example.postopeprom.domain.PromFinalization
import com.example.postopeprom.domain.DigitalSelfEfficacy
import com.example.postopeprom.domain.Qor15Scoring
import com.example.postopeprom.domain.QorMakeup
import com.example.postopeprom.domain.TimepointEvaluator
import com.example.postopeprom.domain.SexCode
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.data.local.entity.FollowUpEventEntity
import com.example.postopeprom.data.local.entity.RoutineVisitEntity
import com.example.postopeprom.data.local.entity.TechnicalEventEntity
import com.example.postopeprom.data.local.entity.UnscheduledSupportEntity
import com.example.postopeprom.domain.ActivationFailureReason
import com.example.postopeprom.domain.AssessmentSubmissionGuard
import com.example.postopeprom.domain.DndPolicyChangeEvent
import com.example.postopeprom.domain.DndPolicyHistory
import com.example.postopeprom.domain.DndPolicySnapshot
import com.example.postopeprom.domain.DndUnalertedOpportunity
import com.example.postopeprom.domain.FollowUpEndRules
import com.example.postopeprom.domain.FollowUpEndStatus
import com.example.postopeprom.domain.FollowUpInitiator
import com.example.postopeprom.domain.NotificationLifecycleType
import com.example.postopeprom.domain.PatientExperienceAdminContext
import com.example.postopeprom.domain.PatientExperienceCompletionStatus
import com.example.postopeprom.domain.PatientExperienceExtra
import com.example.postopeprom.domain.OnboardingAssistance
import com.example.postopeprom.domain.QuestionnaireTelemetryState
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.StudyIds
import com.example.postopeprom.domain.WardIdentity
import com.example.postopeprom.domain.StudyProtocol
import com.example.postopeprom.domain.T0ActivationRules
import com.example.postopeprom.domain.T0ActivationStatus
import com.example.postopeprom.domain.OnboardingAssistanceLevel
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
    val preopSubmittedAtEpochMs: Long,
    val onboardingAssistanceLevel: Int? = null,
    /** 수술전 설명·설문을 다른 태블릿에서 마침. 도움 수준도 그 태블릿에 있습니다(2026-10-06). */
    val preopOnOtherDevice: Boolean = false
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
    /** 이 태블릿 병동 기록과 Study ID·등록번호가 맞지 않습니다. 연구진이 확인하면 다시 시작합니다. */
    data class NeedsConfirmation(val message: String) : StartOutpatientVisitResult()
}

sealed class ActivationResult {
    data object Ok : ActivationResult()
    data class Failed(val message: String) : ActivationResult()
}

sealed class StudyDiscontinuationOutcome {
    data object Completed : StudyDiscontinuationOutcome()
    data object ObservationFinished : StudyDiscontinuationOutcome()
    data object PatientNotFound : StudyDiscontinuationOutcome()
    data class RescueNotSaved(val message: String) : StudyDiscontinuationOutcome()
}

data class AnalysisExportSnapshot(
    val rows: List<ExportRow>,
    val outpatientVisits: List<OutpatientQorVisitEntity>,
    val deviceLabel: String,
    val side: AnalysisSideDatasets
)

private class DiscontinueRolledBack : RuntimeException()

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
        db.withTransaction {
            val dup = db.patientDao().findPostopByRegistrationNumber(reg)
            if (dup != null && dup.studyId != sid) {
                throw DuplicateRegistrationException(dup.studyId)
            }
            val existing = db.patientDao().getByStudyId(sid)
            val studyName = StudyIds.parse(sid)?.study
            val initialEnabled = existing?.dndInitialEnabled ?: isDndEnabled
            val initialStart = existing?.dndInitialStartMinuteOfDay ?: dndStartMinuteOfDay
            val initialEnd = existing?.dndInitialEndMinuteOfDay ?: dndEndMinuteOfDay
            val initialAt = existing?.dndInitialRecordedDatetimeEpochMs ?: nowMs
            db.patientDao().upsert(
                (existing ?: PatientEntity(
                    studyId = sid,
                    patientRegistrationNumber = reg,
                    surgeryEndTimeEpochMs = 0L,
                    groupName = studyName ?: "A",
                    createdAtEpochMs = nowMs
                )).copy(
                    patientRegistrationNumber = reg,
                    surgeryEndTimeEpochMs = existing?.surgeryEndTimeEpochMs ?: 0L,
                    groupName = existing?.groupName?.takeIf { it.isNotBlank() && it != "A" }
                        ?: studyName
                        ?: "A",
                    createdAtEpochMs = existing?.createdAtEpochMs ?: nowMs,
                    isDndEnabled = isDndEnabled,
                    dndStartMinuteOfDay = dndStartMinuteOfDay,
                    dndEndMinuteOfDay = dndEndMinuteOfDay,
                    isPreopOnly = false,
                    staffNote = existing?.staffNote.orEmpty(),
                    isWithdrawn = existing?.isWithdrawn ?: false,
                    dndInitialEnabled = initialEnabled,
                    dndInitialStartMinuteOfDay = initialStart,
                    dndInitialEndMinuteOfDay = initialEnd,
                    dndInitialRecordedDatetimeEpochMs = initialAt
                )
            )
            db.patientDao().insertIssuedStudyId(IssuedStudyIdEntity(studyId = sid, issuedAtEpochMs = nowMs))
            if (existing == null) {
                db.sessionDao().insertPolicyHistory(
                    NotificationPolicyHistoryEntity(
                        historyId = UUID.randomUUID().toString(),
                        changedAtEpochMs = nowMs,
                        changedBy = "enrollment",
                        prevDndStartMinuteOfDay = null,
                        prevDndEndMinuteOfDay = null,
                        newDndStartMinuteOfDay = dndStartMinuteOfDay,
                        newDndEndMinuteOfDay = dndEndMinuteOfDay,
                        reason = "initial",
                        studyId = sid,
                        prevDndEnabled = null,
                        newDndEnabled = isDndEnabled,
                        eventKind = "initial"
                    )
                )
            }
            ensurePreopBaselineAssessment(sid, nowMs)
        }
    }

    /**
     * 다음 번호 제안. 이 태블릿에서 쓴 가장 큰 번호 + 1(2026-11-16). 환자 자료를 지워도 쓴 번호 기록은 남아 이어집니다.
     * 제안만 하고 등록을 막지는 않습니다. 다른 ID로 바꾼 옛 ID도 직접 고르면 다시 쓸 수 있습니다(2026-10-06).
     * 가장 큰 번호가 끝이면 지금 비어 있는 가장 작은 번호를 제안합니다.
     */
    suspend fun nextSerialForStudy(studyName: String): Int {
        fun serials(ids: List<String>) = ids
            .mapNotNull { StudyIds.parse(it) }
            .filter { it.study.equals(studyName.trim(), ignoreCase = true) }
            .map { it.serial }
            .toSet()
        val present = serials(db.patientDao().listAll().map { it.studyId })
        val issued = serials(db.patientDao().listIssuedStudyIds()) + present
        val next = (issued.maxOrNull() ?: (StudyIds.SERIAL_MIN - 1)) + 1
        if (next <= StudyIds.SERIAL_MAX) return next
        return (StudyIds.SERIAL_MIN..StudyIds.SERIAL_MAX).firstOrNull { it !in present }
            ?: StudyIds.SERIAL_MIN
    }

    /**
     * 현재 빌드의 [AppConstants.TARGET_HOURS]·[AppConstants.targetOffsetMillis]에 맞게
     * 평가 일정·알람 슬롯을 재구성합니다. 릴리스→디버그 전환 등으로 DB에 남은
     * 구 시점(예: 2·6·12시간)과 잘못된 planned_time을 정리합니다.
     */
    suspend fun syncAssessmentScheduleForStudy(
        studyId: String,
        surgeryEndEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ScheduleSyncResult = db.withTransaction {
        // 백그라운드 동기화와 환자 제출이 겹쳐도 일정 행을 반쯤 고친 채 남기지 않습니다.
        syncAssessmentScheduleInTransaction(studyId, surgeryEndEpochMs, nowEpochMs)
    }

    private suspend fun syncAssessmentScheduleInTransaction(
        studyId: String,
        surgeryEndEpochMs: Long,
        nowEpochMs: Long
    ): ScheduleSyncResult {
        val patient = db.patientDao().getByStudyId(studyId)
        if (patient?.isPreopOnly == true) return ScheduleSyncResult()
        if (!T0ActivationRules.mayCreatePostoperativeSchedule(
                patient?.t0ActivationStatus,
                surgeryEndEpochMs
            )
        ) {
            return ScheduleSyncResult()
        }

        val existing = db.assessmentDao().listAssessmentsForStudy(studyId)
        // 72h를 받지 못한 환자만 80h 보충 행을 둡니다(2026-11-17). 이미 있는 행은 제출·초안이 있으면 그대로 둡니다.
        val conditionalHours = AppConstants.CONDITIONAL_MAKEUP_HOURS.filter { hour ->
            val row = existing.firstOrNull { it.targetHour == hour }
            if (row != null) {
                val hasResponse = db.promResponseDao().getByAssessmentId(row.assessmentId) != null
                !QorMakeup.conditionalRowObsolete(row, existing, hasResponse)
            } else {
                QorMakeup.conditionalRowDue(hour, existing, surgeryEndEpochMs, nowEpochMs, patient?.isWithdrawn == true)
            }
        }
        val programHours = AppConstants.TARGET_HOURS + conditionalHours.sorted()
        val programSet = programHours.toSet()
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
     * 활성화 뒤 T0 수정. 저장된 T0의 첫 입력 창이 열리기 전까지(2026-09-29), 또는 활성화 후 30분 안이면서
     * 환자 수술후 기록이 없을 때(2026-10-06) 받고, 전달 때와 같은 범위 규칙을 씁니다.
     * 이전·새 값을 [SurgeryEndHistoryEntity]에 남깁니다.
     * 환자 행·이력·일정은 한 트랜잭션입니다.
     */
    suspend fun updateSurgeryEndForStudy(
        studyId: String,
        newSurgeryEndEpochMs: Long,
        nowMs: Long
    ): ActivationResult = db.withTransaction {
        val patient = db.patientDao().getByStudyId(studyId)
            ?: return@withTransaction ActivationResult.Failed("환자를 찾을 수 없습니다.")
        if (patient.isWithdrawn) {
            return@withTransaction ActivationResult.Failed("연구 중단된 환자는 수술 종료 시각을 고칠 수 없습니다.")
        }
        if (patient.surgeryEndTimeEpochMs == newSurgeryEndEpochMs) {
            return@withTransaction ActivationResult.Ok
        }
        if (T0ActivationRules.mayCreatePostoperativeSchedule(
                patient.t0ActivationStatus,
                patient.surgeryEndTimeEpochMs
            )
        ) {
            T0ActivationRules.surgeryEndChangeLockedProblem(
                patient.surgeryEndTimeEpochMs,
                patient.t0ActivationDatetimeEpochMs,
                hasPostoperativePatientRecord(studyId),
                nowMs
            )?.let {
                return@withTransaction ActivationResult.Failed(it)
            }
        }
        T0ActivationRules.timingProblem(newSurgeryEndEpochMs, nowMs)?.let {
            return@withTransaction ActivationResult.Failed(it)
        }
        db.patientDao().upsert(patient.copy(surgeryEndTimeEpochMs = newSurgeryEndEpochMs))
        db.patientDao().insertSurgeryEndChange(
            SurgeryEndHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                studyId = studyId,
                changedAtEpochMs = nowMs,
                previousSurgeryEndEpochMs = patient.surgeryEndTimeEpochMs,
                newSurgeryEndEpochMs = newSurgeryEndEpochMs
            )
        )
        // 활성화 후 30분 유예 중에는 첫 창이 열려 알람이 이미 울렸을 수 있습니다.
        // 응답 기록이 없으니 알람 시각 선택 잠금을 풀어 새 창 기준으로 다시 계산합니다.
        // 화면이 뜨기만 한 빈 초안도 지워, 새 창에서 연 시각·작성 시간이 옛 창부터 세지지 않게 합니다.
        for (hour in AppConstants.TARGET_HOURS) {
            val slot = db.patientReminderSlotDao().get(studyId, hour)
            if (slot != null && slot.selectionLocked) {
                db.patientReminderSlotDao().upsert(slot.copy(selectionLocked = false))
            }
            val assessmentId = db.assessmentDao().getByStudyAndHour(studyId, hour)?.assessmentId ?: continue
            val draft = db.promResponseDao().getByAssessmentId(assessmentId)
            if (draft != null && !draft.hasAnyAnswer()) {
                db.promResponseDao().deleteByAssessmentId(assessmentId)
            }
        }
        if (T0ActivationRules.mayCreatePostoperativeSchedule(
                patient.t0ActivationStatus,
                newSurgeryEndEpochMs
            )
        ) {
            syncAssessmentScheduleForStudy(studyId, newSurgeryEndEpochMs)
        }
        ActivationResult.Ok
    }

    /**
     * 환자가 수술후 시점에 남긴 기록(답이 하나라도 있는 초안, 제출, 거부·결측 사유)이 있는지. 수술전 baseline은 뺍니다.
     * 설문 화면이 뜨기만 해도 생기는 빈 초안(열린 시각만)은 기록으로 보지 않습니다.
     */
    suspend fun hasPostoperativePatientRecord(studyId: String): Boolean =
        db.assessmentDao().listAssessmentsForStudy(studyId).any { a ->
            a.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR && (
                AssessmentSubmissionGuard.isProtected(a, hasPromResponse = false) ||
                    !a.missingReason.isNullOrBlank() ||
                    db.promResponseDao().getByAssessmentId(a.assessmentId)?.hasAnyAnswer() == true
                )
        }

    /** satisfaction_score는 기본값이 0이라 답으로 세지 않습니다. */
    private fun PromResponseEntity.hasAnyAnswer(): Boolean =
        !isDraft ||
            vomitingAnswered ||
            bowelGasAnswered ||
            !freeText.isNullOrBlank() ||
            !deviceUseFrequency.isNullOrBlank() ||
            listOf(
                painRestNrs, painMovementNrs, nauseaScore, vomitingCount, dizzinessScore, sedationScore,
                qor15Breathing, qor15Eating, qor15Resting, qor15Sleeping, qor15Hygiene,
                qor15Communication, qor15Support, qor15Work, qor15EmotionControl, qor15Happiness,
                qor15ModeratePain, qor15SeverePain, qor15NauseaVomiting, qor15Anxiety, qor15Sadness
            ).any { it != null }

    /**
     * 활성화된 환자의 Study ID(연구 이름 포함)를 바꿉니다(2026-10-01 연구자 결정).
     * T0 수정과 같이 첫 설문 창이 열리기 전까지만 받고, 중단 환자는 받지 않습니다.
     * 시점 ID(`<study_id>-<hour>`)와 이 ID를 쓰는 모든 표를 한 트랜잭션으로 옮기고 이전·새 값을 기록합니다.
     * 알람은 호출 측이 옛 ID로 취소하고 새 ID로 다시 예약합니다.
     */
    suspend fun changeStudyId(oldStudyId: String, newStudyId: String, nowMs: Long): ActivationResult {
        val oldId = oldStudyId.trim()
        val newId = newStudyId.trim()
        val parts = StudyIds.parse(newId)
            ?: return ActivationResult.Failed("Study ID 형식을 확인해 주세요.")
        if (oldId == newId) return ActivationResult.Ok
        return db.withTransaction {
            val patient = db.patientDao().getByStudyId(oldId)
                ?: return@withTransaction ActivationResult.Failed("환자를 찾을 수 없습니다.")
            if (patient.isWithdrawn) {
                return@withTransaction ActivationResult.Failed("연구 중단된 환자는 Study ID를 고칠 수 없습니다.")
            }
            if (T0ActivationRules.mayCreatePostoperativeSchedule(
                    patient.t0ActivationStatus,
                    patient.surgeryEndTimeEpochMs
                )
            ) {
                T0ActivationRules.changeLockedProblem(patient.surgeryEndTimeEpochMs, nowMs, "Study ID를")?.let {
                    return@withTransaction ActivationResult.Failed(it)
                }
            }
            if (db.patientDao().getByStudyId(newId) != null) {
                return@withTransaction ActivationResult.Failed("$newId 는 이미 다른 환자가 쓰고 있습니다.")
            }
            val newGroup = parts.study
            val sql = db.openHelper.writableDatabase
            // 부모(patients·assessments) 키를 바꾸는 동안 외래키 검사는 커밋 때 한 번만 합니다.
            sql.execSQL("PRAGMA defer_foreign_keys = ON")
            val prefixLen = oldId.length + 1
            val oldPrefix = "$oldId-"
            val ownAssessments = "SELECT assessment_id FROM assessments WHERE study_id = ?"
            fun renamedId(column: String) =
                "CASE WHEN substr($column, 1, $prefixLen) = ? THEN ? || substr($column, $prefixLen) ELSE $column END"
            sql.execSQL(
                "UPDATE prom_responses SET assessment_id = ${renamedId("assessment_id")} " +
                    "WHERE assessment_id IN ($ownAssessments)",
                arrayOf(oldPrefix, newId, oldId)
            )
            sql.execSQL(
                "UPDATE notification_jobs SET study_id = ?, assessment_id = ${renamedId("assessment_id")} " +
                    "WHERE study_id = ? OR assessment_id IN ($ownAssessments)",
                arrayOf(newId, oldPrefix, newId, oldId, oldId)
            )
            for (table in listOf("follow_up_events", "unscheduled_support_events", "technical_events")) {
                sql.execSQL(
                    "UPDATE $table SET study_id = ?, " +
                        "affected_assessment_id = ${renamedId("affected_assessment_id")} WHERE study_id = ?",
                    arrayOf(newId, oldPrefix, newId, oldId)
                )
            }
            sql.execSQL(
                "UPDATE assessments SET study_id = ?, assessment_id = ${renamedId("assessment_id")} WHERE study_id = ?",
                arrayOf(newId, oldPrefix, newId, oldId)
            )
            for (table in listOf(
                "patient_reminder_slots",
                "notification_policy_history",
                "routine_visits",
                "surgery_end_history",
                "study_id_history"
            )) {
                sql.execSQL("UPDATE $table SET study_id = ? WHERE study_id = ?", arrayOf(newId, oldId))
            }
            sql.execSQL(
                "UPDATE patients SET study_id = ?, group_name = ? WHERE study_id = ?",
                arrayOf(newId, newGroup, oldId)
            )
            sql.execSQL(
                "UPDATE app_session SET locked_study_id = ? WHERE locked_study_id = ?",
                arrayOf(newId, oldId)
            )
            db.patientDao().insertStudyIdChange(
                StudyIdHistoryEntity(
                    historyId = UUID.randomUUID().toString(),
                    studyId = newId,
                    changedAtEpochMs = nowMs,
                    previousStudyId = oldId,
                    newStudyId = newId,
                    previousGroupName = patient.groupName,
                    newGroupName = newGroup
                )
            )
            db.patientDao().insertIssuedStudyId(IssuedStudyIdEntity(studyId = newId, issuedAtEpochMs = nowMs))
            ActivationResult.Ok
        }
    }

    suspend fun recordOnboarding(
        studyId: String,
        level: Int,
        nowMs: Long
    ): ActivationResult {
        OnboardingAssistance.validate(level)?.let {
            return ActivationResult.Failed(it)
        }
        return db.withTransaction {
            val patient = db.patientDao().getByStudyId(studyId)
                ?: return@withTransaction ActivationResult.Failed("환자를 찾을 수 없습니다.")
            if (patient.t0ActivationStatus == T0ActivationStatus.NotActivated.code &&
                patient.onboardingAssistanceLevel != null &&
                patient.onboardingAssistanceLevel != level
            ) {
                return@withTransaction ActivationResult.Failed("활성화하지 않음이 확정된 환자는 도움 수준을 바꿀 수 없습니다.")
            }
            val recorded = patient.copy(
                onboardingAssistanceLevel = level,
                onboardingRecordedDatetimeEpochMs = patient.onboardingRecordedDatetimeEpochMs ?: nowMs
            )
            // 수준 4는 드랍을 거치지 않고 바로 「활성화하지 않음 · 온보딩 후 독립 사용 불가」로 기록합니다(2026-09-30).
            val autoDrop = OnboardingAssistanceLevel.blocksActivation(level) &&
                patient.t0ActivationStatus != T0ActivationStatus.Activated.code
            db.patientDao().upsert(
                if (autoDrop) {
                    recorded.copy(
                        t0ActivationStatus = T0ActivationStatus.NotActivated.code,
                        t0ActivationDatetimeEpochMs = patient.t0ActivationDatetimeEpochMs ?: nowMs,
                        activationScreenFailure = true,
                        activationFailureReason = ActivationFailureReason.UnableIndependentUse.code,
                        activationFailureOtherText = null
                    )
                } else {
                    recorded
                }
            )
            ActivationResult.Ok
        }
    }

    suspend fun recordSelfEfficacy(studyId: String, score: Int, nowMs: Long) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        db.patientDao().upsert(
            patient.copy(
                digitalSelfEfficacy1to5 = score,
                selfEfficacyRecordedDatetimeEpochMs = patient.selfEfficacyRecordedDatetimeEpochMs ?: nowMs
            )
        )
    }

    suspend fun recordDischargeDatetime(studyId: String, dischargeEpochMs: Long): ActivationResult {
        if (dischargeEpochMs <= 0L) return ActivationResult.Failed("퇴원 시각을 확인해 주세요.")
        val patient = db.patientDao().getByStudyId(studyId)
            ?: return ActivationResult.Failed("환자를 찾을 수 없습니다.")
        db.patientDao().upsert(patient.copy(dischargeDatetimeEpochMs = dischargeEpochMs))
        return ActivationResult.Ok
    }

    suspend fun recordPatientExperience(
        studyId: String,
        comment: String?,
        completionStatus: PatientExperienceCompletionStatus,
        noncompletionReason: String?,
        adminContext: PatientExperienceAdminContext,
        nowMs: Long
    ): ActivationResult = db.withTransaction {
        val patient = db.patientDao().getByStudyId(studyId)
            ?: return@withTransaction ActivationResult.Failed("환자를 찾을 수 없습니다.")
        db.patientDao().upsert(
            patient.copy(
                patientExperienceComment = comment?.trim()?.takeIf { it.isNotEmpty() },
                patientExperienceCompletionStatus = completionStatus.code,
                patientExperienceNoncompletionReason = if (
                    completionStatus == PatientExperienceCompletionStatus.NotCompleted
                ) {
                    noncompletionReason?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                },
                patientExperienceAdminContext = adminContext.code,
                patientExperienceInstrumentVersion = PatientExperienceExtra.INSTRUMENT_VERSION,
                patientExperienceAdministeredAtEpochMs =
                    patient.patientExperienceAdministeredAtEpochMs ?: nowMs
            )
        )
        ActivationResult.Ok
    }

    suspend fun activatePostoperative(
        studyId: String,
        surgeryEndEpochMs: Long,
        decisionEpochMs: Long
    ): ActivationResult {
        val patient = db.patientDao().getByStudyId(studyId)
            ?: return ActivationResult.Failed("환자를 찾을 수 없습니다.")
        if (patient.t0ActivationStatus == T0ActivationStatus.NotActivated.code) {
            return ActivationResult.Failed("활성화하지 않기로 확정된 대상입니다.")
        }
        if (patient.t0ActivationStatus == T0ActivationStatus.OtherDevice.code) {
            return ActivationResult.Failed("다른 태블릿에서 진행하기로 기록한 환자입니다.")
        }
        T0ActivationRules.validateActivate(
            surgeryEndEpochMs,
            patient.onboardingAssistanceLevel,
            nowEpochMs = decisionEpochMs
        )?.let {
            return ActivationResult.Failed(it)
        }
        // 다른 태블릿에서 설명한 환자는 도움 수준도 그 태블릿에 있어 여기서는 받지 않습니다(2026-10-06).
        if (patient.onboardingAssistanceLevel == null && !isPreopOnOtherDevice(studyId)) {
            return ActivationResult.Failed("활성화 전에 온보딩을 입력해 주세요.")
        }
        // 일정 생성이 실패하면 활성화도 남기지 않아야 대기 목록에서 사라지지 않습니다.
        db.withTransaction {
            db.patientDao().upsert(
                patient.copy(
                    surgeryEndTimeEpochMs = surgeryEndEpochMs,
                    t0ActivationStatus = T0ActivationStatus.Activated.code,
                    t0ActivationDatetimeEpochMs = patient.t0ActivationDatetimeEpochMs ?: decisionEpochMs,
                    activationScreenFailure = false,
                    activationFailureReason = null,
                    activationFailureOtherText = null
                )
            )
            syncAssessmentScheduleForStudy(studyId, surgeryEndEpochMs)
        }
        return ActivationResult.Ok
    }

    suspend fun doNotActivatePostoperative(
        studyId: String,
        reason: ActivationFailureReason,
        otherText: String?,
        decisionEpochMs: Long
    ): ActivationResult {
        val patient = db.patientDao().getByStudyId(studyId)
            ?: return ActivationResult.Failed("환자를 찾을 수 없습니다.")
        if (patient.t0ActivationStatus == T0ActivationStatus.Activated.code) {
            return ActivationResult.Failed("이미 활성화된 대상입니다.")
        }
        T0ActivationRules.validateDoNotActivate(reason, otherText)?.let {
            return ActivationResult.Failed(it)
        }
        db.patientDao().upsert(
            patient.copy(
                t0ActivationStatus = T0ActivationStatus.NotActivated.code,
                t0ActivationDatetimeEpochMs = patient.t0ActivationDatetimeEpochMs ?: decisionEpochMs,
                activationScreenFailure = true,
                activationFailureReason = reason.code,
                activationFailureOtherText = if (reason == ActivationFailureReason.Other) {
                    otherText?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            )
        )
        return ActivationResult.Ok
    }

    private suspend fun isPreopOnOtherDevice(studyId: String): Boolean =
        db.assessmentDao().getByStudyAndHour(studyId, AppConstants.PREOP_BASELINE_TARGET_HOUR)
            ?.missingReason == MissingReason.OTHER_DEVICE.code

    /**
     * 병동 태블릿(B): 수술전 설명·설문을 다른 태블릿에서 마친 환자를 이 태블릿에 등록한 뒤 부릅니다(2026-10-06).
     * 수술전 시점은 제출로 꾸미지 않고 결측 사유 `other_device`로 남기며, 도움 수준 없이 전달 목록에 올립니다.
     */
    suspend fun markPreopDoneOnOtherDevice(
        patientRegistrationNumber: String,
        nowMs: Long
    ): ActivationResult = db.withTransaction {
        val reg = patientRegistrationNumber.trim()
        val patient = db.patientDao().findPostopByRegistrationNumber(reg)
            ?: return@withTransaction ActivationResult.Failed("먼저 이 태블릿에 환자를 등록해 주세요.")
        if (patient.isWithdrawn) {
            return@withTransaction ActivationResult.Failed("연구 중단된 환자입니다.")
        }
        if (patient.t0ActivationStatus != null || patient.surgeryEndTimeEpochMs > 0L) {
            return@withTransaction ActivationResult.Failed("이미 전달 단계를 지난 환자입니다.")
        }
        ensurePreopBaselineAssessment(patient.studyId, nowMs)
        val preop = db.assessmentDao().getByStudyAndHour(patient.studyId, AppConstants.PREOP_BASELINE_TARGET_HOUR)
            ?: return@withTransaction ActivationResult.Failed("수술전 시점을 준비하지 못했습니다.")
        if (preop.patientFinalized || db.promResponseDao().getByAssessmentId(preop.assessmentId)?.hasAnyAnswer() == true) {
            return@withTransaction ActivationResult.Failed(
                "이 태블릿에서 수술전 설문을 이미 시작했거나 제출했습니다. 그대로 이어서 진행하세요."
            )
        }
        db.promResponseDao().deleteByAssessmentId(preop.assessmentId)
        db.assessmentDao().update(preop.copy(missingReason = MissingReason.OTHER_DEVICE.code))
        ActivationResult.Ok
    }

    /**
     * 외래 태블릿(A): 전달 목록의 「드랍 · 다른 태블릿에서 진행」(2026-10-06).
     * 등록·설명·수술전 설문 자료는 그대로 두고 목록에서만 뺍니다. 활성화 실패(`not_activated`)로 세지 않습니다.
     */
    suspend fun markContinuedOnOtherDevice(studyId: String, decisionEpochMs: Long): ActivationResult =
        db.withTransaction {
            val patient = db.patientDao().getByStudyId(studyId)
                ?: return@withTransaction ActivationResult.Failed("환자를 찾을 수 없습니다.")
            if (patient.t0ActivationStatus != null || patient.surgeryEndTimeEpochMs > 0L) {
                return@withTransaction ActivationResult.Failed("이미 활성화 여부가 정해진 환자입니다.")
            }
            db.patientDao().upsert(
                patient.copy(
                    t0ActivationStatus = T0ActivationStatus.OtherDevice.code,
                    t0ActivationDatetimeEpochMs = decisionEpochMs,
                    activationScreenFailure = false,
                    activationFailureReason = null,
                    activationFailureOtherText = null
                )
            )
            ActivationResult.Ok
        }

    /** 행 전체를 다시 쓰므로 읽기와 쓰기를 묶어 최종 제출 표시를 덮지 않습니다. */
    suspend fun saveQuestionnaireTelemetry(
        assessmentId: String,
        state: QuestionnaireTelemetryState
    ) = db.withTransaction {
        val a = db.assessmentDao().getById(assessmentId) ?: return@withTransaction
        telemetryBeforeWrite?.invoke()
        db.assessmentDao().update(
            a.copy(
                questionnaireOpenDatetimeEpochMs = a.questionnaireOpenDatetimeEpochMs ?: state.openEpochMs,
                firstResponseDatetimeEpochMs = a.firstResponseDatetimeEpochMs ?: state.firstResponseEpochMs,
                elapsedCompletionDurationSec = state.elapsedCompletionDurationSec
                    ?: a.elapsedCompletionDurationSec,
                activeCompletionDurationSec = state.activeCompletionDurationSec,
                questionnaireResumeCount = state.resumeCount,
                openingToSubmissionDurationSec = state.openingToSubmissionDurationSec
                    ?: a.openingToSubmissionDurationSec
            )
        )
    }

    suspend fun recordFollowUpEvent(
        studyId: String,
        status: FollowUpEndStatus,
        eventDatetimeEpochMs: Long,
        initiator: String?,
        primaryReason: String?,
        detailReason: String?,
        isTemporary: Boolean,
        interruptionStartEpochMs: Long?,
        interruptionEndEpochMs: Long?,
        resumptionDatetimeEpochMs: Long?,
        resolved: Boolean?,
        affectedAssessmentId: String?,
        freeText: String?
    ): ActivationResult {
        FollowUpEndRules.validate(status, eventDatetimeEpochMs, detailReason)?.let {
            return ActivationResult.Failed(it)
        }
        if (db.patientDao().getByStudyId(studyId) == null) {
            return ActivationResult.Failed("환자를 찾을 수 없습니다.")
        }
        db.feasibilityEventDao().insertFollowUp(
            FollowUpEventEntity(
                eventId = UUID.randomUUID().toString(),
                studyId = studyId,
                eventDatetimeEpochMs = eventDatetimeEpochMs,
                status = status.code,
                initiator = initiator,
                primaryReason = primaryReason,
                detailReason = detailReason,
                isTemporary = isTemporary,
                interruptionStartEpochMs = interruptionStartEpochMs,
                interruptionEndEpochMs = interruptionEndEpochMs,
                resumptionDatetimeEpochMs = resumptionDatetimeEpochMs,
                resolved = resolved,
                affectedAssessmentId = affectedAssessmentId,
                freeText = freeText
            )
        )
        return ActivationResult.Ok
    }

    suspend fun recordRoutineVisit(
        studyId: String,
        visitDatetimeEpochMs: Long,
        startEpochMs: Long?,
        endEpochMs: Long?,
        durationSec: Int?,
        checklistActivities: String?
    ): ActivationResult {
        if (visitDatetimeEpochMs <= 0L) return ActivationResult.Failed("방문 시각을 입력해 주세요.")
        if (db.patientDao().getByStudyId(studyId) == null) {
            return ActivationResult.Failed("환자를 찾을 수 없습니다.")
        }
        db.feasibilityEventDao().insertVisit(
            RoutineVisitEntity(
                visitId = UUID.randomUUID().toString(),
                studyId = studyId,
                visitDatetimeEpochMs = visitDatetimeEpochMs,
                startEpochMs = startEpochMs,
                endEpochMs = endEpochMs,
                durationSec = durationSec,
                checklistActivities = checklistActivities
            )
        )
        return ActivationResult.Ok
    }

    suspend fun recordUnscheduledSupport(
        studyId: String,
        datetimeEpochMs: Long,
        durationSec: Int?,
        initiator: String,
        type: String,
        action: String?,
        resolved: Boolean?,
        affectedAssessmentId: String?,
        completedInWindowAfterRestore: Boolean?,
        promptingOccurred: Boolean,
        promptingProtocolDeviation: Boolean
    ): ActivationResult {
        if (datetimeEpochMs <= 0L) return ActivationResult.Failed("지원 시각을 입력해 주세요.")
        if (db.patientDao().getByStudyId(studyId) == null) {
            return ActivationResult.Failed("환자를 찾을 수 없습니다.")
        }
        db.feasibilityEventDao().insertSupport(
            UnscheduledSupportEntity(
                supportId = UUID.randomUUID().toString(),
                studyId = studyId,
                datetimeEpochMs = datetimeEpochMs,
                durationSec = durationSec,
                initiator = initiator,
                type = type,
                action = action,
                resolved = resolved,
                affectedAssessmentId = affectedAssessmentId,
                completedInWindowAfterRestore = completedInWindowAfterRestore,
                promptingOccurred = promptingOccurred,
                promptingProtocolDeviation = promptingProtocolDeviation
            )
        )
        return ActivationResult.Ok
    }

    suspend fun recordTechnicalEvent(
        studyId: String?,
        deviceId: String?,
        eventDatetimeEpochMs: Long,
        affectedFunction: String?,
        affectedAssessmentId: String?,
        type: String,
        resolved: Boolean?,
        restorationOrReplacement: String?,
        permanentDataLoss: Boolean,
        primaryOutcomeImpact: Boolean?,
        appVersion: String?,
        materialChange: Boolean
    ) {
        db.feasibilityEventDao().insertTechnical(
            TechnicalEventEntity(
                eventId = UUID.randomUUID().toString(),
                studyId = studyId,
                deviceId = deviceId,
                eventDatetimeEpochMs = eventDatetimeEpochMs,
                affectedFunction = affectedFunction,
                affectedAssessmentId = affectedAssessmentId,
                type = type,
                resolved = resolved,
                restorationOrReplacement = restorationOrReplacement,
                permanentDataLoss = permanentDataLoss,
                primaryOutcomeImpact = primaryOutcomeImpact,
                appVersion = appVersion,
                configurationRef = StudyProtocol.CONFIGURATION_VERSION,
                materialChange = materialChange
            )
        )
    }

    suspend fun dndTimelineForStudy(studyId: String): List<DndPolicySnapshot> {
        val patient = db.patientDao().getByStudyId(studyId)
        val initial = if (patient?.dndInitialRecordedDatetimeEpochMs != null &&
            patient.dndInitialEnabled != null &&
            patient.dndInitialStartMinuteOfDay != null &&
            patient.dndInitialEndMinuteOfDay != null
        ) {
            DndPolicySnapshot(
                enabled = patient.dndInitialEnabled,
                startMinuteOfDay = patient.dndInitialStartMinuteOfDay,
                endMinuteOfDay = patient.dndInitialEndMinuteOfDay,
                effectiveFromEpochMs = patient.dndInitialRecordedDatetimeEpochMs
            )
        } else {
            null
        }
        val changes = db.sessionDao().listPolicyHistoryForStudy(studyId)
            .filter { it.eventKind != "initial" }
            .map { row ->
                DndPolicyChangeEvent(
                    eventId = row.historyId,
                    changedDatetimeEpochMs = row.changedAtEpochMs,
                    enabled = row.newDndEnabled ?: patient?.isDndEnabled ?: true,
                    startMinuteOfDay = row.newDndStartMinuteOfDay ?: patient?.dndStartMinuteOfDay ?: 1380,
                    endMinuteOfDay = row.newDndEndMinuteOfDay ?: patient?.dndEndMinuteOfDay ?: 420,
                    previousEnabled = row.prevDndEnabled,
                    previousStartMinuteOfDay = row.prevDndStartMinuteOfDay,
                    previousEndMinuteOfDay = row.prevDndEndMinuteOfDay,
                    changeReason = row.reason,
                    changedBy = row.changedBy
                )
            }
        return DndPolicyHistory.timeline(initial, changes)
    }

    suspend fun dndUnalertedOpportunity(
        studyId: String,
        windowStart: Long,
        windowEnd: Long,
        postedOrShownCount: Int
    ): Boolean = DndUnalertedOpportunity.isTrue(
        timeline = dndTimelineForStudy(studyId),
        windowStartInclusive = windowStart,
        windowEndInclusive = windowEnd,
        postedOrShownCount = postedOrShownCount
    )

    suspend fun lockPatientSession(studyId: String, nowMs: Long) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        if (patient.isWithdrawn || isObservationFinished(studyId, nowMs)) return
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

    /** 마지막 정규 제출 또는 마지막 창 종료. 구제 응답은 정규 제출로 보지 않습니다. */
    suspend fun isObservationFinished(studyId: String, nowMs: Long): Boolean {
        val patient = getPatient(studyId) ?: return false
        val rows = db.assessmentDao().listAssessmentsForStudy(patient.studyId)
        val lastHour = AppConstants.TARGET_HOURS.maxOrNull() ?: return false
        if (rows.firstOrNull { it.targetHour == lastHour }?.patientFinalized == true) return true
        // 72h를 받지 못했으면 80h 보충 창이 끝나거나 80h를 제출할 때까지 이어집니다(2026-11-17).
        val releaseAt = observationReleaseAtEpochMs(patient, rows, nowMs) ?: return false
        return nowMs >= releaseAt
    }

    /** 연결 해제 시각. [FinalAssessmentWindow.releaseAtEpochMs] 참고. */
    suspend fun observationReleaseAtEpochMs(studyId: String, nowMs: Long): Long? {
        val patient = getPatient(studyId) ?: return null
        return observationReleaseAtEpochMs(patient, db.assessmentDao().listAssessmentsForStudy(patient.studyId), nowMs)
    }

    private fun observationReleaseAtEpochMs(
        patient: PatientEntity,
        rows: List<AssessmentEntity>,
        nowMs: Long
    ): Long? = FinalAssessmentWindow.releaseAtEpochMs(
        surgeryEndEpochMs = patient.surgeryEndTimeEpochMs,
        assessments = rows,
        nowEpochMs = nowMs,
        withdrawn = patient.isWithdrawn
    )

    /** 관찰이 끝나면 연결만 해제합니다. 연구 중단 기록은 만들지 않습니다. */
    suspend fun releasePatientLockIfObservationFinished(
        nowMs: Long,
        expectedStudyId: String? = null
    ): Boolean = db.withTransaction {
        val studyId = getLockedStudyId() ?: return@withTransaction false
        if (expectedStudyId != null && studyId != expectedStudyId) return@withTransaction false
        if (!isObservationFinished(studyId, nowMs)) {
            return@withTransaction false
        }
        clearActivePatientSession()
        true
    }

    suspend fun updatePatientDnd(
        studyId: String,
        changedBy: String,
        reason: String,
        startMinute: Int,
        endMinute: Int,
        enabled: Boolean,
        nowMs: Long
    ) = db.withTransaction {
        // 현재 값과 변경 이력이 어긋나면 full_window_dnd_no_alert 계산이 틀어집니다.
        val patient = db.patientDao().getByStudyId(studyId) ?: return@withTransaction
        db.patientDao().upsert(
            patient.copy(
                isDndEnabled = enabled,
                dndStartMinuteOfDay = startMinute,
                dndEndMinuteOfDay = endMinute
            )
        )
        db.sessionDao().insertPolicyHistory(
            NotificationPolicyHistoryEntity(
                historyId = UUID.randomUUID().toString(),
                changedAtEpochMs = nowMs,
                changedBy = changedBy,
                prevDndStartMinuteOfDay = patient.dndStartMinuteOfDay,
                prevDndEndMinuteOfDay = patient.dndEndMinuteOfDay,
                newDndStartMinuteOfDay = startMinute,
                newDndEndMinuteOfDay = endMinute,
                reason = reason,
                studyId = studyId,
                prevDndEnabled = patient.isDndEnabled,
                newDndEnabled = enabled,
                eventKind = "change"
            )
        )
    }

    /** 권한 거절은 예약 성공이나 알림 표시로 기록하지 않습니다. */
    suspend fun logExactAlarmUnavailable(assessmentId: String, intendedAtEpochMs: Long) {
        val assessment = db.assessmentDao().getById(assessmentId) ?: return
        logNotificationLifecycle(
            assessmentId = assessmentId,
            studyId = assessment.studyId,
            targetHour = assessment.targetHour,
            legacyStatus = NotificationLifecycleType.ExactAlarmUnavailable.code,
            eventType = NotificationLifecycleType.ExactAlarmUnavailable.code,
            intendedTimestampEpochMs = intendedAtEpochMs,
            osScheduledTimestampEpochMs = null,
            actualFiredOrPostedEpochMs = null,
            eventRecordedEpochMs = System.currentTimeMillis(),
            suppressed = false,
            suppressionReason = null,
            rescheduledDestinationEpochMs = null,
            sourceEventId = null,
            dndEnabledSnapshot = null,
            dndStartSnapshot = null,
            dndEndSnapshot = null,
            windowStartEpochMs = null,
            windowEndEpochMs = null
        )
    }

    /** 알람 이벤트 로그 한 건 기록 (발화·억제·슬롯 선택 등, append-only) */
    suspend fun logNotificationEvent(
        assessmentId: String,
        scheduledAtEpochMs: Long,
        firedAtEpochMs: Long?,
        status: String
    ) {
        val assessment = db.assessmentDao().getById(assessmentId)
        val patient = assessment?.let { db.patientDao().getByStudyId(it.studyId) }
        logNotificationLifecycle(
            assessmentId = assessmentId,
            studyId = assessment?.studyId,
            targetHour = assessment?.targetHour,
            legacyStatus = status,
            eventType = NotificationLifecycleType.fromLegacyStatus(status)?.code
                ?: NotificationLifecycleType.Other.code,
            intendedTimestampEpochMs = scheduledAtEpochMs,
            osScheduledTimestampEpochMs = scheduledAtEpochMs,
            actualFiredOrPostedEpochMs = firedAtEpochMs,
            eventRecordedEpochMs = firedAtEpochMs ?: System.currentTimeMillis(),
            suppressed = status == NotificationJobEntity.STATUS_SUPPRESSED_BY_DND ||
                status == NotificationJobEntity.STATUS_SUPPRESSED_DROPPED,
            suppressionReason = when (status) {
                NotificationJobEntity.STATUS_SUPPRESSED_BY_DND,
                NotificationJobEntity.STATUS_SUPPRESSED_DROPPED -> "dnd"
                NotificationJobEntity.STATUS_DROPPED_EXPIRED -> "window_expired"
                else -> null
            },
            rescheduledDestinationEpochMs = null,
            sourceEventId = null,
            dndEnabledSnapshot = patient?.isDndEnabled,
            dndStartSnapshot = patient?.dndStartMinuteOfDay,
            dndEndSnapshot = patient?.dndEndMinuteOfDay,
            windowStartEpochMs = assessment?.let {
                AppConstants.windowStartEpochMs(it.plannedTimeEpochMs, it.targetHour)
            },
            windowEndEpochMs = assessment?.let {
                AppConstants.windowEndInclusiveEpochMs(it.plannedTimeEpochMs, it.targetHour)
            }
        )
        if (status == NotificationJobEntity.STATUS_SHOWN && assessment != null) {
            lockReminderSlotSelection(assessment.studyId, assessment.targetHour)
        }
    }

    suspend fun logNotificationLifecycle(
        assessmentId: String,
        studyId: String?,
        targetHour: Int?,
        legacyStatus: String,
        eventType: String,
        intendedTimestampEpochMs: Long?,
        osScheduledTimestampEpochMs: Long?,
        actualFiredOrPostedEpochMs: Long?,
        eventRecordedEpochMs: Long,
        suppressed: Boolean,
        suppressionReason: String?,
        rescheduledDestinationEpochMs: Long?,
        sourceEventId: String?,
        dndEnabledSnapshot: Boolean?,
        dndStartSnapshot: Int?,
        dndEndSnapshot: Int?,
        windowStartEpochMs: Long?,
        windowEndEpochMs: Long?,
        dndPolicyEventId: String? = null,
        appVersion: String? = null
    ) {
        db.notificationJobDao().upsert(
            NotificationJobEntity(
                jobId = UUID.randomUUID().toString(),
                assessmentId = assessmentId,
                scheduledAtEpochMs = osScheduledTimestampEpochMs ?: intendedTimestampEpochMs ?: 0L,
                firedAtEpochMs = actualFiredOrPostedEpochMs,
                status = legacyStatus,
                studyId = studyId,
                targetHour = targetHour,
                eventType = eventType,
                intendedTimestampEpochMs = intendedTimestampEpochMs,
                osScheduledTimestampEpochMs = osScheduledTimestampEpochMs,
                actualPostedTimestampEpochMs = if (NotificationLifecycleType.isPostedOrShown(eventType)) {
                    actualFiredOrPostedEpochMs
                } else {
                    null
                },
                eventRecordedTimestampEpochMs = eventRecordedEpochMs,
                suppressed = suppressed,
                suppressionReason = suppressionReason,
                rescheduledDestinationEpochMs = rescheduledDestinationEpochMs,
                sourceEventId = sourceEventId,
                dndPolicyEventId = dndPolicyEventId,
                dndEnabledSnapshot = dndEnabledSnapshot,
                dndStartSnapshot = dndStartSnapshot,
                dndEndSnapshot = dndEndSnapshot,
                windowStartEpochMs = windowStartEpochMs,
                windowEndEpochMs = windowEndEpochMs,
                appVersion = appVersion,
                reminderConfigurationRef = StudyProtocol.REMINDER_CONFIGURATION_REF
            )
        )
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
     * 예전 50% DND 겹침(`quiet_hours`) 자동부여는 하지 않습니다.
     * 호출부는 호환을 위해 남겨 두었습니다.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun applyAutomaticMissingReasons(
        studyId: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        return
    }

    suspend fun buildExportRows(appVersion: String): List<ExportRow> {
        val now = System.currentTimeMillis()
        applyAutomaticMissingReasonsForAll(now)
        val deviceLabel = getDeviceLabel()
        val rows = mutableListOf<ExportRow>()
        for (patient in listAllPatientsOrdered()) {
            val dndChangeCount = DndChangeEpisodes.count(
                initial = dndInitialSnapshot(patient),
                events = db.sessionDao().listPolicyHistoryForStudy(patient.studyId).map { row ->
                    DndChangeEpisodes.Event(
                        atEpochMs = row.changedAtEpochMs,
                        enabled = row.newDndEnabled,
                        startMinuteOfDay = row.newDndStartMinuteOfDay,
                        endMinuteOfDay = row.newDndEndMinuteOfDay,
                        initial = row.eventKind == "initial"
                    )
                }
            )
            for (a in db.assessmentDao().listAssessmentsForStudy(patient.studyId)) {
                val stored = db.promResponseDao().getByAssessmentId(a.assessmentId)
                val includeAnswers = stored?.takeIf {
                    a.preDischargeQorRescue ||
                        ExportInclusion.includePromResponse(a.patientFinalized, it.isDraft)
                }
                val response = if (
                    includeAnswers != null &&
                    a.preDischargeQorRescue &&
                    !a.patientFinalized
                ) {
                    includeAnswers.copy(
                        painRestNrs = null,
                        painMovementNrs = null,
                        nauseaScore = null,
                        vomitingCount = null,
                        vomitingAnswered = false,
                        bowelGasPassed = false,
                        bowelGasAnswered = false,
                        dizzinessScore = null,
                        sedationScore = null,
                        freeText = null,
                        submittedAtEpochMs = 0L,
                        timeToCompleteSec = null,
                        activeFillMs = null,
                        formOpenedAtEpochMs = null
                    )
                } else {
                    includeAnswers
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
                val allEvents = db.notificationJobDao().getByAssessmentId(a.assessmentId)
                // 활성화 후 30분 안에 T0를 고치면 옛 창에서 울린 알람 행이 남습니다(2026-10-06).
                // 표의 알람 횟수는 지금 창 기준으로만 셉니다. 창 기록이 없는 옛 행은 그대로 셉니다.
                val currentWindowStart = AppConstants.windowStartEpochMs(a.plannedTimeEpochMs, a.targetHour)
                val events = allEvents.filter {
                    it.windowStartEpochMs == null || it.windowStartEpochMs == currentWindowStart
                }
                val shownTimes = events
                    .filter {
                        it.status == NotificationJobEntity.STATUS_SHOWN ||
                            NotificationLifecycleType.isPostedOrShown(it.eventType)
                    }
                    .mapNotNull { it.actualPostedTimestampEpochMs ?: it.firedAtEpochMs }
                // 환자가 고른 알람 순서는 T0를 고쳐도 이어지므로 선택 기록은 창과 상관없이 봅니다.
                val patientChoseOrLockedSlot = allEvents.any {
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
                        firstAlarmShownEpochMs = shownTimes.minOrNull(),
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
                        dndUnalertedOpportunity = if (hasAlarm) {
                            val windowStart = AppConstants.windowStartEpochMs(
                                a.plannedTimeEpochMs,
                                a.targetHour
                            )
                            val windowEnd = AppConstants.windowEndInclusiveEpochMs(
                                a.plannedTimeEpochMs,
                                a.targetHour
                            )
                            dndUnalertedOpportunity(
                                studyId = patient.studyId,
                                windowStart = windowStart,
                                windowEnd = windowEnd,
                                postedOrShownCount = shownTimes.size
                            )
                        } else {
                            null
                        },
                        dndChangeCount = dndChangeCount,
                        status = ExportStatus.of(patient, a, now)
                    )
                )
            }
        }
        return rows.sortedWith(
            compareBy(
                { it.patient.studyId },
                { if (it.patient.isPreopOnly) 0 else 1 },
                { it.assessment.targetHour }
            )
        )
    }

    suspend fun loadAnalysisSideDatasets(): AnalysisSideDatasets = AnalysisSideDatasets(
        surgeryEndChanges = db.patientDao().listAllSurgeryEndChanges(),
        studyIdChanges = db.patientDao().listAllStudyIdChanges()
    )

    /** 알람 취소는 호출 측(스케줄러)에서 먼저 처리한 뒤 호출하세요. */
    suspend fun deleteAllStudyPayloadAndClearSessionLock() {
        db.withTransaction {
            db.outpatientQorVisitDao().deleteAll()
            db.notificationJobDao().deleteAll()
            db.patientReminderSlotDao().deleteAll()
            db.sessionDao().deleteAllPolicyHistory()
            db.feasibilityEventDao().deleteAllTechnical()
            db.patientDao().deleteAllSurgeryEndChanges()
            db.patientDao().deleteAllStudyIdChanges()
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
    }

    /** 알람 취소는 호출 측(스케줄러)에서 먼저 처리한 뒤 호출하세요. */
    suspend fun deleteStudyPayloadAndClearSessionLockIfNeeded(studyId: String): Boolean {
        val sid = studyId.trim()
        if (sid.isBlank()) return false
        return db.withTransaction {
            if (db.patientDao().getByStudyId(sid) == null) return@withTransaction false
            val assessments = db.assessmentDao().listAssessmentsForStudy(sid)
            assessments.forEach { assessment ->
                db.notificationJobDao().deleteByAssessmentId(assessment.assessmentId)
            }
            db.patientReminderSlotDao().deleteByStudyId(sid)
            db.sessionDao().deletePolicyHistoryForStudy(sid)
            db.notificationJobDao().deleteByStudyId(sid)
            db.feasibilityEventDao().deleteTechnicalForStudy(sid)
            db.patientDao().deleteSurgeryEndChanges(sid)
            db.patientDao().deleteStudyIdChanges(sid)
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
            true
        }
    }

    /**
     * 퇴원 사유 중단 확정일에 예정된 QoR-15K가 아직 없으면 구제 수집 대상을 돌려줍니다.
     * dischargeEpochMs에는 실제 퇴원시각이 아니라 준비/확정 버튼 시각을 전달합니다.
     * 이미 제출했거나 구제 수집한 시점은 null입니다.
     */
    suspend fun findDischargeQorRescueHour(studyId: String, dischargeEpochMs: Long): Int? {
        val patient = db.patientDao().getByStudyId(studyId.trim()) ?: return null
        val assessments = db.assessmentDao().listAssessmentsForStudy(patient.studyId)
        // 24h·48h를 32h·56h에 보충해 제출했으면 다시 구제 수집하지 않습니다(2026-11-16, 11-17).
        val madeUpHours = assessments
            .filter { AppConstants.qorMakeupSourceHour(it.targetHour) != null && it.patientFinalized }
            .filter { a -> db.promResponseDao().getByAssessmentId(a.assessmentId)?.let { Qor15Scoring.total(it) != null } == true }
            .mapNotNull { AppConstants.qorMakeupSourceHour(it.targetHour) }
        val collectedHours = (assessments
            .filter { it.patientFinalized || it.preDischargeQorRescue }
            .map { it.targetHour } + madeUpHours)
            .toSet()
        // 72h를 놓쳐 80h 보충이 잡힌 환자가 80h 날짜에 80h 전·중에 퇴원하면 72h를 구제 수집합니다(2026-11-17).
        // 80h를 제출했으면 madeUpHours에 72h가 들어가 묻지 않습니다.
        QorMakeup.dischargeRescueSourceHour(assessments, patient.surgeryEndTimeEpochMs, dischargeEpochMs)
            ?.takeIf { it !in collectedHours }
            ?.let { return it }
        val hour = DischargeDayQorRescue.shouldOffer(
            surgeryEndEpochMs = patient.surgeryEndTimeEpochMs,
            dischargeEpochMs = dischargeEpochMs,
            alreadyCollected = false
        ) ?: return null
        if (hour in collectedHours) return null
        val assessment = assessments.firstOrNull { it.targetHour == hour } ?: return null
        if (assessment.patientFinalized || assessment.preDischargeQorRescue) return null
        return hour
    }

    suspend fun saveDischargeQorRescue(
        studyId: String,
        targetHour: Int,
        scores: List<Int>,
        nowMs: Long,
        dischargeEpochMs: Long
    ): Boolean {
        if (scores.size != 15 || scores.any { it !in 0..10 }) return false
        if (findDischargeQorRescueHour(studyId, dischargeEpochMs) != targetHour) return false
        if (!AppConstants.includesQor15(targetHour)) return false
        val sid = studyId.trim()
        val assessment = db.assessmentDao().getByStudyAndHour(sid, targetHour) ?: return false
        if (assessment.patientFinalized || assessment.preDischargeQorRescue) return false
        val existing = db.promResponseDao().getByAssessmentId(assessment.assessmentId)
        db.promResponseDao().upsert(
            (existing ?: PromResponseEntity(
                assessmentId = assessment.assessmentId,
                freeText = null
            )).copy(
                qor15Breathing = scores[0],
                qor15Eating = scores[1],
                qor15Resting = scores[2],
                qor15Sleeping = scores[3],
                qor15Hygiene = scores[4],
                qor15Communication = scores[5],
                qor15Support = scores[6],
                qor15Work = scores[7],
                qor15EmotionControl = scores[8],
                qor15Happiness = scores[9],
                qor15ModeratePain = scores[10],
                qor15SeverePain = scores[11],
                qor15NauseaVomiting = scores[12],
                qor15Anxiety = scores[13],
                qor15Sadness = scores[14],
                isDraft = false,
                submittedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs
            )
        )
        db.assessmentDao().update(
            assessment.copy(
                preDischargeQorRescue = true,
                qorRescueSubmittedAtEpochMs = nowMs
            )
        )
        // 72h를 구제 수집했으면 아직 손대지 않은 80h 보충 행은 지웁니다. 같은 QoR를 두 번 받지 않습니다(2026-11-17).
        val afterRescue = db.assessmentDao().listAssessmentsForStudy(sid)
        afterRescue
            .filter { AppConstants.qorMakeupSourceHour(it.targetHour) == targetHour }
            .filter { row ->
                val hasResponse = db.promResponseDao().getByAssessmentId(row.assessmentId) != null
                QorMakeup.conditionalRowObsolete(row, afterRescue, hasResponse)
            }
            .forEach { row ->
                db.notificationJobDao().deleteByAssessmentId(row.assessmentId)
                db.assessmentDao().deleteByAssessmentId(row.assessmentId)
                db.patientReminderSlotDao().deleteByStudyIdExceptHours(
                    sid,
                    afterRescue.map { it.targetHour }.filter { it != row.targetHour }
                )
            }
        return true
    }

    /**
     * 임시저장 쓰기 직전에 구제 수집·정규 제출 여부를 다시 확인합니다.
     * 확인과 쓰기는 한 트랜잭션입니다.
     */
    suspend fun savePromResponseIfStillOpen(response: PromResponseEntity): Boolean {
        return db.withTransaction {
            val assessment = db.assessmentDao().getById(response.assessmentId) ?: return@withTransaction false
            if (assessment.preDischargeQorRescue || assessment.patientFinalized) return@withTransaction false
            db.promResponseDao().upsert(response)
            true
        }
    }

    /** 응답 확정과 시점 완료를 한 트랜잭션으로 저장합니다. 이미 제출됐으면 덮지 않습니다. */
    suspend fun commitFinalProm(
        assessmentId: String,
        nowMs: Long,
        activeFillMs: Long?
    ): Boolean = db.withTransaction {
        val assessment = db.assessmentDao().getById(assessmentId) ?: return@withTransaction false
        if (assessment.patientFinalized) {
            releasePatientLockIfObservationFinished(nowMs, assessment.studyId)
            return@withTransaction true
        }
        if (assessment.preDischargeQorRescue) return@withTransaction false
        val patient = db.patientDao().getByStudyId(assessment.studyId) ?: return@withTransaction false
        if (patient.isWithdrawn) return@withTransaction false
        if (assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR &&
            !DigitalSelfEfficacy.isValid(patient.digitalSelfEfficacy1to5)
        ) return@withTransaction false
        val locked = db.sessionDao().getAppSession()
            ?.takeIf { it.isPatientLocked }
            ?.lockedStudyId
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (assessment.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR) {
            if (locked != assessment.studyId) return@withTransaction false
            val window = TimepointEvaluator().evaluate(
                nowEpochMs = nowMs,
                plannedTimeEpochMs = assessment.plannedTimeEpochMs,
                targetHour = assessment.targetHour,
                completedAtEpochMs = assessment.actualTimeEpochMs,
                firstSubmittedAtEpochMs = assessment.firstSubmittedAtEpochMs
            )
            if (window.status != AssessmentStatus.ACTIVE) return@withTransaction false
        } else if (locked != null && locked != assessment.studyId) {
            return@withTransaction false
        }
        val existing = db.promResponseDao().getByAssessmentId(assessmentId) ?: return@withTransaction false
        if (!existing.isDraft) return@withTransaction false
        val askBowel = !db.promResponseDao().hasPriorBowelGasPassed(
            assessment.studyId,
            assessment.targetHour
        ) && assessment.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR
        val includeQor = QorMakeup.includesQor15(
            assessment.targetHour,
            db.assessmentDao().listAssessmentsForStudy(assessment.studyId)
        )
        if (!PromFinalization.isComplete(existing, assessment.targetHour, askBowel, includeQor)) {
            return@withTransaction false
        }
        val opened = existing.formOpenedAtEpochMs
        db.promResponseDao().upsert(
            existing.copy(
                isDraft = false,
                submittedAtEpochMs = nowMs,
                updatedAtEpochMs = nowMs,
                timeToCompleteSec = FormTelemetry.timeToCompleteSec(opened, nowMs),
                activeFillMs = activeFillMs ?: existing.activeFillMs
            )
        )
        commitFinalPromBeforeAssessmentUpdate?.invoke()
        db.assessmentDao().update(
            assessment.copy(
                patientFinalized = true,
                status = AssessmentStatus.COMPLETED,
                actualTimeEpochMs = nowMs,
                firstSubmittedAtEpochMs = nowMs,
                lateFlag = false
            )
        )
        releasePatientLockIfObservationFinished(nowMs, assessment.studyId)
        true
    }

    @Volatile
    var commitFinalPromBeforeAssessmentUpdate: (() -> Unit)? = null

    /** 경합 재현 테스트용. 읽기와 쓰기 사이에 끼어듭니다. */
    @Volatile
    internal var outpatientDraftBeforeWrite: (suspend () -> Unit)? = null

    @Volatile
    internal var telemetryBeforeWrite: (suspend () -> Unit)? = null

    suspend fun loadAnalysisExportSnapshot(appVersion: String): AnalysisExportSnapshot =
        db.withTransaction {
            val problems = exportInvariantProblems()
            if (problems.isNotEmpty()) {
                error("보내기를 중단했습니다. ${problems.joinToString("; ")}")
            }
            AnalysisExportSnapshot(
                rows = buildExportRows(appVersion),
                outpatientVisits = listSubmittedOutpatientVisits(),
                deviceLabel = getDeviceLabel(),
                side = loadAnalysisSideDatasets()
            )
        }

    private suspend fun exportInvariantProblems(): List<String> {
        val problems = mutableListOf<String>()
        for (patient in db.patientDao().listAll()) {
            val seenHours = mutableSetOf<Int>()
            for (assessment in db.assessmentDao().listAssessmentsForStudy(patient.studyId)) {
                if (!seenHours.add(assessment.targetHour)) {
                    problems += "INV-7 ${assessment.studyId} hour=${assessment.targetHour} duplicate"
                }
                val response = db.promResponseDao().getByAssessmentId(assessment.assessmentId)
                if (assessment.patientFinalized && (response == null || response.isDraft)) {
                    problems += "INV-1 ${assessment.studyId} hour=${assessment.targetHour} completed-without-final-response"
                }
                if (response != null && !response.isDraft &&
                    !assessment.patientFinalized && !assessment.preDischargeQorRescue
                ) {
                    problems += "INV-2 ${assessment.studyId} hour=${assessment.targetHour} final-response-without-completed-assessment"
                }
                if (assessment.preDischargeQorRescue &&
                    (assessment.qorRescueSubmittedAtEpochMs ?: 0L) <= 0L
                ) {
                    problems += "INV-4 ${assessment.studyId} hour=${assessment.targetHour} rescue-without-time"
                }
            }
        }
        return problems
    }

    /**
     * 구제 수집이 있으면 그 저장과 연구 중단을 한 트랜잭션으로 처리합니다.
     * 구제 저장이 거절되면 중단하지 않습니다.
     */
    suspend fun confirmStudyDiscontinuation(
        studyId: String,
        reason: StudyDiscontinuationReason,
        withdrawnAtEpochMs: Long,
        rescueTargetHour: Int?,
        rescueScores: List<Int>?
    ): StudyDiscontinuationOutcome {
        val wantRescue = reason == StudyDiscontinuationReason.Discharge &&
            rescueTargetHour != null &&
            rescueScores != null
        return try {
            db.withTransaction {
                val patient = getPatient(studyId)
                    ?: return@withTransaction StudyDiscontinuationOutcome.PatientNotFound
                // 확인 버튼을 연달아 누르면 두 번째 호출이 follow_up과 withdrawn_at을 다시 쓰지 않게 합니다.
                if (patient.isWithdrawn) return@withTransaction StudyDiscontinuationOutcome.Completed
                if (isObservationFinished(studyId, withdrawnAtEpochMs)) {
                    releasePatientLockIfObservationFinished(withdrawnAtEpochMs, studyId)
                    return@withTransaction StudyDiscontinuationOutcome.ObservationFinished
                }
                if (wantRescue) {
                    val saved = saveDischargeQorRescue(
                        studyId = studyId,
                        targetHour = rescueTargetHour,
                        scores = rescueScores,
                        nowMs = withdrawnAtEpochMs,
                        dischargeEpochMs = withdrawnAtEpochMs
                    )
                    if (!saved) {
                        return@withTransaction StudyDiscontinuationOutcome.RescueNotSaved(
                            "퇴원 전 QoR-15K를 저장하지 못했습니다. 그 시점이 이미 제출되었거나 날짜가 바뀌었습니다. 중단 처리는 하지 않았습니다. 이전으로 돌아가 대상을 다시 확인해 주세요."
                        )
                    }
                }
                if (!discontinueStudy(
                        studyId = studyId,
                        reason = reason,
                        withdrawnAtEpochMs = withdrawnAtEpochMs
                    )
                ) {
                    throw DiscontinueRolledBack()
                }
                StudyDiscontinuationOutcome.Completed
            }
        } catch (_: DiscontinueRolledBack) {
            StudyDiscontinuationOutcome.PatientNotFound
        }
    }

    /** 구제 수집이 있으면 같은 시점의 정규 제출을 받지 않습니다. */
    suspend fun wardPromFinalizeAllowed(assessmentId: String): Boolean {
        val assessment = db.assessmentDao().getById(assessmentId) ?: return false
        return !assessment.patientFinalized && !assessment.preDischargeQorRescue
    }

    /**
     * 수술전 설문을 제출하지 않은 채 등록을 취소합니다.
     * Study ID를 다시 쓸 수 있게 환자·시점·DND 이력을 지웁니다.
     * 이미 제출·활성화된 환자는 지우지 않습니다.
     */
    suspend fun abandonIncompleteEnrollment(studyId: String): Boolean {
        val sid = studyId.trim()
        if (sid.isBlank()) return false
        val patient = db.patientDao().getByStudyId(sid) ?: return false
        if (patient.surgeryEndTimeEpochMs > 0L) return false
        if (patient.t0ActivationStatus == T0ActivationStatus.Activated.code) return false
        if (patient.t0ActivationStatus == T0ActivationStatus.OtherDevice.code) return false
        val assessments = db.assessmentDao().listAssessmentsForStudy(sid)
        if (assessments.any { it.patientFinalized }) return false
        // 다른 태블릿에서 설명·설문을 마쳤다고 기록한 등록은 전달 대상이라 지우지 않습니다.
        if (assessments.any { it.missingReason == MissingReason.OTHER_DEVICE.code }) return false
        db.sessionDao().deletePolicyHistoryForStudy(sid)
        // 제출 없이 그만둔 등록은 쓴 번호로 남기지 않습니다(잘못 고른 번호를 되돌림).
        db.patientDao().deleteIssuedStudyId(sid, patient.createdAtEpochMs)
        return deleteStudyPayloadAndClearSessionLockIfNeeded(sid)
    }

    /** 환자 행을 읽고 다시 쓰므로 다른 칸 저장과 겹쳐도 서로 지우지 않게 트랜잭션으로 묶습니다. */
    suspend fun updateStaffNote(studyId: String, note: String) = db.withTransaction {
        val patient = db.patientDao().getByStudyId(studyId) ?: return@withTransaction
        db.patientDao().upsert(patient.copy(staffNote = note.trim()))
    }

    suspend fun withdrawPatient(studyId: String) {
        val patient = db.patientDao().getByStudyId(studyId) ?: return
        db.patientDao().upsert(patient.copy(isWithdrawn = true))
    }

    /**
     * 연구 중단: 사유·시각을 남기고, 미제출 수술 후 시점에 이유를 채운 뒤
     * 이 기기의 활성 연결을 해제합니다. 과거 종료설문 답은 보존합니다. 알람 취소는 commit 후 호출 측에서 합니다.
     */
    suspend fun discontinueStudy(
        studyId: String,
        reason: StudyDiscontinuationReason,
        withdrawnAtEpochMs: Long
    ): Boolean {
        val sid = studyId.trim()
        val patient = db.patientDao().getByStudyId(sid) ?: return false
        db.patientDao().upsert(
            patient.copy(
                isWithdrawn = true,
                withdrawalReasonCode = reason.code,
                withdrawnAtEpochMs = withdrawnAtEpochMs
            )
        )
        recordFollowUpEvent(
            studyId = sid,
            status = FollowUpEndRules.fromStudyDiscontinuation(reason),
            eventDatetimeEpochMs = withdrawnAtEpochMs,
            initiator = FollowUpInitiator.Investigator.code,
            primaryReason = reason.code,
            detailReason = null,
            isTemporary = false,
            interruptionStartEpochMs = withdrawnAtEpochMs,
            interruptionEndEpochMs = null,
            resumptionDatetimeEpochMs = null,
            resolved = true,
            affectedAssessmentId = null,
            freeText = null
        )
        val remainingReason = reason.remainingMissingReason.code
        db.assessmentDao().listAssessmentsForStudy(sid).forEach { assessment ->
            if (assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) return@forEach
            if (assessment.patientFinalized) return@forEach
            if (!assessment.missingReason.isNullOrBlank()) return@forEach
            if (
                ExportStatus.alreadyMissedBeforeWithdrawal(
                    withdrawnAtEpochMs = withdrawnAtEpochMs,
                    plannedTimeEpochMs = assessment.plannedTimeEpochMs,
                    targetHour = assessment.targetHour
                )
            ) {
                return@forEach
            }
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
                    patient.studyId != skip &&
                    !isObservationFinished(patient.studyId, System.currentTimeMillis())
            }
            .sortedByDescending { it.surgeryEndTimeEpochMs }
    }

    suspend fun listHandoffCandidates(): List<HandoffCandidate> {
        val refused = MissingReason.REFUSED.code
        return db.patientDao().listAll()
            .filter { patient ->
                !patient.isPreopOnly &&
                    !patient.isWithdrawn &&
                    patient.surgeryEndTimeEpochMs <= 0L &&
                    patient.t0ActivationStatus != T0ActivationStatus.NotActivated.code &&
                    patient.t0ActivationStatus != T0ActivationStatus.OtherDevice.code
            }
            .mapNotNull { patient ->
                val preop = db.assessmentDao().getByStudyAndHour(
                    patient.studyId,
                    AppConstants.PREOP_BASELINE_TARGET_HOUR
                ) ?: return@mapNotNull null
                val onOtherDevice = preop.missingReason == MissingReason.OTHER_DEVICE.code
                if (!preop.patientFinalized && !onOtherDevice) return@mapNotNull null
                if (preop.missingReason == refused) return@mapNotNull null
                HandoffCandidate(
                    studyId = patient.studyId,
                    patientRegistrationNumber = patient.patientRegistrationNumber,
                    preopSubmittedAtEpochMs = preop.firstSubmittedAtEpochMs ?: 0L,
                    onboardingAssistanceLevel = patient.onboardingAssistanceLevel,
                    preopOnOtherDevice = onOtherDevice
                )
            }
            // 다른 태블릿에서 설명한 환자는 제출 시각이 없고, 전달하려고 막 등록한 경우라 맨 위에 둡니다.
            .sortedWith(
                compareByDescending<HandoffCandidate> { it.preopOnOtherDevice }
                    .thenByDescending { it.preopSubmittedAtEpochMs }
            )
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
        if (assessment.missingReason == MissingReason.OTHER_DEVICE.code) {
            return EnsurePreopResult.Failed(
                "${patient.studyId}는 다른 태블릿에서 설명·설문을 마친 환자입니다. 「수술 종료 · 전달」에서 전달하세요."
            )
        }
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

    suspend fun setMissingReason(assessmentId: String, reasonCode: String?) = db.withTransaction {
        val a = db.assessmentDao().getById(assessmentId) ?: return@withTransaction
        if (a.patientFinalized) return@withTransaction
        val stored = reasonCode?.let { MissingReason.canonicalCode(it) ?: it }
        db.assessmentDao().update(a.copy(missingReason = stored))
    }

    suspend fun startOutpatientVisit(
        registrationNumber: String,
        ageYears: Int,
        sexCode: String,
        administeredOnEpochMs: Long,
        nowMs: Long,
        studyId: String? = null,
        mismatchConfirmed: Boolean = false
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
        if (studyId != null && StudyIds.parse(studyId) == null) {
            return StartOutpatientVisitResult.Failed("Study ID를 확인해 주세요.")
        }
        if (!mismatchConfirmed) {
            OutpatientStudyIdRules.mismatchWarning(reg, studyId, wardIdentities())?.let {
                return StartOutpatientVisitResult.NeedsConfirmation(it)
            }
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
            updatedAtEpochMs = nowMs,
            studyId = studyId
        )
        db.outpatientQorVisitDao().upsert(visit)
        return StartOutpatientVisitResult.Ok(
            OutpatientVisitSession(visitId = visit.visitId, patientRegistrationNumber = reg)
        )
    }

    /** 외래 방문 정보에서 등록번호로 이 태블릿 병동 Study ID를 미리 채웁니다. */
    suspend fun suggestWardStudyId(registrationNumber: String): String? =
        OutpatientStudyIdRules.suggestedStudyId(registrationNumber, wardIdentities())

    private suspend fun wardIdentities(): List<WardIdentity> =
        db.patientDao().listAll().map { WardIdentity(it.studyId, it.patientRegistrationNumber) }

    suspend fun saveOutpatientVisitDraft(
        visitId: String,
        qor15Scores: List<Int?>,
        painControlSatisfaction7: Int?,
        nowMs: Long,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY,
        activeFillMs: Long? = null
    ): Boolean = db.withTransaction {
        // 확인과 쓰기를 묶어야 늦게 도착한 자동저장이 제출된 방문을 초안으로 되돌리지 않습니다.
        val visit = db.outpatientQorVisitDao().getById(visitId) ?: return@withTransaction false
        if (!visit.isDraft) return@withTransaction false
        outpatientDraftBeforeWrite?.invoke()
        db.outpatientQorVisitDao().upsert(
            visit.withQor15Scores(qor15Scores).withUsability(usability).copy(
                painControlSatisfaction7 = painControlSatisfaction7,
                updatedAtEpochMs = nowMs,
                activeFillMs = activeFillMs ?: visit.activeFillMs
            )
        )
        true
    }

    suspend fun finalizeOutpatientVisit(
        visitId: String,
        qor15Scores: List<Int?>,
        painControlSatisfaction7: Int?,
        nowMs: Long,
        usability: OutpatientUsabilityAnswers = OutpatientUsabilityAnswers.EMPTY,
        activeFillMs: Long? = null
    ): Boolean = db.withTransaction {
        val visit = db.outpatientQorVisitDao().getById(visitId) ?: return@withTransaction false
        if (!visit.isDraft) return@withTransaction true
        if (Qor15Scoring.total(qor15Scores) == null) return@withTransaction false
        if (!PainControlSatisfaction.isValid(painControlSatisfaction7)) return@withTransaction false
        if (!OutpatientUsability.isComplete(usability)) return@withTransaction false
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
        true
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

    private fun dndInitialSnapshot(patient: PatientEntity): DndChangeEpisodes.Snapshot? {
        val enabled = patient.dndInitialEnabled ?: return null
        val start = patient.dndInitialStartMinuteOfDay ?: return null
        val end = patient.dndInitialEndMinuteOfDay ?: return null
        return DndChangeEpisodes.Snapshot(enabled, start, end)
    }
}
