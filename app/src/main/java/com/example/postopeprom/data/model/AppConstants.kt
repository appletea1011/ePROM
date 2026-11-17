package com.example.postopeprom.data.model

import com.example.postopeprom.BuildConfig
import java.util.concurrent.TimeUnit

object AppConstants {
    const val APP_DISPLAY_NAME = "SNUBH ePROM"

    /**
     * 평가 일정·창·QOR-15·알림 간격의 **최종 스펙**: `docs/assessment_schedule_final.md`
     */
    val USE_DEBUG_SHORT_TIMEPOINTS: Boolean = BuildConfig.USE_DEBUG_SHORT_TIMEPOINTS

    /** 수술 전 baseline·설명용 설문. [TARGET_HOURS]·알람 일정에 포함되지 않습니다. */
    const val PREOP_BASELINE_TARGET_HOUR = 0

    /** 수술 후 4~24h: ±1h, 32~72h: ±2h */
    private val RELEASE_TARGET_HOURS: List<Int> = listOf(
        4, 8, 12, 16, 20, 24, 32, 40, 48, 56, 64, 72
    )

    private val RELEASE_QOR15_TARGET_HOURS: Set<Int> = setOf(24, 48, 72)

    /** ±1시간 창 (목표 시각 전후 1시간) */
    private val WINDOW_ONE_HOUR_TARGETS: Set<Int> = setOf(4, 8, 12, 16, 20, 24)

    /**
     * 설문 시점 식별자. 디버그에서는 **분**, 릴리스에서는 **시간** 오프셋.
     */
    val TARGET_HOURS: List<Int> = if (USE_DEBUG_SHORT_TIMEPOINTS) {
        listOf(4, 10, 16)
    } else {
        RELEASE_TARGET_HOURS
    }

    val QOR15_TARGET_HOURS: Set<Int> = if (USE_DEBUG_SHORT_TIMEPOINTS) {
        setOf(10)
    } else {
        RELEASE_QOR15_TARGET_HOURS
    }

    /** 제출 후 10분 수정창. 환자는 제출 확정 후 재진입하지 않으므로 현재 UI에서 사용하지 않습니다. */
    /**
     * TimepointEvaluator 호환용 상수. 환자 재제출 창이 아닙니다.
     * 제출 확정(`patient_finalized`) 뒤에는 수정·재제출할 수 없습니다.
     */
    const val EDIT_WINDOW_MINUTES = 10L

    val REMINDER_INTERVAL_MINUTES: Long
        get() = if (USE_DEBUG_SHORT_TIMEPOINTS) 1L else 30L

    val FINAL_REMINDER_BEFORE_WINDOW_END_MINUTES: Long
        get() = if (USE_DEBUG_SHORT_TIMEPOINTS) 1L else 10L

    private val REMINDER_OPTION_INTERVAL_MINUTES: Long
        get() = if (USE_DEBUG_SHORT_TIMEPOINTS) 1L else 30L

    private val HOUR_MS: Long = TimeUnit.HOURS.toMillis(1)
    private val MINUTE_MS: Long = TimeUnit.MINUTES.toMillis(1)

    fun targetOffsetMillis(targetHour: Int): Long =
        if (USE_DEBUG_SHORT_TIMEPOINTS) {
            targetHour.toLong() * MINUTE_MS
        } else {
            targetHour.toLong() * HOUR_MS
        }

    fun timepointLabel(targetHour: Int): String = when (targetHour) {
        PREOP_BASELINE_TARGET_HOUR -> "수술 전 baseline"
        else -> if (USE_DEBUG_SHORT_TIMEPOINTS) "수술 후 ${targetHour}분" else "수술 후 ${targetHour}시간"
    }

    fun timepointShortLabel(targetHour: Int): String = when (targetHour) {
        PREOP_BASELINE_TARGET_HOUR -> "preop"
        else -> if (USE_DEBUG_SHORT_TIMEPOINTS) "${targetHour}m" else "${targetHour}h"
    }

    fun includesQor15(targetHour: Int): Boolean =
        targetHour == PREOP_BASELINE_TARGET_HOUR || targetHour in QOR15_TARGET_HOURS

