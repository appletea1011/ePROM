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

    fun writeNamedTexts(context: Context, files: Map<String, String>): WrittenFiles {
        files.forEach { (name, body) ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeMediaStoreFile(context, name, mimeFor(name), body)
            } else {
                val dir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                    ?: error("외부 저장소를 사용할 수 없습니다.")
                if (!dir.exists() && !dir.mkdirs()) error("저장 폴더를 만들 수 없습니다.")
                File(dir, name).writeText(body, Charsets.UTF_8)
            }
        }
        val names = files.keys.toList()
        return WrittenFiles(
            csvName = names.firstOrNull { it.endsWith(".csv") }.orEmpty(),
            jsonName = names.firstOrNull { it.endsWith(".json") && !it.contains("manifest") }.orEmpty(),
            hint = "다운로드: ${names.joinToString(", ")}",
            extraNames = names
        )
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
        body: String
    ) {
        val resolver = context.applicationContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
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
