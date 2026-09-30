package com.example.postopeprom.data.export

import org.junit.Assert.assertEquals
import org.junit.Test

/** MediaStore는 MIME과 다른 확장자를 덧붙이므로 README는 text/markdown이어야 `.md`로 남습니다(에뮬레이터 API 35 확인). */
class ExportFileWriterMimeTest {
    @Test fun each_export_file_gets_a_mime_that_keeps_its_extension() {
        assertEquals("text/markdown", ExportFileWriter.mimeFor("ePROM_ANALYSIS_20260930_110100_README.md"))
        assertEquals("text/csv", ExportFileWriter.mimeFor("ePROM_ANALYSIS_20260930_110100_patients.csv"))
        assertEquals("application/json", ExportFileWriter.mimeFor("ePROM_ANALYSIS_20260930_110100.json"))
        assertEquals("application/json", ExportFileWriter.mimeFor("ePROM_RESTRICTED_LINKAGE_20260930_110100_manifest.json"))
    }
}
