package com.museai.container

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DownloadHistoryEntry(
    val id: String,
    val fileName: String,
    val source: String,
    val status: String,
    val detail: String,
    val mimeType: String,
    val timestampMs: Long
)

object DownloadHistoryRepository {
    private const val PREFS_NAME = "muse_download_history"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 50

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    @Synchronized
    fun record(
        context: Context,
        fileName: String,
        source: String,
        status: String,
        detail: String = "",
        mimeType: String = ""
    ) {
        val current = load(context).toMutableList()
        current.add(
            0,
            DownloadHistoryEntry(
                id = UUID.randomUUID().toString(),
                fileName = fileName.ifBlank { "muse_download" },
                source = source,
                status = status,
                detail = detail,
                mimeType = mimeType,
                timestampMs = System.currentTimeMillis()
            )
        )
        save(context, current.take(MAX_ENTRIES))
        _version.value = _version.value + 1
    }

    @Synchronized
    fun load(context: Context): List<DownloadHistoryEntry> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        DownloadHistoryEntry(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            fileName = obj.optString("fileName", "muse_download"),
                            source = obj.optString("source", "WebView"),
                            status = obj.optString("status", "Diproses"),
                            detail = obj.optString("detail", ""),
                            mimeType = obj.optString("mimeType", ""),
                            timestampMs = obj.optLong("timestampMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun clear(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_ENTRIES).apply()
        _version.value = _version.value + 1
    }

    private fun save(context: Context, entries: List<DownloadHistoryEntry>) {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("fileName", entry.fileName)
                    .put("source", entry.source)
                    .put("status", entry.status)
                    .put("detail", entry.detail)
                    .put("mimeType", entry.mimeType)
                    .put("timestampMs", entry.timestampMs)
            )
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }
}
