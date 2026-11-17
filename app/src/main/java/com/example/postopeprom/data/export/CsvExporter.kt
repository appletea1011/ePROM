package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.domain.DischargeDayQorRescue
import com.example.postopeprom.domain.FormTelemetry
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.Qor15Scoring
import com.example.postopeprom.domain.QorMakeup
import com.example.postopeprom.domain.StudyIds
import java.time.ZoneId

data class ExportRow(
    val patient: PatientEntity,
    val assessment: com.example.postopeprom.data.local.entity.AssessmentEntity,
    val response: com.example.postopeprom.data.local.entity.PromResponseEntity?,
    val editableWindowClosed: Boolean,
    val selectedAlarmEpochMs: Long? = null,
    val submittedBeforeAlarm: Boolean? = null,
    val alarmShownCount: Int = 0,
    val alarmSuppressedDndCount: Int = 0,
    val surgeryEndEpochMs: Long? = null,
    val deviceLabel: String = "",
    val appVersion: String = "",
    val missingReason: String? = null,
    val formOpenedAtEpochMs: Long? = null,
    val timeToCompleteSec: Int? = null,
    val activeFillSec: Int? = null,
    val qor15Total: Int? = null,
    val dndUnalertedOpportunity: Boolean? = null,
    val dndChangeCount: Int = 0,
    /** 지금 입력 창에서 알람이 처음 울린 시각(export_version 20). */
    val firstAlarmShownEpochMs: Long? = null,
    val status: String = when {
        assessment.patientFinalized -> ExportStatus.COMPLETED
        MissingReason.fromCode(missingReason ?: assessment.missingReason) == MissingReason.REFUSED ->
            ExportStatus.MISSED
        patient.isWithdrawn -> ExportStatus.MISSED
        else -> assessment.status.name.lowercase()
    }
) {
    val recordKind: String = ExportRecordKind.INPATIENT

    val timepoint: String = AppConstants.timepointShortLabel(assessment.targetHour)

    val isPreop: Boolean = assessment.targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR

    val openedAtEpochMs: Long? = ExportSchema.openedAtEpochMs(
        assessment.questionnaireOpenDatetimeEpochMs,
        formOpenedAtEpochMs
    )
}

data class AnalysisCsvBundle(
    val patients: String,
    val assessments: String,
    val outpatientVisits: String
)

