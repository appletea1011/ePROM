package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.PatientEntity
import java.time.ZoneId

object LinkageExporter {
    val header: List<String> = listOf(
        "export_id",
        "generated_at",
        "study_id",
        "patient_registration_number"
    )

    fun export(
        patients: List<PatientEntity>,
        exportId: String,
        generatedAt: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val lines = patients
            .sortedBy { it.studyId }
            .map { patient ->
                listOf(
                    exportId,
                    generatedAt,
                    patient.studyId,
                    patient.patientRegistrationNumber
                ).joinToString(",")
            }
        return buildString {
            append('\uFEFF')
            appendLine(header.joinToString(","))
            lines.forEach(::appendLine)
        }
    }

    fun containsOutcomeOrEventColumns(csv: String): Boolean {
        val first = csv.lineSequence().firstOrNull().orEmpty().lowercase()
        val banned = listOf(
            "pain_rest", "qor15", "missing_reason", "dnd", "notification",
            "usability", "free_text", "alarm_"
        )
        return banned.any { first.contains(it) }
    }
}
