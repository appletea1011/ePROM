package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.DigitalSelfEfficacy
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsability
import com.example.postopeprom.domain.PainControlSatisfaction
import com.example.postopeprom.domain.PatientExperienceExtra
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

    private val evaluator = TimepointEvaluator()

    /**
     * 분석 파일의 시점 상태.
     * 제출됐으면 completed. 등록이 끝났거나 창이 지났거나 이번만 거절이면 missed.
     * 화면의 pending/active는 아직 등록이 이어지고 창이 안 끝났을 때만 남깁니다.
     * 연구 중단은 patients의 is_withdrawn / withdrawal_reason 에 있으므로 status에 넣지 않습니다.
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
        if (isWithdrawn) return MISSED
        val reason = MissingReason.canonicalCode(missingReason) ?: missingReason
        if (reason == MissingReason.REFUSED.code) return MISSED
        // 수술전 설명·설문을 다른 태블릿에서 마친 환자. 답은 그 태블릿 파일에 있습니다(2026-10-06).
        if (reason == MissingReason.OTHER_DEVICE.code) return MISSED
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

    /** 연구 중단 시각에 입력 창이 이미 닫혀 있으면, 그 시점은 missed로 남깁니다. */
    fun alreadyMissedBeforeWithdrawal(
        withdrawnAtEpochMs: Long,
        plannedTimeEpochMs: Long,
        targetHour: Int
    ): Boolean {
        if (withdrawnAtEpochMs <= 0L) return false
        if (targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) return false
        val windowEnd = AppConstants.windowEndInclusiveEpochMs(plannedTimeEpochMs, targetHour)
        return withdrawnAtEpochMs > windowEnd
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
    val file: String,
    val name: String,
    val applies: String,
    val type: String,
    val descriptionKo: String
)

object ExportSchema {
    const val VERSION = 20

    val qor15ItemColumns: List<String> = listOf(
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
        "qor15_sadness"
    )

    val usabilityColumns: List<String> =
        listOf(OutpatientUsability.COLUMN_BURDEN) + OutpatientUsability.likertItems.map { it.column }

    val patientHeader: List<String> = listOf(
        "study_id",
        "group_name",
        "surgery_end_at",
        "t0_activation_status",
        "t0_activation_datetime",
        "activation_failure_reason",
        "activation_failure_other_text",
        DigitalSelfEfficacy.COLUMN,
        "onboarding_assistance_level",
        "discharge_datetime",
        "dnd_initial_enabled",
        "dnd_initial_start_minute_of_day",
        "dnd_initial_end_minute_of_day",
        "dnd_change_count",
        "is_withdrawn",
        "withdrawal_reason",
        "withdrawn_at",
        "exit_survey_refused"
    ) + usabilityColumns + listOf(
        "staff_note",
        PatientExperienceExtra.COMMENT_COLUMN
    )

    val assessmentHeader: List<String> = listOf(
        "study_id",
        "timepoint",
        "status",
        "missing_reason",
        "planned_at",
        "opened_at",
        "first_response_at",
        "submitted_at",
        "active_fill_sec",
        "questionnaire_resume_count",
        "selected_alarm_at",
        "alarm_shown_count",
        "alarm_suppressed_dnd_count",
        "full_window_dnd_no_alert",
        "pain_rest",
        "pain_movement",
        "nausea",
        "vomiting_count",
        "bowel_gas_passed",
        "qor15_total"
    ) + qor15ItemColumns + listOf(
        "dizziness",
        "sedation",
        "pre_discharge_qor_rescue",
        "qor_rescue_submitted_at",
        "qor_rescue_hours_since_t0",
        "qor_makeup_for"
    )

    /** 예전 중단 사용성(환자 단위). 한 파일에서 외래 사용성과 구분하려고 exit_ 를 붙입니다(export_version 20). */
    val exitUsabilityColumns: List<String> = usabilityColumns.map { "exit_$it" }

    /** 환자 단위 칸. 예전 patients 표에서 study_id 를 빼고 사용성 칸만 exit_ 로 바꾼 것. */
    val patientExportColumns: List<String> =
        patientHeader.drop(1).map { if (it in usabilityColumns) "exit_$it" else it }

    /** 수정 이력 요약(예전 JSON surgery_end_changes·study_id_changes). 환자 단위. */
    val historyColumns: List<String> = listOf(
        "surgery_end_original_at",
        "surgery_end_change_count",
        "previous_study_ids",
        "study_id_changed_at"
    )

