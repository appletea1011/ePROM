package com.example.postopeprom.data.export

import org.junit.Assert.assertEquals
import org.junit.Test

/** MediaStore는 MIME과 다른 확장자를 덧붙이므로 README는 text/markdown이어야 `.md`로 남습니다(에뮬레이터 API 35 확인). */
class ExportFileWriterMimeTest {
    @Test fun each_export_file_gets_a_mime_that_keeps_its_extension() {
        assertEquals("text/markdown", ExportFileWriter.mimeFor("ePROM_ANALYSIS_20260930_110100_README.md"))
        assertEquals("text/csv", ExportFileWriter.mimeFor("병동/Welpass-101_패드1.csv"))
        assertEquals("application/json", ExportFileWriter.mimeFor("ePROM_ANALYSIS_20260930_110100.json"))
        assertEquals("application/json", ExportFileWriter.mimeFor("ePROM_목록_패드1_20261109_100000_manifest.json"))
    }

    /** export_version 19: 분석 폴더 아래 병동·외래 하위 폴더에 씁니다. */
    @Test fun paths_split_into_download_subfolder_and_file_name() {
        assertEquals("" to "a.csv", ExportFileWriter.splitPath("a.csv"))
        assertEquals(
            "ePROM_패드1_20261109_100000/병동" to "Welpass-101_패드1.csv",
            ExportFileWriter.splitPath("ePROM_패드1_20261109_100000/병동/Welpass-101_패드1.csv")
        )
    }

    @Test fun many_files_in_a_folder_are_summarized() {
        val summary = ExportFileWriter.summarize(
            listOf(
                "ePROM_패드1_x/README.md",
                "ePROM_패드1_x/병동/A.csv",
                "ePROM_패드1_x/외래/B.csv",
                "ePROM_목록_패드1_x.csv"
            )
        )
        assertEquals("ePROM_패드1_x/ (파일 3개), ePROM_목록_패드1_x.csv", summary)
    }
}
