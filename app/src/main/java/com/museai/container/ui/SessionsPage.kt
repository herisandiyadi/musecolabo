package com.museai.container.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun SessionsPage(
    accounts: List<MuseAccount>,
    telemetry: HomeTelemetry,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    isDarkTheme: Boolean = MuseColors.isDark,
    onToggleTheme: () -> Unit = {},
    onRefreshTelemetry: () -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val warmAccounts = remember(accounts, warmAccountIds) {
        accounts.filter { it.id in warmAccountIds }
    }
    val cookieAccounts = remember(accounts, cookieAccountIds) {
        accounts.filter { it.id in cookieAccountIds }
    }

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
            item(key = "sessions_header", contentType = "header") {
                MusePageHeader(
                    title = "Sesi",
                    subtitle = "${warmAccounts.size} WebView di RAM · ${cookieAccounts.size} profil menyimpan cookie",
                    telemetry = telemetry
                ) {
                    if (warmAccounts.isNotEmpty()) {
                        MuseActionButton(
                            label = if (adaptive.isSmallPhone) "Bebaskan" else "Bebaskan RAM",
                            icon = Icons.Rounded.CleaningServices,
                            isPrimary = false,
                            onClick = onCloseAllWarmTabs
                        )
                    }
                    if (!adaptive.useNavigationRail) {
                        MuseIconAction(
                            icon = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Tema terang" else "Tema gelap",
                            onClick = onToggleTheme
                        )
                    }
                    MuseIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Segarkan sesi",
                        onClick = onRefreshTelemetry,
                        active = telemetry.isProbing
                    )
                }
            }

            if (adaptive.useTwoColumnDashboard) {
                item(key = "two_col_sessions", contentType = "two_col_sessions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.sectionSpacing),
                        verticalAlignment = Alignment.Top
                    ) {
                        WarmTabsPanel(
                            warmAccounts = warmAccounts,
                            telemetry = telemetry,
                            onOpenAccount = onOpenAccount,
                            onCloseWarmTab = onCloseWarmTab,
                            modifier = Modifier.weight(1f)
                        )
                        SavedCookiesPanel(
                            cookieAccounts = cookieAccounts,
                            totalAccounts = accounts.size,
                            onResetSession = onResetSession,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item(key = "warm_panel", contentType = "warm_panel") {
                    WarmTabsPanel(
                        warmAccounts = warmAccounts,
                        telemetry = telemetry,
                        onOpenAccount = onOpenAccount,
                        onCloseWarmTab = onCloseWarmTab
                    )
                }

                item(key = "cookie_panel", contentType = "cookie_panel") {
                    SavedCookiesPanel(
                        cookieAccounts = cookieAccounts,
                        totalAccounts = accounts.size,
                        onResetSession = onResetSession
                    )
                }
            }

            item(key = "isolation_badge", contentType = "footer_info") {
                BentoCard(
                    shape = MuseShapes.cardLarge,
                    containerColor = MuseColors.SurfaceWhite,
                    borderColor = MuseColors.BorderSubtle
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(adaptive.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(MuseShapes.cardSmall)
                                .background(MuseColors.TealBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MuseColors.Teal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (telemetry.multiProfileSupported) {
                                    "Isolasi Multi-Profile WebView aktif"
                                } else {
                                    "Mode WebView kompatibilitas"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MuseColors.TextPrimary
                            )
                            Text(
                                text = "Engine v${telemetry.webViewVersion} · Total penyimpanan profil ${formatBytes(telemetry.profileStorageBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmTabsPanel(
    warmAccounts: List<MuseAccount>,
    telemetry: HomeTelemetry,
    onOpenAccount: (MuseAccount) -> Unit,
    onCloseWarmTab: (MuseAccount) -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(MuseShapes.cardSmall)
                            .background(MuseColors.SurfaceSand),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Tab aktif di RAM",
                            style = MaterialTheme.typography.titleSmall,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "Heap ${telemetry.appHeapUsedMb}/${telemetry.appHeapMaxMb} MB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextSecondary
                        )
                    }
                }

                MuseStatusTag(
                    text = "${warmAccounts.size} aktif",
                    dotColor = if (warmAccounts.isNotEmpty()) MuseColors.Teal else MuseColors.TextMuted,
                    containerColor = if (warmAccounts.isNotEmpty()) MuseColors.TealBg else MuseColors.SurfaceSand,
                    contentColor = if (warmAccounts.isNotEmpty()) MuseColors.TealInk else MuseColors.TextSecondary
                )
            }

            Text(
                text = "Menutup tab RAM melepaskan memori WebView tanpa menghapus cookie login akun.",
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextMuted
            )

            if (warmAccounts.isEmpty()) {
                Surface(
                    shape = MuseShapes.cardMedium,
                    color = MuseColors.SurfaceSand.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tidak ada instance WebView yang sedang ditahan di RAM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                warmAccounts.forEach { account ->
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(MuseShapes.cardSmall)
                                    .background(account.accentColor.copy(alpha = 0.15f))
                                    .border(1.dp, account.accentColor.copy(alpha = 0.4f), MuseShapes.cardSmall),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = account.initials,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = account.accentColor
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MuseColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Durasi ${formatCompactDuration(account.totalSessionSeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MuseColors.TextSecondary,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                onClick = { onOpenAccount(account) },
                                shape = MuseShapes.chip,
                                color = MuseColors.Teal
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Buka ${account.label}",
                                        tint = MuseColors.OnTeal,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { onCloseWarmTab(account) },
                                shape = MuseShapes.chip,
                                color = MuseColors.PinkBg,
                                border = BorderStroke(1.dp, MuseColors.PinkSoft)
                            ) {
                                Box(
                                    modifier = Modifier.size(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Tutup tab RAM ${account.label}",
                                        tint = MuseColors.DangerInk,
                                        modifier = Modifier.size(15.dp)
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

@Composable
private fun SavedCookiesPanel(
    cookieAccounts: List<MuseAccount>,
    totalAccounts: Int,
    onResetSession: (MuseAccount) -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(MuseShapes.cardSmall)
                            .background(MuseColors.SurfaceSand),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MuseColors.LavenderDeep,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Cookie login tersimpan",
                            style = MaterialTheme.typography.titleSmall,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "Kredensial sesi per profil",
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextSecondary
                        )
                    }
                }

                MuseStatusTag(
                    text = "${cookieAccounts.size}/$totalAccounts profil",
                    containerColor = MuseColors.SurfaceSand,
                    contentColor = MuseColors.TextSecondary
                )
            }

            Text(
                text = "Reset sesi akan menghapus cookie dan penyimpanan lokal pada profil terkait.",
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextMuted
            )

            if (cookieAccounts.isEmpty()) {
                Surface(
                    shape = MuseShapes.cardMedium,
                    color = MuseColors.SurfaceSand.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada profil dengan cookie login muse.ai tersimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                cookieAccounts.forEach { account ->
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(MuseShapes.cardSmall)
                                    .background(account.accentColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = account.initials,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = account.accentColor
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MuseColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${account.openCount}× dibuka · ${account.lastOpenedText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MuseColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = { onResetSession(account) },
                                shape = MuseShapes.chip,
                                color = MuseColors.YellowBg,
                                border = BorderStroke(1.dp, MuseColors.YellowSoft)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MuseColors.YellowInk,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MuseColors.YellowInk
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
