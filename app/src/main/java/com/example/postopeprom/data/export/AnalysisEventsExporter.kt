package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.AppDatabase
import com.example.postopeprom.data.local.entity.FollowUpEventEntity
import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.data.local.entity.StudyIdHistoryEntity
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity
import com.example.postopeprom.domain.StudyProtocol
import java.time.ZoneId

data class AnalysisProvenance(
    val exportId: String,
    val generatedAt: String,
    val timezone: String,
    val appVersion: String,
    val roomSchemaVersion: Int = AppDatabase.SCHEMA_VERSION,
    val protocolVersion: String = StudyProtocol.PROTOCOL_VERSION,
    val instrumentVersion: String = StudyProtocol.INSTRUMENT_VERSION,
    val configurationVersion: String = StudyProtocol.CONFIGURATION_VERSION,
    val gitCommit: String = ""
)

data class AnalysisSideDatasets(
    val notificationJobs: List<NotificationJobEntity> = emptyList(),
    val dndHistory: List<NotificationPolicyHistoryEntity> = emptyList(),
    val followUps: List<FollowUpEventEntity> = emptyList(),
    val surgeryEndChanges: List<SurgeryEndHistoryEntity> = emptyList(),
    val studyIdChanges: List<StudyIdHistoryEntity> = emptyList()
)

object AnalysisEventsExporter {
    val notificationHeader: List<String> = listOf(
        "event_id",
        "study_id",
        "assessment_id",
        "target_hour",
        "event_type",
        "intended_at",
        "os_scheduled_at",
        "fired_or_posted_at",
        "recorded_at",
        "suppressed",
        "suppression_reason",
        "rescheduled_destination_at",
        "source_event_id",
        "dnd_enabled_snapshot",
        "dnd_start_snapshot",
        "dnd_end_snapshot",
        "window_start_at",
        "window_end_at",
        "app_version"
    )

    val dndHistoryHeader: List<String> = listOf(
        "dnd_policy_event_id",
        "study_id",
        "event_kind",
        "changed_at",
        "changed_by",
        "prev_enabled",
        "prev_start_minute",
        "prev_end_minute",
        "new_enabled",
        "new_start_minute",
        "new_end_minute",
        "change_reason"
    )

    val followUpHeader: List<String> = listOf(
        "event_id",
        "study_id",
        "status",
        "event_at",
        "initiator",
        "primary_reason",
        "detail_reason",
        "is_temporary",
        "interruption_start_at",
        "interruption_end_at",
        "resumption_at",
        "resolved",
        "affected_assessment_id",
        "free_text"
    )

    val provenanceHeader: List<String> = listOf(
        "export_id",
        "generated_at",
        "timezone",
        "app_version",
        "room_schema_version",
        "protocol_version",
        "instrument_version",
        "configuration_version"
    )

    private fun csv(header: List<String>, rows: List<List<String>>): String = buildString {
        append('\uFEFF')
        appendLine(header.joinToString(","))
        rows.forEach { appendLine(it.joinToString(",") { CsvCells.escape(it) }) }
    }

    private fun cell(value: String?): String = value.orEmpty()

    private fun flag(value: Boolean?): String = when (value) {
        null -> ""
        true -> "1"
        false -> "0"
    }

    fun notificationCsv(
        events: List<NotificationJobEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = csv(
        notificationHeader,
        events.sortedBy { it.eventRecordedTimestampEpochMs ?: it.firedAtEpochMs ?: 0L }.map { e ->
            listOf(
                cell(e.jobId),
                cell(e.studyId),
                cell(e.assessmentId),
                e.targetHour?.toString().orEmpty(),
                cell(e.eventType),
                ExportDateTimes.format(e.intendedTimestampEpochMs, zoneId),
                ExportDateTimes.format(e.osScheduledTimestampEpochMs, zoneId),
                ExportDateTimes.format(e.actualPostedTimestampEpochMs ?: e.firedAtEpochMs, zoneId),
                ExportDateTimes.format(e.eventRecordedTimestampEpochMs, zoneId),
                flag(e.suppressed),
                cell(e.suppressionReason),
                ExportDateTimes.format(e.rescheduledDestinationEpochMs, zoneId),
                cell(e.sourceEventId),
                flag(e.dndEnabledSnapshot),
                e.dndStartSnapshot?.toString().orEmpty(),
                e.dndEndSnapshot?.toString().orEmpty(),
                ExportDateTimes.format(e.windowStartEpochMs, zoneId),
                ExportDateTimes.format(e.windowEndEpochMs, zoneId),
                cell(e.appVersion)
            )
        }
    )

    fun dndHistoryCsv(
        history: List<NotificationPolicyHistoryEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = csv(
        dndHistoryHeader,
        history.sortedBy { it.changedAtEpochMs }.map { h ->
            listOf(
                cell(h.historyId),
                cell(h.studyId),
                cell(h.eventKind),
                ExportDateTimes.format(h.changedAtEpochMs, zoneId),
                cell(h.changedBy),
                flag(h.prevDndEnabled),
                h.prevDndStartMinuteOfDay?.toString().orEmpty(),
                h.prevDndEndMinuteOfDay?.toString().orEmpty(),
                flag(h.newDndEnabled),
                h.newDndStartMinuteOfDay?.toString().orEmpty(),
                h.newDndEndMinuteOfDay?.toString().orEmpty(),
                cell(h.reason)
            )
        }
    )

    fun followUpCsv(
        events: List<FollowUpEventEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = csv(
        followUpHeader,
        events.sortedBy { it.eventDatetimeEpochMs }.map { e ->
            listOf(
                cell(e.eventId),
                cell(e.studyId),
                cell(e.status),
                ExportDateTimes.format(e.eventDatetimeEpochMs, zoneId),
                cell(e.initiator),
                cell(e.primaryReason),
                cell(e.detailReason),
                flag(e.isTemporary),
                ExportDateTimes.format(e.interruptionStartEpochMs, zoneId),
                ExportDateTimes.format(e.interruptionEndEpochMs, zoneId),
                ExportDateTimes.format(e.resumptionDatetimeEpochMs, zoneId),
                flag(e.resolved),
                cell(e.affectedAssessmentId),
                cell(e.freeText)
            )
        }
    )

    fun provenanceCsv(provenance: AnalysisProvenance): String = csv(
        provenanceHeader,
        listOf(
            listOf(
                cell(provenance.exportId),
                cell(provenance.generatedAt),
                cell(provenance.timezone),
                cell(provenance.appVersion),
                provenance.roomSchemaVersion.toString(),
                cell(provenance.protocolVersion),
                cell(provenance.instrumentVersion),
                cell(provenance.configurationVersion)
            )
        )
    )

    fun containsDirectIdentifier(csv: String): Boolean {
        val header = csv.lineSequence().firstOrNull().orEmpty().lowercase()
        return header.contains("patient_registration_number") ||
            header.contains("patient_name") ||
            header.contains("registration_number")
    }
}
