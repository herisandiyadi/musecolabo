package com.museai.container.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.museai.container.DownloadHistoryEntry
import com.museai.container.DownloadStatus
import com.museai.container.DownloadTaskState
import com.museai.container.MuseDownloadController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonitorPage(
    accounts: List<MuseAccount>,
    telemetry: HomeTelemetry,
    dailyActivity: List<DailyActivityPoint>,
    isDarkTheme: Boolean = MuseColors.isDark,
    onToggleTheme: () -> Unit = {},
    onRefreshTelemetry: () -> Unit,
    downloadHistory: List<DownloadHistoryEntry> = emptyList(),
    onClearDownloadHistory: () -> Unit = {},
    activeDownloads: List<DownloadTaskState> = emptyList(),
    onCancelDownload: (String) -> Unit = {},
    isGridAccounts: Boolean = true,
    onSetGridAccounts: (Boolean) -> Unit = {},
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onSetThemeMode: (AppThemeMode) -> Unit = {},
    wallpaperState: WallpaperState = WallpaperState(),
    onSelectWallpaperPreset: (String) -> Unit = {},
    onPickCustomWallpaper: () -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val activeCount = remember(accounts) { accounts.count { it.status == AccountStatus.ACTIVE } }
    val newCount = remember(accounts) { accounts.count { it.status == AccountStatus.NEW } }
    val totalOpens = remember(accounts) { accounts.sumOf { it.openCount } }
    val totalDurationSeconds = remember(accounts) { accounts.sumOf { it.totalSessionSeconds } }

    MuseCenteredViewport(modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = adaptive.horizontalPadding,
                end = adaptive.horizontalPadding,
                top = adaptive.verticalPadding,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(adaptive.sectionSpacing)
        ) {
            item(key = "monitor_header", contentType = "header") {
                MusePageHeader(
                    title = "Monitor",
                    subtitle = "Kesehatan memori, penyimpanan profil, dan koneksi jaringan",
                    telemetry = telemetry
                ) {
                    if (!adaptive.useNavigationRail) {
                        MuseIconAction(
                            icon = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Tema terang" else "Tema gelap",
                            onClick = onToggleTheme
                        )
                    }
                    MuseIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Segarkan telemetri",
                        onClick = onRefreshTelemetry,
                        active = telemetry.isProbing
                    )
                }
            }

            item(key = "telemetry_grid", contentType = "telemetry_grid") {
                TelemetryKpiGrid(
                    telemetry = telemetry,
                    columns = adaptive.telemetryColumns,
                    onProbeClick = onRefreshTelemetry
                )
            }

            if (adaptive.useTwoColumnDashboard) {
                item(key = "hero_and_activity_row", contentType = "dashboard_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.sectionSpacing),
                        verticalAlignment = Alignment.Top
                    ) {
                        HeroSessionSummaryCard(
                            totalAccounts = accounts.size,
                            activeCount = activeCount,
                            newCount = newCount,
                            totalOpens = totalOpens,
                            totalDurationSeconds = totalDurationSeconds,
                            cookieCount = telemetry.cookieProfileCount,
                            modifier = Modifier.weight(1f)
                        )
                        HeroActivityAndDistributionCard(
                            accounts = accounts,
                            dailyActivity = dailyActivity,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "ops_and_quotas_row", contentType = "dashboard_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.sectionSpacing),
                        verticalAlignment = Alignment.Top
                    ) {
                        AccountOpsSummaryCard(
                            accounts = accounts,
                            modifier = Modifier.weight(1f)
                        )
                        AccountQuotaSummaryCard(
                            accounts = accounts,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item(key = "hero_summary", contentType = "hero_summary") {
                    HeroSessionSummaryCard(
                        totalAccounts = accounts.size,
                        activeCount = activeCount,
                        newCount = newCount,
                        totalOpens = totalOpens,
                        totalDurationSeconds = totalDurationSeconds,
                        cookieCount = telemetry.cookieProfileCount
                    )
                }

                item(key = "hero_activity", contentType = "hero_activity") {
                    HeroActivityAndDistributionCard(
                        accounts = accounts,
                        dailyActivity = dailyActivity
                    )
                }

                item(key = "agent_ops", contentType = "agent_ops") {
                    AccountOpsSummaryCard(accounts = accounts)
                }

                item(key = "account_quotas", contentType = "account_quotas") {
                    AccountQuotaSummaryCard(accounts = accounts)
                }
            }

            item(key = "appearance_settings", contentType = "appearance_settings") {
                AppearanceAndWallpaperCard(
                    isGridAccounts = isGridAccounts,
                    onSetGridAccounts = onSetGridAccounts,
                    themeMode = themeMode,
                    onSetThemeMode = onSetThemeMode,
                    wallpaperState = wallpaperState,
                    onSelectWallpaperPreset = onSelectWallpaperPreset,
                    onPickCustomWallpaper = onPickCustomWallpaper,
                    onClearWallpaper = onClearWallpaper
                )
            }

            item(key = "download_history", contentType = "download_history") {
                DownloadHistoryCard(
                    entries = downloadHistory,
                    activeDownloads = activeDownloads,
                    onCancelDownload = onCancelDownload,
                    onClear = onClearDownloadHistory
                )
            }

            item(key = "backup_restore", contentType = "backup_restore") {
                BackupRestoreCard(
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup
                )
            }
        }
    }
}

@Composable
private fun BackupRestoreCard(
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Cadangan & Pemulihan Data",
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary
            )
            Text(
                text = "Ekspor daftar akun, grup, riwayat obrolan grup, pengaturan proxy, dan tema ke berkas JSON sebelum memperbarui atau memindahkan aplikasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onExportBackup,
                    shape = MuseShapes.cardMedium,
                    color = MuseColors.Teal,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Upload,
                            contentDescription = "Ekspor cadangan",
                            tint = MuseColors.OnTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ekspor (.json)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MuseColors.OnTeal,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    onClick = onImportBackup,
                    shape = MuseShapes.cardMedium,
                    color = MuseColors.SurfaceSand,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Impor cadangan",
                            tint = MuseColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Impor (.json)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MuseColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
            Text(
                text = "Catatan: Sesi login WebView (cookie) tetap terikat di perangkat oleh sistem Android dan tidak ikut diekspor demi keamanan.",
                style = MaterialTheme.typography.labelSmall,
                color = MuseColors.TextMuted
            )
        }
    }
}

