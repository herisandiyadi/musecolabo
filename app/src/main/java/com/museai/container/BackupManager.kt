package com.museai.container

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    private const val BACKUP_FORMAT = "musecolabo_backup"
    private const val BACKUP_VERSION = 1

    private const val PREFS_ACCOUNTS = "muse_multi_prefs"
    private const val KEY_ACCOUNTS = "accounts_json"
    private const val KEY_DAILY_ACTIVITY = "daily_activity_json"

    private const val PREFS_GROUPS = "muse_group_prefs"
    private const val KEY_GROUPS = "groups_json"
    private const val KEY_MESSAGES = "messages_json"

    private const val PREFS_PROXY = "muse_proxy_config"
    private const val KEY_PROXY = "proxy_string"

    private const val PREFS_UI = "muse_ui_prefs"
    private const val KEY_DARK_THEME = "dark_theme"

    data class ImportResult(
        val accountCount: Int,
        val groupCount: Int,
        val messageCount: Int,
        val hasProxy: Boolean,
        val isDarkTheme: Boolean?
    )

    fun exportBackupJson(context: Context): String {
        val appContext = context.applicationContext
        val accountPrefs = appContext.getSharedPreferences(PREFS_ACCOUNTS, Context.MODE_PRIVATE)
        val groupPrefs = appContext.getSharedPreferences(PREFS_GROUPS, Context.MODE_PRIVATE)
        val proxyPrefs = appContext.getSharedPreferences(PREFS_PROXY, Context.MODE_PRIVATE)
        val uiPrefs = appContext.getSharedPreferences(PREFS_UI, Context.MODE_PRIVATE)

        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("exportedAtEpochMs", System.currentTimeMillis())

            val accountsRaw = accountPrefs.getString(KEY_ACCOUNTS, null)
            put("accounts", if (!accountsRaw.isNullOrBlank()) JSONArray(accountsRaw) else JSONArray())

            val activityRaw = accountPrefs.getString(KEY_DAILY_ACTIVITY, null)
            put("dailyActivity", if (!activityRaw.isNullOrBlank()) JSONArray(activityRaw) else JSONArray())

            val groupsRaw = groupPrefs.getString(KEY_GROUPS, null)
            put("groups", if (!groupsRaw.isNullOrBlank()) JSONArray(groupsRaw) else JSONArray())

            val messagesRaw = groupPrefs.getString(KEY_MESSAGES, null)
            put("groupMessages", if (!messagesRaw.isNullOrBlank()) JSONArray(messagesRaw) else JSONArray())

            put("proxy", proxyPrefs.getString(KEY_PROXY, "") ?: "")
            put("darkTheme", uiPrefs.getBoolean(KEY_DARK_THEME, true))
        }
        return root.toString(2)
    }

    fun importBackupJson(context: Context, jsonText: String): ImportResult {
        val root = JSONObject(jsonText)
        val format = root.optString("format", "")
        if (format != BACKUP_FORMAT && !root.has("accounts") && !root.has("groups")) {
            throw IllegalArgumentException("Berkas bukan cadangan MuseColabo yang valid.")
        }

        val appContext = context.applicationContext
        val accountPrefs = appContext.getSharedPreferences(PREFS_ACCOUNTS, Context.MODE_PRIVATE)
        val groupPrefs = appContext.getSharedPreferences(PREFS_GROUPS, Context.MODE_PRIVATE)
        val proxyPrefs = appContext.getSharedPreferences(PREFS_PROXY, Context.MODE_PRIVATE)
        val uiPrefs = appContext.getSharedPreferences(PREFS_UI, Context.MODE_PRIVATE)

        val accountsArr = root.optJSONArray("accounts") ?: JSONArray()
        val activityArr = root.optJSONArray("dailyActivity") ?: JSONArray()
        val groupsArr = root.optJSONArray("groups") ?: JSONArray()
        val messagesArr = root.optJSONArray("groupMessages") ?: JSONArray()

        accountPrefs.edit().apply {
            putString(KEY_ACCOUNTS, accountsArr.toString())
            if (root.has("dailyActivity")) {
                putString(KEY_DAILY_ACTIVITY, activityArr.toString())
            }
            apply()
        }

        groupPrefs.edit().apply {
            putString(KEY_GROUPS, groupsArr.toString())
            putString(KEY_MESSAGES, messagesArr.toString())
            apply()
        }

        val proxyStr = root.optString("proxy", "").trim()
        proxyPrefs.edit().apply {
            if (proxyStr.isNotEmpty()) {
                putString(KEY_PROXY, proxyStr)
            } else {
                remove(KEY_PROXY)
            }
            apply()
        }
        val parsedProxy = ProxyRepository.ProxyConfig.parse(proxyStr)
        ProxyRepository.applySystemProxy(parsedProxy)

        val importedDarkTheme = if (root.has("darkTheme")) {
            val dark = root.optBoolean("darkTheme", true)
            uiPrefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
            dark
        } else {
            null
        }

        return ImportResult(
            accountCount = accountsArr.length(),
            groupCount = groupsArr.length(),
            messageCount = messagesArr.length(),
            hasProxy = proxyStr.isNotEmpty(),
            isDarkTheme = importedDarkTheme
        )
    }
}
