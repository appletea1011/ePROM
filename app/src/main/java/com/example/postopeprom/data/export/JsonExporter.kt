package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.FollowUpEventEntity
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.StudyIdHistoryEntity
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.DischargeDayQorRescue
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.PainControlSatisfaction
import com.example.postopeprom.domain.Qor15Scoring
import java.time.ZoneId

/**
 * 환자 단위로 묶은 JSON. CSV의 wide/sparse 표보다 LLM이 한 환자의 경과를 읽기 쉽습니다.
 */
class JsonExporter(
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val appVersion: String = "",
    private val exportedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun export(rows: List<ExportRow>): String =
        export(rows, emptyList())

    fun export(
        rows: List<ExportRow>,
        outpatientVisits: List<OutpatientQorVisitEntity>,
        deviceLabel: String? = null,
        side: AnalysisSideDatasets = AnalysisSideDatasets(),
        provenance: AnalysisProvenance? = null
    ): String {
        val buf = JsonBuf()
        buf.obj {
            field("export_version", ExportSchema.VERSION)
            field("app_version", appVersion)
            field("timezone", zoneId.id)
            field("exported_at", at(exportedAtEpochMs))
            field(
                "device_label",
                rows.firstOrNull()?.deviceLabel?.ifBlank { null }
                    ?: deviceLabel?.ifBlank { null }
            )
            if (provenance != null) {
                fieldObj("provenance") {
                    field("export_id", provenance.exportId)
                    field("protocol_version", provenance.protocolVersion)
                    field("instrument_version", provenance.instrumentVersion)
                    field("configuration_version", provenance.configurationVersion)
                    field("room_schema_version", provenance.roomSchemaVersion)
                }
            }
            fieldArr("patients") {
                rows.groupBy { it.patient.studyId }
                    .entries
                    .sortedWith(
                        compareBy(
                            { if (it.value.first().patient.isPreopOnly) 0 else 1 },
                            { it.key }
                        )
                    )
                    .forEach { (studyId, studyRows) ->
                        itemObj {
                            val patient = studyRows.first().patient
                            field("study_id", studyId)
                            field("group_name", patient.groupName)
                            field(
                                "surgery_end_at",
                                at(studyRows.first().surgeryEndEpochMs).ifEmpty { null }
                            )
                            field("t0_activation_status", patient.t0ActivationStatus)
                            field(
                                "t0_activation_datetime",
                                at(patient.t0ActivationDatetimeEpochMs).ifEmpty { null }
                            )
                            field("activation_failure_reason", patient.activationFailureReason)
                            field("activation_failure_other_text", patient.activationFailureOtherText)
                            field("digital_self_efficacy_1to5", patient.digitalSelfEfficacy1to5)
                            field("onboarding_assistance_level", patient.onboardingAssistanceLevel)
                            field("discharge_datetime", at(patient.dischargeDatetimeEpochMs).ifEmpty { null })
                            field("dnd_initial_enabled", patient.dndInitialEnabled)
                            field("dnd_initial_start_minute_of_day", patient.dndInitialStartMinuteOfDay)
                            field("dnd_initial_end_minute_of_day", patient.dndInitialEndMinuteOfDay)
                            field("dnd_change_count", studyRows.first().dndChangeCount)
                            field("staff_note", patient.staffNote.takeIf { it.isNotBlank() })
                            field(
                                "patient_experience_comment",
                                patient.patientExperienceComment?.takeIf { it.isNotBlank() }
                            )
                            if (patient.isWithdrawn) {
                                fieldObj("discontinuation") {
                                    field("reason", patient.withdrawalReasonCode)
                                    field(
                                        "withdrawn_at",
                                        at(patient.withdrawnAtEpochMs).ifEmpty { null }
                                    )
                                    field("exit_survey_refused", patient.exitSurveyRefused)
                                    if (!patient.exitSurveyRefused) {
                                        val answers = patient.exitUsabilityAnswers()
                                        fieldObj("exit_usability") {
                                            field("global_burden_0_10", answers.burden0to10)
                                            val likert = answers.paddedLikert()
                                            OutpatientUsability.likertItems.forEachIndexed { index, item ->
                                                field(item.jsonKey, likert.getOrNull(index))
                                            }
                                        }
                                    }
                                }
                            }
                            fieldArr("assessments") {
                                studyRows.sortedBy { it.assessment.targetHour }
                                    .forEach { row -> writeAssessment(row) }
                            }
                        }
                    }
            }
            fieldArr("outpatient_visits") {
                outpatientVisits
                    .sortedWith(
                        compareBy(
                            { it.visitId },
                            { it.administeredOnEpochMs },
                            { it.submittedAtEpochMs }
                        )
                    )
                    .forEach { writeOutpatientVisit(it) }
            }
            writeSideDatasets(side)
        }
        return buf.toString()
    }

    private fun JsonBuf.writeSideDatasets(side: AnalysisSideDatasets) {
        fieldArr("notification_events") {
            side.notificationJobs.sortedBy {
                it.eventRecordedTimestampEpochMs ?: it.firedAtEpochMs ?: 0L
            }.forEach { writeNotification(it) }
        }
        fieldArr("dnd_policy_history") {
            side.dndHistory.sortedBy { it.changedAtEpochMs }.forEach { writeDndHistory(it) }
        }
        fieldArr("follow_up_events") {
            side.followUps.sortedBy { it.eventDatetimeEpochMs }.forEach { writeFollowUp(it) }
        }
        fieldArr("surgery_end_changes") {
            side.surgeryEndChanges.sortedBy { it.changedAtEpochMs }.forEach { writeSurgeryEndChange(it) }
        }
        fieldArr("study_id_changes") {
            side.studyIdChanges.sortedBy { it.changedAtEpochMs }.forEach { writeStudyIdChange(it) }
        }
    }

    private fun JsonBuf.writeStudyIdChange(c: StudyIdHistoryEntity) {
        itemObj {
            field("event_id", c.historyId)
            field("study_id", c.studyId)
            field("changed_at", at(c.changedAtEpochMs).ifEmpty { null })
            field("previous_study_id", c.previousStudyId)
            field("new_study_id", c.newStudyId)
            field("previous_group_name", c.previousGroupName)
            field("new_group_name", c.newGroupName)
        }
    }

    private fun JsonBuf.writeSurgeryEndChange(c: SurgeryEndHistoryEntity) {
        itemObj {
            field("event_id", c.historyId)
            field("study_id", c.studyId)
            field("changed_at", at(c.changedAtEpochMs).ifEmpty { null })
            field("previous_surgery_end", at(c.previousSurgeryEndEpochMs).ifEmpty { null })
            field("new_surgery_end", at(c.newSurgeryEndEpochMs).ifEmpty { null })
        }
    }

    private fun JsonBuf.writeAssessment(row: ExportRow) {
        itemObj {
            val a = row.assessment
            field("timepoint", row.timepoint)
            field("status", row.status)
            field("pre_discharge_qor_rescue", if (a.preDischargeQorRescue) 1 else 0)
            field(
                "qor_rescue_submitted_at",
                at(a.qorRescueSubmittedAtEpochMs).ifEmpty { null }
            )
            field(
                "qor_rescue_hours_since_t0",
                if (a.preDischargeQorRescue) {
                    DischargeDayQorRescue.hoursSinceT0(
                        row.patient.surgeryEndTimeEpochMs,
                        a.qorRescueSubmittedAtEpochMs ?: 0L
                    )
                } else {
                    null
                }
            )
            field("missing_reason", ExportSchema.exportMissingReason(row.missingReason).ifEmpty { null })
            field(
                "planned_at",
                if (a.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) {
                    null
                } else {
                    at(a.plannedTimeEpochMs).ifEmpty { null }
                }
            )
            field("opened_at", at(row.openedAtEpochMs).ifEmpty { null })
            field("first_response_at", at(a.firstResponseDatetimeEpochMs).ifEmpty { null })
            field("submitted_at", at(
                row.response?.submittedAtEpochMs?.takeIf { row.assessment.patientFinalized && it > 0L }
            ).ifEmpty { null })
            field("active_fill_sec", row.activeFillSec)
            field("questionnaire_resume_count", a.questionnaireResumeCount)
            field("full_window_dnd_no_alert", row.dndUnalertedOpportunity)
            if (row.assessment.targetHour != AppConstants.PREOP_BASELINE_TARGET_HOUR) {
                fieldObj("alarm") {
                    field("selected_at", at(row.selectedAlarmEpochMs).ifEmpty { null })
                    field("shown_count", row.alarmShownCount)
                    field("suppressed_dnd_count", row.alarmSuppressedDndCount)
                }
            }
            val r = row.response
            if (r != null) {
                fieldObj("prom") {
                    field("pain_rest", r.painRestNrs)
                    field("pain_movement", r.painMovementNrs)
                    field("nausea", r.nauseaScore)
                    if (r.vomitingAnswered) field("vomiting_count", r.vomitingCount)
                    if (r.bowelGasAnswered) field("bowel_gas_passed", r.bowelGasPassed)
                    field("dizziness", r.dizzinessScore)
                    field("sedation", r.sedationScore)
                    if (AppConstants.includesQor15(a.targetHour)) {
                        fieldObj("qor15") {
                            field("total", row.qor15Total)
                            field("breathing", r.qor15Breathing)
                            field("eating", r.qor15Eating)
                            field("resting", r.qor15Resting)
                            field("sleeping", r.qor15Sleeping)
                            field("hygiene", r.qor15Hygiene)
                            field("communication", r.qor15Communication)
                            field("support", r.qor15Support)
                            field("work", r.qor15Work)
                            field("emotion_control", r.qor15EmotionControl)
                            field("happiness", r.qor15Happiness)
                            field("moderate_pain", r.qor15ModeratePain)
                            field("severe_pain", r.qor15SeverePain)
                            field("nausea_vomiting", r.qor15NauseaVomiting)
                            field("anxiety", r.qor15Anxiety)
                            field("sadness", r.qor15Sadness)
                        }
                    }
                }
            }
        }
    }

    private fun JsonBuf.writeNotification(e: NotificationJobEntity) {
        itemObj {
            field("event_id", e.jobId)
            field("study_id", e.studyId)
            field("assessment_id", e.assessmentId)
            field("target_hour", e.targetHour)
            field("event_type", e.eventType)
            field("intended_at", at(e.intendedTimestampEpochMs).ifEmpty { null })
            field("os_scheduled_at", at(e.osScheduledTimestampEpochMs).ifEmpty { null })
            field(
                "fired_or_posted_at",
                at(e.actualPostedTimestampEpochMs ?: e.firedAtEpochMs).ifEmpty { null }
            )
            field("recorded_at", at(e.eventRecordedTimestampEpochMs).ifEmpty { null })
            field("suppressed", e.suppressed)
            field("suppression_reason", e.suppressionReason)
            field(
                "rescheduled_destination_at",
                at(e.rescheduledDestinationEpochMs).ifEmpty { null }
            )
            field("dnd_enabled_snapshot", e.dndEnabledSnapshot)
            field("window_start_at", at(e.windowStartEpochMs).ifEmpty { null })
            field("window_end_at", at(e.windowEndEpochMs).ifEmpty { null })
            field("app_version", e.appVersion)
        }
    }

    private fun JsonBuf.writeDndHistory(h: NotificationPolicyHistoryEntity) {
        itemObj {
            field("dnd_policy_event_id", h.historyId)
            field("study_id", h.studyId)
            field("event_kind", h.eventKind)
            field("changed_at", at(h.changedAtEpochMs).ifEmpty { null })
            field("changed_by", h.changedBy)
            field("prev_enabled", h.prevDndEnabled)
            field("new_enabled", h.newDndEnabled)
            field("change_reason", h.reason)
        }
    }

    private fun JsonBuf.writeFollowUp(e: FollowUpEventEntity) {
        itemObj {
            field("event_id", e.eventId)
            field("study_id", e.studyId)
            field("status", e.status)
            field("event_at", at(e.eventDatetimeEpochMs).ifEmpty { null })
            field("initiator", e.initiator)
            field("primary_reason", e.primaryReason)
            field("detail_reason", e.detailReason)
            field("is_temporary", e.isTemporary)
            field("resolved", e.resolved)
            field("affected_assessment_id", e.affectedAssessmentId)
            field("free_text", e.freeText)
        }
    }

    private fun JsonBuf.writeOutpatientVisit(visit: OutpatientQorVisitEntity) {
        itemObj {
            val scores = visit.qor15Scores()
            field("visit_id", visit.visitId)
            // 외래 방문 정보에서 받은 병동 Study ID(export_version 19). Study ID 없음·예전 방문은 null.
            field("study_id", visit.studyId)
            field("age_years", visit.ageYears)
            field("sex", visit.sexCode)
            field("administered_on", date(visit.administeredOnEpochMs).ifEmpty { null })
            field("opened_at", at(visit.formOpenedAtEpochMs).ifEmpty { null })
            field("submitted_at", at(visit.submittedAtEpochMs).ifEmpty { null })
            field("active_fill_sec", FormTelemetry.activeFillSec(visit.activeFillMs))
            field(PainControlSatisfaction.COLUMN, visit.painControlSatisfaction7)
            fieldObj("usability") {
                val answers = visit.usabilityAnswers()
                field("global_burden_0_10", answers.burden0to10)
                val likert = answers.paddedLikert()
                OutpatientUsability.likertItems.forEachIndexed { index, item ->
                    field(item.jsonKey, likert.getOrNull(index))
                }
            }
            fieldObj("qor15") {
                field("total", Qor15Scoring.total(scores))
                field("breathing", scores.getOrNull(0))
                field("eating", scores.getOrNull(1))
                field("resting", scores.getOrNull(2))
                field("sleeping", scores.getOrNull(3))
                field("hygiene", scores.getOrNull(4))
                field("communication", scores.getOrNull(5))
                field("support", scores.getOrNull(6))
                field("work", scores.getOrNull(7))
                field("emotion_control", scores.getOrNull(8))
                field("happiness", scores.getOrNull(9))
                field("moderate_pain", scores.getOrNull(10))
                field("severe_pain", scores.getOrNull(11))
                field("nausea_vomiting", scores.getOrNull(12))
                field("anxiety", scores.getOrNull(13))
                field("sadness", scores.getOrNull(14))
            }
        }
    }

    private fun at(epochMs: Long?): String = ExportDateTimes.format(epochMs, zoneId)

    private fun date(epochMs: Long?): String = ExportDateTimes.formatDate(epochMs, zoneId)
}

