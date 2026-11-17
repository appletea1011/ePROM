package com.example.postopeprom.data.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AnalysisDocsSyncTest {

    @Test
    fun dictionary_covers_every_exporter_header() {
        val namesByFile = AnalysisCatalog.allColumns().groupBy { it.file }.mapValues { (_, docs) ->
            docs.map { it.name }
        }
        AnalysisCatalog.exporterHeaders().forEach { (file, header) ->
            assertEquals(file, header, namesByFile[file])
        }
        assertEquals(AnalysisCatalog.files.map { it.stem }.toSet(), namesByFile.keys)
        assertEquals(AnalysisCatalog.files.map { it.stem }.toSet(), AnalysisCatalog.exporterHeaders().keys)
    }

    @Test
    fun every_file_documents_registration_number() {
        // export_version 20: 목록 파일 없이 모든 파일에 등록번호가 있습니다.
        AnalysisCatalog.files.forEach { spec ->
            assertTrue(
                spec.stem,
                AnalysisCatalog.allColumns().any { it.file == spec.stem && it.name == "patient_registration_number" }
            )
        }
    }

    @Test
    fun committed_dictionary_and_file_map_match_code() {
        val dir = sampleExportDir()
        writeUtf8(File(dir, "data_dictionary.csv"), AnalysisCatalog.dictionaryCsv())
        writeUtf8(File(dir, "file_map.csv"), AnalysisCatalog.fileMapCsv())
        assertEquals(
            AnalysisCatalog.dictionaryCsv(),
            File(dir, "data_dictionary.csv").readText(Charsets.UTF_8)
        )
        assertEquals(
            AnalysisCatalog.fileMapCsv(),
            File(dir, "file_map.csv").readText(Charsets.UTF_8)
        )
    }

    @Test
    fun interpretation_guide_mentions_catalog_and_version() {
        val guide = readRepoFile("docs/analysis_guide.md")
        AnalysisCatalog.interpretationGuideSnippets.forEach { snippet ->
            assertTrue("analysis_guide.md 에 없음: $snippet", guide.contains(snippet))
        }
        val decisions = readRepoFile("docs/DECISIONS.md")
        assertTrue(decisions.contains("export_version **${ExportSchema.VERSION}**"))
        assertTrue(decisions.contains("analysis_guide.md"))
        val exportSpec = readRepoFile("docs/export_spec.md")
        assertTrue(exportSpec.contains("analysis_guide.md"))
    }

    private fun readRepoFile(relative: String): String {
        val file = File(repoRoot(), relative)
        assertTrue("missing $relative", file.isFile)
        return file.readText(Charsets.UTF_8)
    }

    private fun sampleExportDir(): File =
        File(repoRoot(), "docs/sample_clinical_export").apply { mkdirs() }

    private fun repoRoot(): File {
        val cwd = File(System.getProperty("user.dir")!!)
        return when {
            File(cwd, "docs").isDirectory && File(cwd, "app").isDirectory -> cwd
            File(cwd.parentFile, "docs").isDirectory -> cwd.parentFile
            else -> cwd
        }
    }

    private fun writeUtf8(file: File, text: String) {
        file.writeText(text, Charsets.UTF_8)
    }
}
