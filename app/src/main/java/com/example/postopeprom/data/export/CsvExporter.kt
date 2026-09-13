package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientExport
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.Qor15Scoring
import java.time.ZoneId

data class ExportRow(
    val patient: PatientEntity,
    val assessment: AssessmentEntity,
    val response: PromResponseEntity?,
    val editableWindowClosed: Boolean,
    /** 환자가 선택한 첫 알림 시각 (preop 등 알람 없는 시점은 null) */
    val selectedAlarmEpochMs: Long? = null,
    /**
     * 제출이 고른 첫 알림 시각보다 앞이면 true.
     * 알람을 고르지 않았거나 미제출이면 null.
     */
    val submittedBeforeAlarm: Boolean? = null,
    /** 알람이 실제로 울린 횟수 */
    val alarmShownCount: Int = 0,
    /** 방해금지 시간으로 억제된 횟수. 컬럼명은 호환을 위해 유지합니다. */
    val alarmSuppressedDndCount: Int = 0,
    val surgeryEndEpochMs: Long? = null,
    val deviceLabel: String = "",
    val appVersion: String = "",
    val missingReason: String? = null,
    val formOpenedAtEpochMs: Long? = null,
    val timeToCompleteSec: Int? = null,
    val activeFillSec: Int? = null,
    val qor15Total: Int? = null,
    val status: String = when {
        assessment.patientFinalized -> ExportStatus.COMPLETED
        patient.isWithdrawn -> ExportStatus.DISCONTINUED
        MissingReason.fromCode(missingReason ?: assessment.missingReason) in setOf(
            MissingReason.REFUSED,
            MissingReason.QUIET_HOURS
        ) -> ExportStatus.MISSED
        else -> assessment.status.name.lowercase()
    }
) {
    val recordKind: String = ExportRecordKind.INPATIENT

    val timepoint: String = AppConstants.timepointShortLabel(assessment.targetHour)

    val isPreop: Boolean = assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR
}