    /**
     * QoR-15K 보충 시점(24h→32h 2026-11-16, 48h→56h·72h→80h 2026-11-17). QoR-15K를 받지 못하면(창이 지남·이번만 거부)
     * 보충 시점 설문에 같은 QoR-15K를 함께 받습니다. 키 = 보충하는 시점, 값 = 대신 받는 QoR 시점.
     * 32h·56h는 정규 시점이라 일정·창이 그대로입니다. 80h는 정규 12시점 밖의 **조건부 시점**으로,
     * 72h를 받지 못한 환자에게만 72h 창이 닫힌 뒤 만들어집니다([CONDITIONAL_MAKEUP_HOURS]). 창은 ±2h.
     */
    private val RELEASE_QOR15_MAKEUP_HOURS: Map<Int, Int> = mapOf(32 to 24, 56 to 48, 80 to 72)

    val QOR15_MAKEUP_HOURS: Map<Int, Int> = if (USE_DEBUG_SHORT_TIMEPOINTS) {
        emptyMap()
    } else {
        RELEASE_QOR15_MAKEUP_HOURS
    }

    /** 이 시점이 QoR-15K 보충 시점이면 대신 받는 시점, 아니면 null. */
    fun qorMakeupSourceHour(targetHour: Int): Int? = QOR15_MAKEUP_HOURS[targetHour]

    /** 정규 [TARGET_HOURS] 밖에서 원래 시점을 놓친 환자에게만 생기는 보충 시점(80h). */
    val CONDITIONAL_MAKEUP_HOURS: Set<Int> = QOR15_MAKEUP_HOURS.keys.filter { it !in TARGET_HOURS }.toSet()

    /** 정규 시점이거나 조건부 보충 시점이면 일정·알람 대상입니다. */
    fun isScheduleHour(targetHour: Int): Boolean =
        targetHour in TARGET_HOURS || targetHour in CONDITIONAL_MAKEUP_HOURS

    fun alarmRepeatIntervalDescription(): String =
        if (USE_DEBUG_SHORT_TIMEPOINTS) "1분" else "30분"

    /**
     * 입력 가능 구간을 30분 간격으로 나눈 칸 수.
     * 끝나는 시각은 알람이 울려도 바로 입력이 끝나므로 선택지에 넣지 않습니다.
     */
    fun reminderOptionCount(targetHour: Int): Int {
        val fullWidthMinutes = (windowHalfWidthMillis(targetHour) * 2L) / MINUTE_MS
        return (fullWidthMinutes / REMINDER_OPTION_INTERVAL_MINUTES).toInt().coerceAtLeast(1)
    }

    /** 목표 시각(창 중앙). */
    fun defaultReminderOptionIndex(targetHour: Int): Int {
        val halfWidthMinutes = windowHalfWidthMillis(targetHour) / MINUTE_MS
        val idx = (halfWidthMinutes / REMINDER_OPTION_INTERVAL_MINUTES).toInt()
        return idx.coerceIn(0, reminderOptionCount(targetHour) - 1)
    }

    fun reminderOptionTriggerEpochMs(plannedTimeEpochMs: Long, targetHour: Int, optionIndex: Int): Long {
        val count = reminderOptionCount(targetHour).coerceAtLeast(1)
        val idx = optionIndex.coerceIn(0, count - 1)
        val offsetFromWindowStartMinutes = idx * REMINDER_OPTION_INTERVAL_MINUTES
        return windowStartEpochMs(plannedTimeEpochMs, targetHour) +
            offsetFromWindowStartMinutes * MINUTE_MS
    }

    fun windowHalfWidthMillis(targetHour: Int): Long {
        if (USE_DEBUG_SHORT_TIMEPOINTS) {
            return 2 * MINUTE_MS
        }
        val halfHours = if (targetHour in WINDOW_ONE_HOUR_TARGETS) 1.0 else 2.0
        return (halfHours * HOUR_MS.toDouble()).toLong()
    }

    fun windowStartEpochMs(plannedTimeEpochMs: Long, targetHour: Int): Long =
        plannedTimeEpochMs - windowHalfWidthMillis(targetHour)

