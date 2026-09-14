package com.example.postopeprom.domain

data class QuestionnaireTelemetryState(
    val openEpochMs: Long? = null,
    val firstResponseEpochMs: Long? = null,
    val submissionEpochMs: Long? = null,
    val activeCompletionDurationMs: Long = 0L,
    val resumeCount: Int = 0,
    val activeStartedEpochMs: Long? = null,
    val lastInteractionEpochMs: Long? = null,
    val inactive: Boolean = true,
    val screenOff: Boolean = false
) {
    val elapsedCompletionDurationSec: Long?
        get() {
            val first = firstResponseEpochMs ?: return null
            val submit = submissionEpochMs ?: return null
            return ((submit - first) / 1000L).coerceAtLeast(0L)
        }

    val openingToSubmissionDurationSec: Long?
        get() {
            val open = openEpochMs ?: return null
            val submit = submissionEpochMs ?: return null
            return ((submit - open) / 1000L).coerceAtLeast(0L)
        }

    val activeCompletionDurationSec: Long
        get() = activeCompletionDurationMs / 1000L
}

object QuestionnaireTelemetry {
    const val INACTIVE_AFTER_MS = 10_000L
    const val RESUME_AFTER_MS = 30_000L

    fun onOpen(state: QuestionnaireTelemetryState, nowMs: Long): QuestionnaireTelemetryState {
        if (state.openEpochMs != null) return state
        return state.copy(openEpochMs = nowMs)
    }

    /** Draft restore / crash recovery. Does not count as a resume. */
    fun restore(
        openEpochMs: Long?,
        firstResponseEpochMs: Long?
    ): QuestionnaireTelemetryState = QuestionnaireTelemetryState(
        openEpochMs = openEpochMs,
        firstResponseEpochMs = firstResponseEpochMs
    )

    fun onInteraction(
        state: QuestionnaireTelemetryState,
        nowMs: Long,
        isFirstAnswer: Boolean
    ): QuestionnaireTelemetryState {
        var next = state
        val first = next.firstResponseEpochMs
        if (isFirstAnswer && first == null) {
            next = next.copy(firstResponseEpochMs = nowMs)
        }
        val last = next.lastInteractionEpochMs
        val gap = if (last != null) nowMs - last else null
        val shouldResume = last != null &&
            gap != null &&
            gap >= RESUME_AFTER_MS &&
            first != null &&
            nowMs != first
        if (shouldResume) {
            next = next.copy(resumeCount = next.resumeCount + 1)
        }
        next = closeActiveIfNeeded(next, nowMs)
        return next.copy(
            lastInteractionEpochMs = nowMs,
            inactive = false,
            activeStartedEpochMs = nowMs,
            screenOff = false
        )
    }

    fun onScreenOff(state: QuestionnaireTelemetryState, nowMs: Long): QuestionnaireTelemetryState {
        val closed = closeActiveIfNeeded(state, nowMs)
        return closed.copy(inactive = true, activeStartedEpochMs = null, screenOff = true)
    }

    fun onIdleCheck(state: QuestionnaireTelemetryState, nowMs: Long): QuestionnaireTelemetryState {
        val last = state.lastInteractionEpochMs ?: return state
        if (!state.inactive && nowMs - last >= INACTIVE_AFTER_MS) {
            return closeActiveIfNeeded(state, last + INACTIVE_AFTER_MS).copy(
                inactive = true,
                activeStartedEpochMs = null
            )
        }
        return state
    }

    fun onSubmit(state: QuestionnaireTelemetryState, nowMs: Long): QuestionnaireTelemetryState {
        val closed = closeActiveIfNeeded(state, nowMs)
        return closed.copy(
            submissionEpochMs = nowMs,
            inactive = true,
            activeStartedEpochMs = null
        )
    }

    private fun closeActiveIfNeeded(
        state: QuestionnaireTelemetryState,
        nowMs: Long
    ): QuestionnaireTelemetryState {
        val started = state.activeStartedEpochMs ?: return state
        val added = (nowMs - started).coerceAtLeast(0L)
        return state.copy(
            activeCompletionDurationMs = state.activeCompletionDurationMs + added,
            activeStartedEpochMs = null
        )
    }
}
