package com.example.postopeprom.domain

/**
 * 폼 단위 작성 시간.
 * 벽시계 소요([timeToCompleteSec])와, 입력이 끊기면 멈추는 활성 시간([FormActiveFillClock])을 함께 둡니다.
 */
object FormTelemetry {
    /** 이 시간 동안 입력·스크롤이 없으면 활성 타이머를 멈춥니다. */
    const val IDLE_PAUSE_MS = 10_000L

    fun timeToCompleteSec(openedAtEpochMs: Long?, submittedAtEpochMs: Long): Int? =
        openedAtEpochMs?.let { opened ->
            ((submittedAtEpochMs - opened).coerceAtLeast(0L) / 1000L).toInt()
        }

    fun activeFillSec(activeFillMs: Long?): Int? =
        activeFillMs?.let { (it / 1000L).toInt().coerceAtLeast(0) }
}

/** CSV/JSON에 어떤 행·응답을 넣을지. 초안·미제출 수술전 orphan은 준수율을 왜곡합니다. */
object ExportInclusion {
    fun includePromResponse(patientFinalized: Boolean, isDraft: Boolean): Boolean =
        patientFinalized && !isDraft

    fun includeOutpatientVisit(isDraft: Boolean): Boolean = !isDraft

    fun dropUnsubmittedPreop(
        isPreopOnly: Boolean,
        patientFinalized: Boolean,
        firstSubmittedAtEpochMs: Long?,
        missingReason: String? = null
    ): Boolean =
        isPreopOnly &&
            !patientFinalized &&
            firstSubmittedAtEpochMs == null &&
            missingReason.isNullOrBlank()
}

/**
 * 입력·스크롤이 이어지는 동안만 누적합니다.
 * [FormTelemetry.IDLE_PAUSE_MS] 이상 입력이 없거나 화면이 백그라운드면 멈췄다가,
 * 다음 입력에서 다시 셉니다.
 */
class FormActiveFillClock(
    private val idlePauseMs: Long = FormTelemetry.IDLE_PAUSE_MS
) {
    var accumulatedMs: Long = 0L
        private set
    private var lastMarkAt: Long? = null
    private var running: Boolean = false

    fun restore(accumulatedMs: Long) {
        this.accumulatedMs = accumulatedMs.coerceAtLeast(0L)
    }

    fun onInteraction(now: Long = System.currentTimeMillis()) {
        flush(now)
        running = true
        lastMarkAt = now
    }

    fun pause(now: Long = System.currentTimeMillis()) {
        flush(now)
        running = false
        lastMarkAt = null
    }

    fun snapshot(now: Long = System.currentTimeMillis()): Long {
        if (!running) return accumulatedMs
        val last = lastMarkAt ?: return accumulatedMs
        return accumulatedMs + countedDelta(last, now)
    }

    private fun flush(now: Long) {
        if (!running) return
        val last = lastMarkAt ?: return
        accumulatedMs += countedDelta(last, now)
        lastMarkAt = now
    }

    private fun countedDelta(from: Long, to: Long): Long =
        (to - from).coerceAtLeast(0L).coerceAtMost(idlePauseMs)
}
