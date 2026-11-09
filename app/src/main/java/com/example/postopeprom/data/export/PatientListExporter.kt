package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.domain.ExportInclusion
import com.example.postopeprom.domain.StudyIds
import java.time.ZoneId

/**
 * 보내기 파일·폴더 이름(export_version 19).
 * 태블릿 구분은 기기 설정의 「기기 이름」을 씁니다. 비어 있으면 [UNNAMED_DEVICE].
 */
object ExportNames {
    const val UNNAMED_DEVICE = "기기이름없음"
    const val WARD_DIR = "병동"
    const val OUTPATIENT_DIR = "외래"

    private val unsafe = Regex("""[\\/:*?"<>|\s]+""")

    /** 파일 이름에 넣을 수 있게 바꿉니다. 공백·경로 문자는 밑줄로. */
    fun safePart(text: String): String =
        text.trim().replace(unsafe, "_").trim('_')

    fun deviceTag(deviceLabel: String): String =
        safePart(deviceLabel).ifBlank { UNNAMED_DEVICE }

    fun analysisFolder(deviceTag: String, timestamp: String): String = "ePROM_${deviceTag}_$timestamp"

    fun listFileName(deviceTag: String, timestamp: String): String = "ePROM_목록_${deviceTag}_$timestamp.csv"

    fun listManifestName(deviceTag: String, timestamp: String): String =
        "ePROM_목록_${deviceTag}_${timestamp}_manifest.json"

    fun wardFile(studyId: String, deviceTag: String): String =
        "$WARD_DIR/${safePart(studyId)}_$deviceTag.csv"

    /** 외래 파일 기본 이름. 같은 이름이 겹치면 호출하는 쪽이 방문 키 앞부분을 붙입니다. */
    fun outpatientFileStem(studyId: String?, administeredOnCompact: String, deviceTag: String): String {
        val id = studyId?.let { safePart(it) }?.ifBlank { null } ?: StudyIds.NO_STUDY_ID_FILE_TAG
        val date = administeredOnCompact.ifBlank { "날짜없음" }
        return "$OUTPATIENT_DIR/${id}_${date}_$deviceTag"
    }
}

/**
 * 목록(제한 파일). 이 태블릿의 Study ID 1개 = 1줄. 등록번호가 있어 분석 폴더와 따로 저장하고 분석·LLM에 넣지 않습니다.
 *
 * - ward: 이 태블릿에 병동 기록이 있는 Study ID. 같은 Study ID의 외래 방문이 있으면 외래 요약 칸을 채웁니다.
 * - outpatient_only: 외래 방문만 있고 이 태블릿에는 병동 기록이 없는 Study ID(다른 태블릿에서 병동 진행).
 * - outpatient_no_study_id: Study ID 없이 시행한 외래 방문 1건.
 *
 * 태블릿끼리 대조는 여러 태블릿의 목록을 모은 뒤 study_id 와 patient_registration_number 로 합니다.
 */
