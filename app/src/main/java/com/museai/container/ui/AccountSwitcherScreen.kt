package com.museai.container.ui

import com.museai.container.DownloadHistoryEntry
import com.museai.container.DownloadTaskState

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.museai.container.ProxyRepository
import java.util.Locale

@Composable
fun AccountSwitcherScreen(
    accounts: List<MuseAccount>,
    groups: List<LocalGroup>,
    groupMessages: List<LocalGroupMessage>,
    selectedHomeTab: HomeTab,
    selectedFilter: AccountFilter,
    telemetry: HomeTelemetry,
    dailyActivity: List<DailyActivityPoint>,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    onHomeTabSelected: (HomeTab) -> Unit,
    onFilterSelected: (AccountFilter) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onRenameAccount: (MuseAccount, String) -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit,
    onCreateGroup: (String, List<String>) -> Unit,
    onDeleteGroup: (LocalGroup) -> Unit,
    onToggleGroupPin: (LocalGroup) -> Unit,
    onUpdateGroup: (LocalGroup, String, List<String>) -> Unit,
    onSendGroupMessage: (LocalGroup, String, GroupAttachment?, LocalGroupMessage?) -> Unit,
    pendingGroupAttachment: GroupAttachment?,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickFile: () -> Unit,
    onTakePhoto: () -> Unit,
    onClearPendingAttachment: () -> Unit,
    onOpenAttachment: (String) -> Unit,
    relayRunningGroupId: String?,
    relayStatusText: String,
    relayStageAccountId: String?,
    onToggleGroupRelay: (LocalGroup, Boolean, Int) -> Unit,
    onSetQaMode: (LocalGroup, Boolean) -> Unit,
    onStopRelay: () -> Unit,
    autoRunningGroupId: String?,
    onSetAutoSettings: (LocalGroup, Int, Int) -> Unit,
    onStartAutoMode: (LocalGroup) -> Unit,
    onStopAutoMode: () -> Unit,
    onDownloadGroupTranscript: (LocalGroup) -> Unit,
    onShareGroupTranscript: (LocalGroup) -> Unit,
    onDownloadTechLog: () -> Unit,
    onShareTechLog: () -> Unit,
    isDarkTheme: Boolean = MuseColors.isDark,
    onToggleTheme: () -> Unit = {},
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
    var renamingAccount by remember { mutableStateOf<MuseAccount?>(null) }
    var resettingAccount by remember { mutableStateOf<MuseAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<MuseAccount?>(null) }
    var isSinglePaneChatActive by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selectedHomeTab) {
        if (selectedHomeTab != HomeTab.GROUPS) {
            isSinglePaneChatActive = false
        }
    }

    MonitorCanvasBackground(modifier = modifier) {
        MuseAdaptiveRoot { adaptive ->
            val showBottomBar = !adaptive.useNavigationRail &&
                !(selectedHomeTab == HomeTab.GROUPS && isSinglePaneChatActive)

            Row(modifier = Modifier.fillMaxSize()) {
                if (adaptive.useNavigationRail) {
                    MuseSideNavigation(
                        selectedTab = selectedHomeTab,
                        expanded = adaptive.useExpandedRail,
                        accountsCount = accounts.size,
                        groupsCount = groups.size,
                        warmCount = warmAccountIds.size,
                        museOnline = telemetry.museOnline,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        onTabSelected = onHomeTabSelected,
                        onAddAccountClick = onAddAccountClick
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Crossfade(
                            targetState = selectedHomeTab,
                            animationSpec = tween(durationMillis = 160),
                            label = "home_tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                HomeTab.ACCOUNTS -> AccountsPage(
                                    isGridAccounts = isGridAccounts,
                                    accounts = accounts,
                                    selectedFilter = selectedFilter,
                                    telemetry = telemetry,
                                    warmAccountIds = warmAccountIds,
                                    cookieAccountIds = cookieAccountIds,
                                    onFilterSelected = onFilterSelected,
                                    onRefreshTelemetry = onRefreshTelemetry,
                                    onOpenAccount = onOpenAccount,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleTheme,
                                    onAddAccountClick = onAddAccountClick,
                                    onRename = { renamingAccount = it },
                                    onReset = { resettingAccount = it },
                                    onDelete = { deletingAccount = it }
                                )

                                HomeTab.GROUPS -> GroupsPage(
                                    accounts = accounts,
                                    groups = groups,
                                    messages = groupMessages,
                                    onCreateGroup = onCreateGroup,
                                    onDeleteGroup = onDeleteGroup,
                                    onToggleGroupPin = onToggleGroupPin,
                                    onUpdateGroup = onUpdateGroup,
                                    onSendMessage = onSendGroupMessage,
                                    pendingGroupAttachment = pendingGroupAttachment,
                                    onPickPhoto = onPickPhoto,
                                    onPickVideo = onPickVideo,
                                    onPickFile = onPickFile,
                                    onTakePhoto = onTakePhoto,
                                    onClearPendingAttachment = onClearPendingAttachment,
                                    onOpenAttachment = onOpenAttachment,
                                    relayRunningGroupId = relayRunningGroupId,
                                    relayStatusText = relayStatusText,
                                    relayStageAccountId = relayStageAccountId,
                                    onToggleGroupRelay = onToggleGroupRelay,
                                    onSetQaMode = onSetQaMode,
                                    onStopRelay = onStopRelay,
                                    autoRunningGroupId = autoRunningGroupId,
                                    onSetAutoSettings = onSetAutoSettings,
                                    onStartAutoMode = onStartAutoMode,
                                    onStopAutoMode = onStopAutoMode,
                                    onDownloadGroupTranscript = onDownloadGroupTranscript,
                                    onShareGroupTranscript = onShareGroupTranscript,
                                    onDownloadTechLog = onDownloadTechLog,
                                    onShareTechLog = onShareTechLog,
                                    telemetry = telemetry,
                                    onRefreshTelemetry = onRefreshTelemetry,
                                    onSinglePaneChatActiveChanged = { isSinglePaneChatActive = it }
                                )

                                HomeTab.MONITOR -> MonitorPage(
                                    accounts = accounts,
                                    telemetry = telemetry,
                                    dailyActivity = dailyActivity,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleTheme,
                                    onRefreshTelemetry = onRefreshTelemetry,
                                    downloadHistory = downloadHistory,
                                    onClearDownloadHistory = onClearDownloadHistory,
                                    activeDownloads = activeDownloads,
                                    onCancelDownload = onCancelDownload,
                                    isGridAccounts = isGridAccounts,
                                    onSetGridAccounts = onSetGridAccounts,
                                    themeMode = themeMode,
                                    onSetThemeMode = onSetThemeMode,
                                    wallpaperState = wallpaperState,
                                    onSelectWallpaperPreset = onSelectWallpaperPreset,
                                    onPickCustomWallpaper = onPickCustomWallpaper,
                                    onClearWallpaper = onClearWallpaper,
                                    onExportBackup = onExportBackup,
                                    onImportBackup = onImportBackup
                                )

                                HomeTab.SESSIONS -> SessionsPage(
                                    accounts = accounts,
                                    telemetry = telemetry,
                                    warmAccountIds = warmAccountIds,
                                    cookieAccountIds = cookieAccountIds,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleTheme,
                                    onRefreshTelemetry = onRefreshTelemetry,
                                    onOpenAccount = onOpenAccount,
                                    onCloseWarmTab = onCloseWarmTab,
                                    onCloseAllWarmTabs = onCloseAllWarmTabs,
                                    onResetSession = { resettingAccount = it }
                                )
                            }
                        }
                    }

                    if (showBottomBar) {
                        MuseBottomNavigationBar(
                            selectedTab = selectedHomeTab,
                            accountsCount = accounts.size,
                            groupsCount = groups.size,
                            warmCount = warmAccountIds.size,
                            museOnline = telemetry.museOnline,
                            isSmallPhone = adaptive.isSmallPhone,
                            onTabSelected = onHomeTabSelected
                        )
                    }
                }
            }
        }
    }

    renamingAccount?.let { target ->
        RenameAccountDialog(
            account = target,
            onDismiss = { renamingAccount = null },
            onConfirm = { newLabel ->
                onRenameAccount(target, newLabel)
                renamingAccount = null
            }
        )
    }

    resettingAccount?.let { target ->
        ConfirmActionDialog(
            title = "Reset sesi akun?",
            message = "Cookie dan penyimpanan lokal untuk \"${target.label}\" akan dibersihkan. Anda perlu login ulang ke muse.ai pada profil ini.",
            confirmLabel = "Reset sesi",
            isDestructive = true,
            onDismiss = { resettingAccount = null },
            onConfirm = {
                onResetSession(target)
                resettingAccount = null
            }
        )
    }

    deletingAccount?.let { target ->
        ConfirmActionDialog(
            title = "Hapus profil akun?",
            message = "Profil \"${target.label}\" beserta seluruh data sesinya akan dihapus permanen dari perangkat ini.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onDismiss = { deletingAccount = null },
            onConfirm = {
                onDeleteAccount(target)
                deletingAccount = null
            }
        )
    }
}

