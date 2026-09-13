package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.DeviceUseFrequency
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.TimepointEvaluator

object ExportRecordKind {
    const val INPATIENT = "inpatient"
    const val OUTPATIENT = "outpatient"
}

object ExportStatus {
    const val PENDING = "pending"
    const val ACTIVE = "active"
    const val COMPLETED = "completed"
    const val MISSED = "missed"
    const val DISCONTINUED = "discontinued"

    private val evaluator = TimepointEvaluator()

    /**
     * 내보내기용 시점 상태.
     * 앱 내부 [AssessmentStatus]와 달리, 거부·방해금지는 missed,
     * 연구 중단 후 미제출 시점은 discontinued 입니다.
     */
    fun of(
        patientFinalized: Boolean,
        isWithdrawn: Boolean,
        missingReason: String?,
        plannedTimeEpochMs: Long,
        targetHour: Int,
        actualTimeEpochMs: Long?,
        firstSubmittedAtEpochMs: Long?,
        nowEpochMs: Long
    ): String {
        if (patientFinalized) return COMPLETED
        if (isWithdrawn) return DISCONTINUED
        val reason = MissingReason.canonicalCode(missingReason) ?: missingReason
        if (reason == MissingReason.REFUSED.code || reason == MissingReason.QUIET_HOURS.code) {
            return MISSED
        }
        if (targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) return PENDING
        return when (
            evaluator.evaluate(
                nowEpochMs = nowEpochMs,
                plannedTimeEpochMs = plannedTimeEpochMs,
                targetHour = targetHour,
                completedAtEpochMs = actualTimeEpochMs,
                firstSubmittedAtEpochMs = firstSubmittedAtEpochMs
            ).status
        ) {
            AssessmentStatus.COMPLETED -> COMPLETED
            AssessmentStatus.MISSED -> MISSED
            AssessmentStatus.ACTIVE -> ACTIVE
            AssessmentStatus.PENDING -> PENDING
        }
    }

    fun of(patient: PatientEntity, assessment: AssessmentEntity, nowEpochMs: Long): String = of(
        patientFinalized = assessment.patientFinalized,
        isWithdrawn = patient.isWithdrawn,
        missingReason = assessment.missingReason,
        plannedTimeEpochMs = assessment.plannedTimeEpochMs,
        targetHour = assessment.targetHour,
        actualTimeEpochMs = assessment.actualTimeEpochMs,
        firstSubmittedAtEpochMs = assessment.firstSubmittedAtEpochMs,
        nowEpochMs = nowEpochMs
    )
}

data class ExportColumnDoc(
    val name: String,
    val applies: String,
    val type: String,
    val descriptionKo: String
)

object ExportSchema {
    const val VERSION = 5

    /**
     * 제출 확정 시각이 고른 첫 알림 시각보다 앞이면 true.
     * 알람을 고르지 않았거나 미제출이면 null(CSV 빈 칸).
     */
    fun submittedBeforeAlarm(
        selectedAlarmEpochMs: Long?,
        submittedAtEpochMs: Long?
    ): Boolean? {
        val selected = selectedAlarmEpochMs?.takeIf { it > 0L } ?: return null
        val submitted = submittedAtEpochMs?.takeIf { it > 0L } ?: return null
        return submitted < selected
    }

    val csvHeader: List<String> = listOf(
        "record_kind",
        "study_id",
        "patient_registration_number",
        "group_name",
        "device_label",
        "app_version",
        "surgery_end_at",
        "timepoint",
        "target_hour",
        "includes_qor15",
        "status",
        "window_closed",
        "missing_reason",
        "planned_at",
        "form_opened_at",
        "submitted_at",
        "time_to_complete_sec",
        "active_fill_sec",
        "selected_alarm_at",
        "submitted_before_alarm",
        "alarm_shown_count",
        "alarm_suppressed_dnd_count",
        DeviceUseFrequency.COLUMN,
        "pain_rest",
        "pain_movement",
        "nausea",
        "vomiting_count",
        "bowel_gas_passed",
        "qor15_total",
        "qor15_breathing",
        "qor15_eating",
        "qor15_resting",
        "qor15_sleeping",
        "qor15_hygiene",
        "qor15_communication",
        "qor15_support",
        "qor15_work",
        "qor15_emotion_control",
        "qor15_happiness",
        "qor15_moderate_pain",
        "qor15_severe_pain",
        "qor15_nausea_vomiting",
        "qor15_anxiety",
        "qor15_sadness",
        "dizziness",
        "sedation",
        "satisfaction",
        "free_text",
        "updated_at",
        "age_years",
        "sex",
        "administered_on",
        "pain_control_satisfaction_7",
        OutpatientUsability.COLUMN_BURDEN
    ) + OutpatientUsability.likertItems.map { it.column } + listOf(
        "is_withdrawn",
        "withdrawal_reason",
        "withdrawn_at",
        "exit_survey_refused"
    )

