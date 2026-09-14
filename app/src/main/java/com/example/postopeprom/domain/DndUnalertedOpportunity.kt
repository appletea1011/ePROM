package com.example.postopeprom.domain

/**
 * Primary denominator exclusion. Not [MissingReason.QUIET_HOURS] and not
 * DND overlap ≥50%. Reconstructible from DND history + posted/shown events.
 */
object DndUnalertedOpportunity {
    fun isTrue(
        timeline: List<DndPolicySnapshot>,
        windowStartInclusive: Long,
        windowEndInclusive: Long,
        postedOrShownCount: Int
    ): Boolean {
        if (postedOrShownCount != 0) return false
        return DndPolicyHistory.coversEntireWindow(
            timeline = timeline,
            windowStartInclusive = windowStartInclusive,
            windowEndInclusive = windowEndInclusive
        )
    }
}
