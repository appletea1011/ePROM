package com.example.postopeprom.ui

import com.example.postopeprom.data.export.ExportDateTimes
import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.KoreanRelativeDateTime
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.Qor15Scoring
import com.example.postopeprom.domain.SexCode
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.domain.TimepointEvaluator
import java.time.ZoneId

/** 관리자「데이터」탭: 시점 칸 요약 */
data class AdminDataCell(
    val targetHour: Int,
    val label: String,
    val assessmentId: String? = null,
    val canRecordMissingReason: Boolean = false,
    val missingReason: String? = null
)

data class AdminWardExportRow(
    val studyId: String,
    val patientRegistrationNumber: String,
    val statusLabel: String,
    val surgeryEndLabel: String,
    val cells: List<AdminDataCell>
)

data class AdminOutpatientExportRow(
    val visitId: String,
    val patientRegistrationNumber: String,
    /** 외래 방문 정보에서 고른 병동 Study ID. 없으면 「-」. */
    val studyIdLabel: String = "-",
    val ageLabel: String,
    val sexLabel: String,
    val administeredOnLabel: String,
    val statusLabel: String,
    val qor15TotalLabel: String,
    val painSatisfactionLabel: String,
    val burdenLabel: String,
    val submittedAtLabel: String
)

data class AdminDataExportSheets(
    val wardRows: List<AdminWardExportRow>,
    val outpatientRows: List<AdminOutpatientExportRow>
)

object AdminDataExportOverview {
    val wardTimepointHours: List<Int> =
        listOf(AppConstants.PREOP_BASELINE_TARGET_HOUR) + AppConstants.TARGET_HOURS

    private val evaluator = TimepointEvaluator()

    fun build(
        patients: List<PatientEntity>,
        assessmentsByStudyId: Map<String, List<AssessmentEntity>>,
        outpatientVisits: List<OutpatientQorVisitEntity>,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AdminDataExportSheets {
        val ward = ArrayList<AdminWardExportRow>()
        for (patient in patients) {
            if (patient.isPreopOnly) continue
            val byHour = assessmentsByStudyId[patient.studyId].orEmpty().associateBy { it.targetHour }
            ward += toWardRow(patient, byHour, nowEpochMs, zoneId)
        }
        return AdminDataExportSheets(
            wardRows = ward,
            outpatientRows = outpatientVisits.map { toOutpatientRow(it, nowEpochMs, zoneId) }
        )
    }

    private fun toWardRow(
        patient: PatientEntity,
        byHour: Map<Int, AssessmentEntity>,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): AdminWardExportRow {
        val cells = wardTimepointHours.map { hour ->
            val assessment = byHour[hour]
            if (assessment == null) {
                AdminDataCell(targetHour = hour, label = "—")
            } else {
                AdminDataCell(
                    targetHour = hour,
                    label = assessmentCellLabel(assessment, nowEpochMs),
                    assessmentId = assessment.assessmentId,
                    canRecordMissingReason = !assessment.patientFinalized,
                    missingReason = assessment.missingReason
                )
            }
        }
        return AdminWardExportRow(
            studyId = patient.studyId,
            patientRegistrationNumber = patient.patientRegistrationNumber,
            statusLabel = when {
                patient.isWithdrawn ->
                    StudyDiscontinuationReason.fromCode(patient.withdrawalReasonCode)?.shortLabelKo
                        ?: "중도 탈락"
                patient.surgeryEndTimeEpochMs <= 0L -> "등록됨 (수술 전)"
                else -> "병동"
            },
            surgeryEndLabel = datetimeLabel(patient.surgeryEndTimeEpochMs, nowEpochMs, zoneId),
            cells = cells
        )
    }

    private fun toOutpatientRow(
        visit: OutpatientQorVisitEntity,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): AdminOutpatientExportRow {
        val sex = SexCode.fromCode(visit.sexCode)
        return AdminOutpatientExportRow(
            visitId = visit.visitId,
            studyIdLabel = visit.studyId ?: "-",
            patientRegistrationNumber = visit.patientRegistrationNumber,
            ageLabel = visit.ageYears.toString(),
            sexLabel = sex?.labelKo ?: visit.sexCode,
            administeredOnLabel = ExportDateTimes.formatDate(visit.administeredOnEpochMs, zoneId)
                .ifBlank { "—" },
            statusLabel = if (visit.isDraft) "초안" else "제출",
            qor15TotalLabel = dash(Qor15Scoring.total(visit.qor15Scores())),
            painSatisfactionLabel = dash(visit.painControlSatisfaction7),
            burdenLabel = dash(visit.usabilityGlobalBurden0to10),
            submittedAtLabel = datetimeLabel(visit.submittedAtEpochMs, nowEpochMs, zoneId)
        )
    }

    private fun assessmentCellLabel(assessment: AssessmentEntity, nowEpochMs: Long): String {
        if (assessment.patientFinalized) return "제출"
        if (!assessment.missingReason.isNullOrBlank()) {
            val reason = MissingReason.fromCode(assessment.missingReason)
            return if (reason != null) "미제출·${reason.labelKo}" else "미제출"
        }
        val ev = evaluator.evaluate(
            nowEpochMs = nowEpochMs,
            plannedTimeEpochMs = assessment.plannedTimeEpochMs,
            targetHour = assessment.targetHour,
            completedAtEpochMs = assessment.actualTimeEpochMs,
            firstSubmittedAtEpochMs = assessment.firstSubmittedAtEpochMs
        )
        return when (ev.status) {
            AssessmentStatus.PENDING -> "예정"
            AssessmentStatus.MISSED -> {
                val reason = MissingReason.fromCode(assessment.missingReason)
                if (reason != null) "미제출·${reason.labelKo}" else "미제출"
            }
            AssessmentStatus.ACTIVE, AssessmentStatus.COMPLETED -> "—"
        }
    }

    private fun dash(value: Int?): String = value?.toString() ?: "—"

    private fun datetimeLabel(epochMs: Long?, nowEpochMs: Long, zoneId: ZoneId): String {
        if (epochMs == null || epochMs <= 0L) return "—"
        return KoreanRelativeDateTime.formatDateTime(epochMs, nowEpochMs, zoneId)
    }
}
