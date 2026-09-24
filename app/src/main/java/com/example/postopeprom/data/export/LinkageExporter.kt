package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.OutpatientQorVisitEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.domain.ExportInclusion

object LinkageExporter {
    const val TYPE_WARD = "ward"
    const val TYPE_OUTPATIENT = "outpatient"

    val header: List<String> = listOf(
        "export_id",
        "generated_at",
        "linkage_record_type",
        "study_id",
        "visit_id",
        "patient_registration_number"
    )

    fun export(
        patients: List<PatientEntity>,
        outpatientVisits: List<OutpatientQorVisitEntity> = emptyList(),
        exportId: String,
        generatedAt: String
    ): String {
        val ward = patients
            .sortedBy { it.studyId }
            .map { patient ->
                listOf(
                    exportId,
                    generatedAt,
                    TYPE_WARD,
                    patient.studyId,
                    "",
                    patient.patientRegistrationNumber
                )
            }
        val outpatient = outpatientVisits
            .filter { ExportInclusion.includeOutpatientVisit(it.isDraft) }
            .sortedBy { it.visitId }
            .map { visit ->
                listOf(
                    exportId,
                    generatedAt,
                    TYPE_OUTPATIENT,
                    "",
                    visit.visitId,
                    visit.patientRegistrationNumber
                )
            }
        return buildString {
            append('\uFEFF')
            appendLine(header.joinToString(","))
            (ward + outpatient).forEach { row ->
                appendLine(row.joinToString(",") { CsvCells.escape(it) })
            }
        }
    }

    fun containsOutcomeOrEventColumns(csv: String): Boolean {
        val first = csv.lineSequence().firstOrNull().orEmpty().lowercase()
        val banned = listOf(
            "pain_rest", "qor15", "missing_reason", "dnd", "notification",
            "usability", "free_text", "alarm_", "age_years", "sex",
            "administered", "status"
        )
        return banned.any { first.contains(it) }
    }
}
