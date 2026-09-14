package com.example.postopeprom.data.export

import java.security.MessageDigest

data class ExportManifestFile(
    val filename: String,
    val byteLength: Int,
    val sha256: String
)

object ExportManifest {
    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { b -> "%02x".format(b) }
    }

    fun json(
        exportId: String,
        packageKind: String,
        generatedAt: String,
        schemaVersion: Int,
        appVersion: String,
        files: List<ExportManifestFile>,
        timezone: String = ""
    ): String {
        val fileJson = files.joinToString(",") { file ->
            """{"filename":"${file.filename}","byte_length":${file.byteLength},"sha256":"${file.sha256}"}"""
        }
        return """{"export_id":"$exportId","package_kind":"$packageKind","generated_at":"$generatedAt","timezone":"$timezone","schema_version":$schemaVersion,"app_version":"$appVersion","files":[$fileJson]}"""
    }
}
