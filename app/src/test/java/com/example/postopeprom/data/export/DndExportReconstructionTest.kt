package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.NotificationJobEntity
import com.example.postopeprom.data.local.entity.NotificationPolicyHistoryEntity
import com.example.postopeprom.domain.DndPolicyChangeEvent
import com.example.postopeprom.domain.DndPolicyHistory
import com.example.postopeprom.domain.DndPolicySnapshot
import com.example.postopeprom.domain.DndUnalertedOpportunity
import com.example.postopeprom.domain.NotificationLifecycleType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DndExportReconstructionTest {

    @Test
    fun raw_history_and_posted_zero_reconstructs_primary_exclusion() {
        val windowStart = epoch(2026, 9, 14, 23, 0)
        val windowEnd = epoch(2026, 9, 15, 6, 59)
        val history = listOf(
            NotificationPolicyHistoryEntity(
                historyId = "h0",
                changedAtEpochMs = windowStart - 3_600_000L,
                changedBy = "enrollment",
                prevDndStartMinuteOfDay = null,
                prevDndEndMinuteOfDay = null,
                newDndStartMinuteOfDay = 23 * 60,
                newDndEndMinuteOfDay = 7 * 60,
                reason = "initial",
                studyId = "Welpass-001",
                prevDndEnabled = null,
                newDndEnabled = true,
                eventKind = "initial"
            )
        )
        val events = emptyList<NotificationJobEntity>()
        val csv = AnalysisEventsExporter.dndHistoryCsv(history)
        assertTrue(csv.contains("Welpass-001"))
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(csv))
        assertFalse(AnalysisEventsExporter.containsDirectIdentifier(
            AnalysisEventsExporter.notificationCsv(events)
        ))
        val reconstructed = reconstruct(history)
        val posted = events.count { NotificationLifecycleType.isPostedOrShown(it.eventType) }
        assertTrue(DndUnalertedOpportunity.isTrue(reconstructed, windowStart, windowEnd, posted))
    }

    @Test
    fun posted_shown_event_blocks_exclusion_even_in_full_dnd() {
        val windowStart = epoch(2026, 9, 14, 23, 0)
        val windowEnd = epoch(2026, 9, 15, 6, 59)
        val history = listOf(
            NotificationPolicyHistoryEntity(
                historyId = "h0",
                changedAtEpochMs = windowStart - 1,
                changedBy = "admin",
                prevDndStartMinuteOfDay = null,
                prevDndEndMinuteOfDay = null,
                newDndStartMinuteOfDay = 23 * 60,
                newDndEndMinuteOfDay = 7 * 60,
                reason = "initial",
                studyId = "S1",
                newDndEnabled = true,
                eventKind = "initial"
            )
        )
        val events = listOf(
            NotificationJobEntity(
                jobId = "n1",
                assessmentId = "S1-4",
                scheduledAtEpochMs = windowStart + 1,
                firedAtEpochMs = windowStart + 1,
                status = "shown",
                studyId = "S1",
                eventType = NotificationLifecycleType.PostedShown.code,
                actualPostedTimestampEpochMs = windowStart + 1
            )
        )
        val reconstructed = reconstruct(history)
        val posted = events.count { NotificationLifecycleType.isPostedOrShown(it.eventType) }
        assertFalse(DndUnalertedOpportunity.isTrue(reconstructed, windowStart, windowEnd, posted))
    }

    private fun reconstruct(
        history: List<NotificationPolicyHistoryEntity>
    ): List<DndPolicySnapshot> {
        val initialRow = history.firstOrNull { it.eventKind == "initial" }
        val initial = initialRow?.let {
            DndPolicySnapshot(
                enabled = it.newDndEnabled == true,
                startMinuteOfDay = it.newDndStartMinuteOfDay ?: 1380,
                endMinuteOfDay = it.newDndEndMinuteOfDay ?: 420,
                effectiveFromEpochMs = it.changedAtEpochMs
            )
        }
        val changes = history.filter { it.eventKind != "initial" }.map { row ->
            DndPolicyChangeEvent(
                eventId = row.historyId,
                changedDatetimeEpochMs = row.changedAtEpochMs,
                enabled = row.newDndEnabled == true,
                startMinuteOfDay = row.newDndStartMinuteOfDay ?: 1380,
                endMinuteOfDay = row.newDndEndMinuteOfDay ?: 420,
                previousEnabled = row.prevDndEnabled,
                previousStartMinuteOfDay = row.prevDndStartMinuteOfDay,
                previousEndMinuteOfDay = row.prevDndEndMinuteOfDay
            )
        }
        return DndPolicyHistory.timeline(initial, changes)
    }

    private fun epoch(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, min)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