internal class JsonBuf {
    private val sb = StringBuilder()
    private var indent = 0
    private val pendingComma = ArrayDeque<Boolean>().apply { addLast(false) }

    fun obj(block: JsonBuf.() -> Unit) {
        sb.append('{')
        indent++
        pendingComma.addLast(false)
        block()
        pendingComma.removeLast()
        indent--
        newline()
        pad()
        sb.append('}')
    }

    fun fieldArr(name: String, block: JsonBuf.() -> Unit) {
        key(name)
        sb.append('[')
        indent++
        pendingComma.addLast(false)
        block()
        pendingComma.removeLast()
        indent--
        newline()
        pad()
        sb.append(']')
    }

    fun fieldObj(name: String, block: JsonBuf.() -> Unit) {
        key(name)
        obj(block)
    }

    fun itemObj(block: JsonBuf.() -> Unit) {
        commaNewline()
        pad()
        obj(block)
    }

    fun field(name: String, value: String?) {
        key(name)
        if (value == null) sb.append("null") else sb.append(quote(value))
    }

    fun field(name: String, value: Int) {
        key(name)
        sb.append(value)
    }

    fun field(name: String, value: Boolean?) {
        key(name)
        when (value) {
            null -> sb.append("null")
            true -> sb.append("true")
            false -> sb.append("false")
        }
    }

    fun field(name: String, value: Int?) {
        key(name)
        if (value == null) sb.append("null") else sb.append(value)
    }

    private fun key(name: String) {
        commaNewline()
        pad()
        sb.append(quote(name))
        sb.append(": ")
    }

    private fun commaNewline() {
        if (pendingComma.last()) sb.append(',')
        pendingComma[pendingComma.lastIndex] = true
        newline()
    }

    private fun newline() {
        sb.append('\n')
    }

    private fun pad() {
        repeat(indent) { sb.append("  ") }
    }

    override fun toString(): String = sb.toString()

    companion object {
        fun quote(text: String): String = buildString {
            append('"')
            for (c in text) {
                when (c) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (c.code < 0x20) {
                        append("\\u")
                        append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        append(c)
                    }
                }
            }
            append('"')
        }
    }
}
