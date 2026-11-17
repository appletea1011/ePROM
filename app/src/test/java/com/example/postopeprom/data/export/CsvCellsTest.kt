package com.example.postopeprom.data.export

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvCellsTest {
    @Test
    fun quotes_comma_quote_and_newlines() {
        assertEquals("plain", CsvCells.escape("plain"))
        assertEquals("\"a,b\"", CsvCells.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvCells.escape("say \"hi\""))
        assertEquals("\"PCA 확인\n보행 후\"", CsvCells.escape("PCA 확인\n보행 후"))
        assertEquals("\"line\r\nbreak\"", CsvCells.escape("line\r\nbreak"))
        assertEquals("", CsvCells.escape(null))
    }

    @Test
    fun round_trip_keeps_commas_quotes_and_newlines() {
        val samples = listOf(
            "일반 문자열",
            "comma,value",
            "quote\"value",
            "line1\nline2",
            "line1\r\nline2",
            "한글, \"따옴표\"\n다음 줄",
            "ePROM-001",
            "visit-id",
            "99999999"
        )
        val csv = samples.joinToString("\n") { CsvCells.escape(it) }
        assertEquals(samples, CsvRfc4180.parseRecords(csv).map { it.single() })
    }

    @Test fun event_csv_encodes_each_cell_only_once() {
        val raw = "test, \"quoted\"\r\nnext"
        val patient = com.example.postopeprom.data.local.entity.PatientEntity(
            studyId = "ePROM-001",
            patientRegistrationNumber = "99999999",
            surgeryEndTimeEpochMs = 0L,
            groupName = "ePROM",
            createdAtEpochMs = 1L,
            staffNote = raw
        )
        val row = ExportRow(
            patient = patient,
            assessment = com.example.postopeprom.data.local.entity.AssessmentEntity("ePROM-001-0", "ePROM-001", 0, 1L),
            response = null,
            editableWindowClosed = false
        )
        val csv = CsvExporter().exportAll(listOf(row), emptyList(), AnalysisSideDatasets(), "\uD328\uB4DC1", 1L, "test")
        val rows = CsvRfc4180.parseRecords(csv.removePrefix("\uFEFF"))
        assertEquals(raw, rows[1][rows[0].indexOf("staff_note")])
        assertEquals(rows[0].size, rows[1].size)
    }
}

internal object CsvRfc4180 {
    fun parseRecords(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val cell = StringBuilder()
        var row = mutableListOf<String>()
        var quoted = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < csv.length && csv[i + 1] == '"') {
                        cell.append('"')
                        i += 2
                        continue
                    }
                    quoted = false
                } else {
                    cell.append(ch)
                }
            } else when (ch) {
                '"' -> quoted = true
                ',' -> {
                    row += cell.toString()
                    cell.clear()
                }
                '\n' -> {
                    row += cell.toString()
                    cell.clear()
                    rows += row
                    row = mutableListOf()
                }
                '\r' -> Unit
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString()
            rows += row
        }
        return rows
    }
}