    /**
     * 보내기 파일(export_version 20). 태블릿 한 대 = CSV 한 개. 1행 = 설문 1회.
     * timepoint 가 preop(수술전) · 4h…72h(병동) · outpatient(수술후 외래)이고, 칸은 그 셋을 합친 것입니다.
     * 앞: 식별·보낸 정보. 가운데: 설문 칸(그 행에 해당하는 칸만 값). 뒤: 환자 단위 칸(병동 행에서 그 환자의 모든 행에 같은 값).
     */
    val exportHeader: List<String> = listOf(
        "study_id",
        "patient_registration_number",
        "device_label",
        "exported_at",
        "app_version",
        "timepoint",
        "visit_id",
        "status",
        "missing_reason",
        "planned_at",
        "administered_on",
        "opened_at",
        "first_response_at",
        "submitted_at",
        "active_fill_sec",
        "questionnaire_resume_count",
        "selected_alarm_at",
        "first_alarm_shown_at",
        "alarm_shown_count",
        "alarm_suppressed_dnd_count",
        "full_window_dnd_no_alert",
        "pain_rest",
        "pain_movement",
        "nausea",
        "vomiting_count",
        "bowel_gas_passed",
        "qor15_total"
    ) + qor15ItemColumns + listOf(
        "dizziness",
        "sedation",
        "pre_discharge_qor_rescue",
        "qor_rescue_submitted_at",
        "qor_rescue_hours_since_t0",
        "qor_makeup_for",
        "age_years",
        "sex",
        PainControlSatisfaction.COLUMN
    ) + usabilityColumns + patientExportColumns + historyColumns

    /** 외래 행의 timepoint 값. */
    const val OUTPATIENT_TIMEPOINT = "outpatient"

    val outpatientHeader: List<String> = listOf(
        "visit_id",
        "study_id",
        "patient_registration_number",
        "device_label",
        "opened_at",
        "submitted_at",
        "active_fill_sec",
        "age_years",
        "sex",
        "administered_on",
        PainControlSatisfaction.COLUMN,
        "qor15_total"
    ) + qor15ItemColumns + usabilityColumns

    /** 내부 집계용. 보내기 칸은 없습니다. */
    fun submittedBeforeAlarm(
        selectedAlarmEpochMs: Long?,
        submittedAtEpochMs: Long?
    ): Boolean? {
        val selected = selectedAlarmEpochMs?.takeIf { it > 0L } ?: return null
        val submitted = submittedAtEpochMs?.takeIf { it > 0L } ?: return null
        return submitted < selected
    }

    fun openedAtEpochMs(
        questionnaireOpenEpochMs: Long?,
        formOpenedEpochMs: Long?
    ): Long? = questionnaireOpenEpochMs?.takeIf { it > 0L }
        ?: formOpenedEpochMs?.takeIf { it > 0L }

    fun exportMissingReason(raw: String?): String {
        val code = MissingReason.canonicalCode(raw) ?: raw.orEmpty()
        if (code.isBlank()) return ""
        return if (code == MissingReason.QUIET_HOURS.code) "" else code
    }

