package com.example.postopeprom.data.export

/**
 * 보내기 파일 지도(export_version 20). 열 이름 원본은 [ExportSchema.exportHeader],
 * 해석은 `docs/analysis_guide.md`.
 *
 * - 태블릿 한 대 = `ePROM_<기기이름>_<시각>.csv` 한 개. 수술전·병동 12시점·수술후 외래가 한 파일에 있습니다.
 * - 목록·JSON·README·기록 파일은 없습니다. 모든 행에 study_id 와 등록번호가 함께 있어 파일 전체가 제한 자료입니다.
 */
data class AnalysisFileSpec(
    val stem: String,
    val fileName: String,
    val packageKind: String,
    val grainKo: String,
    val keyKo: String,
    val joinKo: String,
    val llmAttach: String,
    val onDevice: Boolean = true
)

object AnalysisCatalog {
    const val PACKAGE_EXPORT = "EXPORT_RESTRICTED"
    const val LLM_AFTER_REMOVING_REGISTRATION = "core_after_removing_registration"

    const val STEM_EXPORT = "eprom_export"

    /** CSV 앞 BOM(엑셀 한글). */
    private val CSV_BOM: Char = 0xFEFF.toChar()

    /** ExportSchema.columns 의 설명 묶음. 한 파일에 합쳐 쓰므로 이 순서로 찾습니다. */
    private const val WARD = "ward_patient"
    private const val PATIENT = "patients"
    private const val OUTPATIENT = "outpatient_visit"

    val files: List<AnalysisFileSpec> = listOf(
        AnalysisFileSpec(
            stem = STEM_EXPORT,
            fileName = "ePROM_<기기이름>_<시각>.csv",
            packageKind = PACKAGE_EXPORT,
            grainKo = "설문 1회. 병동 환자는 수술전(preop) + 12시점 행, 수술후 외래는 방문마다 1행(timepoint=outpatient)",
            keyKo = "병동: device_label + study_id + timepoint. 외래: visit_id",
            joinKo = "study_id 로 수술전·병동·외래를 잇고 patient_registration_number 로 대조",
            llmAttach = LLM_AFTER_REMOVING_REGISTRATION
        )
    )

    /** 한 파일에서 뜻이 넓어지거나 새로 생긴 칸의 설명(export_version 20). */
    private val exportDocs: Map<String, Pair<String, String>> = linkedMapOf(
        "study_id" to ("문자열" to "Study ID. 병동 행은 그 환자의 ID, 외래 행은 외래 방문 정보에서 고른 병동 Study ID(Study ID 없음·2026-11-09 이전 방문은 빈 칸)."),
        "patient_registration_number" to ("문자열" to "병원 등록번호. 태블릿 사이에서 Study ID가 맞는지 대조용. 이 칸 때문에 파일 전체가 제한 자료. LLM·외부 공유 전에는 지움."),
        "device_label" to ("문자열" to "보낸 태블릿의 기기 이름(패드1~패드6). 파일 이름과 같음. 고르기 전에는 빈 칸이거나 예전에 직접 입력한 이름."),
        "exported_at" to ("시각" to "이 파일을 보낸 시각. 여러 번 받은 파일을 합칠 때 같은 행이면 더 늦은 값을 씀."),
        "app_version" to ("문자열" to "보낸 앱 버전."),
        "timepoint" to ("코드" to "preop(수술전) | 4h | 8h | … | 72h(병동) | 80h(72h를 놓친 환자만, 준수율 제외) | outpatient(수술후 외래). QoR-15K는 preop·24h·48h·72h·outpatient. 24h·48h·72h를 제출하지 못했으면 32h·56h·80h에 QoR-15K를 함께 받음(qor_makeup_for)."),
        "visit_id" to ("문자열" to "외래 행만. 외래 방문 가명 키."),
        "status" to ("코드" to "completed=제출함. missed=어떤 이유로든 제출하지 않음(창이 지남, 이번만 거부, 연구 중단 후 남은 시점). pending=아직 등록 중이고 창 전. active=아직 등록 중이고 지금 창 안. 외래 행은 제출한 방문만 있어 늘 completed. 연구 중단 여부는 같은 행 뒤쪽의 is_withdrawn."),
        "administered_on" to ("날짜" to "외래 행만. 외래 설문 시행일(yyyy-MM-dd)."),
        "opened_at" to ("시각" to "설문 화면을 연 시각. 병동은 환자가 그 시점 PROM 화면을 연 시각(입력 창 시작이 아니고 알람 전체화면만 뜬 것은 넣지 않음), 외래는 외래 설문을 연 시각."),
        "first_alarm_shown_at" to ("시각" to "병동 수술후 행만. 지금 입력 창에서 알람이 처음 울린 시각(예전 JSON 알람 기록에서). 울린 적 없으면 빈 칸."),
        "age_years" to ("정수" to "외래 행만. 외래 방문 때 입력한 나이."),
        "sex" to ("코드" to "외래 행만. M | F."),
        "group_name" to ("문자열" to "연구 이름(Welpass, Maxigesic, ePROM 등). 병동 행은 환자 정보, 외래 행은 Study ID 앞부분."),
        "surgery_end_original_at" to ("시각" to "활성화 뒤 T0(수술 종료 시각)를 고쳤으면 처음 T0. 안 고쳤으면 빈 칸. 지금 T0는 surgery_end_at."),
        "surgery_end_change_count" to ("정수" to "활성화 뒤 T0를 고친 횟수."),
        "previous_study_ids" to ("문자열" to "활성화 뒤 Study ID를 고쳤으면 예전 ID(바뀐 순서, ; 구분). 예전에 보낸 파일의 옛 ID는 그 파일의 exported_at 이 study_id_changed_at 보다 앞설 때만 지금 ID로 바꿈(옛 ID는 새 환자에게 다시 쓰일 수 있음)."),
        "study_id_changed_at" to ("시각" to "마지막으로 Study ID를 고친 시각.")
    )

