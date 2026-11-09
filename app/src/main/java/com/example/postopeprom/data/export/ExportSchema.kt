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
    const val VERSION = 19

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
        "qor_rescue_hours_since_t0"
    )

    val outpatientHeader: List<String> = listOf(
        "visit_id",
        "study_id",
        "opened_at",
        "submitted_at",
        "active_fill_sec",
        "age_years",
        "sex",
        "administered_on",
        PainControlSatisfaction.COLUMN,
        "qor15_total"
    ) + qor15ItemColumns + usabilityColumns

    /** 목록의 시점별 상태 칸(수술전 + 12시점). 값은 병동 파일의 status 와 같습니다. */
    val listStatusColumns: List<String> =
        (listOf(AppConstants.PREOP_BASELINE_TARGET_HOUR) + AppConstants.TARGET_HOURS)
            .map { "status_" + AppConstants.timepointShortLabel(it) }

    /**
     * 목록(제한 파일, export_version 19). 이 태블릿의 Study ID 1개 = 1줄.
     * 환자 단위 칸은 예전 patients 표와 같고, 등록번호·시점별 상태·외래 요약을 더합니다.
     * 통증·QoR 같은 시점별 결과는 넣지 않습니다(환자별 병동 파일에만).
     */
    val patientListHeader: List<String> = listOf(
        "device_label",
        "exported_at",
        "record_type",
        "study_id",
        "group_name",
        "patient_registration_number"
    ) + patientHeader.drop(2) + listStatusColumns + listOf(
        "postop_completed_count",
        "outpatient_visit_count",
        "outpatient_last_administered_on",
        "outpatient_visit_ids"
    )

    /** 식별자 정책 검사용. 분석 폴더의 CSV(병동·외래 파일) 어디에도 등록번호가 없습니다. */
    val analysisHeaders: List<List<String>> = listOf(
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
        ExportColumnDoc("ward_patient", "study_id", "병동", "문자열", "병동 Study ID. 파일 하나가 환자 1명이며 목록·외래 파일의 study_id 와 이음."),
        ExportColumnDoc("ward_patient", "timepoint", "병동", "코드", "preop | 4h | 8h | … | 72h. QoR-15K는 preop·24h·48h·72h."),
        ExportColumnDoc(
            "ward_patient",
            "status",
            "병동",
            "코드",
            "completed=제출함. missed=어떤 이유로든 제출하지 않음(창이 지남, 이번만 거부, 연구 중단 후 남은 시점). pending=아직 등록 중이고 창 전. active=아직 등록 중이고 지금 창 안. 연구 중단 여부는 JSON 환자 객체 또는 목록의 is_withdrawn. 화면용 진행 상태와 다름."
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
        ExportColumnDoc("ward_patient", "alarm_shown_count", "병동", "정수", "해당 시점의 지금 입력 창에서 알람이 실제로 울린 횟수. 수술 종료 시각을 고치기 전 옛 창의 알람은 세지 않음(JSON 알람 기록에는 남음). 수술전은 빈 칸."),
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
        ExportColumnDoc("outpatient_visit", "visit_id", "외래", "문자열", "외래 방문 가명 키."),
        ExportColumnDoc(
            "outpatient_visit",
            "study_id",
            "외래",
            "문자열",
            "외래 방문 정보에서 고른 병동 Study ID(export_version 19). 병동 파일과 이음. Study ID 없음 또는 2026-11-09 이전 방문은 빈 칸."
        ),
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

    fun analystReadme(): String = """
        SNUBH ePROM ANALYSIS (export_version $VERSION)

        폴더 구성
        - 이 README 와 JSON 한 개(환자 객체 1회 + assessments[] + outpatient_visits[] + 이벤트 배열)
        - 병동/<study_id>_<기기이름>.csv : 병동 환자 1명의 수술전 + 12시점(최대 13줄, 활성화 전에는 수술전만)
        - 외래/<study_id 또는 ID없음>_<시행일>_<기기이름>.csv : 외래 방문 1건(1줄)
        - 목록(ePROM_목록_<기기이름>_<시각>.csv)은 등록번호가 있는 제한 파일이라 이 폴더 밖에 따로 저장됩니다.

        LLM에 넣을 때
        1) 이 README
        2) JSON 한 개
        3) 표가 필요하면 병동·외래 파일
        알람·DND·추적 종료는 JSON 안에 있습니다. 별도 이벤트 CSV는 만들지 않습니다.
        정기 방문·비정기 지원·기술 사건은 보내지 않습니다.
        목록과 등록번호는 넣지 마세요.

        키
        - 병동 환자: study_id
        - 병동 시점: study_id + timepoint
        - 외래: visit_id. 외래 방문 정보에서 고른 study_id 로 병동과 잇습니다(Study ID 없음·2026-11-09 이전 방문은 빈 칸).
        - 환자 불변 값(활성화·온보딩·퇴원·중단·연구진 특이사항·환자경험 메모)은 JSON 환자 객체에만 있습니다. 표로는 목록(제한 파일)에 있습니다.
        - staff_note 는 연구진 시행상황·운영 메모. patient_experience_comment 는 환자가 말한 앱 사용 경험을 연구진이 선택 입력. 둘 다 성명·등록번호·병실을 넣지 않습니다. 사용성 점수에 넣지 않습니다. 완료상태·시행맥락 칸은 없습니다.

        이 폴더는 보낸 태블릿 한 대의 스냅샷입니다. 매번 그때까지의 전체가 들어 있으니 태블릿마다 가장 최근 폴더만 쓰세요.
        외래를 다른 태블릿에서 했으면 그 태블릿 폴더의 외래 파일을 study_id 로 붙입니다.
        저장소 해석본: docs/analysis_guide.md . 열 사전: data_dictionary.csv . 파일 지도: file_map.csv .

        준수율
        - Primary는 alert-opportunity protocol-adherent completion 입니다.
          t0_activation_status=activated 이고 full_window_dnd_no_alert=1 이 아닌 수술후 시점이 분모입니다.
          withdrawal_reason=discharge 이고 withdrawn_at 이 있으면 planned_at <= withdrawn_at 인 시점만 포함합니다.
          종료 기준은 퇴원 사유로 중단을 확정한 시각입니다. 표로는 목록의 withdrawn_at, JSON은 discontinuation.withdrawn_at 입니다.
          분석 경계는 병동 ePROM 추가 수집을 실제로 멈춘 시각입니다. 확인 버튼이 늦게 눌렸으면 withdrawn_at 을 고치지 말고
          운영기록으로 실제 중단 시각을 판정해 근거를 이 파일 밖에 남기세요. 앱은 이 예외를 자동으로 처리하지 않습니다.
          다른 중단 사유이거나 시각이 없으면 이 기준으로 자르지 않습니다. status, is_withdrawn, missing_reason 만으로 분모를 바꾸지 않습니다.
          discharge_datetime 은 과거 실제 퇴원 시각 보존용이며 v16의 분모 기준이 아닙니다.
        - all-scheduled descriptive completion 은 status=completed / assessments 행입니다. Primary가 아닙니다. key secondary 입니다.
        - status 는 제출(completed)과 미제출(missed)이 결과입니다. 연구 중단은 JSON 환자 객체(표로는 목록)의 is_withdrawn / withdrawal_reason 입니다.
        - 등록이 끝난 환자의 미제출 시점은 pending/active 로 두지 않고 missed 입니다.
        - withdrawal_reason=discharge 는 administrative observation end 입니다. ePROM discontinuation rate 로 세지 않습니다.
        - pre_discharge_qor_rescue=1 은 퇴원 전 QoR-15K 구제 수집입니다. status=completed 가 아니며 시간창 내 완료율에 넣지 않습니다. 작성 시각은 qor_rescue_submitted_at, T0 이후 시간은 qor_rescue_hours_since_t0 입니다.
          그날 앞서 거부(missing_reason=refused)한 QoR 시점도 구제 대상이며, 구제 후에도 refused 는 남습니다.
        - withdrawal_reason=patient_request 는 ePROM 중단과 전체 동의철회를 구분하지 않습니다. 일시 중단·재개 기록은 없습니다.
        - 퇴원 사유 중단 확정 시각 이전/같은 target 가 미완료이면 primary noncompletion 입니다.
        - 퇴원 사유 중단 확정 시각 이후 target 만 Primary 분모에서 뺍니다.
        - 마지막 정규 설문 제출 또는 마지막 창 종료는 정상 종료로 연결만 해제하며, withdrawal/follow_up 기록을 만들지 않습니다.

        DND
        - Primary 제외는 exported full_window_dnd_no_alert 입니다. 앱이 계산한 값을 그대로 씁니다.
        - dnd_initial_enabled, dnd_initial_start_minute_of_day, dnd_initial_end_minute_of_day, dnd_change_count,
          alarm shown/suppressed count 는 QC·기술 기술용입니다.
        - dnd_change_count 는 최초 설정 이후 실제 값 변경을 마지막 실제 변경부터 30분 rolling gap 으로 묶은 episode 수입니다.
        - 이력만으로 시점별 DND 구간을 완전히 다시 만들 수는 없습니다.
        - missing_reason 에 quiet_hours 는 없습니다.

        작성 시간
        - opened_at, first_response_at, submitted_at, active_fill_sec
        - 벽시계 초는 시각을 빼서 계산하세요. 미리 계산한 초 칸은 없습니다.

        QoR-15K
        - 문항 11–15는 이미 역채점(높을수록 좋음). 다시 뒤집지 마세요.
        - 총점은 qor15_total. QoR 시점: preop, 24h, 48h, 72h.

        missing_reason
        - refused | discharged | other | other_device(수술전만. 다른 태블릿에서 설명·설문을 마침)
        - 창이 지났는데 이유가 없으면 빈 칸 + status=missed

        export_version 17 변경
        - CSV의 staff_note, patient_experience_comment, activation_failure_other_text 가 = + - @ 로 시작하면 앞에 ' 를 붙입니다(Excel 수식 실행 방지). JSON은 원문입니다.
        - JSON 알람 이벤트의 scheduled / intended / dnd_pre_shift / dnd_pre_drop 은 예약 결정이 바뀔 때만 기록합니다. 16 이하 파일에는 화면 복귀마다 같은 행이 반복될 수 있으니 행 수를 알람 수로 세지 마세요.
        - provenance 의 room_schema_version 은 실제 DB 버전(19), configuration_version 은 eprom-room19-feasibility-v1.1 입니다.
        - JSON surgery_end_changes 는 활성화 뒤 연구진이 수술 종료 시각(T0)을 바꾼 기록입니다(이전·새 값, 바꾼 시각).
          수정은 원래 T0의 첫 설문 창이 열리기 전에만 할 수 있어 모든 수술후 planned_at 이 새 T0 기준입니다.
          T0를 앞당겼으면 새 창의 앞부분이 changed_at 보다 앞설 수 있습니다(그 구간에는 알람이 없었음).

        export_version 18 변경
        - JSON study_id_changes 는 활성화 뒤 연구진이 Study ID(연구 이름 포함)를 바꾼 기록입니다(이전·새 ID와 그룹, 바꾼 시각).
          모든 표와 시점 ID(<study_id>-<시점>)는 새 ID로 옮겨져 있고 study_id 칸은 지금 ID입니다.
          예전에 보낸 파일의 previous_study_id 를 이 표로 지금 ID에 맞춰 붙이되, 옛 ID는 새 환자에게 다시 쓰일 수 있으니
          그 파일의 exported_at 이 changed_at 보다 앞설 때만 바꾸세요(2026-10-06).
          수정은 첫 설문 창이 열리기 전에만 할 수 있습니다. 연구 이름을 바꾸면 group_name 도 바뀝니다.
        - surgery_end_changes 의 T0 수정은 첫 설문 창이 열린 뒤라도 활성화 후 30분 안이고 환자 수술후 기록(작성 중·제출·거부)이
          없으면 받습니다. 그래서 옛 T0 기준 창이 잠깐 열려 알람이 울렸을 수 있지만 응답은 없고, 모든 수술후 planned_at 은 새 T0 기준입니다.
          그 알람 행의 window_start_at / window_end_at 은 옛 T0 기준 값 그대로이고, assessments 의 alarm_shown_count /
          alarm_suppressed_dnd_count 는 지금 창 기준이라 그 행을 세지 않습니다.
        - 한 환자를 두 태블릿에서 나눠 진행할 수 있습니다. 수술전 설명·설문을 한 태블릿에서 하면 그 파일은
          t0_activation_status=other_device(활성화 실패 아님)이고, 전달한 태블릿 파일은 수술전 행이 missing_reason=other_device 입니다.
          같은 study_id 로 수술전 답·도움 수준은 앞 파일에서, 수술후는 뒤 파일에서 가져와 합치세요.
        - provenance 의 room_schema_version 은 20, configuration_version 은 eprom-room20-feasibility-v1.2 입니다.

        export_version 19 변경
        - 표 3개(patients / assessments / outpatient_visits)를 없애고 환자별 파일로 나눴습니다.
          병동/<study_id>_<기기이름>.csv 는 예전 assessments 와 같은 칸이고 환자 1명만 담습니다.
          외래/…csv 는 예전 outpatient_visits 와 같은 칸에 study_id 를 더했고 방문 1건만 담습니다.
        - 외래 방문 정보에서 병동 Study ID를 받습니다. 외래 study_id 로 병동 파일과 이을 수 있습니다(예전에는 등록번호로만 이었음).
          앱은 같은 태블릿의 병동 기록과만 대조합니다. 태블릿끼리의 대조는 목록을 모은 뒤 등록번호로 하세요.
        - 예전 patients 칸과 RESTRICTED_LINKAGE 는 목록 하나로 합쳤습니다. 목록은 등록번호가 있어 분석·LLM에 넣지 않습니다.
        - provenance 의 room_schema_version 은 21, configuration_version 은 eprom-room21-feasibility-v1.3 입니다.
    """.trimIndent()
}
