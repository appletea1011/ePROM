package com.example.postopeprom.domain

import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus

/** Room 엔티티 없이 설문 진행을 계산하기 위한 스냅샷 */
data class AssessmentSnapshot(
    val targetHour: Int,
    val plannedTimeEpochMs: Long,
    val patientFinalized: Boolean = false,
    val actualTimeEpochMs: Long? = null,
    val firstSubmittedAtEpochMs: Long? = null,
    val missingReason: String? = null
)

enum class TimepointLane {
    Completed,
    Current,
    Upcoming,
    Missed,
    Declined
}

enum class WaitScreenRefreshAction {
    /** 같은 시점 대기 UI만 갱신 */
    KeepWaiting,
    /** ACTIVE/MISSED/제출 등으로 전체 평가 재선택 */
    FullRefresh
}

/**
 * 활성 설문 선택·대기 화면 전환 규칙.
 * 방해금지 시간과 무관하게 시각(창)만으로 상태를 판정합니다.
 * 방해금지는 발화 시점에 알람 소리만 억제합니다(화면 동작은 동일).
 */
object AssessmentProgression {
    private val evaluator = TimepointEvaluator()

    fun pickWritable(
        assessments: List<AssessmentSnapshot>,
        nowEpochMs: Long
    ): AssessmentSnapshot? {
        val lastFinalized = assessments
            .filter { it.patientFinalized }
            .maxOfOrNull { it.targetHour }
        val scored = mutableListOf<Pair<AssessmentSnapshot, Int>>()
        for (a in assessments.sortedBy { it.targetHour }) {
            if (a.patientFinalized || a.actualTimeEpochMs != null) continue
            if (!a.missingReason.isNullOrBlank()) continue
            if (lastFinalized != null && a.targetHour <= lastFinalized) continue
            val status = statusOf(a, nowEpochMs)
            if (status != AssessmentStatus.ACTIVE) continue
            scored.add(a to a.targetHour)
        }
        return scored.minByOrNull { it.second }?.first
    }

    fun findNextPending(
        assessments: List<AssessmentSnapshot>,
        nowEpochMs: Long
    ): AssessmentSnapshot? {
        val lastFinalized = assessments
            .filter { it.patientFinalized }
            .maxOfOrNull { it.targetHour }
        val candidates = mutableListOf<Pair<AssessmentSnapshot, Long>>()
        for (a in assessments.sortedBy { it.targetHour }) {
            if (a.patientFinalized || a.actualTimeEpochMs != null) continue
            if (!a.missingReason.isNullOrBlank()) continue
            if (lastFinalized != null && a.targetHour <= lastFinalized) continue
            if (statusOf(a, nowEpochMs) != AssessmentStatus.PENDING) continue
            val ws = AppConstants.windowStartEpochMs(a.plannedTimeEpochMs, a.targetHour)
            candidates.add(a to ws)
        }
        return candidates.minByOrNull { it.second }?.first
    }

    /**
     * 대기 화면에서 매분 갱신할 때:
     * - PENDING → 같은 시점 대기 유지
     * - ACTIVE / MISSED / COMPLETED → 전체 재선택 (다음 설문·입력 창으로)
     */
    fun waitScreenRefreshAction(waitTargetStatus: AssessmentStatus): WaitScreenRefreshAction =
        when (waitTargetStatus) {
            AssessmentStatus.PENDING -> WaitScreenRefreshAction.KeepWaiting
            AssessmentStatus.ACTIVE,
            AssessmentStatus.MISSED,
            AssessmentStatus.COMPLETED -> WaitScreenRefreshAction.FullRefresh
        }

    fun statusOf(assessment: AssessmentSnapshot, nowEpochMs: Long): AssessmentStatus =
        evaluator.evaluate(
            nowEpochMs = nowEpochMs,
            plannedTimeEpochMs = assessment.plannedTimeEpochMs,
            targetHour = assessment.targetHour,
            completedAtEpochMs = assessment.actualTimeEpochMs,
            firstSubmittedAtEpochMs = assessment.firstSubmittedAtEpochMs
        ).status

    fun lane(
        assessment: AssessmentSnapshot,
        nowEpochMs: Long,
        writableTargetHour: Int?
    ): TimepointLane {
        if (assessment.patientFinalized) return TimepointLane.Completed
        if (!assessment.missingReason.isNullOrBlank()) return TimepointLane.Declined
        val status = statusOf(assessment, nowEpochMs)
        return when {
            writableTargetHour != null && assessment.targetHour == writableTargetHour ->
                TimepointLane.Current
            status == AssessmentStatus.MISSED -> TimepointLane.Missed
            status == AssessmentStatus.PENDING -> TimepointLane.Upcoming
            status == AssessmentStatus.ACTIVE -> TimepointLane.Current
            else -> TimepointLane.Completed
        }
    }
}