    private fun applies(name: String): String = when (name) {
        "visit_id", "administered_on", "age_years", "sex" -> "외래"
        else -> "공통"
    }

    /** 칸 설명. 헤더 순서대로 새 설명 → 병동 시점 → 환자 단위(exit_ 사용성 포함) → 외래 순으로 찾습니다. */
    fun allColumns(): List<ExportColumnDoc> {
        val ward = ExportSchema.columns.filter { it.file == WARD }.associateBy { it.name }
        val patient = ExportSchema.columns.filter { it.file == PATIENT }.associateBy { it.name }
        val outpatient = ExportSchema.columns.filter { it.file == OUTPATIENT }.associateBy { it.name }
        return ExportSchema.exportHeader.map { name ->
            exportDocs[name]?.let { (type, description) ->
                ExportColumnDoc(STEM_EXPORT, name, applies(name), type, description)
            }
                ?: ward[name]?.copy(file = STEM_EXPORT, applies = "병동")
                ?: patient[name]?.copy(
                    file = STEM_EXPORT,
                    applies = "병동",
                    descriptionKo = patient.getValue(name).descriptionKo + " 환자 단위 값이라 그 환자의 병동 행마다 같음."
                )
                ?: patient[name.removePrefix("exit_")]?.takeIf { name.startsWith("exit_") }?.let {
                    it.copy(
                        file = STEM_EXPORT,
                        name = name,
                        applies = "병동",
                        descriptionKo = "연구 중단 사용성(2026-09-25 이전 자료만). " + it.descriptionKo
                    )
                }
                ?: outpatient[name]?.copy(file = STEM_EXPORT, applies = "외래")
                ?: error("열 설명 없음: $name")
        }
    }

    fun exporterHeaders(): Map<String, List<String>> = mapOf(STEM_EXPORT to ExportSchema.exportHeader)

    fun dictionaryCsv(): String = buildString {
        append(CSV_BOM)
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
        append(CSV_BOM)
        appendLine("file,package_kind,grain_ko,key_ko,join_ko,llm_attach,on_device")
        files.forEach { spec ->
            append(csvCell(spec.fileName))
            append(',')
            append(spec.packageKind)
            append(',')
            append(csvCell(spec.grainKo))
            append(',')
            append(csvCell(spec.keyKo))
            append(',')
            append(csvCell(spec.joinKo))
            append(',')
            append(spec.llmAttach)
            append(',')
            appendLine(if (spec.onDevice) "yes" else "no")
        }
    }

    val interpretationGuideSnippets: List<String> = buildList {
        add("export_version ${ExportSchema.VERSION}")
        add("withdrawn_at")
        add("discharge_datetime")
        files.forEach { add(it.fileName) }
        add("visit_id")
        add("study_id")
        add("합본")
        add("재역채점")
        add("full_window_dnd_no_alert")
        add("quiet_hours")
        add("device_label")
        add("outpatient")
        add("on_device")
        add("dnd_change_count")
        add("patient_registration_number")
        add("first_alarm_shown_at")
        add("qor_makeup_for")
        add("all-scheduled")
        add("alert-opportunity")
        add("administrative observation end")
    }

    private fun csvCell(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
