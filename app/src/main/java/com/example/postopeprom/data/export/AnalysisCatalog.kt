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
    val llmAttach: String,
    val onDevice: Boolean = true
) {
    val csvName: String = "$stem.csv"
}

object AnalysisCatalog {
    const val PACKAGE_ANALYSIS = "ANALYSIS"
    const val PACKAGE_LINKAGE = "RESTRICTED_LINKAGE"
    const val LLM_CORE = "core"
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
            stem = "restricted_linkage",
            packageKind = PACKAGE_LINKAGE,
            grainKo = "병동 환자 1명 또는 제출된 외래 방문 1회",
            keyKo = "ward는 study_id, outpatient는 visit_id",
            joinKo = "ward는 patients.study_id, outpatient는 outpatient_visits.visit_id. 분석 프롬프트에 넣지 않음",
            llmAttach = LLM_NEVER
        )
    )

    val extraColumns: List<ExportColumnDoc> =
        docs("restricted_linkage", "연결", LinkageExporter.header, mapOf(
            "export_id" to ("문자열" to "연결파일 보내기 키. ANALYSIS export_id 와 다름."),
            "generated_at" to ("시각" to "생성 시각."),
            "linkage_record_type" to ("코드" to "ward=병동 환자. outpatient=ANALYSIS에 포함된 제출 외래 방문."),
            "study_id" to ("문자열" to "병동 행만. 외래 행은 빈 칸."),
            "visit_id" to ("문자열" to "외래 행만. 병동 행은 빈 칸. 앱이 만든 방문 키이며 등록번호가 아님."),
            "patient_registration_number" to ("문자열" to "병원 등록번호. 분석 LLM에 넣지 않음. 최종 분석자료에서는 제거하고 비식별 longitudinal ID만 남김.")
        ))

    fun allColumns(): List<ExportColumnDoc> = ExportSchema.columns + extraColumns

    fun exporterHeaders(): Map<String, List<String>> = mapOf(
        "patients" to ExportSchema.patientHeader,
        "assessments" to ExportSchema.assessmentHeader,
        "outpatient_visits" to ExportSchema.outpatientHeader,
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
        appendLine("file,package_kind,grain_ko,key_ko,join_ko,llm_attach,on_device")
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
            append(spec.llmAttach)
            append(',')
            appendLine(if (spec.onDevice) "yes" else "no")
        }
    }

    val interpretationGuideSnippets: List<String> = buildList {
        add("export_version ${ExportSchema.VERSION}")
        add("withdrawn_at")
        add("discharge_datetime")
        files.forEach { add(it.csvName) }
        add("visit_id")
        add("study_id")
        add("합본")
        add("재역채점")
        add("full_window_dnd_no_alert")
        add("quiet_hours")
        add("device_label")
        add("outpatient_visits")
        add("on_device")
        add("표 3개")
        add("dnd_change_count")
        add("linkage_record_type")
        add("all-scheduled")
        add("alert-opportunity")
        add("administrative observation end")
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