@Composable
private fun HeroSessionSummaryCard(
    totalAccounts: Int,
    activeCount: Int,
    newCount: Int,
    totalOpens: Int,
    totalDurationSeconds: Long,
    cookieCount: Int,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val activeRatio = if (totalAccounts > 0) activeCount.toFloat() / totalAccounts else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = activeRatio,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "active_ratio_anim"
    )
    val activePercent = (activeRatio * 100f).toInt()

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ringkasan sesi profil",
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary
                )
                MuseStatusTag(
                    text = "$activeCount aktif · $newCount baru",
                    dotColor = if (activeCount > 0) MuseColors.Teal else MuseColors.TextMuted,
                    containerColor = MuseColors.SurfaceSand,
                    contentColor = MuseColors.TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(if (adaptive.isSmallPhone) 74.dp else 84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 8.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = MuseColors.SurfaceRaised,
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        if (animatedRatio > 0f) {
                            drawArc(
                                color = MuseColors.Teal,
                                startAngle = 135f,
                                sweepAngle = 270f * animatedRatio,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$activePercent%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (adaptive.isSmallPhone) 16.sp else 18.sp
                            ),
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = MuseColors.TextMuted
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Total profil terisolasi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuseColors.TextMuted
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$totalAccounts",
                            style = MaterialTheme.typography.displaySmall,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "akun",
                            style = MaterialTheme.typography.titleSmall,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Text(
                        text = "Cookie, penyimpanan lokal, dan cache dipisahkan per profil.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeutralMetricCell(
                    label = "Total dibuka",
                    value = "${totalOpens}×",
                    modifier = Modifier.weight(1f)
                )
                NeutralMetricCell(
                    label = "Durasi sesi",
                    value = formatCompactDuration(totalDurationSeconds),
                    modifier = Modifier.weight(1f)
                )
                NeutralMetricCell(
                    label = "Cookie siap",
                    value = "$cookieCount/$totalAccounts",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NeutralMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MuseShapes.cardMedium,
        color = MuseColors.SurfaceSand,
        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MuseColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MuseColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroActivityAndDistributionCard(
    accounts: List<MuseAccount>,
    dailyActivity: List<DailyActivityPoint>,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val weekTotal = remember(dailyActivity) { dailyActivity.sumOf { it.count } }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aktivitas 7 hari",
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary
                    )
                    Text(
                        text = "Frekuensi pembukaan profil harian",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                }
                MuseStatusTag(
                    text = "$weekTotal sesi",
                    containerColor = MuseColors.TealBg,
                    contentColor = MuseColors.TealInk
                )
            }

            if (accounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MuseColors.SurfaceSand),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        accounts.forEach { acc ->
                            val weight = acc.openCount.coerceAtLeast(1).toFloat()
                            val barColor = if (acc.status == AccountStatus.ACTIVE) {
                                acc.accentColor
                            } else {
                                acc.accentColor.copy(alpha = 0.45f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .background(barColor)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        accounts.take(6).forEach { acc ->
                            MuseStatusTag(
                                text = "${acc.label} (${acc.openCount}×)",
                                dotColor = acc.accentColor,
                                containerColor = MuseColors.SurfaceSand,
                                contentColor = MuseColors.TextSecondary
                            )
                        }
                    }
                }
            }

            ActivitySparklineBars(dailyActivity = dailyActivity)
        }
    }
}

