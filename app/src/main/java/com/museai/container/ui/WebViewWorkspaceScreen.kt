package com.museai.container.ui

import android.content.Context
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt

private const val FLOATING_PREFS = "muse_floating_bar_prefs"
private const val KEY_X_FRACTION = "x_fraction"
private const val KEY_Y_FRACTION = "y_fraction"
private const val DEFAULT_X_FRACTION = 1f
private const val DEFAULT_Y_FRACTION = 0.02f

@Composable
fun WebViewWorkspaceScreen(
    activeAccount: MuseAccount,
    allAccounts: List<MuseAccount>,
    renderEpoch: Int,
    webViewFactory: (Context, MuseAccount, (Int) -> Unit) -> WebView,
    onBackToAccounts: () -> Unit,
    onSwitchAccount: (MuseAccount) -> Unit,
    onSyncUsage: (WebView) -> Unit,
    onWebAction: (String) -> Unit,
    telemetry: HomeTelemetry? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences(FLOATING_PREFS, Context.MODE_PRIVATE)
    }

    var loadProgress by remember(activeAccount.id) { mutableIntStateOf(0) }
    var currentWebView by remember(activeAccount.id) { mutableStateOf<WebView?>(null) }
    var quickBarExpanded by remember(activeAccount.id) { mutableStateOf(false) }
    var switcherMenuExpanded by remember(activeAccount.id) { mutableStateOf(false) }
    val latestOnBackToAccounts by rememberUpdatedState(onBackToAccounts)
    val latestOnSwitchAccount by rememberUpdatedState(onSwitchAccount)
    val latestOnSyncUsage by rememberUpdatedState(onSyncUsage)
    val latestOnWebAction by rememberUpdatedState(onWebAction)

    var xFraction by remember {
        mutableFloatStateOf(prefs.getFloat(KEY_X_FRACTION, DEFAULT_X_FRACTION).coerceIn(0f, 1f))
    }
    var yFraction by remember {
        mutableFloatStateOf(prefs.getFloat(KEY_Y_FRACTION, DEFAULT_Y_FRACTION).coerceIn(0f, 1f))
    }
    var floatingBarSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler {
        val webView = currentWebView
        if (webView != null && webView.canGoBack()) {
            webView.goBack()
        } else {
            latestOnBackToAccounts()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MuseColors.ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        key(activeAccount.id, renderEpoch) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    webViewFactory(ctx, activeAccount) { newProgress ->
                        loadProgress = newProgress
                    }.apply {
                        if (url.isNullOrBlank() || url == "about:blank") {
                            loadUrl(activeAccount.targetUrl)
                        }
                        currentWebView = this
                    }
                },
                update = { webView ->
                    currentWebView = webView
                    webView.resumeTimers()
                    webView.onResume()
                },
                onRelease = { webView ->
                    webView.onPause()
                    (webView.parent as? ViewGroup)?.removeView(webView)
                }
            )
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = MuseColors.MintPrimary,
                trackColor = MuseColors.ObsidianBg
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            val density = LocalDensity.current
            val viewportWidth = maxWidth
            val maxBarWidth = (viewportWidth - 4.dp).coerceIn(240.dp, 380.dp)
            val isCompactViewport = viewportWidth < 360.dp

            val maxWidthPx = with(density) { maxWidth.toPx() }
            val maxHeightPx = with(density) { maxHeight.toPx() }
            val availableX = (maxWidthPx - floatingBarSize.width).coerceAtLeast(1f)
            val availableY = (maxHeightPx - floatingBarSize.height).coerceAtLeast(1f)
            val maxOffsetX = (maxWidthPx - floatingBarSize.width).coerceAtLeast(0f)
            val maxOffsetY = (maxHeightPx - floatingBarSize.height).coerceAtLeast(0f)

            val offsetX = (xFraction * maxOffsetX).roundToInt()
            val offsetY = (yFraction * maxOffsetY).roundToInt()

            val updatePosition: (Offset) -> Unit = { delta ->
                val nextX = (xFraction * maxOffsetX + delta.x).coerceIn(0f, maxOffsetX)
                val nextY = (yFraction * maxOffsetY + delta.y).coerceIn(0f, maxOffsetY)
                xFraction = if (maxOffsetX > 0f) (nextX / availableX).coerceIn(0f, 1f) else 0f
                yFraction = if (maxOffsetY > 0f) (nextY / availableY).coerceIn(0f, 1f) else 0f
            }

            val persistPosition: () -> Unit = {
                prefs.edit()
                    .putFloat(KEY_X_FRACTION, xFraction)
                    .putFloat(KEY_Y_FRACTION, yFraction)
                    .apply()
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .onSizeChanged { floatingBarSize = it }
            ) {
                AnimatedContent(
                    targetState = quickBarExpanded,
                    label = "quick_bar_state"
                ) { expanded ->
                    if (!expanded) {
                        CollapsedProfilePill(
                            account = activeAccount,
                            maxLabelWidth = (viewportWidth * 0.45f).coerceIn(110.dp, 190.dp),
                            onExpand = { quickBarExpanded = true },
                            onDrag = updatePosition,
                            onDragEnd = persistPosition
                        )
                    } else {
                        ExpandedQuickBar(
                            activeAccount = activeAccount,
                            allAccounts = allAccounts,
                            telemetry = telemetry,
                            maxBarWidth = maxBarWidth,
                            isCompactViewport = isCompactViewport,
                            switcherMenuExpanded = switcherMenuExpanded,
                            onToggleSwitcherMenu = { switcherMenuExpanded = it },
                            onBackToAccounts = { latestOnBackToAccounts() },
                            onSwitchAccount = { nextAccount ->
                                switcherMenuExpanded = false
                                quickBarExpanded = false
                                latestOnSwitchAccount(nextAccount)
                            },
                            onSyncUsage = {
                                currentWebView?.let { latestOnSyncUsage(it) }
                            },
                            onWebAction = { testId -> latestOnWebAction(testId) },
                            onReload = { currentWebView?.reload() },
                            onCollapse = { quickBarExpanded = false },
                            onDrag = updatePosition,
                            onDragEnd = persistPosition
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsedProfilePill(
    account: MuseAccount,
    maxLabelWidth: Dp,
    onExpand: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    val latestOnExpand by rememberUpdatedState(onExpand)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    Surface(
        shape = CircleShape,
        color = MuseColors.SurfaceGlass,
        border = BorderStroke(1.dp, MuseColors.BorderStrong),
        shadowElevation = 4.dp,
        modifier = Modifier.pointerInput(account.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var dragStarted = false
                var totalDelta = Offset.Zero
                val pointerId = down.id
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        if (!dragStarted) {
                            latestOnExpand()
                        } else {
                            latestOnDragEnd()
                        }
                        break
                    }
                    val delta = change.positionChange()
                    if (!dragStarted) {
                        totalDelta += delta
                        if (totalDelta.getDistance() > viewConfiguration.touchSlop) {
                            dragStarted = true
                            change.consume()
                            latestOnDrag(totalDelta)
                        }
                    } else {
                        change.consume()
                        latestOnDrag(delta)
                    }
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Geser tombol akun",
                tint = MuseColors.WorkspaceTextMuted,
                modifier = Modifier.size(14.dp)
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(account.accentColor)
            )
            val pillLabel = account.usageQuota?.weeklyUsedPercent?.let {
                "${account.label} · $it%"
            } ?: account.label
            Text(
                text = pillLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MuseColors.WorkspaceTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = maxLabelWidth)
            )
        }
    }
}

@Composable
private fun ExpandedQuickBar(
    activeAccount: MuseAccount,
    allAccounts: List<MuseAccount>,
    telemetry: HomeTelemetry?,
    maxBarWidth: Dp,
    isCompactViewport: Boolean,
    switcherMenuExpanded: Boolean,
    onToggleSwitcherMenu: (Boolean) -> Unit,
    onBackToAccounts: () -> Unit,
    onSwitchAccount: (MuseAccount) -> Unit,
    onSyncUsage: () -> Unit,
    onWebAction: (String) -> Unit,
    onReload: () -> Unit,
    onCollapse: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val buttonSize = if (isCompactViewport) 34.dp else 38.dp

    Surface(
        shape = MuseShapes.cardLarge,
        color = MuseColors.SurfaceGlass,
        border = BorderStroke(1.dp, MuseColors.BorderStrong),
        shadowElevation = 6.dp,
        modifier = Modifier
            .widthIn(max = maxBarWidth)
            .pointerInput(activeAccount.id) {
                detectDragGestures(
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() }
                ) { change, dragAmount ->
                    change.consume()
                    latestOnDrag(dragAmount)
                }
            }
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = "Geser panel akun",
                    tint = MuseColors.WorkspaceTextMuted,
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(15.dp)
                )

                IconButton(
                    onClick = onBackToAccounts,
                    modifier = Modifier.size(buttonSize)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke daftar akun",
                        tint = MuseColors.WorkspaceTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(activeAccount.accentColor)
                        )
                        Text(
                            text = activeAccount.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MuseColors.WorkspaceTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val workspaceSub = telemetry?.publicIp?.let { ip ->
                        val flag = countryCodeToFlagEmoji(telemetry.publicCountryCode)
                        val cc = telemetry.publicCountryCode?.let { " ($it)" }.orEmpty()
                        "muse.ai · $flag $ip$cc"
                    } ?: "muse.ai"
                    Text(
                        text = workspaceSub,
                        style = MaterialTheme.typography.labelSmall,
                        color = MuseColors.WorkspaceTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { onToggleSwitcherMenu(true) },
                        modifier = Modifier.size(buttonSize)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Pindah akun cepat",
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = switcherMenuExpanded,
                        onDismissRequest = { onToggleSwitcherMenu(false) },
                        containerColor = MuseColors.SurfaceMenu
                    ) {
                        allAccounts.forEach { account ->
                            val isCurrent = account.id == activeAccount.id
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isCurrent) "${account.label} (Aktif)" else account.label,
                                        color = if (isCurrent) MuseColors.TealInk else MuseColors.WorkspaceTextPrimary
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(account.accentColor)
                                    )
                                },
                                onClick = { onSwitchAccount(account) }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSyncUsage,
                    modifier = Modifier.size(buttonSize)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueryStats,
                        contentDescription = "Sinkronkan kuota Muse",
                        tint = MuseColors.Teal,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onReload,
                    modifier = Modifier.size(buttonSize)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang halaman",
                        tint = MuseColors.WorkspaceTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(buttonSize)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Lipat bilah cepat",
                        tint = MuseColors.WorkspaceTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WebShortcutChip(
                    label = "Chats",
                    icon = Icons.Rounded.ChatBubbleOutline,
                    compact = isCompactViewport,
                    onClick = { onWebAction("hatch-chat-switcher-trigger") },
                    modifier = Modifier.weight(1f)
                )
                WebShortcutChip(
                    label = "Search",
                    icon = Icons.Rounded.Search,
                    compact = isCompactViewport,
                    onClick = { onWebAction("hatch-nav-search") },
                    modifier = Modifier.weight(1f)
                )
                WebShortcutChip(
                    label = "More",
                    icon = Icons.Rounded.MoreHoriz,
                    compact = isCompactViewport,
                    onClick = { onWebAction("hatch-dock-more") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WebShortcutChip(
    label: String,
    icon: ImageVector,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MuseShapes.cardSmall,
        color = MuseColors.SurfaceElevated,
        border = BorderStroke(1.dp, MuseColors.BorderStrong),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 10.dp,
                vertical = 7.dp
            ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MuseColors.Teal,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MuseColors.WorkspaceTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