    val columns: List<ExportColumnDoc> = listOf(
        ExportColumnDoc("record_kind", "둘 다", "코드", "inpatient(병동 등록) | outpatient(외래 방문). 수술전 행도 병동 등록이면 inpatient이며 timepoint=preop로 구분합니다."),
        ExportColumnDoc("study_id", "병동", "문자열", "연구 ID. 예: Welpass-001. 외래 행은 빈 칸."),
        ExportColumnDoc("patient_registration_number", "둘 다", "문자열", "병원 환자등록번호."),
        ExportColumnDoc("group_name", "병동", "문자열", "연구명(Welpass, Maxigesic 등). 외래 행은 빈 칸."),
        ExportColumnDoc("device_label", "둘 다", "문자열", "관리자가 기기에 넣은 짧은 이름."),
        ExportColumnDoc("app_version", "둘 다", "문자열", "내보내기 시점 앱 버전."),
        ExportColumnDoc("surgery_end_at", "병동", "시각", "수술 종료(T0). 수술 종료 전·수술전 대기 행은 빈 칸."),
        ExportColumnDoc("timepoint", "둘 다", "코드", "preop | 4h | 8h | … | 72h | outpatient."),
        ExportColumnDoc("target_hour", "병동", "정수", "시점 숫자. 수술전=0. 외래 행은 빈 칸."),
        ExportColumnDoc("includes_qor15", "둘 다", "0/1", "프로토콜상 QoR-15K가 있는 시점인지."),
        ExportColumnDoc(
            "status",
            "둘 다",
            "코드",
            "completed=제출 확정. pending=아직 창 전. active=지금 입력 창. missed=창이 지났거나 이번 설문만 거부·방해금지. discontinued=연구 중단 후 남은 미제출 시점. 외래 제출 행은 completed."
        ),
        ExportColumnDoc("window_closed", "둘 다", "0/1", "환자가 해당 시점을 제출 확정했는지(patient_finalized)."),
        ExportColumnDoc(
            "missing_reason",
            "병동",
            "코드",
            "refused=이번 설문만 거부. quiet_hours=입력 창의 절반 이상이 방해금지와 겹침(자동). discharged=연구진 사후 입력 또는 퇴원 중단의 잔여 시점. other=검사·상태 등 또는 퇴원 이외 연구 중단의 잔여 시점."
        ),
        ExportColumnDoc("planned_at", "병동", "시각", "수술후 목표 시각(입력 창의 중앙). 수술전·외래는 빈 칸."),
        ExportColumnDoc("form_opened_at", "둘 다", "시각", "해당 시점 설문을 연 시각. 초안만 열고 미제출이어도 남을 수 있습니다."),
        ExportColumnDoc("submitted_at", "둘 다", "시각", "제출 확정 시각."),
        ExportColumnDoc("time_to_complete_sec", "둘 다", "초", "폼을 연 뒤 제출까지 벽시계 초."),
        ExportColumnDoc("active_fill_sec", "둘 다", "초", "입력이 이어진 동안만 센 초(한동안 멈추면 일시정지)."),
        ExportColumnDoc(
            "selected_alarm_at",
            "병동",
            "시각",
            "환자가 대기 화면에서 고른 첫 알림 시각. 고르지 않았고 알람도 안 울렸으면 빈 칸(기본 슬롯만 있는 상태는 넣지 않음). 수술전은 빈 칸."
        ),
        ExportColumnDoc(
            "submitted_before_alarm",
            "병동",
            "0/1",
            "제출 확정이 고른 첫 알림 시각보다 앞이면 1. 입력 창이 알람보다 먼저 열려 그 사이에 낸 경우입니다. 알람을 고르지 않았거나 미제출이면 빈 칸."
        ),
        ExportColumnDoc("alarm_shown_count", "병동", "정수", "해당 시점에 알람이 실제로 울린 횟수. 반복 알림이면 2 이상. 수술전·외래는 빈 칸."),
        ExportColumnDoc(
            "alarm_suppressed_dnd_count",
            "병동",
            "정수",
            "방해금지 시간이라 알람을 억제한 횟수(종료 시각으로 미루거나, 창이 끝나 버린 경우 포함). 수술전·외래는 빈 칸."
        ),
        ExportColumnDoc(
            DeviceUseFrequency.COLUMN,
            "병동",
            "코드",
            "수술전 전용. 평소 스마트폰·태블릿 사용 빈도. rarely=거의 사용하지 않음, sometimes=가끔 사용함, daily=거의 매일 사용함. 수술후·외래는 빈 칸."
        ),
        ExportColumnDoc("pain_rest", "병동", "0–10", "안정 시 통증. 미제출·초안 제외 행은 빈 칸."),
        ExportColumnDoc("pain_movement", "병동", "0–10", "움직임 시 통증."),
        ExportColumnDoc("nausea", "병동", "0–10", "메스꺼움."),
        ExportColumnDoc("vomiting_count", "병동", "0–3", "구토 횟수. 문항을 답한 경우만."),
        ExportColumnDoc("bowel_gas_passed", "병동", "0/1", "장내 가스 통과. 문항을 답한 경우만. 이미 통과한 뒤 숨긴 시점은 앱이 0으로 저장할 수 있음."),
        ExportColumnDoc("qor15_total", "둘 다", "0–150", "QoR-15K 15문항 합. 2부는 앱에서 이미 뒤집어 저장(높을수록 좋음). 분석 시 재역채점 금지. 미완성이면 빈 칸."),
        ExportColumnDoc("qor15_breathing", "둘 다", "0–10", "QoR-15K 1번. 해당 시점이 아니면 빈 칸."),
        ExportColumnDoc("qor15_eating", "둘 다", "0–10", "2번."),
        ExportColumnDoc("qor15_resting", "둘 다", "0–10", "3번."),
        ExportColumnDoc("qor15_sleeping", "둘 다", "0–10", "4번."),
        ExportColumnDoc("qor15_hygiene", "둘 다", "0–10", "5번."),
        ExportColumnDoc("qor15_communication", "둘 다", "0–10", "6번."),
        ExportColumnDoc("qor15_support", "둘 다", "0–10", "7번."),
        ExportColumnDoc("qor15_work", "둘 다", "0–10", "8번."),
        ExportColumnDoc("qor15_emotion_control", "둘 다", "0–10", "9번."),
        ExportColumnDoc("qor15_happiness", "둘 다", "0–10", "10번."),
        ExportColumnDoc("qor15_moderate_pain", "둘 다", "0–10", "11번. 이미 역채점되어 저장."),
        ExportColumnDoc("qor15_severe_pain", "둘 다", "0–10", "12번. 이미 역채점되어 저장."),
        ExportColumnDoc("qor15_nausea_vomiting", "둘 다", "0–10", "13번. 이미 역채점되어 저장."),
        ExportColumnDoc("qor15_anxiety", "둘 다", "0–10", "14번. 이미 역채점되어 저장."),
        ExportColumnDoc("qor15_sadness", "둘 다", "0–10", "15번. 이미 역채점되어 저장."),
        ExportColumnDoc("dizziness", "병동", "0–10", "어지럼."),
        ExportColumnDoc("sedation", "병동", "0–10", "졸림."),
        ExportColumnDoc("satisfaction", "병동", "정수", "병동 PROM에 남겨 둔 칸. 현재 환자 화면에서는 0으로 저장됩니다."),
        ExportColumnDoc("free_text", "병동", "문자열", "자유 기술. 있으면 CSV에서 따옴표 처리."),
        ExportColumnDoc(
            "updated_at",
            "둘 다",
            "시각",
            "응답 행을 마지막으로 저장한 시각(작성 중 자동저장 포함). 제출 행에서는 보통 submitted_at과 같거나 그 직전입니다."
        ),
        ExportColumnDoc("age_years", "외래", "정수", "외래 방문 시 입력한 나이. 병동 행은 빈 칸."),
        ExportColumnDoc("sex", "외래", "코드", "M | F."),
        ExportColumnDoc("administered_on", "외래", "날짜", "외래 설문 시행일(yyyy-MM-dd)."),
        ExportColumnDoc("pain_control_satisfaction_7", "외래", "1–7", "수술 후 통증 조절 만족도."),
        ExportColumnDoc(OutpatientUsability.COLUMN_BURDEN, "외래·중단", "0–10", "반복 설문의 전반적 부담. 외래 방문 또는 연구 중단 사용성 설문."),
    ) + OutpatientUsability.likertItems.map { item ->
        ExportColumnDoc(item.column, "외래·중단", "1–5", item.text)
    } + listOf(
        ExportColumnDoc("is_withdrawn", "병동", "0/1", "연구 중단 여부. 외래 행은 빈 칸."),
        ExportColumnDoc("withdrawal_reason", "병동", "코드", "patient_request | investigator_judgment | app_tablet_problem | discharge."),
        ExportColumnDoc("withdrawn_at", "병동", "시각", "연구 중단 시각."),
        ExportColumnDoc("exit_survey_refused", "병동", "0/1", "중단 사용성 설문을 거부했는지. 중단하지 않은 행은 빈 칸.")
    )

    fun dictionaryCsv(): String = buildString {
        append('\uFEFF')
        appendLine("column,applies,type,description_ko")
        columns.forEach { column ->
            append(column.name)
            append(',')
            append(column.applies)
            append(',')
            append(column.type)
            append(',')
            append('"')
            append(column.descriptionKo.replace("\"", "\"\""))
            appendLine('"')
        }
    }
}
