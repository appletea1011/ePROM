package com.example.postopeprom.data.export

import com.example.postopeprom.data.local.entity.AssessmentEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.model.AppConstants
import com.example.postopeprom.data.model.AssessmentStatus
import com.example.postopeprom.domain.DigitalSelfEfficacy
import com.example.postopeprom.domain.MissingReason
import com.example.postopeprom.domain.OutpatientUsability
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
    const val DISCONTINUED = "discontinued"

    private val evaluator = TimepointEvaluator()

    /**
     * 내보내기용 시점 상태.
     * 거부만 missed로 강제하고, 예전 quiet_hours 코드는 창 평가에 맡깁니다.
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
        if (reason == MissingReason.REFUSED.code) return MISSED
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
    val file: String,
    val name: String,
    val applies: String,
    val type: String,
    val descriptionKo: String
)

object ExportSchema {
    const val VERSION = 7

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
        "additional_instruction_count",
        "onboarding_duration_sec",
        "discharge_datetime",
        "dnd_initial_enabled",
        "is_withdrawn",
        "withdrawal_reason",
        "withdrawn_at",
        "exit_survey_refused"
    ) + usabilityColumns + listOf(
        PatientExperienceExtra.COMMENT_COLUMN,
        "patient_experience_completion_status",
        "patient_experience_admin_context"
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
        "dnd_unalerted_opportunity",
        "pain_rest",
        "pain_movement",
        "nausea",
        "vomiting_count",
        "bowel_gas_passed",
        "qor15_total"
    ) + qor15ItemColumns + listOf(
        "dizziness",
        "sedation"
    )

    val outpatientHeader: List<String> = listOf(
        "visit_id",
        "opened_at",
        "submitted_at",
        "active_fill_sec",
        "age_years",
        "sex",
        "administered_on",
        "pain_control_satisfaction_7",
        "qor15_total"
    ) + qor15ItemColumns + usabilityColumns

    /** 식별자 정책 검사용. 분석 CSV 어디에도 등록번호가 없습니다. */
    val analysisHeaders: List<List<String>> = listOf(
        patientHeader,
        assessmentHeader,
        outpatientHeader
    )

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
        ExportColumnDoc("patients", "group_name", "병동", "문자열", "연구명(Welpass, Maxigesic 등)."),
        ExportColumnDoc("patients", "surgery_end_at", "병동", "시각", "수술 종료(T0). 수술전 대기 행은 빈 칸."),
        ExportColumnDoc("patients", "t0_activation_status", "병동", "코드", "activated | not_activated. 기존 v16 행은 빈 칸."),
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
        ExportColumnDoc("patients", "onboarding_assistance_level", "병동", "0–4", "연구자 온보딩 도움 수준. 4는 활성화 차단."),
        ExportColumnDoc("patients", "additional_instruction_count", "병동", "정수", "추가 설명 횟수."),
        ExportColumnDoc("patients", "onboarding_duration_sec", "병동", "초", "온보딩 시간."),
        ExportColumnDoc("patients", "discharge_datetime", "병동", "시각", "실제 퇴원 시각. ePROM 중단 실패가 아님."),
        ExportColumnDoc("patients", "dnd_initial_enabled", "병동", "0/1", "최초 DND 설정. 기존 불완전 이력은 빈 칸."),
        ExportColumnDoc("patients", "is_withdrawn", "병동", "0/1", "연구 중단 여부."),
        ExportColumnDoc(
            "patients",
            "withdrawal_reason",
            "병동",
            "코드",
            "patient_request | investigator_judgment | app_tablet_problem | discharge."
        ),
        ExportColumnDoc("patients", "withdrawn_at", "병동", "시각", "연구 중단 시각."),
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
            PatientExperienceExtra.COMMENT_COLUMN,
            "병동",
            "문자열",
            "환자경험 전용 자유기술."
        ),
        ExportColumnDoc("patients", "patient_experience_completion_status", "병동", "코드", "completed | not_completed."),
        ExportColumnDoc(
            "patients",
            "patient_experience_admin_context",
            "병동",
            "코드",
            "planned_completion | discontinuation."
        ),
        ExportColumnDoc("assessments", "study_id", "병동", "문자열", "patients.study_id와 조인."),
        ExportColumnDoc("assessments", "timepoint", "병동", "코드", "preop | 4h | 8h | … | 72h. QoR-15K는 preop·24h·48h·72h."),
        ExportColumnDoc(
            "assessments",
            "status",
            "병동",
            "코드",
            "completed=제출 확정. pending=아직 창 전. active=지금 입력 창. missed=창이 지났거나 이번 설문만 거부. discontinued=연구 중단 후 남은 미제출 시점."
        ),
        ExportColumnDoc(
            "assessments",
            "missing_reason",
            "병동",
            "코드",
            "refused=이번 설문만 거부. discharged=연구진 사후 입력 또는 퇴원 중단의 잔여 시점. other=검사·상태 등 또는 퇴원 이외 연구 중단의 잔여 시점. 예전 quiet_hours는 비움."
        ),
        ExportColumnDoc("assessments", "planned_at", "병동", "시각", "수술후 목표 시각(입력 창의 중앙). 수술전은 빈 칸."),
        ExportColumnDoc(
            "assessments",
            "opened_at",
            "병동",
            "시각",
            "해당 설문 인스턴스를 연 시각. 초안만 열고 미제출이어도 남을 수 있습니다."
        ),
        ExportColumnDoc("assessments", "first_response_at", "병동", "시각", "첫 응답 시각. 이후 수정으로 덮지 않음."),
        ExportColumnDoc("assessments", "submitted_at", "병동", "시각", "제출 확정 시각."),
        ExportColumnDoc(
            "assessments",
            "active_fill_sec",
            "병동",
            "초",
            "입력이 이어진 동안만 센 초(한동안 멈추면 일시정지). 벽시계 차는 opened_at·first_response_at·submitted_at으로 계산."
        ),
        ExportColumnDoc("assessments", "questionnaire_resume_count", "병동", "정수", "30초 이상 무조작 후 재개 횟수."),
        ExportColumnDoc(
            "assessments",
            "selected_alarm_at",
            "병동",
            "시각",
            "환자가 대기 화면에서 고른 첫 알림 시각. 고르지 않았고 알람도 안 울렸으면 빈 칸. 수술전은 빈 칸."
        ),
        ExportColumnDoc("assessments", "alarm_shown_count", "병동", "정수", "해당 시점에 알람이 실제로 울린 횟수. 수술전은 빈 칸."),
        ExportColumnDoc(
            "assessments",
            "alarm_suppressed_dnd_count",
            "병동",
            "정수",
            "방해금지라서 알람을 억제한 횟수. 수술전은 빈 칸."
        ),
        ExportColumnDoc(
            "assessments",
            "dnd_unalerted_opportunity",
            "병동",
            "0/1",
            "창 전체가 당시 DND로 덮이고 posted/shown=0일 때만 1."
        ),
        ExportColumnDoc("assessments", "pain_rest", "병동", "0–10", "안정 시 통증. 미제출·초안 제외 행은 빈 칸."),
        ExportColumnDoc("assessments", "pain_movement", "병동", "0–10", "움직임 시 통증."),
        ExportColumnDoc("assessments", "nausea", "병동", "0–10", "메스꺼움."),
        ExportColumnDoc("assessments", "vomiting_count", "병동", "0–3", "구토 횟수. 문항을 답한 경우만."),
        ExportColumnDoc(
            "assessments",
            "bowel_gas_passed",
            "병동",
            "0/1",
            "장내 가스 통과. 문항을 답한 경우만."
        ),
        ExportColumnDoc(
            "assessments",
            "qor15_total",
            "병동",
            "0–150",
            "QoR-15K 15문항 합. 2부는 이미 역채점(높을수록 좋음). 분석 시 재역채점 금지. 미완성이면 빈 칸."
        )
    ) + qor15ItemColumns.mapIndexed { index, name ->
        val note = if (index >= 10) " 이미 역채점되어 저장." else ""
        ExportColumnDoc("assessments", name, "병동", "0–10", "QoR-15K ${index + 1}번.$note")
    } + listOf(
        ExportColumnDoc("assessments", "dizziness", "병동", "0–10", "어지럼."),
        ExportColumnDoc("assessments", "sedation", "병동", "0–10", "졸림."),
        ExportColumnDoc("outpatient_visits", "visit_id", "외래", "문자열", "외래 방문 가명 키."),
        ExportColumnDoc("outpatient_visits", "opened_at", "외래", "시각", "외래 설문을 연 시각."),
        ExportColumnDoc("outpatient_visits", "submitted_at", "외래", "시각", "제출 확정 시각."),
        ExportColumnDoc("outpatient_visits", "active_fill_sec", "외래", "초", "입력이 이어진 동안만 센 초."),
        ExportColumnDoc("outpatient_visits", "age_years", "외래", "정수", "외래 방문 시 입력한 나이."),
        ExportColumnDoc("outpatient_visits", "sex", "외래", "코드", "M | F."),
        ExportColumnDoc("outpatient_visits", "administered_on", "외래", "날짜", "외래 설문 시행일(yyyy-MM-dd)."),
        ExportColumnDoc("outpatient_visits", "pain_control_satisfaction_7", "외래", "1–7", "수술 후 통증 조절 만족도."),
        ExportColumnDoc(
            "outpatient_visits",
            "qor15_total",
            "외래",
            "0–150",
            "QoR-15K 합. 2부 재역채점 금지."
        )
    ) + qor15ItemColumns.mapIndexed { index, name ->
        ExportColumnDoc("outpatient_visits", name, "외래", "0–10", "QoR-15K ${index + 1}번.")
    } + listOf(
        ExportColumnDoc(
            "outpatient_visits",
            OutpatientUsability.COLUMN_BURDEN,
            "외래",
            "0–10",
            "반복 설문의 전반적 부담."
        )
    ) + OutpatientUsability.likertItems.map { item ->
        ExportColumnDoc("outpatient_visits", item.column, "외래", "1–5", item.text)
    }

    fun dictionaryCsv(): String = AnalysisCatalog.dictionaryCsv()

    fun analystReadme(): String = """
        SNUBH ePROM ANALYSIS (export_version $VERSION)

        LLM에 넣을 때
        1) 이 README
        2) JSON 한 개 (환자 객체 1회 + assessments[])
        3) 질문이 알람·DND·방문·지원·기술사건일 때만 해당 이벤트 CSV
        patients.csv / assessments.csv / outpatient_visits.csv 는 같은 내용의 표입니다.
        RESTRICTED_LINKAGE 와 등록번호는 넣지 마세요.

        키
        - 병동 환자: study_id
        - 병동 시점: study_id + timepoint
        - 외래: visit_id (환자 객체에 넣지 않음. study_id 없음)
        - 환자 불변 값(활성화·온보딩·퇴원·중단·환자경험)은 patients / JSON 환자 객체에만 있습니다.

        이 파일은 보낸 태블릿 한 대의 스냅샷입니다. 병동 기기와 외래 기기가 다르면 visit_id 로 study_id 를 알 수 없습니다.
        저장소 해석본: docs/analysis_guide.md . 열 사전: data_dictionary.csv . 파일 지도: file_map.csv .

        준수율
        - 분모: assessments 행. 분자: status=completed
        - discontinued 는 연구 중단 후 받지 않은 시점. missed 와 나누세요.
        - is_withdrawn 은 환자 플래그입니다. 이미 제출한 시점은 completed 로 남습니다.

        DND
        - 제외 플래그는 dnd_unalerted_opportunity (창 전체 DND + posted/shown=0) 만 씁니다.
        - missing_reason 에 quiet_hours 는 없습니다.

        작성 시간
        - opened_at, first_response_at, submitted_at, active_fill_sec
        - 벽시계 초는 시각을 빼서 계산하세요. 미리 계산한 초 칸은 없습니다.

        QoR-15K
        - 문항 11–15는 이미 역채점(높을수록 좋음). 다시 뒤집지 마세요.
        - 총점은 qor15_total. QoR 시점: preop, 24h, 48h, 72h.

        missing_reason
        - refused | discharged | other
        - 창이 지났는데 이유가 없으면 빈 칸 + status=missed
    """.trimIndent()
}