class CsvExporter(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {
    fun export(rows: List<ExportRow>): String = export(rows, emptyList())

    fun export(
        rows: List<ExportRow>,
        outpatientVisits: List<OutpatientQorVisitEntity>,
        deviceLabel: String = rows.firstOrNull()?.deviceLabel.orEmpty(),
        appVersion: String = rows.firstOrNull()?.appVersion.orEmpty()
    ): String {
        val header = ExportSchema.csvHeader

        val lines = rows.map { row -> wardLine(row) } +
            outpatientVisits
                .sortedWith(
                    compareBy(
                        { it.patientRegistrationNumber },
                        { it.administeredOnEpochMs },
                        { it.submittedAtEpochMs }
                    )
                )
                .map { visit -> outpatientLine(visit, deviceLabel, appVersion) }

        return buildString {
            append('\uFEFF')
            appendLine(header.joinToString(","))
            lines.forEach(::appendLine)
        }
    }

    private fun wardLine(row: ExportRow): String {
        val r = row.response
        val hasAlarm = !row.isPreop
        val fields = listOf(
            row.recordKind,
            row.patient.studyId,
            row.patient.patientRegistrationNumber,
            row.patient.groupName,
            sanitizePlain(row.deviceLabel),
            row.appVersion,
            at(row.surgeryEndEpochMs),
            row.timepoint,
            row.assessment.targetHour.toString(),
            flag(AppConstants.includesQor15(row.assessment.targetHour)),
            row.status,
            flag(row.editableWindowClosed),
            row.missingReason.orEmpty(),
            if (row.isPreop) "" else at(row.assessment.plannedTimeEpochMs),
            at(row.formOpenedAtEpochMs),
            at(r?.submittedAtEpochMs),
            row.timeToCompleteSec?.toString().orEmpty(),
            row.activeFillSec?.toString().orEmpty(),
            at(row.selectedAlarmEpochMs),
            optionalFlag(row.submittedBeforeAlarm),
            if (hasAlarm) row.alarmShownCount.toString() else "",
            if (hasAlarm) row.alarmSuppressedDndCount.toString() else "",
            if (row.isPreop) r?.deviceUseFrequency.orEmpty() else "",
            r?.painRestNrs?.toString().orEmpty(),
            r?.painMovementNrs?.toString().orEmpty(),
            r?.nauseaScore?.toString().orEmpty(),
            if (r?.vomitingAnswered == true) r.vomitingCount?.toString().orEmpty() else "",
            if (r?.bowelGasAnswered == true) flag(r.bowelGasPassed) else "",
            row.qor15Total?.toString().orEmpty(),
            r?.qor15Breathing?.toString().orEmpty(),
            r?.qor15Eating?.toString().orEmpty(),
            r?.qor15Resting?.toString().orEmpty(),
            r?.qor15Sleeping?.toString().orEmpty(),
            r?.qor15Hygiene?.toString().orEmpty(),
            r?.qor15Communication?.toString().orEmpty(),
            r?.qor15Support?.toString().orEmpty(),
            r?.qor15Work?.toString().orEmpty(),
            r?.qor15EmotionControl?.toString().orEmpty(),
            r?.qor15Happiness?.toString().orEmpty(),
            r?.qor15ModeratePain?.toString().orEmpty(),
            r?.qor15SeverePain?.toString().orEmpty(),
            r?.qor15NauseaVomiting?.toString().orEmpty(),
            r?.qor15Anxiety?.toString().orEmpty(),
            r?.qor15Sadness?.toString().orEmpty(),
            r?.dizzinessScore?.toString().orEmpty(),
            r?.sedationScore?.toString().orEmpty(),
            r?.satisfactionScore?.toString().orEmpty(),
            sanitize(r?.freeText),
            at(r?.updatedAtEpochMs)
        ) + wardPatientTail(row.patient)
        return fields.joinToString(",")
    }

    private fun wardPatientTail(patient: PatientEntity): List<String> {
        val answers = patient.exitUsabilityAnswers()
        val fillUsability = patient.isWithdrawn &&
            !patient.exitSurveyRefused &&
            OutpatientUsability.isComplete(answers)
        val burdenAndLikert = if (fillUsability) {
            listOf(answers.burden0to10?.toString().orEmpty()) +
                answers.paddedLikert().map { it?.toString().orEmpty() }
        } else {
            List(1 + OutpatientUsability.LIKERT_COUNT) { "" }
        }
        return listOf("", "", "", "") +
            burdenAndLikert +
            listOf(
                flag(patient.isWithdrawn),
                patient.withdrawalReasonCode.orEmpty(),
                at(patient.withdrawnAtEpochMs.takeIf { it > 0L }),
                if (patient.isWithdrawn) flag(patient.exitSurveyRefused) else ""
            )
    }

    private fun outpatientLine(
        visit: OutpatientQorVisitEntity,
        deviceLabel: String,
        appVersion: String
    ): String {
        val scores = visit.qor15Scores()
        val fields = listOf(
            ExportRecordKind.OUTPATIENT,
            "",
            visit.patientRegistrationNumber,
            "",
            sanitizePlain(deviceLabel),
            appVersion,
            "",
            OutpatientExport.TIMEPOINT,
            "",
            flag(true),
            ExportStatus.COMPLETED,
            flag(true),
            "",
            "",
            at(visit.formOpenedAtEpochMs),
            at(visit.submittedAtEpochMs),
            visit.timeToCompleteSec?.toString().orEmpty(),
            FormTelemetry.activeFillSec(visit.activeFillMs)?.toString().orEmpty(),
            "",
            "",
            "",
            "",
            "",
            "",
            "",
            "",
            "",
            "",
            Qor15Scoring.total(scores)?.toString().orEmpty(),
            scores.getOrNull(0)?.toString().orEmpty(),
            scores.getOrNull(1)?.toString().orEmpty(),
            scores.getOrNull(2)?.toString().orEmpty(),
            scores.getOrNull(3)?.toString().orEmpty(),
            scores.getOrNull(4)?.toString().orEmpty(),
            scores.getOrNull(5)?.toString().orEmpty(),
            scores.getOrNull(6)?.toString().orEmpty(),
            scores.getOrNull(7)?.toString().orEmpty(),
            scores.getOrNull(8)?.toString().orEmpty(),
            scores.getOrNull(9)?.toString().orEmpty(),
            scores.getOrNull(10)?.toString().orEmpty(),
            scores.getOrNull(11)?.toString().orEmpty(),
            scores.getOrNull(12)?.toString().orEmpty(),
            scores.getOrNull(13)?.toString().orEmpty(),
            scores.getOrNull(14)?.toString().orEmpty(),
            "",
            "",
            "",
            "",
            at(visit.updatedAtEpochMs),
            visit.ageYears.toString(),
            visit.sexCode,
            date(visit.administeredOnEpochMs),
            visit.painControlSatisfaction7?.toString().orEmpty(),
            visit.usabilityGlobalBurden0to10?.toString().orEmpty()
        ) + visit.usabilityAnswers().paddedLikert().map { it?.toString().orEmpty() } +
            listOf("", "", "", "")
        return fields.joinToString(",")
    }

    private fun at(epochMs: Long?): String = ExportDateTimes.format(epochMs, zoneId)

    private fun date(epochMs: Long?): String = ExportDateTimes.formatDate(epochMs, zoneId)

    private fun flag(value: Boolean): String = if (value) "1" else "0"

    private fun optionalFlag(value: Boolean?): String = when (value) {
        null -> ""
        true -> "1"
        false -> "0"
    }

    private fun sanitize(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return "\"" + text.replace("\"", "\"\"") + "\""
    }

    private fun sanitizePlain(text: String): String {
        if (text.isBlank()) return ""
        if (text.contains(',') || text.contains('"')) return sanitize(text)
        return text
    }
}
