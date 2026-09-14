package com.example.postopeprom.data.export

/**
 * 분석 보내기 파일 지도. 열 이름 원본은 각 exporter 헤더,
 * 해석은 `docs/analysis_guide.md`.
 */
data class AnalysisFileSpec(
    val stem: String,
    val packageKind: String,
    val grainKo: String,
    val keyKo: String,
    val joinKo: String,
    val llmAttach: String
) {
    val csvName: String = "$stem.csv"
}

object AnalysisCatalog {
    const val PACKAGE_ANALYSIS = "ANALYSIS"
    const val PACKAGE_LINKAGE = "RESTRICTED_LINKAGE"
    const val LLM_CORE = "core"
    const val LLM_EVENTS = "events"
    const val LLM_NEVER = "never"

    val files: List<AnalysisFileSpec> = listOf(
        AnalysisFileSpec(
            stem = "patients",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "병동 환자 1명",
            keyKo = "study_id",
            joinKo = "—",
            llmAttach = LLM_CORE
        ),
        AnalysisFileSpec(
            stem = "assessments",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "병동 시점 1개",
            keyKo = "study_id + timepoint",
            joinKo = "patients.study_id",
            llmAttach = LLM_CORE
        ),
        AnalysisFileSpec(
            stem = "outpatient_visits",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "외래 방문 1회",
            keyKo = "visit_id",
            joinKo = "없음 (병동 study_id와 붙이지 않음)",
            llmAttach = LLM_CORE
        ),
        AnalysisFileSpec(
            stem = "notification_events",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "알람 생애주기 1건",
            keyKo = "event_id",
            joinKo = "study_id, assessment_id",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "dnd_history",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "DND 정책 변경 1건",
            keyKo = "dnd_policy_event_id",
            joinKo = "study_id",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "follow_up",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "추적 종료 사건 1건",
            keyKo = "event_id",
            joinKo = "study_id",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "routine_visits",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "직원 정기 방문 1건",
            keyKo = "visit_id",
            joinKo = "study_id. outpatient_visits.visit_id 와 다른 키",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "unscheduled_support",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "비정기 지원 1건",
            keyKo = "support_id",
            joinKo = "study_id",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "technical_events",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "기술 사건 1건",
            keyKo = "event_id",
            joinKo = "study_id",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "provenance",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "보내기 1건",
            keyKo = "export_id",
            joinKo = "—",
            llmAttach = LLM_EVENTS
        ),
        AnalysisFileSpec(
            stem = "restricted_linkage",
            packageKind = PACKAGE_LINKAGE,
            grainKo = "병동 등록 환자 1명",
            keyKo = "study_id + patient_registration_number",
            joinKo = "patients.study_id. 분석 프롬프트에 넣지 않음",
            llmAttach = LLM_NEVER
        )
    )