@Composable
private fun MuseSideNavigation(
    selectedTab: HomeTab,
    expanded: Boolean,
    accountsCount: Int,
    groupsCount: Int,
    warmCount: Int,
    museOnline: Boolean?,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onTabSelected: (HomeTab) -> Unit,
    onAddAccountClick: () -> Unit
) {
    val railWidth = if (expanded) 204.dp else 76.dp
    Row(modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight()
                .background(MuseColors.SurfaceWhite)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = if (expanded) 12.dp else 8.dp, vertical = 14.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (expanded) 6.dp else 0.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (expanded) Arrangement.spacedBy(10.dp) else Arrangement.Center
            ) {
                Surface(
                    shape = MuseShapes.cardSmall,
                    color = MuseColors.TealBg,
                    border = BorderStroke(1.dp, MuseColors.TealSoft),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Hub,
                            contentDescription = "MuseColabo",
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (expanded) {
                    Column {
                        Text(
                            text = "MuseColabo",
                            style = MaterialTheme.typography.titleSmall,
                            color = MuseColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Multi-session container",
                            style = MaterialTheme.typography.labelSmall,
                            color = MuseColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            HomeTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val (icon, countText, statusDot) = navTabVisuals(
                    tab = tab,
                    accountsCount = accountsCount,
                    groupsCount = groupsCount,
                    warmCount = warmCount,
                    museOnline = museOnline
                )

                val bg = if (selected) MuseColors.SurfaceRaised else Color.Transparent
                val border = if (selected) BorderStroke(1.dp, MuseColors.BorderStrong) else null
                val fg = if (selected) MuseColors.TealInk else MuseColors.TextSecondary

                Surface(
                    onClick = { onTabSelected(tab) },
                    shape = MuseShapes.cardMedium,
                    color = bg,
                    border = border,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (expanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (selected) MuseColors.Teal else MuseColors.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MuseColors.TextPrimary else MuseColors.TextSecondary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            if (statusDot != null) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusDot)
                                )
                            } else if (countText != null) {
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = fg
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) MuseColors.Teal else MuseColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (statusDot != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(statusDot)
                                    )
                                }
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) MuseColors.TextPrimary else MuseColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            }

            Surface(
                onClick = onToggleTheme,
                shape = MuseShapes.cardMedium,
                color = MuseColors.SurfaceSand,
                border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (expanded) 12.dp else 0.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDarkTheme) "Beralih ke tema terang" else "Beralih ke tema gelap",
                        tint = MuseColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (expanded) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDarkTheme) "Tema terang" else "Tema gelap",
                            style = MaterialTheme.typography.labelLarge,
                            color = MuseColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Surface(
                onClick = onAddAccountClick,
                shape = MuseShapes.cardMedium,
                color = MuseColors.Teal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (expanded) 12.dp else 0.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah akun",
                        tint = MuseColors.OnTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    if (expanded) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tambah akun",
                            style = MaterialTheme.typography.labelLarge,
                            color = MuseColors.OnTeal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MuseColors.BorderSubtle)
        )
    }
}

