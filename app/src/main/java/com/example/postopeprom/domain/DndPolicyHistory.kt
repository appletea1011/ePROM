package com.example.postopeprom.domain

data class DndPolicySnapshot(
    val enabled: Boolean,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val effectiveFromEpochMs: Long,
    val eventId: String? = null,
    val incompleteLegacy: Boolean = false
)

data class DndPolicyChangeEvent(
    val eventId: String,
    val changedDatetimeEpochMs: Long,
    val enabled: Boolean,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val previousEnabled: Boolean? = null,
    val previousStartMinuteOfDay: Int? = null,
    val previousEndMinuteOfDay: Int? = null,
    val changeReason: String? = null,
    val changedBy: String? = null
)

object DndPolicyHistory {
    const val SAMPLE_STEP_MS = 60_000L

    fun timeline(
        initial: DndPolicySnapshot?,
        changes: List<DndPolicyChangeEvent>
    ): List<DndPolicySnapshot> {
        val ordered = changes.sortedBy { it.changedDatetimeEpochMs }
        val out = mutableListOf<DndPolicySnapshot>()
        if (initial != null) out += initial
        for (change in ordered) {
            out += DndPolicySnapshot(
                enabled = change.enabled,
                startMinuteOfDay = change.startMinuteOfDay,
                endMinuteOfDay = change.endMinuteOfDay,
                effectiveFromEpochMs = change.changedDatetimeEpochMs,
                eventId = change.eventId
            )
        }
        return out.sortedBy { it.effectiveFromEpochMs }
    }

    fun effectiveAt(timeline: List<DndPolicySnapshot>, epochMs: Long): DndPolicySnapshot? {
        return timeline
            .filter { it.effectiveFromEpochMs <= epochMs }
            .maxByOrNull { it.effectiveFromEpochMs }
    }

    fun isMinuteCovered(epochMs: Long, snapshot: DndPolicySnapshot): Boolean {
        if (!snapshot.enabled) return false
        return ReminderDndAligner.isInDndAt(
            epochMs = epochMs,
            dndStartMinuteOfDay = snapshot.startMinuteOfDay,
            dndEndMinuteOfDay = snapshot.endMinuteOfDay,
            enabled = true
        )
    }

    fun coversEntireWindow(
        timeline: List<DndPolicySnapshot>,
        windowStartInclusive: Long,
        windowEndInclusive: Long
    ): Boolean {
        if (windowEndInclusive < windowStartInclusive) return false
        var t = windowStartInclusive
        while (t <= windowEndInclusive) {
            val snap = effectiveAt(timeline, t) ?: return false
            if (!isMinuteCovered(t, snap)) return false
            t += SAMPLE_STEP_MS
        }
        return true
    }
}