class CsvExporter(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {
    fun exportBundle(
        rows: List<ExportRow>,
        outpatientVisits: List<OutpatientQorVisitEntity> = emptyList()
    ): AnalysisCsvBundle = AnalysisCsvBundle(
        patients = exportPatients(rows),
        assessments = exportAssessments(rows),
        outpatientVisits = exportOutpatientVisits(outpatientVisits)
    )

    fun exportPatients(rows: List<ExportRow>): String {
        val patients = rows
            .distinctBy { it.patient.studyId }
            .sortedBy { it.patient.studyId }
        return csv(ExportSchema.patientHeader, patients.map { row ->
            patientCells(row.patient, row.surgeryEndEpochMs, row.dndChangeCount)
        })
    }

    fun exportAssessments(rows: List<ExportRow>): String =
        csv(ExportSchema.assessmentHeader, rows.map { assessmentLine(it) })

    /**
     * 보내기 파일(export_version 20). 태블릿 한 대 = CSV 한 개. 1행 = 설문 1회.
     * 병동 환자의 수술전·12시점 행 뒤에 외래 방문 행(timepoint=outpatient)을 붙이고, Study ID 순으로 둡니다.
     * Study ID 없는 외래는 맨 뒤입니다. 칸 순서는 [ExportSchema.exportHeader].
     */
    fun exportAll(
        rows: List<ExportRow>,
        outpatientVisits: List<OutpatientQorVisitEntity>,
        history: AnalysisSideDatasets,
        deviceLabel: String,
        exportedAtEpochMs: Long,
        appVersion: String
    ): String {
        val device = deviceLabel.trim()
        val common = mapOf("device_label" to device, "exported_at" to at(exportedAtEpochMs), "app_version" to appVersion)
        val sortable = mutableListOf<Pair<Triple<String, Int, String>, Map<String, String>>>()

        rows.groupBy { it.patient.studyId }.forEach { (studyId, patientRows) ->
            val first = patientRows.first()
            val patient = ExportSchema.patientExportColumns.zip(
                patientCells(first.patient, first.surgeryEndEpochMs, first.dndChangeCount).drop(1)
            ).toMap() + historyCells(studyId, history)
            patientRows.forEach { row ->
                val values = ExportSchema.assessmentHeader.zip(assessmentLine(row)).toMap() + patient + common + mapOf(
                    "patient_registration_number" to row.patient.patientRegistrationNumber,
                    "first_alarm_shown_at" to if (row.isPreop) "" else at(row.firstAlarmShownEpochMs)
                )
                sortable += Triple(studyId, row.assessment.targetHour, "") to values
            }
        }
        outpatientVisits.forEach { visit ->
            val values = ExportSchema.outpatientHeader.zip(outpatientLine(visit, device)).toMap() + common + mapOf(
                "timepoint" to ExportSchema.OUTPATIENT_TIMEPOINT,
                "status" to ExportStatus.COMPLETED,
                "group_name" to visit.studyId?.let { StudyIds.parse(it)?.study }.orEmpty()
            )
            val order = date(visit.administeredOnEpochMs) + visit.submittedAtEpochMs + visit.visitId
            sortable += Triple(visit.studyId ?: "￿", Int.MAX_VALUE, order) to values
        }

        return csv(
            ExportSchema.exportHeader,
            sortable.sortedWith(compareBy({ it.first.first }, { it.first.second }, { it.first.third }))
                .map { (_, values) -> ExportSchema.exportHeader.map { values[it].orEmpty() } }
        )
    }

    /** 환자 단위 수정 이력 요약. 처음 T0, T0 수정 횟수, 예전 Study ID(바뀐 순서, ; 구분), 마지막 Study ID 수정 시각. */
    private fun historyCells(studyId: String, history: AnalysisSideDatasets): Map<String, String> {
        val t0 = history.surgeryEndChanges.filter { it.studyId == studyId }.sortedBy { it.changedAtEpochMs }
        val ids = history.studyIdChanges.filter { it.studyId == studyId }.sortedBy { it.changedAtEpochMs }
        return mapOf(
            "surgery_end_original_at" to at(t0.firstOrNull()?.previousSurgeryEndEpochMs),
            "surgery_end_change_count" to t0.size.toString(),
            "previous_study_ids" to ids.joinToString(";") { it.previousStudyId },
            "study_id_changed_at" to at(ids.lastOrNull()?.changedAtEpochMs)
        )
    }

    fun exportOutpatientVisits(visits: List<OutpatientQorVisitEntity>, deviceLabel: String = ""): String {
        val sorted = visits.sortedWith(
            compareBy({ it.visitId }, { it.administeredOnEpochMs }, { it.submittedAtEpochMs })
        )
        return csv(ExportSchema.outpatientHeader, sorted.map { outpatientLine(it, deviceLabel.trim()) })
    }

    /** 환자 단위 칸(예전 patients 표). 병동 파일 뒤쪽 칸이 이 값을 씁니다. */
    internal fun patientCells(
        patient: PatientEntity,
        surgeryEndEpochMs: Long?,
        dndChangeCount: Int
    ): List<String> {
        val answers = patient.exitUsabilityAnswers()
        val fillUsability = patient.isWithdrawn &&
            !patient.exitSurveyRefused &&
            OutpatientUsability.isComplete(answers)
        val usability = if (fillUsability) {
            listOf(answers.burden0to10?.toString().orEmpty()) +
                answers.paddedLikert().map { it?.toString().orEmpty() }
        } else {
            List(1 + OutpatientUsability.LIKERT_COUNT) { "" }
        }
        return listOf(
            patient.studyId,
            patient.groupName,
            at(surgeryEndEpochMs),
            patient.t0ActivationStatus.orEmpty(),
            at(patient.t0ActivationDatetimeEpochMs),
            patient.activationFailureReason.orEmpty(),
            sanitizePlain(patient.activationFailureOtherText.orEmpty()),
            patient.digitalSelfEfficacy1to5?.toString().orEmpty(),
            patient.onboardingAssistanceLevel?.toString().orEmpty(),
            at(patient.dischargeDatetimeEpochMs),
            optionalFlag(patient.dndInitialEnabled),
            patient.dndInitialStartMinuteOfDay?.toString().orEmpty(),
            patient.dndInitialEndMinuteOfDay?.toString().orEmpty(),
            dndChangeCount.toString(),
            flag(patient.isWithdrawn),
            patient.withdrawalReasonCode.orEmpty(),
            at(patient.withdrawnAtEpochMs.takeIf { it > 0L }),
            if (patient.isWithdrawn) flag(patient.exitSurveyRefused) else ""
        ) + usability + listOf(
            sanitizePlain(patient.staffNote),
            sanitizePlain(patient.patientExperienceComment.orEmpty())
        )
    }

    private fun assessmentLine(row: ExportRow): List<String> {
        val r = row.response
        val hasAlarm = !row.isPreop
        val scores = r?.let {
            listOf(
                it.qor15Breathing,
                it.qor15Eating,
                it.qor15Resting,
                it.qor15Sleeping,
                it.qor15Hygiene,
                it.qor15Communication,
                it.qor15Support,
                it.qor15Work,
                it.qor15EmotionControl,
                it.qor15Happiness,
                it.qor15ModeratePain,
                it.qor15SeverePain,
                it.qor15NauseaVomiting,
                it.qor15Anxiety,
                it.qor15Sadness
            )
        } ?: List(15) { null }
        return listOf(
            row.patient.studyId,
            row.timepoint,
            row.status,
            ExportSchema.exportMissingReason(row.missingReason),
            if (row.isPreop) "" else at(row.assessment.plannedTimeEpochMs),
            at(row.openedAtEpochMs),
            at(row.assessment.firstResponseDatetimeEpochMs),
            at(if (row.assessment.patientFinalized) r?.submittedAtEpochMs else null),
            row.activeFillSec?.toString().orEmpty(),
            row.assessment.questionnaireResumeCount?.toString().orEmpty(),
            at(row.selectedAlarmEpochMs),
            if (hasAlarm) row.alarmShownCount.toString() else "",
            if (hasAlarm) row.alarmSuppressedDndCount.toString() else "",
            optionalFlag(row.dndUnalertedOpportunity),
            r?.painRestNrs?.toString().orEmpty(),
            r?.painMovementNrs?.toString().orEmpty(),
            r?.nauseaScore?.toString().orEmpty(),
            if (r?.vomitingAnswered == true) r.vomitingCount?.toString().orEmpty() else "",
            if (r?.bowelGasAnswered == true) flag(r.bowelGasPassed) else "",
            row.qor15Total?.toString().orEmpty()
        ) + scores.map { it?.toString().orEmpty() } + listOf(
            r?.dizzinessScore?.toString().orEmpty(),
            r?.sedationScore?.toString().orEmpty(),
            if (row.assessment.preDischargeQorRescue) "1" else "0",
            at(row.assessment.qorRescueSubmittedAtEpochMs),
            if (row.assessment.preDischargeQorRescue) {
                DischargeDayQorRescue.hoursSinceT0(
                    row.patient.surgeryEndTimeEpochMs,
                    row.assessment.qorRescueSubmittedAtEpochMs ?: 0L
                ).orEmpty()
            } else {
                ""
            },
            QorMakeup.exportValue(
                row.assessment.targetHour,
                row.assessment.patientFinalized,
                scores.any { it != null }
            )
        )
    }

    private fun outpatientLine(visit: OutpatientQorVisitEntity, deviceLabel: String): List<String> {
        val scores = visit.qor15Scores()
        return listOf(
            visit.visitId,
            visit.studyId.orEmpty(),
            visit.patientRegistrationNumber,
            deviceLabel,
            at(visit.formOpenedAtEpochMs),
            at(visit.submittedAtEpochMs),
            FormTelemetry.activeFillSec(visit.activeFillMs)?.toString().orEmpty(),
            visit.ageYears.toString(),
            visit.sexCode,
            date(visit.administeredOnEpochMs),
            visit.painControlSatisfaction7?.toString().orEmpty(),
            Qor15Scoring.total(scores)?.toString().orEmpty()
        ) + scores.map { it?.toString().orEmpty() } +
            listOf(visit.usabilityGlobalBurden0to10?.toString().orEmpty()) +
            visit.usabilityAnswers().paddedLikert().map { it?.toString().orEmpty() }
    }

    private fun csv(header: List<String>, rows: List<List<String>>): String = buildString {
        append('\uFEFF')
        appendLine(header.joinToString(","))
        rows.forEach { line ->
            require(line.size == header.size) {
                "CSV 열 수 불일치: header=${header.size} line=${line.size}"
            }
            appendLine(line.joinToString(",") { CsvCells.escape(it) })
        }
    }

    private fun at(epochMs: Long?): String = ExportDateTimes.format(epochMs, zoneId)

    private fun date(epochMs: Long?): String = ExportDateTimes.formatDate(epochMs, zoneId)

    private fun flag(value: Boolean): String = if (value) "1" else "0"

    private fun optionalFlag(value: Boolean?): String = when (value) {
        null -> ""
        true -> "1"
        false -> "0"
    }

    private fun sanitizePlain(text: String): String = CsvCells.formulaSafe(text)
}