@Composable
private fun MuseBottomNavigationBar(
    selectedTab: HomeTab,
    accountsCount: Int,
    groupsCount: Int,
    warmCount: Int,
    museOnline: Boolean?,
    isSmallPhone: Boolean,
    onTabSelected: (HomeTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MuseColors.SurfaceWhite)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MuseColors.BorderSubtle)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = if (isSmallPhone) 6.dp else 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val (icon, countText, statusDot) = navTabVisuals(
                    tab = tab,
                    accountsCount = accountsCount,
                    groupsCount = groupsCount,
                    warmCount = warmCount,
                    museOnline = museOnline
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(MuseShapes.cardMedium)
                        .background(if (selected) MuseColors.SurfaceRaised else Color.Transparent)
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (selected) MuseColors.Teal else MuseColors.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                            if (statusDot != null) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusDot)
                                )
                            } else if (countText != null && !isSmallPhone) {
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MuseColors.TealInk else MuseColors.TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isSmallPhone) 10.sp else 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) MuseColors.TextPrimary else MuseColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private data class NavTabVisual(
    val icon: ImageVector,
    val countText: String?,
    val statusDot: Color?
)

private fun navTabVisuals(
    tab: HomeTab,
    accountsCount: Int,
    groupsCount: Int,
    warmCount: Int,
    museOnline: Boolean?
): NavTabVisual = when (tab) {
    HomeTab.ACCOUNTS -> NavTabVisual(
        icon = Icons.Rounded.Group,
        countText = if (accountsCount > 0) "$accountsCount" else null,
        statusDot = null
    )
    HomeTab.GROUPS -> NavTabVisual(
        icon = Icons.Rounded.Forum,
        countText = if (groupsCount > 0) "$groupsCount" else null,
        statusDot = null
    )
    HomeTab.MONITOR -> NavTabVisual(
        icon = Icons.Rounded.QueryStats,
        countText = null,
        statusDot = when (museOnline) {
            true -> MuseColors.Teal
            false -> MuseColors.DangerRed
            null -> null
        }
    )
    HomeTab.SESSIONS -> NavTabVisual(
        icon = Icons.Rounded.Memory,
        countText = if (warmCount > 0) "$warmCount" else null,
        statusDot = null
    )
}

