package com.example.postopeprom.data.export

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 분석용 CSV·JSON을 USB(MTP)로 PC에서 열 수 있는 위치에 저장합니다.
 *
 * - API 29+: 공용 **다운로드** 폴더(MediaStore).
 * - API 28: 앱 외부 전용 `Documents` 폴더(MTP에서 `Android/data/<패키지>/files/Documents`).
 */
object ExportFileWriter {

    data class WrittenFiles(
        val csvName: String,
        val jsonName: String,
        val hint: String,
        val extraNames: List<String> = emptyList()
    )

    /**
     * 이름에 `/` 가 있으면 다운로드 아래 하위 폴더에 씁니다(export_version 19의 환자별 폴더).
     */
    fun writeNamedTexts(context: Context, files: Map<String, String>): WrittenFiles {
        files.forEach { (path, body) ->
            val (folder, name) = splitPath(path)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeMediaStoreFile(context, name, mimeFor(name), body, folder)
            } else {
                val base = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                    ?: error("외부 저장소를 사용할 수 없습니다.")
                val dir = if (folder.isEmpty()) base else File(base, folder)
                if (!dir.exists() && !dir.mkdirs()) error("저장 폴더를 만들 수 없습니다.")
                File(dir, name).writeText(body, Charsets.UTF_8)
            }
        }
        val names = files.keys.toList()
        return WrittenFiles(
            csvName = names.firstOrNull { it.endsWith(".csv") }.orEmpty(),
            jsonName = names.firstOrNull { it.endsWith(".json") && !it.contains("manifest") }.orEmpty(),
            hint = "다운로드: ${summarize(names)}",
            extraNames = names
        )
    }

    /** `a/b/c.csv` → (`a/b`, `c.csv`). */
    internal fun splitPath(path: String): Pair<String, String> {
        val slash = path.lastIndexOf('/')
        return if (slash < 0) "" to path else path.substring(0, slash) to path.substring(slash + 1)
    }

    /** 폴더에 담긴 파일은 「폴더/ (N개)」로 줄여 보입니다. */
    internal fun summarize(paths: List<String>): String {
        val top = paths.groupBy { it.substringBefore('/', missingDelimiterValue = "") }
        val loose = top[""].orEmpty()
        val folders = top.filterKeys { it.isNotEmpty() }.map { (folder, inside) -> "$folder/ (파일 ${inside.size}개)" }
        return (folders + loose).joinToString(", ")
    }

    /** MediaStore는 MIME과 맞지 않는 확장자를 덧붙입니다(README가 `.md.json`으로 저장되던 원인). */
    internal fun mimeFor(name: String): String = when {
        name.endsWith(".csv") -> "text/csv"
        name.endsWith(".md") -> "text/markdown"
        else -> "application/json"
    }

    fun writeForPcImport(context: Context, csv: String, json: String): WrittenFiles {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val csvName = "postop_eprom_export_$ts.csv"
        val jsonName = "postop_eprom_export_$ts.json"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeWithMediaStore(context, csvName, jsonName, csv, json)
        } else {
            writeToAppExternalDocuments(context, csvName, jsonName, csv, json)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeWithMediaStore(
        context: Context,
        csvName: String,
        jsonName: String,
        csv: String,
        json: String
    ): WrittenFiles {
        writeMediaStoreFile(context, csvName, "text/csv", csv)
        writeMediaStoreFile(context, jsonName, "application/json", json)
        return WrittenFiles(
            csvName = csvName,
            jsonName = jsonName,
            hint = "다운로드: $csvName, $jsonName (USB 파일 전송 모드에서 PC의 다운로드 폴더로 복사하세요)"
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeMediaStoreFile(
        context: Context,
        displayName: String,
        mimeType: String,
        body: String,
        folder: String = ""
    ) {
        val resolver = context.applicationContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                if (folder.isEmpty()) Environment.DIRECTORY_DOWNLOADS else "${Environment.DIRECTORY_DOWNLOADS}/$folder"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: error("다운로드 폴더에 파일을 만들 수 없습니다.")
        resolver.openOutputStream(uri)?.use { out ->
            out.write(body.toByteArray(Charsets.UTF_8))
        } ?: error("파일에 쓸 수 없습니다.")
        resolver.update(
            uri,
            ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
            null,
            null
        )
    }

    private fun writeToAppExternalDocuments(
        context: Context,
        csvName: String,
        jsonName: String,
        csv: String,
        json: String
    ): WrittenFiles {
        val dir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: error("외부 저장소를 사용할 수 없습니다.")
        if (!dir.exists() && !dir.mkdirs()) {
            error("저장 폴더를 만들 수 없습니다.")
        }
        File(dir, csvName).writeText(csv, Charsets.UTF_8)
        File(dir, jsonName).writeText(json, Charsets.UTF_8)
        val pathHint =
            "${dir.absolutePath}\nPC USB 연결 후 Android/data/${context.packageName}/files/Documents 에서 복사하세요."
        return WrittenFiles(csvName, jsonName, "$csvName, $jsonName\n$pathHint")
    }
}
