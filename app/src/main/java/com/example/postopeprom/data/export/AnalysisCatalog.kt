package com.example.postopeprom.data.export

/**
 * 보내기 파일 지도(export_version 19). 열 이름 원본은 각 exporter 헤더,
 * 해석은 `docs/analysis_guide.md`.
 *
 * - 분석 폴더 `ePROM_<기기이름>_<시각>/`: README·JSON + 병동 환자별 파일 + 외래 방문별 파일.
 * - 목록 `ePROM_목록_<기기이름>_<시각>.csv`: 등록번호가 있는 제한 파일. 분석 폴더 밖에 따로 저장.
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
    const val PACKAGE_ANALYSIS = "ANALYSIS"
    const val PACKAGE_LIST = "RESTRICTED_LIST"
    const val LLM_CORE = "core"
    const val LLM_NEVER = "never"

    const val STEM_LIST = "patient_list"
    const val STEM_WARD = "ward_patient"
    const val STEM_OUTPATIENT = "outpatient_visit"

    /** ExportSchema.columns 안의 환자 단위 설명(예전 patients 표). 목록 설명의 바탕으로만 씁니다. */
    private const val PATIENT_BASE = "patients"

    val files: List<AnalysisFileSpec> = listOf(
        AnalysisFileSpec(
            stem = STEM_WARD,
            fileName = "병동/<study_id>_<기기이름>.csv",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "병동 환자 1명의 시점 1개 (파일 하나 = 환자 1명, 수술전 + 12시점, 활성화 전에는 수술전만)",
            keyKo = "study_id + timepoint",
            joinKo = "목록·외래 파일의 study_id",
            llmAttach = LLM_CORE
        ),
        AnalysisFileSpec(
            stem = STEM_OUTPATIENT,
            fileName = "외래/<study_id 또는 ID없음>_<시행일>_<기기이름>.csv",
            packageKind = PACKAGE_ANALYSIS,
            grainKo = "외래 방문 1회 (파일 하나 = 방문 1건)",
            keyKo = "visit_id",
            joinKo = "study_id 로 병동 파일과 이음 (Study ID 없음·예전 방문은 빈 칸)",
            llmAttach = LLM_CORE
        ),
        AnalysisFileSpec(
            stem = STEM_LIST,
            fileName = "ePROM_목록_<기기이름>_<시각>.csv",
            packageKind = PACKAGE_LIST,
            grainKo = "이 태블릿의 Study ID 1개 (외래만 있는 ID 포함) 또는 Study ID 없는 외래 방문 1회",
            keyKo = "study_id (Study ID 없는 외래는 outpatient_visit_ids)",
            joinKo = "병동·외래 파일의 study_id. 등록번호가 있어 분석 프롬프트에 넣지 않음",
            llmAttach = LLM_NEVER
        )
    )

    private val listExtraDocs: Map<String, Pair<String, String>> = linkedMapOf<String, Pair<String, String>>().apply {
        this["device_label"] = ("문자열" to "기기 설정에서 고른 기기 이름(패드1~패드6, 고른 뒤 잠김). 파일 이름에도 들어감. 고르기 전 파일은 빈 칸이거나 예전에 직접 입력한 이름이고, 빈 칸이면 파일 이름은 기기이름없음.")
        this["exported_at"] = ("시각" to "목록을 만든 시각.")
        this["record_type"] = (
                "코드" to "ward=이 태블릿에 병동 기록이 있는 Study ID. outpatient_only=외래 방문만 있고 병동 기록은 다른 태블릿에 있음. " +
                    "outpatient_no_study_id=Study ID 없이 시행한 외래 방문 1건."
                )
        this["patient_registration_number"] = ("문자열" to "병원 등록번호. 태블릿 사이 Study ID 대조용. 분석·LLM에 넣지 않음. 최종 분석자료에서는 제거.")
        ExportSchema.listStatusColumns.forEach { column ->
            val timepoint = column.removePrefix("status_")
            this[column] = ("코드" to "$timepoint 시점 상태. 병동 파일의 status 와 같음(completed | missed | pending | active). 병동 기록이 없으면 빈 칸.")
        }
        this["postop_completed_count"] = ("정수" to "수술후 12시점 중 completed 수. 병동 기록이 없으면 빈 칸.")
        this["outpatient_visit_count"] = ("정수" to "이 태블릿에서 이 Study ID로 제출한 외래 방문 수.")
        this["outpatient_last_administered_on"] = ("날짜" to "가장 최근 외래 시행일(yyyy-MM-dd).")
        this["outpatient_visit_ids"] = ("문자열" to "외래 방문 키(visit_id). 여럿이면 ; 로 구분. 외래 파일 안의 visit_id 와 같음.")
    }

    /** 목록 열 설명. 헤더 순서대로 예전 patients 설명 또는 목록 전용 설명을 붙입니다. */
    private fun listColumns(): List<ExportColumnDoc> {
        val base = ExportSchema.columns.filter { it.file == PATIENT_BASE }.associateBy { it.name }
        return ExportSchema.patientListHeader.map { name ->
            base[name]?.copy(file = STEM_LIST)
                ?: listExtraDocs[name]?.let { (type, description) ->
                    ExportColumnDoc(STEM_LIST, name, "목록", type, description)
                }
                ?: error("목록 열 설명 없음: $name")
        }
    }

    fun allColumns(): List<ExportColumnDoc> =
        ExportSchema.columns.filter { it.file != PATIENT_BASE } + listColumns()

    fun exporterHeaders(): Map<String, List<String>> = mapOf(
        STEM_WARD to ExportSchema.assessmentHeader,
        STEM_OUTPATIENT to ExportSchema.outpatientHeader,
        STEM_LIST to ExportSchema.patientListHeader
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
        add("outpatient_visit")
        add("on_device")
        add("record_type")
        add("dnd_change_count")
        add("patient_registration_number")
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
