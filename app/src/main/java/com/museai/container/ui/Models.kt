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
    val color: Color
) {
    // 6 opsi warna sebagai tag per-akun (mirip Finder labels), bukan palette brand.
    // Brand palette (R-29) tetap: Teal + Amber + Coral di Theme.kt, aksen Teal.
    TEAL("mint", "Teal", Color(0xFF2DD4BF)),
    YELLOW("amber", "Amber", Color(0xFFD4A24A)),
    PINK("coral", "Coral", Color(0xFFD66A7D)),
    LAVENDER("lavender", "Slate", Color(0xFF8299BA)),
    ORANGE("emerald", "Sand", Color(0xFFC3925B)),
    CYAN("cyan", "Ocean", Color(0xFF3B8FA8));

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
    val isProbing: Boolean = false,
    val lastUpdatedText: String = "-"
)

@Immutable
data class LocalGroup(
    val id: String,
    val name: String,
    val memberIds: List<String> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val relayEnabled: Boolean = false,
    val relayRounds: Int = 1,
    /** Mode Tanya Jawab (v1.8.0): tiap anggota menjawab pertanyaan pemilik
     *  grup secara langsung, satu putaran, tanpa menanggapi jawaban lain. */
    val qaMode: Boolean = false,
    /** Mode Otomatis: batas giliran anggota per sesi otomatis. */
    val autoMaxTurns: Int = 50,
    /** Mode Otomatis: jeda (detik) antar lari estafet. */
    val autoDelaySec: Int = 15,
    /** Grup disematkan di atas daftar. */
    val pinned: Boolean = false
)

@Immutable
data class LocalGroupMessage(
    val id: String,
    val groupId: String,
    val senderLabel: String,
    val text: String,
    val epochMs: Long = 0L,
    /** "user" untuk pemilik, "system" untuk pesan sistem, selain itu id akun pengirim. */
    val senderId: String = "user",
    /** Lampiran pesan (URI konten file salinan di penyimpanan aplikasi). */
    val attachmentUri: String? = null,
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentSize: Long = 0L,
    /** Balasan mengutip pesan lain: label + isi pesan yang dikutip. */
    val replyToLabel: String? = null,
    val replyToText: String? = null
)

/** Lampiran yang dipilih pengguna sebelum dikirim (belum tersimpan). */
data class GroupAttachment(
    val uri: Uri,
    val name: String,
    val mime: String?,
    val size: Long
)