    val extraColumns: List<ExportColumnDoc> =
        docs("notification_events", "알람", AnalysisEventsExporter.notificationHeader, mapOf(
            "event_id" to ("문자열" to "알람 사건 키."),
            "study_id" to ("문자열" to "병동 환자."),
            "assessment_id" to ("문자열" to "시점 행 키. 보통 study_id-시간."),
            "target_hour" to ("정수" to "목표 시간. 수술전 0, 수술후 4–72."),
            "event_type" to ("코드" to "intended | scheduled | fired | posted_shown | dnd_pre_shift | dnd_pre_drop | receiver_dnd_suppression | receiver_dnd_reschedule | window_expired_drop | notification_permission_unavailable | exact_alarm_unavailable | cancelled_after_completion | other."),
            "intended_at" to ("시각" to "앱이 울리려던 시각."),
            "os_scheduled_at" to ("시각" to "OS에 예약한 시각."),
            "fired_or_posted_at" to ("시각" to "실제 게시·표시 시각."),
            "recorded_at" to ("시각" to "앱이 사건을 기록한 시각."),
            "suppressed" to ("0/1" to "억제 여부."),
            "suppression_reason" to ("코드" to "억제 사유. 없으면 빈 칸."),
            "rescheduled_destination_at" to ("시각" to "DND 때문에 옮긴 목적지 시각."),
            "source_event_id" to ("문자열" to "이 사건을 만든 이전 사건."),
            "dnd_enabled_snapshot" to ("0/1" to "사건 당시 DND 켜짐."),
            "dnd_start_snapshot" to ("정수" to "당시 DND 시작(하루 분)."),
            "dnd_end_snapshot" to ("정수" to "당시 DND 끝(하루 분)."),
            "window_start_at" to ("시각" to "해당 시점 입력 창 시작."),
            "window_end_at" to ("시각" to "해당 시점 입력 창 끝."),
            "app_version" to ("문자열" to "사건 당시 앱 버전.")
        )) + docs("dnd_history", "DND", AnalysisEventsExporter.dndHistoryHeader, mapOf(
            "dnd_policy_event_id" to ("문자열" to "DND 이력 키."),
            "study_id" to ("문자열" to "병동 환자. 기기 전역 변경은 빈 칸일 수 있음."),
            "event_kind" to ("코드" to "initial | change 등."),
            "changed_at" to ("시각" to "변경 시각."),
            "changed_by" to ("문자열" to "변경 주체. enrollment 등."),
            "prev_enabled" to ("0/1" to "이전 켜짐. 최초 행은 빈 칸."),
            "prev_start_minute" to ("정수" to "이전 시작(하루 분)."),
            "prev_end_minute" to ("정수" to "이전 끝(하루 분)."),
            "new_enabled" to ("0/1" to "이후 켜짐."),
            "new_start_minute" to ("정수" to "이후 시작(하루 분)."),
            "new_end_minute" to ("정수" to "이후 끝(하루 분)."),
            "change_reason" to ("문자열" to "변경 사유.")
        )) + docs("follow_up", "추적", AnalysisEventsExporter.followUpHeader, mapOf(
            "event_id" to ("문자열" to "추적 종료 사건 키."),
            "study_id" to ("문자열" to "병동 환자."),
            "status" to ("코드" to "추적 상태."),
            "event_at" to ("시각" to "사건 시각."),
            "initiator" to ("코드" to "시작한 쪽."),
            "primary_reason" to ("코드" to "주 사유."),
            "detail_reason" to ("코드" to "세부 사유."),
            "is_temporary" to ("0/1" to "일시 중단이면 1."),
            "interruption_start_at" to ("시각" to "중단 시작."),
            "interruption_end_at" to ("시각" to "중단 끝."),
            "resumption_at" to ("시각" to "재개 시각."),
            "resolved" to ("0/1" to "해소 여부."),
            "affected_assessment_id" to ("문자열" to "영향 받은 시점 행."),
            "free_text" to ("문자열" to "직원 메모. PROM free_text 가 아님.")
        )) + docs("routine_visits", "방문", AnalysisEventsExporter.routineVisitHeader, mapOf(
            "visit_id" to ("문자열" to "직원 정기 방문 키. 외래 visit_id 와 다름."),
            "study_id" to ("문자열" to "병동 환자."),
            "visit_at" to ("시각" to "방문 시각."),
            "duration_sec" to ("초" to "방문 길이."),
            "checklist_activities" to ("문자열" to "점검 활동.")
        )) + docs("unscheduled_support", "지원", AnalysisEventsExporter.supportHeader, mapOf(
            "support_id" to ("문자열" to "비정기 지원 키."),
            "study_id" to ("문자열" to "병동 환자."),
            "datetime" to ("시각" to "지원 시각."),
            "duration_sec" to ("초" to "지원 길이."),
            "initiator" to ("코드" to "시작한 쪽."),
            "type" to ("코드" to "지원 종류."),
            "action" to ("코드" to "조치."),
            "resolved" to ("0/1" to "해소 여부."),
            "affected_assessment_id" to ("문자열" to "영향 받은 시점 행."),
            "completed_in_window_after_restore" to ("0/1" to "복구 후 창 안에서 제출."),
            "prompting_occurred" to ("0/1" to "직원이 답변을 유도했는지."),
            "prompting_protocol_deviation" to ("0/1" to "유도가 프로토콜 이탈인지.")
        )) + docs("technical_events", "기술", AnalysisEventsExporter.technicalHeader, mapOf(
            "event_id" to ("문자열" to "기술 사건 키."),
            "study_id" to ("문자열" to "병동 환자. 기기 단위면 빈 칸일 수 있음."),
            "device_id" to ("문자열" to "직원이 적은 기기 식별. device_label 과 다를 수 있음."),
            "event_at" to ("시각" to "사건 시각."),
            "affected_function" to ("코드" to "영향 기능."),
            "affected_assessment_id" to ("문자열" to "영향 받은 시점 행."),
            "type" to ("코드" to "사건 종류."),
            "resolved" to ("0/1" to "해소 여부."),
            "restoration_or_replacement" to ("문자열" to "복구·교체 내용."),
            "permanent_data_loss" to ("0/1" to "영구 손실."),
            "primary_outcome_impact" to ("0/1" to "주 결과에 영향."),
            "app_version" to ("문자열" to "당시 앱 버전."),
            "configuration_ref" to ("문자열" to "설정 참조."),
            "material_change" to ("0/1" to "실질적 변경.")
        )) + docs("provenance", "보내기", AnalysisEventsExporter.provenanceHeader, mapOf(
            "export_id" to ("문자열" to "이 보내기 묶음 키."),
            "generated_at" to ("시각" to "생성 시각."),
            "timezone" to ("문자열" to "기기 시간대. 예: Asia/Seoul."),
            "app_version" to ("문자열" to "앱 versionName."),
            "room_schema_version" to ("정수" to "Room 버전. 현재 17."),
            "protocol_version" to ("문자열" to "프로토콜. 예: feasibility-v1.1."),
            "instrument_version" to ("문자열" to "문항 세트 버전."),
            "configuration_version" to ("문자열" to "설정 버전.")
        )) + docs("restricted_linkage", "연결", LinkageExporter.header, mapOf(
            "export_id" to ("문자열" to "연결파일 보내기 키. ANALYSIS export_id 와 다름."),
            "generated_at" to ("시각" to "생성 시각."),
            "study_id" to ("문자열" to "병동 연구 ID."),
            "patient_registration_number" to ("문자열" to "병원 등록번호. 분석 LLM에 넣지 않음.")
        ))