class PatientListExporter(
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val csvExporter: CsvExporter = CsvExporter(zoneId)
) {
    fun export(
        patients: List<PatientEntity>,
        rows: List<ExportRow>,
        outpatientVisits: List<OutpatientQorVisitEntity>,
        deviceLabel: String,
        exportedAt: String
    ): String {
        val header = ExportSchema.patientListHeader
        val rowsByStudy = rows.groupBy { it.patient.studyId }
        val submitted = outpatientVisits
            .filter { ExportInclusion.includeOutpatientVisit(it.isDraft) }
            .sortedWith(compareBy({ it.administeredOnEpochMs }, { it.submittedAtEpochMs }, { it.visitId }))
        val visitsByStudy = submitted.filter { it.studyId != null }.groupBy { it.studyId!! }
        val wardIds = patients.map { it.studyId }.toSet()

        val lines = mutableListOf<List<String>>()
        patients.sortedBy { it.studyId }.forEach { patient ->
            val patientRows = rowsByStudy[patient.studyId].orEmpty()
            val first = patientRows.firstOrNull()
            val patientCells = csvExporter.patientCells(
                patient = patient,
                surgeryEndEpochMs = first?.surgeryEndEpochMs ?: patient.surgeryEndTimeEpochMs.takeIf { it > 0L },
                dndChangeCount = first?.dndChangeCount ?: 0
            )
            val statusByTimepoint = patientRows.associate { it.timepoint to it.status }
            val statuses = ExportSchema.listStatusColumns.map { column ->
                statusByTimepoint[column.removePrefix("status_")].orEmpty()
            }
            val completed = patientRows.count { !it.isPreop && it.status == ExportStatus.COMPLETED }
            lines += listOf(
                deviceLabel,
                exportedAt,
                TYPE_WARD,
                patient.studyId,
                patient.groupName,
                patient.patientRegistrationNumber
            ) + patientCells.drop(2) + statuses + listOf(completed.toString()) +
                outpatientSummary(visitsByStudy[patient.studyId].orEmpty())
        }
        visitsByStudy
            .filterKeys { it !in wardIds }
            .toSortedMap()
            .forEach { (studyId, visits) ->
                lines += outpatientOnlyLine(
                    type = TYPE_OUTPATIENT_ONLY,
                    studyId = studyId,
                    visits = visits,
                    deviceLabel = deviceLabel,
                    exportedAt = exportedAt
                )
            }
        submitted.filter { it.studyId == null }.forEach { visit ->
            lines += outpatientOnlyLine(
                type = TYPE_OUTPATIENT_NO_STUDY_ID,
                studyId = null,
                visits = listOf(visit),
                deviceLabel = deviceLabel,
                exportedAt = exportedAt
            )
        }

        return buildString {
            append('\uFEFF')
            appendLine(header.joinToString(","))
            lines.forEach { line ->
                require(line.size == header.size) {
                    "목록 열 수 불일치: header=${header.size} line=${line.size}"
                }
                appendLine(line.joinToString(",") { CsvCells.escape(it) })
            }
        }
    }

    private fun outpatientOnlyLine(
        type: String,
        studyId: String?,
        visits: List<OutpatientQorVisitEntity>,
        deviceLabel: String,
        exportedAt: String
    ): List<String> {
        val latest = visits.last()
        val group = studyId?.let { StudyIds.parse(it)?.study }.orEmpty()
        val patientBlank = List(ExportSchema.patientHeader.size - 2) { "" }
        val statusBlank = List(ExportSchema.listStatusColumns.size) { "" }
        return listOf(
            deviceLabel,
            exportedAt,
            type,
            studyId.orEmpty(),
            group,
            latest.patientRegistrationNumber
        ) + patientBlank + statusBlank + listOf("") + outpatientSummary(visits)
    }

    private fun outpatientSummary(visits: List<OutpatientQorVisitEntity>): List<String> {
        if (visits.isEmpty()) return listOf("0", "", "")
        return listOf(
            visits.size.toString(),
            ExportDateTimes.formatDate(visits.last().administeredOnEpochMs, zoneId),
            visits.joinToString(";") { it.visitId }
        )
    }

    companion object {
        const val TYPE_WARD = "ward"
        const val TYPE_OUTPATIENT_ONLY = "outpatient_only"
        const val TYPE_OUTPATIENT_NO_STUDY_ID = "outpatient_no_study_id"

        /** 목록에 넣지 않는 시점별 결과 칸. 등록번호가 있는 파일에 건강 결과를 모으지 않습니다. */
        private val outcomeFragments = listOf(
            "pain_rest", "pain_movement", "nausea", "vomiting", "qor15", "dizziness", "sedation",
            "free_text", "age_years", "sex", "pain_control"
        )

        fun containsOutcomeColumns(csv: String): Boolean {
            val first = csv.lineSequence().firstOrNull().orEmpty().lowercase()
            return outcomeFragments.any { first.contains(it) }
        }
    }
}