    val columns: List<ExportColumnDoc> = listOf(
        ExportColumnDoc("patients", "study_id", "병동", "문자열", "연구 ID. 예: Welpass-001."),
        ExportColumnDoc("patients", "group_name", "병동", "문자열", "연구명(Welpass, Maxigesic, ePROM 등)."),
        ExportColumnDoc("patients", "surgery_end_at", "병동", "시각", "수술 종료(T0). 수술전 대기 행은 빈 칸."),
        ExportColumnDoc("patients", "t0_activation_status", "병동", "코드", "activated | not_activated | other_device. other_device=수술전 설명·설문만 이 태블릿에서 하고 수술 후는 다른 태블릿에서 진행(활성화 실패 아님, 2026-10-06). 기존 v16 행은 빈 칸."),
        ExportColumnDoc("patients", "t0_activation_datetime", "병동", "시각", "활성화 결정 시각."),
        ExportColumnDoc(
            "patients",
            "activation_failure_reason",
            "병동",
            "코드",
            "icu_admission | immediate_postoperative_clinical_inability | unable_independent_use_after_onboarding | surgery_cancelled | other."
        ),
        ExportColumnDoc("patients", "activation_failure_other_text", "병동", "문자열", "other일 때만 선택 입력."),
        ExportColumnDoc("patients", DigitalSelfEfficacy.COLUMN, "병동", "1–5", DigitalSelfEfficacy.QUESTION),
        ExportColumnDoc("patients", "onboarding_assistance_level", "병동", "0–4", "연구자 온보딩 도움 수준. 4이면 활성화하지 않음(unable_independent_use_after_onboarding)으로 자동 기록."),
        ExportColumnDoc("patients", "discharge_datetime", "병동", "시각", "과거 실제 퇴원 시각(보존용). 신규 수집하지 않으며 v16 종료 기준은 discharge 사유의 withdrawn_at."),
        ExportColumnDoc("patients", "dnd_initial_enabled", "병동", "0/1", "최초 DND 설정. 기존 불완전 이력은 빈 칸."),
        ExportColumnDoc(
            "patients",
            "dnd_initial_start_minute_of_day",
            "병동",
            "정수",
            "최초 DND 시작(하루 분, 0–1439). 예: 1380=23:00."
        ),
        ExportColumnDoc(
            "patients",
            "dnd_initial_end_minute_of_day",
            "병동",
            "정수",
            "최초 DND 끝(하루 분, 0–1439). 예: 420=07:00."
        ),
        ExportColumnDoc(
            "patients",
            "dnd_change_count",
            "병동",
            "정수",
            "최초 설정 이후 실제 값 변경을 30분 rolling gap으로 묶은 episode 수. 같은 값 재저장과 최초 설정은 포함하지 않음."
        ),
        ExportColumnDoc("patients", "is_withdrawn", "병동", "0/1", "연구 중단 여부."),
        ExportColumnDoc(
            "patients",
            "withdrawal_reason",
            "병동",
            "코드",
            "patient_request | investigator_judgment | app_tablet_problem | discharge."
        ),
        ExportColumnDoc("patients", "withdrawn_at", "병동", "시각", "중단 확정 버튼 시각. withdrawal_reason=discharge일 때 관찰 종료 및 Primary 분모 절단 기준."),
        ExportColumnDoc("patients", "exit_survey_refused", "병동", "0/1", "중단 사용성 설문을 거부했는지. 중단하지 않은 행은 빈 칸."),
        ExportColumnDoc(
            "patients",
            OutpatientUsability.COLUMN_BURDEN,
            "중단",
            "0–10",
            "연구 중단 사용성: 반복 설문의 전반적 부담."
        )
    ) + OutpatientUsability.likertItems.map { item ->
        ExportColumnDoc("patients", item.column, "중단", "1–5", item.text)
    } + listOf(
        ExportColumnDoc(
            "patients",
            "staff_note",
            "병동",
            "문자열",
            "연구진 시행상황·운영상 특이사항. 성명·등록번호·병실을 적지 않음."
        ),
        ExportColumnDoc(
            "patients",
            PatientExperienceExtra.COMMENT_COLUMN,
            "병동",
            "문자열",
            "환자가 말한 앱 사용 경험을 연구진이 선택 입력. 사용성 점수에 넣지 않음. 성명·등록번호·병실을 적지 않음."
        ),
        ExportColumnDoc("ward_patient", "study_id", "병동", "문자열", "병동 Study ID. 파일 하나가 환자 1명이며 외래 파일의 study_id 와 이음."),
        ExportColumnDoc(
            "ward_patient",
            "patient_registration_number",
            "병동",
            "문자열",
            "병원 등록번호(export_version 20부터). 태블릿 사이에서 Study ID가 맞는지 대조용. 이 칸 때문에 보내기 폴더 전체가 제한 자료. LLM·외부 공유 전에는 이 칸을 지움."
        ),
        ExportColumnDoc(
            "ward_patient",
            "device_label",
            "병동",
            "문자열",
            "보낸 태블릿의 기기 이름(패드1~패드6). 파일 이름 끝과 같음. 고르기 전에는 빈 칸이거나 예전에 직접 입력한 이름."
        ),
        ExportColumnDoc("ward_patient", "timepoint", "병동", "코드", "preop | 4h | 8h | … | 72h | 80h(72h를 놓친 환자만). QoR-15K는 preop·24h·48h·72h. 24h·48h·72h를 제출하지 못했으면 32h·56h·80h에도(qor_makeup_for)."),
        ExportColumnDoc(
            "ward_patient",
            "status",
            "병동",
            "코드",
            "completed=제출함. missed=어떤 이유로든 제출하지 않음(창이 지남, 이번만 거부, 연구 중단 후 남은 시점). pending=아직 등록 중이고 창 전. active=아직 등록 중이고 지금 창 안. 연구 중단 여부는 같은 파일 뒤쪽의 is_withdrawn. 화면용 진행 상태와 다름."
        ),
        ExportColumnDoc(
            "ward_patient",
            "missing_reason",
            "병동",
            "코드",
            "refused=이번 설문만 거부. discharged=연구진 사후 입력 또는 퇴원 중단의 잔여 시점. other=검사·상태 등 또는 퇴원 이외 연구 중단의 잔여 시점. other_device=수술전 시점만, 설명·설문을 다른 태블릿에서 마침(답은 그 태블릿 파일). 예전 quiet_hours는 비움."
        ),
        ExportColumnDoc("ward_patient", "planned_at", "병동", "시각", "수술후 목표 시각(입력 창의 중앙). 수술전은 빈 칸."),
        ExportColumnDoc(
            "ward_patient",
            "opened_at",
            "병동",
            "시각",
            "환자가 해당 시점 PROM 화면을 연 시각. 입력 창 시작이 아님. 알람 전체화면만 뜬 것은 넣지 않음. 초안만 열고 미제출이어도 남을 수 있음."
        ),
        ExportColumnDoc("ward_patient", "first_response_at", "병동", "시각", "첫 응답 시각. 이후 수정으로 덮지 않음."),
        ExportColumnDoc("ward_patient", "submitted_at", "병동", "시각", "제출 확정 시각."),
        ExportColumnDoc(
            "ward_patient",
            "active_fill_sec",
            "병동",
            "초",
            "입력이 이어진 동안만 센 초(한동안 멈추면 일시정지). 벽시계 차는 opened_at·first_response_at·submitted_at으로 계산."
        ),
        ExportColumnDoc("ward_patient", "questionnaire_resume_count", "병동", "정수", "30초 이상 무조작 후 재개 횟수."),
        ExportColumnDoc(
            "ward_patient",
            "selected_alarm_at",
            "병동",
            "시각",
            "환자가 대기 화면에서 고른 첫 알림 시각. 고르지 않았고 알람도 안 울렸으면 빈 칸. 수술전은 빈 칸."
        ),
        ExportColumnDoc("ward_patient", "alarm_shown_count", "병동", "정수", "해당 시점의 지금 입력 창에서 알람이 실제로 울린 횟수. 수술 종료 시각을 고치기 전 옛 창의 알람은 세지 않음(기록 파일에는 남음). 수술전은 빈 칸."),
        ExportColumnDoc(
            "ward_patient",
            "alarm_suppressed_dnd_count",
            "병동",
            "정수",
            "지금 입력 창에서 방해금지라서 알람을 억제한 횟수. 옛 창 기록은 세지 않음. 수술전은 빈 칸."
        ),
        ExportColumnDoc(
            "ward_patient",
            "full_window_dnd_no_alert",
            "병동",
            "0/1",
            "입력 창 전체가 당시 방해금지(DND)로 덮여 알람이 한 번도 표시되지 않으면 1."
        ),
        ExportColumnDoc("ward_patient", "pain_rest", "병동", "0–10", "안정 시 통증. 미제출·초안 제외 행은 빈 칸."),
        ExportColumnDoc("ward_patient", "pain_movement", "병동", "0–10", "움직임 시 통증."),
        ExportColumnDoc("ward_patient", "nausea", "병동", "0–10", "메스꺼움."),
        ExportColumnDoc("ward_patient", "vomiting_count", "병동", "0–3", "구토 횟수. 문항을 답한 경우만."),
        ExportColumnDoc(
            "ward_patient",
            "bowel_gas_passed",
            "병동",
            "0/1",
            "장내 가스 통과. 문항을 답한 경우만."
        ),
        ExportColumnDoc(
            "ward_patient",
            "qor15_total",
            "병동",
            "0–150",
            "QoR-15K 15문항 합. 2부는 이미 역채점(높을수록 좋음). 분석 시 재역채점 금지. 미완성이면 빈 칸."
        )
    ) + qor15ItemColumns.mapIndexed { index, name ->
        val note = if (index >= 10) " 이미 역채점되어 저장." else ""
        ExportColumnDoc("ward_patient", name, "병동", "0–10", "QoR-15K ${index + 1}번.$note")
    } + listOf(
        ExportColumnDoc("ward_patient", "dizziness", "병동", "0–10", "어지럼."),
        ExportColumnDoc("ward_patient", "sedation", "병동", "0–10", "졸림."),
        ExportColumnDoc(
            "ward_patient",
            "pre_discharge_qor_rescue",
            "병동",
            "0/1",
            "퇴원 전 QoR-15K 구제 수집이면 1. 시간창 안 일반 ePROM 완료가 아니므로 status=completed 로 세지 않음."
        ),
        ExportColumnDoc(
            "ward_patient",
            "qor_rescue_submitted_at",
            "병동",
            "시각",
            "구제 수집을 실제로 작성한 시각. 구제 수집이 아니면 빈 칸."
        ),
        ExportColumnDoc(
            "ward_patient",
            "qor_rescue_hours_since_t0",
            "병동",
            "소수",
            "구제 수집 시각의 T0(수술 종료) 이후 경과시간(시간, 소수 1자리). 구제 수집이 아니면 빈 칸."
        ),
        ExportColumnDoc(
            "ward_patient",
            "qor_makeup_for",
            "병동",
            "코드",
            "24h(48h·72h)에 QoR-15K를 받지 못해(창이 지남·이번만 거부) 32h(56h·80h) 설문에 QoR-15K를 함께 받았으면 그 행에 24h(48h·72h). 그 행의 qor15_* 칸이 원래 시점을 대신한 값(2026-11-16, 11-17). 80h는 72h를 놓친 환자만 생기는 조건부 시점. 그 밖에는 빈 칸."
        ),
        ExportColumnDoc("outpatient_visit", "visit_id", "외래", "문자열", "외래 방문 가명 키."),
        ExportColumnDoc(
            "outpatient_visit",
            "study_id",
            "외래",
            "문자열",
            "외래 방문 정보에서 고른 병동 Study ID(export_version 19). 병동 파일과 이음. Study ID 없음 또는 2026-11-09 이전 방문은 빈 칸."
        ),
        ExportColumnDoc(
            "outpatient_visit",
            "patient_registration_number",
            "외래",
            "문자열",
            "외래 방문 정보에 입력한 병원 등록번호(export_version 20부터). 병동 파일의 등록번호와 같은지로 Study ID를 대조. Study ID 없는 방문도 이 칸으로 이음. LLM·외부 공유 전에는 지움."
        ),
        ExportColumnDoc("outpatient_visit", "device_label", "외래", "문자열", "외래 설문을 한 태블릿의 기기 이름. 파일 이름 끝과 같음."),
        ExportColumnDoc("outpatient_visit", "opened_at", "외래", "시각", "외래 설문을 연 시각."),
        ExportColumnDoc("outpatient_visit", "submitted_at", "외래", "시각", "제출 확정 시각."),
        ExportColumnDoc("outpatient_visit", "active_fill_sec", "외래", "초", "입력이 이어진 동안만 센 초."),
        ExportColumnDoc("outpatient_visit", "age_years", "외래", "정수", "외래 방문 시 입력한 나이."),
        ExportColumnDoc("outpatient_visit", "sex", "외래", "코드", "M | F."),
        ExportColumnDoc("outpatient_visit", "administered_on", "외래", "날짜", "외래 설문 시행일(yyyy-MM-dd)."),
        ExportColumnDoc(
            "outpatient_visit",
            PainControlSatisfaction.COLUMN,
            "외래",
            "0–10",
            "수술 후 통증 조절 만족도(NRS). 0=전혀 만족하지 않음, 10=매우 만족."
        ),
        ExportColumnDoc(
            "outpatient_visit",
            "qor15_total",
            "외래",
            "0–150",
            "QoR-15K 합. 2부 재역채점 금지."
        )
    ) + qor15ItemColumns.mapIndexed { index, name ->
        ExportColumnDoc("outpatient_visit", name, "외래", "0–10", "QoR-15K ${index + 1}번.")
    } + listOf(
        ExportColumnDoc(
            "outpatient_visit",
            OutpatientUsability.COLUMN_BURDEN,
            "외래",
            "0–10",
            "반복 설문의 전반적 부담."
        )
    ) + OutpatientUsability.likertItems.map { item ->
        ExportColumnDoc("outpatient_visit", item.column, "외래", "1–5", item.text)
    }

    fun dictionaryCsv(): String = AnalysisCatalog.dictionaryCsv()
}