@Composable
private fun AccountsPage(
    isGridAccounts: Boolean = true,
    accounts: List<MuseAccount>,
    selectedFilter: AccountFilter,
    telemetry: HomeTelemetry,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    onFilterSelected: (AccountFilter) -> Unit,
    onRefreshTelemetry: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onRename: (MuseAccount) -> Unit,
    onReset: (MuseAccount) -> Unit,
    onDelete: (MuseAccount) -> Unit
) {
    val adaptive = LocalMuseAdaptive.current
    val activeCount = remember(accounts) { accounts.count { it.status == AccountStatus.ACTIVE } }
    val newCount = remember(accounts) { accounts.count { it.status == AccountStatus.NEW } }

    val context = LocalContext.current
    val proxyRepo = remember(context) { ProxyRepository(context) }
    var showProxyDialog by remember { mutableStateOf(false) }
    var proxyActive by remember { mutableStateOf(proxyRepo.loadProxy() != null) }

    if (showProxyDialog) {
        ProxyConfigDialog(
            initialValue = proxyRepo.loadProxyString(),
            onDismiss = { showProxyDialog = false },
            onSave = { input ->
                val parsed = ProxyRepository.ProxyConfig.parse(input)
                proxyRepo.saveProxyString(input)
                proxyActive = parsed != null
                showProxyDialog = false
                ProxyRepository.applySystemProxy(parsed) {
                    onRefreshTelemetry()
                }
            },
            onClear = {
                proxyRepo.saveProxy(null)
                proxyActive = false
                showProxyDialog = false
                ProxyRepository.applySystemProxy(null) {
                    onRefreshTelemetry()
                }
            }
        )
    }

    val filteredAccounts = remember(accounts, selectedFilter) {
        when (selectedFilter) {
            AccountFilter.ALL -> accounts
            AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
            AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
        }
    }

    val cols = if (isGridAccounts) maxOf(2, adaptive.accountColumns) else 1

    MuseCenteredViewport {
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = adaptive.horizontalPadding,
                end = adaptive.horizontalPadding,
                top = adaptive.verticalPadding,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(adaptive.sectionSpacing),
            horizontalArrangement = Arrangement.spacedBy(adaptive.sectionSpacing)
        ) {
            item(key = "accounts_header", span = { GridItemSpan(cols) }, contentType = "header") {
                MusePageHeader(
                    title = "Akun",
                    subtitle = "${accounts.size} profil terdaftar · $activeCount aktif · ${warmAccountIds.size} di RAM",
                    telemetry = telemetry
                ) {
                    Surface(
                        onClick = { showProxyDialog = true },
                        shape = MuseShapes.cardSmall,
                        color = if (proxyActive) MuseColors.TealBg else MuseColors.SurfaceWhite,
                        border = BorderStroke(
                            1.dp,
                            if (proxyActive) MuseColors.TealSoft else MuseColors.BorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lan,
                                contentDescription = "Konfigurasi proxy",
                                tint = if (proxyActive) MuseColors.Teal else MuseColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            if (!adaptive.isSmallPhone) {
                                Text(
                                    text = if (proxyActive) "Proxy aktif" else "Proxy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (proxyActive) MuseColors.TealInk else MuseColors.TextSecondary
                                )
                            }
                        }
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
                        contentDescription = "Segarkan status",
                        onClick = onRefreshTelemetry,
                        active = telemetry.isProbing
                    )

                    if (!adaptive.useNavigationRail) {
                        MuseActionButton(
                            label = if (adaptive.isSmallPhone) "Tambah" else "Tambah akun",
                            icon = Icons.Rounded.Add,
                            onClick = onAddAccountClick
                        )
                    }
                }
            }

            item(key = "filter_section", span = { GridItemSpan(cols) }, contentType = "filter_section") {
                SegmentedAccountFilterBar(
                    selectedFilter = selectedFilter,
                    allCount = accounts.size,
                    activeCount = activeCount,
                    newCount = newCount,
                    isSmallPhone = adaptive.isSmallPhone,
                    onFilterSelected = onFilterSelected
                )
            }

            if (filteredAccounts.isEmpty()) {
                item(key = "empty_state", span = { GridItemSpan(cols) }, contentType = "empty_state") {
                    EmptyAccountsCard(
                        isFiltered = selectedFilter != AccountFilter.ALL,
                        onAddClick = onAddAccountClick,
                        onResetFilter = { onFilterSelected(AccountFilter.ALL) }
                    )
                }
            } else {
                items(
                    items = filteredAccounts,
                    key = { it.id },
                    contentType = { "account_card" }
                ) { account ->
                    AccountProfileCard(
                        account = account,
                        isWarmInRam = account.id in warmAccountIds,
                        hasSavedCookie = account.id in cookieAccountIds,
                        onOpen = { onOpenAccount(account) },
                        onRename = { onRename(account) },
                        onReset = { onReset(account) },
                        onDelete = { onDelete(account) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedAccountFilterBar(
    selectedFilter: AccountFilter,
    allCount: Int,
    activeCount: Int,
    newCount: Int,
    isSmallPhone: Boolean,
    onFilterSelected: (AccountFilter) -> Unit
) {
    Surface(
        shape = MuseShapes.cardMedium,
        color = MuseColors.SurfaceWhite,
        border = BorderStroke(1.dp, MuseColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AccountFilter.entries.forEach { filter ->
                val selected = filter == selectedFilter
                val count = when (filter) {
                    AccountFilter.ALL -> allCount
                    AccountFilter.ACTIVE -> activeCount
                    AccountFilter.NEW -> newCount
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(MuseShapes.cardSmall)
                        .background(if (selected) MuseColors.SurfaceRaised else Color.Transparent)
                        .then(
                            if (selected) {
                                Modifier.border(1.dp, MuseColors.BorderStrong, MuseShapes.cardSmall)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onFilterSelected(filter) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isSmallPhone) 4.dp else 6.dp)
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) MuseColors.TextPrimary else MuseColors.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MuseColors.TealInk else MuseColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountProfileCard(
    account: MuseAccount,
    isWarmInRam: Boolean,
    hasSavedCookie: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    val adaptive = LocalMuseAdaptive.current
    var menuExpanded by remember { mutableStateOf(false) }

    BentoCard(
        onClick = onOpen,
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        borderColor = if (isWarmInRam) MuseColors.BorderStrong else MuseColors.BorderSubtle,
        borderWidth = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(adaptive.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(MuseShapes.cardMedium)
                            .background(account.accentColor.copy(alpha = 0.14f))
                            .border(
                                width = 1.dp,
                                color = account.accentColor.copy(alpha = 0.42f),
                                shape = MuseShapes.cardMedium
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.initials,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = account.accentColor
                        )
                    }
                    if (isWarmInRam) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(MuseColors.SurfaceWhite)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(MuseColors.Teal)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = account.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val secondaryLine = account.detectedName?.takeIf { it.isNotBlank() }
                        ?: account.lastOpenedText
                    Text(
                        text = secondaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (account.detectedName.isNullOrBlank()) {
                            MuseColors.TextMuted
                        } else {
                            MuseColors.TextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opsi akun ${account.label}",
                            tint = MuseColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MuseColors.SurfaceMenu
                    ) {
                        DropdownMenuItem(
                            text = { Text("Ubah nama", color = MuseColors.TextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = MuseColors.TextSecondary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Reset sesi", color = MuseColors.YellowInk) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = MuseColors.YellowInk
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onReset()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus akun", color = MuseColors.DangerInk) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MuseColors.DangerInk
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadge(status = account.status)

                VmStatePill(
                    vmState = account.vmState,
                    sessionExpired = account.sessionExpired
                )

                if (isWarmInRam) {
                    MuseStatusTag(
                        text = "RAM aktif",
                        dotColor = MuseColors.Teal,
                        containerColor = MuseColors.TealBg,
                        contentColor = MuseColors.TealInk
                    )
                } else if (hasSavedCookie) {
                    MuseStatusTag(
                        text = "Cookie siap",
                        containerColor = MuseColors.SurfaceSand,
                        contentColor = MuseColors.TextSecondary
                    )
                }

                if (account.unreadCount > 0) {
                    MuseStatusTag(
                        text = "${account.unreadCount} pesan baru",
                        dotColor = MuseColors.DangerRed,
                        containerColor = MuseColors.PinkBg,
                        contentColor = MuseColors.PinkDeep
                    )
                }

                if (account.pendingApprovalsCount > 0) {
                    MuseStatusTag(
                        text = "${account.pendingApprovalsCount} persetujuan",
                        dotColor = MuseColors.Yellow,
                        containerColor = MuseColors.YellowBg,
                        contentColor = MuseColors.YellowInk
                    )
                }
            }

            account.usageQuota?.let { quota ->
                AccountUsageQuotaSection(quota = quota)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MuseColors.BorderSubtle)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${account.openCount}× dibuka",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuseColors.TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuseColors.TextMuted
                    )
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MuseColors.TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = formatCompactDuration(account.totalSessionSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = MuseColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onOpen,
                    shape = MuseShapes.cardSmall,
                    color = if (isWarmInRam) MuseColors.TealBg else MuseColors.Teal,
                    border = if (isWarmInRam) BorderStroke(1.dp, MuseColors.TealSoft) else null
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (isWarmInRam) "Lanjutkan" else "Buka",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isWarmInRam) MuseColors.TealInk else MuseColors.OnTeal,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Buka ${account.label}",
                            tint = if (isWarmInRam) MuseColors.TealInk else MuseColors.OnTeal,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountUsageQuotaSection(
    quota: MuseUsageQuota,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardMedium,
        color = MuseColors.SurfaceSand.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Kuota token",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MuseColors.TextPrimary
                    )
                    if (quota.planName.isNotEmpty()) {
                        MuseStatusTag(
                            text = quota.planName,
                            containerColor = MuseColors.SurfaceMenu,
                            contentColor = MuseColors.TealInk
                        )
                    }
                }
                if (quota.syncedAtText.isNotEmpty()) {
                    Text(
                        text = quota.syncedAtText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MuseColors.TextMuted,
                        maxLines = 1
                    )
                }
            }

            quota.weeklyUsedPercent?.let { weeklyPct ->
                val barColor = when {
                    weeklyPct >= 90 -> MuseColors.DangerRed
                    weeklyPct >= 75 -> MuseColors.Yellow
                    else -> MuseColors.Teal
                }
                val rightLabel = buildString {
                    append("$weeklyPct%")
                    if (quota.weeklyResetText.isNotEmpty()) {
                        append(" · reset ${quota.weeklyResetText}")
                    }
                }
                QuotaBarRow(
                    title = "Mingguan",
                    valueText = rightLabel,
                    percent = weeklyPct,
                    barColor = barColor
                )
            }

            if (quota.additionalUsedPercent != null || quota.additionalLeftText.isNotEmpty()) {
                val extraPct = quota.additionalUsedPercent ?: 0
                val rightLabel = buildString {
                    if (quota.additionalUsedPercent != null) {
                        append("${quota.additionalUsedPercent}%")
                    }
                    if (quota.additionalLeftText.isNotEmpty()) {
                        if (isNotEmpty()) append(" · ")
                        append(quota.additionalLeftText)
                    }
                }
                val title = if (quota.additionalPermanent) "Tambahan (Permanen)" else "Tambahan"
                QuotaBarRow(
                    title = title,
                    valueText = rightLabel,
                    percent = extraPct,
                    barColor = MuseColors.LavenderDeep
                )
            }
        }
    }
}

@Composable
private fun QuotaBarRow(
    title: String,
    valueText: String,
    percent: Int,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MuseColors.TextSecondary,
                maxLines = 1
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MuseColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(MuseColors.CanvasBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent.coerceIn(0, 100) / 100f).coerceAtLeast(if (percent > 0) 0.03f else 0f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun StatusBadge(status: AccountStatus) {
    val (bg, fg, dot) = when (status) {
        AccountStatus.ACTIVE -> Triple(MuseColors.TealBg, MuseColors.TealInk, MuseColors.Teal)
        AccountStatus.NEW -> Triple(MuseColors.SurfaceSand, MuseColors.TextSecondary, MuseColors.Yellow)
    }
    MuseStatusTag(
        text = status.label,
        dotColor = dot,
        containerColor = bg,
        contentColor = fg
    )
}

@Composable
private fun VmStatePill(
    vmState: String?,
    sessionExpired: Boolean
) {
    if (sessionExpired) {
        MuseStatusTag(
            text = "Sesi kedaluwarsa",
            dotColor = MuseColors.DangerRed,
            containerColor = MuseColors.PinkBg,
            contentColor = MuseColors.DangerInk
        )
        return
    }

    val state = vmState?.trim()?.lowercase().orEmpty()
    if (state.isEmpty()) return

    val (bg, fg, dot) = when (state) {
        "live", "running", "active" -> Triple(MuseColors.TealBg, MuseColors.TealInk, MuseColors.Teal)
        "sleeping", "sleep", "idle", "paused" -> Triple(MuseColors.SurfaceSand, MuseColors.TextSecondary, MuseColors.TextMuted)
        "error", "failed", "dead" -> Triple(MuseColors.PinkBg, MuseColors.DangerInk, MuseColors.DangerRed)
        else -> Triple(MuseColors.YellowBg, MuseColors.YellowInk, MuseColors.Yellow)
    }

    MuseStatusTag(
        text = "VM $state",
        dotColor = dot,
        containerColor = bg,
        contentColor = fg
    )
}

@Composable
private fun ProxyConfigDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    val parsed = remember(text) { ProxyRepository.ProxyConfig.parse(text) }
    val isValid = text.isBlank() || parsed != null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lan,
                    contentDescription = null,
                    tint = MuseColors.Teal,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Konfigurasi proxy",
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan proxy HTTP dengan format host:port:user:pass",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = !isValid,
                    shape = MuseShapes.cardSmall,
                    placeholder = {
                        Text(
                            text = "23.26.35.246:12324:user:pass",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    colors = museTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (parsed != null) {
                    Text(
                        text = "Tervalidasi: ${parsed.host}:${parsed.port} (akun ${parsed.user})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuseColors.TealInk
                    )
                } else if (text.isNotBlank()) {
                    Text(
                        text = "Format belum sesuai. Gunakan 4 bagian yang dipisahkan titik dua.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuseColors.DangerInk
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text) },
                enabled = isValid
            ) {
                Text(
                    text = "Simpan",
                    color = if (isValid) MuseColors.Teal else MuseColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialValue.isNotBlank()) {
                    TextButton(onClick = onClear) {
                        Text("Matikan", color = MuseColors.DangerInk)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = MuseColors.TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun EmptyAccountsCard(
    isFiltered: Boolean,
    onAddClick: () -> Unit,
    onResetFilter: () -> Unit
) {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MuseColors.SurfaceWhite,
        borderColor = MuseColors.BorderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isFiltered) "Tidak ada profil pada filter ini" else "Belum ada profil akun",
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isFiltered) {
                    "Tampilkan semua profil atau buat akun baru."
                } else {
                    "Buat profil pertama untuk login ke muse.ai dengan cookie dan penyimpanan yang terpisah."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (isFiltered) {
                MuseActionButton(
                    label = "Tampilkan semua",
                    isPrimary = false,
                    onClick = onResetFilter
                )
            } else {
                MuseActionButton(
                    label = "Tambah profil pertama",
                    icon = Icons.Rounded.Add,
                    onClick = onAddClick
                )
            }
        }
    }
}

@Composable
private fun RenameAccountDialog(
    account: MuseAccount,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(account.id) { mutableStateOf(account.label) }
    val trimmed = text.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        title = {
            Text(
                text = "Ubah nama profil",
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 32) text = it },
                singleLine = true,
                shape = MuseShapes.cardSmall,
                label = { Text("Label akun") },
                colors = museTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty()
            ) {
                Text(
                    text = "Simpan",
                    color = if (trimmed.isNotEmpty()) MuseColors.Teal else MuseColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MuseColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MuseColors.TextSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (isDestructive) MuseColors.DangerInk else MuseColors.Teal,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = MuseColors.TextSecondary)
            }
        }
    )
}

internal fun formatCompactDuration(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "0m"
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}j ${minutes}m"
        minutes > 0L -> "${minutes}m"
        else -> "${seconds}d"
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