    fun windowEndInclusiveEpochMs(plannedTimeEpochMs: Long, targetHour: Int): Long =
        plannedTimeEpochMs + windowHalfWidthMillis(targetHour)

    fun finalReminderEpochMs(plannedTimeEpochMs: Long, targetHour: Int): Long {
        val start = windowStartEpochMs(plannedTimeEpochMs, targetHour)
        val end = windowEndInclusiveEpochMs(plannedTimeEpochMs, targetHour)
        val candidate = end - TimeUnit.MINUTES.toMillis(FINAL_REMINDER_BEFORE_WINDOW_END_MINUTES)
        return candidate.coerceAtLeast(start)
    }

    fun nextRepeatReminderEpochMs(
        firstTriggerEpochMs: Long,
        nowEpochMs: Long,
        windowEndInclusiveEpochMs: Long,
        intervalMinutes: Long = REMINDER_INTERVAL_MINUTES
    ): Long? {
        if (nowEpochMs > windowEndInclusiveEpochMs) return null
        val stepMs = TimeUnit.MINUTES.toMillis(intervalMinutes)
        var candidate = firstTriggerEpochMs + stepMs
        while (candidate <= nowEpochMs) {
            candidate += stepMs
        }
        return if (candidate <= windowEndInclusiveEpochMs) candidate else null
    }

    fun nextChainedRepeatEpochMs(
        lastFiredEpochMs: Long,
        windowEndInclusiveEpochMs: Long,
        intervalMinutes: Long = REMINDER_INTERVAL_MINUTES
    ): Long? {
        val next = lastFiredEpochMs + TimeUnit.MINUTES.toMillis(intervalMinutes)
        return if (next <= windowEndInclusiveEpochMs) next else null
    }

    fun surgeryEndEpochMs(plannedTimeEpochMs: Long, targetHour: Int): Long =
        plannedTimeEpochMs - targetOffsetMillis(targetHour)

    fun patientAssessmentHeading(targetHour: Int): String {
        if (targetHour == PREOP_BASELINE_TARGET_HOUR) return "수술 전 baseline"
        if (!isScheduleHour(targetHour)) return "이번 설문"
        val windowLabel = if (USE_DEBUG_SHORT_TIMEPOINTS) {
            "목표 시각 전후 2분"
        } else if (targetHour in WINDOW_ONE_HOUR_TARGETS) {
            "목표 시각 전후 1시간"
        } else {
            "목표 시각 전후 2시간"
        }
        return "${timepointLabel(targetHour)} ($windowLabel)"
    }

    /** 환자 화면 제목. 검증된 문항 문구가 아니라 시점 표시입니다. */
    fun patientQuestionnaireTitle(targetHour: Int): String =
        when (targetHour) {
            PREOP_BASELINE_TARGET_HOUR -> "수술 전 설문"
            else -> "${timepointLabel(targetHour)} 설문"
        }

    fun patientQuestionnaireWindowCaption(targetHour: Int): String? {
        if (targetHour == PREOP_BASELINE_TARGET_HOUR) return null
        if (!isScheduleHour(targetHour)) return null
        return if (USE_DEBUG_SHORT_TIMEPOINTS) {
            "목표 시각 전후 2분 동안 입력할 수 있습니다."
        } else if (targetHour in WINDOW_ONE_HOUR_TARGETS) {
            "목표 시각 전후 1시간 동안 입력할 수 있습니다."
        } else {
            "목표 시각 전후 2시간 동안 입력할 수 있습니다."
        }
    }

    /** 증상 문항: NRS 5 + 구토 (+ 장내 가스). */
    fun symptomQuestionCount(includeBowelGas: Boolean): Int =
        6 + if (includeBowelGas) 1 else 0

    /** 해당 시점 전체 문항 수. 클라이언트에서 진행(예: 12 / 22)을 계산합니다. */
    fun totalQuestionCount(targetHour: Int, includeBowelGas: Boolean): Int =
        symptomQuestionCount(includeBowelGas) +
            (if (includesQor15(targetHour)) 15 else 0) +
            if (targetHour == PREOP_BASELINE_TARGET_HOUR) 1 else 0
}