@Composable
private fun ActivitySparklineBars(dailyActivity: List<DailyActivityPoint>) {
    val maxCount = dailyActivity.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1

    Surface(
        shape = MuseShapes.cardMedium,
        color = MuseColors.SurfaceSand.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
    ) {
        if (dailyActivity.isEmpty()) {
            Text(
                text = "Belum ada riwayat aktivitas minggu ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextMuted,
                modifier = Modifier.padding(14.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                dailyActivity.forEachIndexed { index, point ->
                    val isToday = index == dailyActivity.lastIndex
                    val fraction = if (point.count == 0) {
                        0.10f
                    } else {
                        (point.count.toFloat() / maxCount).coerceIn(0.20f, 1f)
                    }
                    val animatedHeight by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        label = "bar_height_$index"
                    )
                    val barColor = when {
                        point.count == 0 -> MuseColors.BorderSubtle
                        isToday -> MuseColors.Teal
                        else -> MuseColors.Teal.copy(alpha = 0.42f)
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (point.count > 0) "${point.count}" else "–",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (point.count > 0) MuseColors.TextPrimary else MuseColors.TextMuted
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .fillMaxHeight(animatedHeight)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(barColor)
                            )
                        }
                        Text(
                            text = point.dayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isToday) MuseColors.TealInk else MuseColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryKpiGrid(
    telemetry: HomeTelemetry,
    columns: Int,
    onProbeClick: () -> Unit
) {
    val heapRatio = (telemetry.appHeapUsedMb.toFloat() / telemetry.appHeapMaxMb.coerceAtLeast(1)).coerceIn(0f, 1f)
    val heapBarColor = when {
        heapRatio >= 0.9f -> MuseColors.DangerRed
        heapRatio >= 0.75f -> MuseColors.Yellow
        else -> MuseColors.Teal
    }

    val storageRatio = (telemetry.profileStorageBytes.toFloat() / (256f * 1024f * 1024f)).coerceIn(0.05f, 1f)
    val shortVersion = telemetry.webViewVersion.split(".").take(2).joinToString(".")

    val (probeValue, probeSub, probeColor, probeProgress) = when {
        telemetry.isProbing -> Quadruple(
            "Menguji…",
            "Memeriksa koneksi HTTPS",
            MuseColors.Yellow,
            0.5f
        )
        telemetry.museOnline == true -> {
            val ms = telemetry.museLatencyMs ?: 0L
            val color = when {
                telemetry.proxyFallbackDirect -> MuseColors.Yellow
                ms > 1000L -> MuseColors.Yellow
                else -> MuseColors.Teal
            }
            val ipBrief = telemetry.publicIp?.let { ip ->
                val cc = telemetry.publicCountryCode?.let { " ($it)" }.orEmpty()
                "IP $ip$cc"
            }
            val routeBrief = when {
                telemetry.isUsingProxy -> "Proxy"
                telemetry.proxyFallbackDirect -> "Direct"
                else -> null
            }
            val httpBrief = telemetry.museHttpStatus?.let { "HTTP $it" }
            val sub = listOfNotNull(ipBrief, routeBrief, httpBrief)
                .joinToString(" · ")
                .ifEmpty { "Ketuk untuk uji ulang" }
            Quadruple(
                if (ms > 0L) "$ms ms" else "Online",
                sub,
                color,
                (1f - (ms / 1600f)).coerceIn(0.2f, 1f)
            )
        }
        telemetry.museOnline == false -> Quadruple(
            "Offline",
            "Tidak terjangkau · ketuk untuk uji",
            MuseColors.DangerRed,
            1f
        )
        else -> Quadruple(
            "– ms",
            "Ketuk untuk menguji jaringan",
            MuseColors.TextMuted,
            0.1f
        )
    }

    val specs = listOf(
        KpiSpec(
            icon = Icons.Rounded.Memory,
            title = "Memori & Heap",
            mainValue = "${telemetry.appHeapUsedMb}/${telemetry.appHeapMaxMb} MB",
            subValue = String.format(
                Locale.US,
                "RAM %.1f/%.1f GB (%d%%)",
                telemetry.deviceRamUsedGb,
                telemetry.deviceRamTotalGb,
                telemetry.deviceRamPercent
            ),
            barColor = heapBarColor,
            progress = heapRatio.coerceAtLeast(0.05f),
            onClick = null
        ),
        KpiSpec(
            icon = Icons.Rounded.Storage,
            title = "Penyimpanan Profil",
            mainValue = formatBytes(telemetry.profileStorageBytes),
            subValue = String.format(Locale.US, "Ruang perangkat bebas %.1f GB", telemetry.deviceFreeGb),
            barColor = MuseColors.Teal,
            progress = storageRatio,
            onClick = null
        ),
        KpiSpec(
            icon = Icons.Rounded.Web,
            title = "Engine WebView",
            mainValue = "v$shortVersion",
            subValue = if (telemetry.multiProfileSupported) {
                "Multi-Profile · ${telemetry.warmWebViewCount} tab di RAM"
            } else {
                "Mode kompatibilitas tunggal"
            },
            barColor = if (telemetry.multiProfileSupported) MuseColors.Teal else MuseColors.Yellow,
            progress = if (telemetry.multiProfileSupported) 1f else 0.45f,
            onClick = null
        ),
        KpiSpec(
            icon = Icons.Rounded.Language,
            title = "Koneksi muse.ai",
            mainValue = probeValue,
            subValue = probeSub,
            barColor = probeColor,
            progress = probeProgress,
            onClick = onProbeClick
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        specs.chunked(columns.coerceAtLeast(1)).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    TelemetryTile(
                        spec = item,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

private data class KpiSpec(
    val icon: ImageVector,
    val title: String,
    val mainValue: String,
    val subValue: String,
    val barColor: Color,
    val progress: Float,
    val onClick: (() -> Unit)?
)

@Composable
private fun TelemetryTile(
    spec: KpiSpec,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = spec.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "tile_progress_${spec.title}"
    )

    BentoCard(
        modifier = modifier,
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle,
        onClick = spec.onClick
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MuseColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = MuseColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = spec.mainValue,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MuseColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MuseColors.SurfaceSand)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(spec.barColor)
                )
            }

            Text(
                text = spec.subValue,
                style = MaterialTheme.typography.labelSmall,
                color = MuseColors.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountOpsSummaryCard(
    accounts: List<MuseAccount>,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val liveCount = remember(accounts) {
        accounts.count { it.vmState?.trim()?.lowercase() in listOf("live", "running", "active") }
    }
    val expiredCount = remember(accounts) { accounts.count { it.sessionExpired } }
    val totalUnread = remember(accounts) { accounts.sumOf { it.unreadCount } }
    val totalApprovals = remember(accounts) { accounts.sumOf { it.pendingApprovalsCount } }
    val accountsWithTasks = remember(accounts) { accounts.filter { it.scheduledTasks.isNotEmpty() } }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Operasional akun",
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary
                    )
                    Text(
                        text = "Status VM, pesan masuk, dan antrean persetujuan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                }
                if (expiredCount > 0) {
                    MuseStatusTag(
                        text = "$expiredCount kedaluwarsa",
                        dotColor = MuseColors.DangerRed,
                        containerColor = MuseColors.PinkBg,
                        contentColor = MuseColors.DangerInk
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeutralMetricCell(
                    label = "VM aktif",
                    value = "$liveCount/${accounts.size}",
                    modifier = Modifier.weight(1f)
                )
                NeutralMetricCell(
                    label = "Pesan baru",
                    value = "$totalUnread",
                    modifier = Modifier.weight(1f)
                )
                NeutralMetricCell(
                    label = "Persetujuan",
                    value = "$totalApprovals",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Tugas terjadwal",
                style = MaterialTheme.typography.labelLarge,
                color = MuseColors.TextSecondary
            )

            if (accountsWithTasks.isEmpty()) {
                Text(
                    text = "Belum ada tugas terjadwal yang terdeteksi pada akun aktif.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextMuted
                )
            } else {
                accountsWithTasks.forEach { account ->
                    Surface(
                        shape = MuseShapes.cardMedium,
                        color = MuseColors.SurfaceSand,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(account.accentColor)
                                )
                                Text(
                                    text = account.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MuseColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                MuseStatusTag(
                                    text = "${account.scheduledTasks.size}",
                                    containerColor = MuseColors.SurfaceRaised,
                                    contentColor = MuseColors.TealInk
                                )
                            }
                            account.scheduledTasks.forEach { task ->
                                Text(
                                    text = "• $task",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MuseColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountQuotaSummaryCard(
    accounts: List<MuseAccount>,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val syncedAccounts = remember(accounts) { accounts.filter { it.usageQuota != null } }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Ringkasan kuota token",
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary
                    )
                    Text(
                        text = "Pemakaian mingguan & kuota tambahan per profil",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                }
                MuseStatusTag(
                    text = "${syncedAccounts.size}/${accounts.size} tersinkron",
                    containerColor = MuseColors.TealBg,
                    contentColor = MuseColors.TealInk
                )
            }

            if (syncedAccounts.isEmpty()) {
                Text(
                    text = "Belum ada data kuota. Buka salah satu akun yang sudah login agar kuota tersinkron otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextMuted
                )
            } else {
                syncedAccounts.forEach { account ->
                    val quota = account.usageQuota ?: return@forEach
                    val pct = quota.weeklyUsedPercent ?: 0
                    val barColor = when {
                        pct >= 90 -> MuseColors.DangerRed
                        pct >= 75 -> MuseColors.Yellow
                        else -> MuseColors.Teal
                    }

                    Surface(
                        shape = MuseShapes.cardMedium,
                        color = MuseColors.SurfaceSand,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(account.accentColor)
                                    )
                                    Text(
                                        text = account.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MuseColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = quota.planName.ifEmpty { "Muse" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MuseColors.TealInk
                                )
                            }

                            if (quota.weeklyUsedPercent != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(MuseColors.CanvasBg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((pct.coerceIn(0, 100) / 100f).coerceAtLeast(if (pct > 0) 0.03f else 0f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }

                            val weeklySummary = quota.weeklyUsedPercent?.let {
                                val reset = if (quota.weeklyResetText.isNotEmpty()) " (reset ${quota.weeklyResetText})" else ""
                                "Mingguan $it%$reset"
                            } ?: "Mingguan –"
                            val extraSummary = buildString {
                                append("Tambahan ")
                                if (quota.additionalUsedPercent != null) {
                                    append("${quota.additionalUsedPercent}%")
                                } else {
                                    append("–")
                                }
                                if (quota.additionalLeftText.isNotEmpty()) {
                                    append(" · ${quota.additionalLeftText}")
                                }
                            }
                            Text(
                                text = "$weeklySummary  ·  $extraSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun DownloadHistoryCard(
    entries: List<DownloadHistoryEntry>,
    activeDownloads: List<DownloadTaskState> = emptyList(),
    onCancelDownload: (String) -> Unit = {},
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val timeFormatter = remember { SimpleDateFormat("dd MMM · HH:mm", Locale("id", "ID")) }
    val runningDownloads = remember(activeDownloads) {
        activeDownloads.filter { it.status == DownloadStatus.RUNNING }
    }

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Riwayat Unduhan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary
                    )
                    val subtitleText = when {
                        runningDownloads.isNotEmpty() -> "${runningDownloads.size} sedang mengunduh · ${entries.size} riwayat"
                        entries.isEmpty() -> "Belum ada unduhan tercatat"
                        else -> "${entries.size} unduhan terbaru"
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextMuted
                    )
                }
                if (entries.isNotEmpty()) {
                    Surface(
                        onClick = onClear,
                        shape = MuseShapes.pill,
                        color = MuseColors.SurfaceSand,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Text(
                            text = "Bersihkan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (runningDownloads.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    runningDownloads.forEach { task ->
                        Surface(
                            shape = MuseShapes.cardMedium,
                            color = MuseColors.TealBg,
                            border = BorderStroke(1.dp, MuseColors.TealSoft),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = task.fileName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MuseColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = task.detail.ifBlank {
                                                MuseDownloadController.formatProgressDetail(
                                                    task.downloadedBytes,
                                                    task.totalBytes
                                                )
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MuseColors.TealInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onCancelDownload(task.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Batalkan unduhan",
                                            tint = MuseColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                val fraction = task.progressFraction
                                if (fraction != null) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape),
                                        color = MuseColors.Teal,
                                        trackColor = MuseColors.SurfaceWhite,
                                        strokeCap = StrokeCap.Round
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape),
                                        color = MuseColors.Teal,
                                        trackColor = MuseColors.SurfaceWhite,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (entries.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    entries.take(10).forEach { entry ->
                        val statusColor = when (entry.status) {
                            "Berhasil" -> MuseColors.Teal
                            "Gagal" -> MuseColors.Pink
                            else -> MuseColors.Orange
                        }
                        Surface(
                            shape = MuseShapes.cardMedium,
                            color = MuseColors.SurfaceSand,
                            border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = entry.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MuseColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val timeStr = if (entry.timestampMs > 0L) {
                                        timeFormatter.format(Date(entry.timestampMs))
                                    } else ""
                                    val subtitle = listOfNotNull(
                                        entry.source.takeIf { it.isNotBlank() },
                                        timeStr.takeIf { it.isNotBlank() },
                                        entry.detail.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ")
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MuseColors.TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                MuseStatusTag(
                                    text = entry.status,
                                    dotColor = statusColor,
                                    containerColor = MuseColors.SurfaceWhite,
                                    contentColor = MuseColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun AppearanceAndWallpaperCard(
    isGridAccounts: Boolean,
    onSetGridAccounts: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onSetThemeMode: (AppThemeMode) -> Unit,
    wallpaperState: WallpaperState,
    onSelectWallpaperPreset: (String) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val presets = WallpaperPreset.entries

    BentoCard(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Tampilan, Wallpaper & Tema",
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary
                )
                Text(
                    text = "Atur tata letak akun, latar belakang, dan mode tema",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextMuted
                )
            }

            // 1. Tampilan Daftar Akun: Grid / List
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tampilan Daftar Akun",
                    style = MaterialTheme.typography.labelMedium,
                    color = MuseColors.TextSecondary
                )
                Surface(
                    shape = MuseShapes.cardMedium,
                    color = MuseColors.SurfaceSand,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(true to "Grid", false to "List").forEach { (grid, label) ->
                            val selected = isGridAccounts == grid
                            Surface(
                                onClick = { onSetGridAccounts(grid) },
                                shape = MuseShapes.cardMedium,
                                color = if (selected) MuseColors.Teal else Color.Transparent,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MuseColors.OnTeal else MuseColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Wallpaper presets + Custom Wallpaper + Hapus
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Wallpaper",
                    style = MaterialTheme.typography.labelMedium,
                    color = MuseColors.TextSecondary
                )
                val rows = presets.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = wallpaperState.mode == preset.id
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.75f)
                                        .clip(MuseShapes.cardMedium)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MuseColors.Teal else MuseColors.BorderSubtle,
                                            shape = MuseShapes.cardMedium
                                        )
                                        .clickable { onSelectWallpaperPreset(preset.id) }
                                ) {
                                    ScenicPresetCanvas(
                                        preset = preset,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            repeat(3 - rowPresets.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onPickCustomWallpaper,
                        shape = MuseShapes.pill,
                        color = if (wallpaperState.mode == "custom") MuseColors.TealSoft else MuseColors.SurfaceSand,
                        border = BorderStroke(
                            1.dp,
                            if (wallpaperState.mode == "custom") MuseColors.Teal else MuseColors.BorderSubtle
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Custom Wallpaper",
                                style = MaterialTheme.typography.labelLarge,
                                color = MuseColors.TextPrimary
                            )
                        }
                    }

                    if (wallpaperState.mode != "none") {
                        Text(
                            text = "Hapus wallpaper",
                            style = MaterialTheme.typography.labelLarge,
                            color = MuseColors.Pink,
                            modifier = Modifier
                                .clip(MuseShapes.pill)
                                .clickable { onClearWallpaper() }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // 3. Tema: Terang / Gelap / Ikuti sistem
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tema",
                    style = MaterialTheme.typography.labelMedium,
                    color = MuseColors.TextSecondary
                )
                Surface(
                    shape = MuseShapes.cardMedium,
                    color = MuseColors.SurfaceSand,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            Surface(
                                onClick = { onSetThemeMode(mode) },
                                shape = MuseShapes.cardMedium,
                                color = if (selected) MuseColors.Teal else Color.Transparent,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MuseColors.OnTeal else MuseColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
