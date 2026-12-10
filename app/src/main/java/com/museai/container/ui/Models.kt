package com.museai.container.ui

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class AccountStatus(val label: String) {
    ACTIVE("Sesi Aktif"),
    NEW("Baru")
}

enum class AccountFilter(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    NEW("Baru")
}

enum class HomeTab(val label: String) {
    ACCOUNTS("Akun"),
    GROUPS("Grup"),
    MONITOR("Monitor"),
    SESSIONS("Sesi")
}

enum class AccentPreset(
    val id: String,
    val label: String,
    val darkColor: Color,
    val lightColor: Color
) {
    // 6 opsi warna sebagai tag per-akun (mirip Finder labels), bukan palette brand.
    // Otomatis menyesuaikan kecerahan agar tetap kontras di tema gelap maupun terang.
    TEAL("mint", "Teal", Color(0xFF2DD4BF), Color(0xFF0D9488)),
    YELLOW("amber", "Amber", Color(0xFFD4A24A), Color(0xFFC27803)),
    PINK("coral", "Coral", Color(0xFFD66A7D), Color(0xFFCF3C58)),
    LAVENDER("lavender", "Slate", Color(0xFF8299BA), Color(0xFF4C6485)),
    ORANGE("emerald", "Sand", Color(0xFFC3925B), Color(0xFFA86B32)),
    CYAN("cyan", "Ocean", Color(0xFF3B8FA8), Color(0xFF1F748F));

    val color: Color
        get() = if (MuseColors.isDark) darkColor else lightColor

    companion object {
        fun fromId(id: String): AccentPreset =
            entries.firstOrNull { it.id == id } ?: TEAL
    }
}

@Immutable
data class MuseUsageQuota(
    val planName: String = "",
    val weeklyUsedPercent: Int? = null,
    val weeklyResetText: String = "",
    val additionalUsedPercent: Int? = null,
    val additionalLeftText: String = "",
    val additionalPermanent: Boolean = false,
    val syncedAtEpochMs: Long = 0L,
    val syncedAtText: String = ""
)

@Immutable
data class MuseAccount(
    val id: String,
    val label: String,
    val status: AccountStatus = AccountStatus.NEW,
    val accentId: String = AccentPreset.TEAL.id,
    val lastOpenedText: String = "Belum dibuka",
    val targetUrl: String = MUSE_BASE_URL,
    val openCount: Int = 0,
    val totalSessionSeconds: Long = 0L,
    val lastOpenedEpochMs: Long = 0L,
    val usageQuota: MuseUsageQuota? = null,
    val detectedName: String? = null,
    val vmState: String? = null,
    val vmName: String? = null,
    val sessionExpired: Boolean = false,
    val unreadCount: Int = 0,
    val pendingApprovalsCount: Int = 0,
    val scheduledTasks: List<String> = emptyList()
) {
    val accentColor: Color
        get() = AccentPreset.fromId(accentId).color

    val initials: String
        get() = label
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "M" }

    companion object {
        const val MUSE_BASE_URL = "https://muse.ai"
    }
}

@Immutable
data class DailyActivityPoint(
    val dayLabel: String,
    val count: Int
)

@Immutable
data class HomeTelemetry(
    val appHeapUsedMb: Int = 0,
    val appHeapMaxMb: Int = 1,
    val deviceRamUsedGb: Float = 0f,
    val deviceRamTotalGb: Float = 0f,
    val deviceRamPercent: Int = 0,
    val profileStorageBytes: Long = 0L,
    val deviceFreeGb: Float = 0f,
    val webViewVersion: String = "-",
    val multiProfileSupported: Boolean = true,
    val warmWebViewCount: Int = 0,
    val cookieProfileCount: Int = 0,
    val museOnline: Boolean? = null,
    val museLatencyMs: Long? = null,
    val museHttpStatus: Int? = null,
    val publicIp: String? = null,
    val publicCountry: String? = null,
    val publicCountryCode: String? = null,
    val isUsingProxy: Boolean = false,
    val proxyFallbackDirect: Boolean = false,
    val isProbing: Boolean = false,
    val lastUpdatedText: String = "-"
)

fun countryCodeToFlagEmoji(code: String?): String {
    val clean = code?.trim()?.uppercase().orEmpty()
    if (clean.length != 2 || clean == "XX" || clean == "T1") return "🌐"
    if (clean[0] !in 'A'..'Z' || clean[1] !in 'A'..'Z') return "🌐"
    val first = clean[0].code - 'A'.code + 0x1F1E6
    val second = clean[1].code - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

fun formatCountryDisplay(country: String?, countryCode: String?): String? {
    val cleanCountry = country?.trim()?.takeIf { it.isNotEmpty() }
    val cleanCode = countryCode?.trim()?.uppercase()?.takeIf {
        it.length == 2 && it != "XX" && it != "T1"
    }
    return when {
        cleanCountry != null && cleanCode != null -> "$cleanCountry ($cleanCode)"
        cleanCountry != null -> cleanCountry
        cleanCode != null -> cleanCode
        else -> null
    }
}

@Immutable
data class LocalGroup(
    val id: String,
    val name: String,
    val memberIds: List<String> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val relayEnabled: Boolean = false,
    val relayRounds: Int = 1,
    val qaMode: Boolean = false,
    val autoMaxTurns: Int = 50,
    val autoDelaySec: Int = 15,
    val pinned: Boolean = false
)

@Immutable
data class LocalGroupMessage(
    val id: String,
    val groupId: String,
    val senderLabel: String,
    val text: String,
    val epochMs: Long = 0L,
    val senderId: String = "user",
    val attachmentUri: String? = null,
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentSize: Long = 0L,
    val replyToLabel: String? = null,
    val replyToText: String? = null
)

data class GroupAttachment(
    val uri: Uri,
    val name: String,
    val mime: String?,
    val size: Long
)