    fun allColumns(): List<ExportColumnDoc> = ExportSchema.columns + extraColumns

    fun exporterHeaders(): Map<String, List<String>> = mapOf(
        "patients" to ExportSchema.patientHeader,
        "assessments" to ExportSchema.assessmentHeader,
        "outpatient_visits" to ExportSchema.outpatientHeader,
        "notification_events" to AnalysisEventsExporter.notificationHeader,
        "dnd_history" to AnalysisEventsExporter.dndHistoryHeader,
        "follow_up" to AnalysisEventsExporter.followUpHeader,
        "routine_visits" to AnalysisEventsExporter.routineVisitHeader,
        "unscheduled_support" to AnalysisEventsExporter.supportHeader,
        "technical_events" to AnalysisEventsExporter.technicalHeader,
        "provenance" to AnalysisEventsExporter.provenanceHeader,
        "restricted_linkage" to LinkageExporter.header
    )

    fun dictionaryCsv(): String = buildString {
        append('\uFEFF')
        appendLine("file,column,applies,type,description_ko")
        allColumns().forEach { column ->
            append(column.file)
            append(',')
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

    fun fileMapCsv(): String = buildString {
        append('\uFEFF')
        appendLine("file,package_kind,grain_ko,key_ko,join_ko,llm_attach")
        files.forEach { spec ->
            append(spec.csvName)
            append(',')
            append(spec.packageKind)
            append(',')
            append(csvCell(spec.grainKo))
            append(',')
            append(csvCell(spec.keyKo))
            append(',')
            append(csvCell(spec.joinKo))
            append(',')
            appendLine(spec.llmAttach)
        }
    }

    val interpretationGuideSnippets: List<String> = buildList {
        add("export_version ${ExportSchema.VERSION}")
        files.forEach { add(it.csvName) }
        add("visit_id")
        add("study_id")
        add("합본")
        add("재역채점")
        add("dnd_unalerted_opportunity")
        add("quiet_hours")
        add("device_label")
        add("routine_visits")
        add("outpatient_visits")
    }

    private fun docs(
        file: String,
        applies: String,
        header: List<String>,
        byName: Map<String, Pair<String, String>>
    ): List<ExportColumnDoc> {
        require(byName.keys == header.toSet()) {
            "$file dictionary keys ${byName.keys} != header ${header.toSet()}"
        }
        return header.map { name ->
            val (type, description) = byName.getValue(name)
            ExportColumnDoc(file, name, applies, type, description)
        }
    }

    private fun csvCell(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
