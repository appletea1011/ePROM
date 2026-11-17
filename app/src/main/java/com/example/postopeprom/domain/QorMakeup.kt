package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.model.AppConstants

/**
 * QoR-15K 보충(24h→32h 2026-11-16, 48h→56h·72h→80h 2026-11-17 연구자 결정).
 * 원래 시점 설문을 제출하지 못했으면(창이 지남·이번만 거부) 보충 시점 설문에 QoR-15K 15문항을 함께 받습니다.
 * 24h 창은 25h에 닫히고 32h 창은 30h에, 48h 창은 50h에 닫히고 56h 창은 54h에, 72h 창은 74h에 닫히고
 * 80h 창은 78h에 열리므로 보충 시점을 여는 때에는 원래 시점 결과가 이미 정해져 있습니다.
 * 보충한 값은 보충 시점 행에 그대로 저장하고, 보내기에서 `qor_makeup_for=24h`(`48h`·`72h`)로 표시합니다.
 *
 * 80h는 정규 12시점 밖의 조건부 시점입니다. 72h를 받지 못했고(퇴원 구제 수집도 없음) 중단되지 않은 환자에게만
 * 72h 창이 닫힌 뒤 80h 창이 끝나기 전에 행을 만들고, 그 환자의 연결 해제를 80h 창 끝까지 늦춥니다.
 * 퇴원 구제 수집과는 서로 배타적입니다. 한쪽으로 72h QoR를 받으면 다른 쪽은 묻지 않습니다.
 */
object QorMakeup {

    /** 이 시점 설문에 QoR-15K를 넣는지. [assessments]는 같은 환자의 시점 목록. */
    fun includesQor15(targetHour: Int, assessments: List<AssessmentEntity>): Boolean {
        if (AppConstants.includesQor15(targetHour)) return true
        val source = AppConstants.qorMakeupSourceHour(targetHour) ?: return false
        val sourceAssessment = assessments.firstOrNull { it.targetHour == source } ?: return false
        return !sourceCollected(sourceAssessment)
    }

    /** 보내기 `qor_makeup_for`. 보충 시점을 제출했고 QoR 답이 있으면 대신 받은 시점 이름. */
    fun exportValue(targetHour: Int, finalized: Boolean, hasQorAnswers: Boolean): String {
        val source = AppConstants.qorMakeupSourceHour(targetHour) ?: return ""
        return if (finalized && hasQorAnswers) AppConstants.timepointShortLabel(source) else ""
    }

    private fun sourceCollected(source: AssessmentEntity): Boolean =
        source.patientFinalized || source.preDischargeQorRescue

    private fun windowEnd(surgeryEndEpochMs: Long, hour: Int): Long =
        AppConstants.windowEndInclusiveEpochMs(surgeryEndEpochMs + AppConstants.targetOffsetMillis(hour), hour)

    /**
     * 조건부 보충 시점(80h) 행을 지금 새로 만들어야 하는지.
     * 원래 시점(72h) 창이 닫혔고, 72h를 제출·구제 수집하지 않았고, 80h 창이 아직 끝나지 않았을 때만입니다.
     * 이미 지난 환자(옛 자료)에게 미제출 80h 행이 생기지 않게 합니다.
     */
    fun conditionalRowDue(
        makeupHour: Int,
        assessments: List<AssessmentEntity>,
        surgeryEndEpochMs: Long,
        nowEpochMs: Long,
        withdrawn: Boolean
    ): Boolean {
        if (makeupHour !in AppConstants.CONDITIONAL_MAKEUP_HOURS) return false
        if (withdrawn || surgeryEndEpochMs <= 0L) return false
        val source = AppConstants.qorMakeupSourceHour(makeupHour) ?: return false
        val sourceRow = assessments.firstOrNull { it.targetHour == source } ?: return false
        if (sourceCollected(sourceRow)) return false
        return nowEpochMs > windowEnd(surgeryEndEpochMs, source) &&
            nowEpochMs <= windowEnd(surgeryEndEpochMs, makeupHour)
    }

    /**
     * 이미 있는 조건부 보충 행을 일정에서 지워도 되는지.
     * 원래 시점을 퇴원 구제 수집 등으로 받았고, 보충 행에 제출·초안이 전혀 없을 때만입니다.
     */
    fun conditionalRowObsolete(
        makeupRow: AssessmentEntity,
        assessments: List<AssessmentEntity>,
        hasResponse: Boolean
    ): Boolean {
        if (makeupRow.targetHour !in AppConstants.CONDITIONAL_MAKEUP_HOURS) return false
        if (hasResponse || AssessmentSubmissionGuard.isProtected(makeupRow, hasResponse)) return false
        val source = AppConstants.qorMakeupSourceHour(makeupRow.targetHour) ?: return true
        val sourceRow = assessments.firstOrNull { it.targetHour == source } ?: return true
        return sourceCollected(sourceRow)
    }

    /**
     * 72h를 받지 못해 80h 보충이 남아 있으면 그 창이 끝난 직후 시각(연결 해제 시각), 아니면 null.
     * 80h를 이미 제출했거나 연구를 중단했으면 null입니다.
     */
    fun pendingMakeupReleaseAtEpochMs(
        assessments: List<AssessmentEntity>,
        surgeryEndEpochMs: Long,
        withdrawn: Boolean
    ): Long? {
        if (withdrawn || surgeryEndEpochMs <= 0L) return null
        return AppConstants.CONDITIONAL_MAKEUP_HOURS.mapNotNull { makeupHour ->
            val source = AppConstants.qorMakeupSourceHour(makeupHour) ?: return@mapNotNull null
            val sourceRow = assessments.firstOrNull { it.targetHour == source } ?: return@mapNotNull null
            if (sourceCollected(sourceRow)) return@mapNotNull null
            if (assessments.any { it.targetHour == makeupHour && it.patientFinalized }) return@mapNotNull null
            windowEnd(surgeryEndEpochMs, makeupHour) + 1L
        }.maxOrNull()
    }

    /**
     * 퇴원일이 조건부 보충 시점(80h)의 달력 날짜이고 80h를 아직 제출하지 않았으면, 대신 받을 원래 시점(72h).
     * 80h 행이 만들어진 환자만 해당합니다. 72h를 이미 받았으면 null.
     */
    fun dischargeRescueSourceHour(
        assessments: List<AssessmentEntity>,
        surgeryEndEpochMs: Long,
        dischargeEpochMs: Long,
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()
    ): Int? {
        if (surgeryEndEpochMs <= 0L || dischargeEpochMs <= 0L) return null
        val dischargeDate = java.time.Instant.ofEpochMilli(dischargeEpochMs).atZone(zoneId).toLocalDate()
        return AppConstants.CONDITIONAL_MAKEUP_HOURS.sorted().firstNotNullOfOrNull { makeupHour ->
            val makeupRow = assessments.firstOrNull { it.targetHour == makeupHour } ?: return@firstNotNullOfOrNull null
            if (makeupRow.patientFinalized) return@firstNotNullOfOrNull null
            val source = AppConstants.qorMakeupSourceHour(makeupHour) ?: return@firstNotNullOfOrNull null
            val sourceRow = assessments.firstOrNull { it.targetHour == source } ?: return@firstNotNullOfOrNull null
            if (sourceCollected(sourceRow)) return@firstNotNullOfOrNull null
            val makeupDate = java.time.Instant.ofEpochMilli(makeupRow.plannedTimeEpochMs).atZone(zoneId).toLocalDate()
            if (makeupDate == dischargeDate) source else null
        }
    }
}
