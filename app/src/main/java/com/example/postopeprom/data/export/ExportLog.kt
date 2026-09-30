package com.example.postopeprom.data.export

import android.content.Context

/**
 * 이 기기에서 마지막으로 보내기에 성공한 시각(WP-8). 삭제 확인창 안내에만 씁니다.
 * 연구 자료가 아니므로 Room이 아닌 기기 설정에 둡니다.
 */
object ExportLog {
    private const val PREFS = "export_log"
    private const val KEY_ANALYSIS = "last_analysis_export_at"
    private const val KEY_LINKAGE = "last_linkage_export_at"

    fun recordAnalysis(context: Context, atEpochMs: Long) = put(context, KEY_ANALYSIS, atEpochMs)

    fun recordLinkage(context: Context, atEpochMs: Long) = put(context, KEY_LINKAGE, atEpochMs)

    fun analysisAt(context: Context): Long? = get(context, KEY_ANALYSIS)

    fun linkageAt(context: Context): Long? = get(context, KEY_LINKAGE)

    private fun put(context: Context, key: String, value: Long) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(key, value).apply()
    }

    private fun get(context: Context, key: String): Long? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(key)) prefs.getLong(key, 0L) else null
    }
}
