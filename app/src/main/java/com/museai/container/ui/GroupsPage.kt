package com.museai.container.ui

import com.museai.container.DownloadHistoryRepository

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GroupsPage(
    accounts: List<MuseAccount>,
    groups: List<LocalGroup>,
    messages: List<LocalGroupMessage>,
    onCreateGroup: (String, List<String>) -> Unit,
    onDeleteGroup: (LocalGroup) -> Unit,
    onToggleGroupPin: (LocalGroup) -> Unit,
    onUpdateGroup: (LocalGroup, String, List<String>) -> Unit,
    onSendMessage: (LocalGroup, String, GroupAttachment?, LocalGroupMessage?) -> Unit,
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
    onSinglePaneChatActiveChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val sortedGroups = remember(groups) {
        groups.sortedWith(
            compareByDescending<LocalGroup> { it.pinned }
                .thenByDescending { it.createdAtEpochMs }
        )
    }

    var openGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    val openGroup = sortedGroups.firstOrNull { it.id == openGroupId }
        ?: if (adaptive.useTwoPaneGroups) sortedGroups.firstOrNull() else null

    val singlePaneChatOpen = !adaptive.useTwoPaneGroups && openGroup != null

    LaunchedEffect(singlePaneChatOpen) {
        onSinglePaneChatActiveChanged(singlePaneChatOpen)
    }

    DisposableEffect(Unit) {
        onDispose { onSinglePaneChatActiveChanged(false) }
    }

    BackHandler(enabled = singlePaneChatOpen) {
        openGroupId = null
    }

    if (adaptive.useTwoPaneGroups) {
        val listPaneWidth = if (adaptive.width >= 1080.dp) 340.dp else 300.dp
        Row(modifier = modifier.fillMaxSize()) {
            GroupListView(
                accounts = accounts,
                groups = sortedGroups,
                messages = messages,
                selectedGroupId = openGroup?.id,
                relayRunningGroupId = relayRunningGroupId,
                autoRunningGroupId = autoRunningGroupId,
                isSplitPane = true,
                onOpenGroup = { openGroupId = it.id },
                onCreateClick = { showCreate = true },
                onToggleGroupPin = onToggleGroupPin,
                onUpdateGroup = onUpdateGroup,
                modifier = Modifier
                    .width(listPaneWidth)
                    .fillMaxHeight()
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MuseColors.BorderSubtle)
            )

            if (openGroup != null) {
                GroupChatView(
                    group = openGroup,
                    accounts = accounts,
                    messages = messages.filter { it.groupId == openGroup.id },
                    showBackButton = false,
                    onBack = { openGroupId = null },
                    onDelete = {
                        onDeleteGroup(openGroup)
                        openGroupId = null
                    },
                    onSend = { text, attachment, replyTo ->
                        onSendMessage(openGroup, text, attachment, replyTo)
                    },
                    pendingAttachment = pendingGroupAttachment,
                    onPickPhoto = onPickPhoto,
                    onPickVideo = onPickVideo,
                    onPickFile = onPickFile,
                    onTakePhoto = onTakePhoto,
                    onClearPendingAttachment = onClearPendingAttachment,
                    onOpenAttachment = onOpenAttachment,
                    relayRunning = relayRunningGroupId == openGroup.id,
                    relayStatusText = relayStatusText,
                    relayStageAccount = accounts.firstOrNull { it.id == relayStageAccountId },
                    onToggleRelay = { enabled, rounds -> onToggleGroupRelay(openGroup, enabled, rounds) },
                    onSetQaMode = { enabled -> onSetQaMode(openGroup, enabled) },
                    onStopRelay = onStopRelay,
                    autoRunning = autoRunningGroupId == openGroup.id,
                    onSetAutoSettings = { maxTurns, delaySec ->
                        onSetAutoSettings(openGroup, maxTurns, delaySec)
                    },
                    onStartAutoMode = { onStartAutoMode(openGroup) },
                    onStopAutoMode = onStopAutoMode,
                    onDownloadTranscript = { onDownloadGroupTranscript(openGroup) },
                    onShareTranscript = { onShareGroupTranscript(openGroup) },
                    onDownloadTechLog = onDownloadTechLog,
                    onShareTechLog = onShareTechLog,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            } else {
                EmptySplitChatPlaceholder(
                    onCreateClick = { showCreate = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    } else {
        if (openGroup != null) {
            GroupChatView(
                group = openGroup,
                accounts = accounts,
                messages = messages.filter { it.groupId == openGroup.id },
                showBackButton = true,
                onBack = { openGroupId = null },
                onDelete = {
                    onDeleteGroup(openGroup)
                    openGroupId = null
                },
                onSend = { text, attachment, replyTo ->
                    onSendMessage(openGroup, text, attachment, replyTo)
                },
                pendingAttachment = pendingGroupAttachment,
                onPickPhoto = onPickPhoto,
                onPickVideo = onPickVideo,
                onPickFile = onPickFile,
                onTakePhoto = onTakePhoto,
                onClearPendingAttachment = onClearPendingAttachment,
                onOpenAttachment = onOpenAttachment,
                relayRunning = relayRunningGroupId == openGroup.id,
                relayStatusText = relayStatusText,
                relayStageAccount = accounts.firstOrNull { it.id == relayStageAccountId },
                onToggleRelay = { enabled, rounds -> onToggleGroupRelay(openGroup, enabled, rounds) },
                onSetQaMode = { enabled -> onSetQaMode(openGroup, enabled) },
                onStopRelay = onStopRelay,
                autoRunning = autoRunningGroupId == openGroup.id,
                onSetAutoSettings = { maxTurns, delaySec ->
                    onSetAutoSettings(openGroup, maxTurns, delaySec)
                },
                onStartAutoMode = { onStartAutoMode(openGroup) },
                onStopAutoMode = onStopAutoMode,
                onDownloadTranscript = { onDownloadGroupTranscript(openGroup) },
                onShareTranscript = { onShareGroupTranscript(openGroup) },
                onDownloadTechLog = onDownloadTechLog,
                onShareTechLog = onShareTechLog,
                modifier = modifier
            )
        } else {
            MuseCenteredViewport(modifier = modifier) {
                GroupListView(
                    accounts = accounts,
                    groups = sortedGroups,
                    messages = messages,
                    selectedGroupId = null,
                    relayRunningGroupId = relayRunningGroupId,
                    autoRunningGroupId = autoRunningGroupId,
                    isSplitPane = false,
                    onOpenGroup = { openGroupId = it.id },
                    onCreateClick = { showCreate = true },
                    onToggleGroupPin = onToggleGroupPin,
                    onUpdateGroup = onUpdateGroup
                )
            }
        }
    }

    if (showCreate) {
        CreateGroupDialog(
            accounts = accounts,
            onDismiss = { showCreate = false },
            onCreate = { name, memberIds ->
                onCreateGroup(name, memberIds)
                showCreate = false
            }
        )
    }
}

@Composable
private fun EmptySplitChatPlaceholder(
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MuseColors.CanvasBg)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MuseShapes.cardMedium)
                    .background(MuseColors.SurfaceWhite)
                    .border(1.dp, MuseColors.BorderSubtle, MuseShapes.cardMedium),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = MuseColors.Teal,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "Ruang diskusi & estafet grup",
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Buat grup baru untuk menghubungkan beberapa profil akun Muse agar saling berdiskusi atau menjawab pertanyaan secara estafet.",
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            MuseActionButton(
                label = "Buat grup",
                icon = Icons.Rounded.Add,
                onClick = onCreateClick
            )
        }
    }
}

@Composable
private fun GroupListView(
    accounts: List<MuseAccount>,
    groups: List<LocalGroup>,
    messages: List<LocalGroupMessage>,
    selectedGroupId: String?,
    relayRunningGroupId: String?,
    autoRunningGroupId: String?,
    isSplitPane: Boolean,
    onOpenGroup: (LocalGroup) -> Unit,
    onCreateClick: () -> Unit,
    onToggleGroupPin: (LocalGroup) -> Unit,
    onUpdateGroup: (LocalGroup, String, List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    var menuGroup by remember { mutableStateOf<LocalGroup?>(null) }
    var editGroup by remember { mutableStateOf<LocalGroup?>(null) }

    val horizontalPad = if (isSplitPane) 14.dp else adaptive.horizontalPadding

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = adaptive.verticalPadding,
            bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isSplitPane) 10.dp else adaptive.sectionSpacing)
    ) {
        item(key = "groups_header", contentType = "header") {
            MusePageHeader(
                title = "Grup",
                subtitle = if (isSplitPane) {
                    "${groups.size} grup terdaftar"
                } else {
                    "Diskusi lokal & estafet balasan antar-sesi muse.ai"
                }
            ) {
                MuseActionButton(
                    label = if (isSplitPane || adaptive.isSmallPhone) "Buat" else "Buat grup",
                    icon = Icons.Rounded.Add,
                    onClick = onCreateClick,
                    compact = isSplitPane || adaptive.isSmallPhone
                )
            }
        }

        if (groups.isEmpty()) {
            item(key = "groups_empty", contentType = "empty") {
                BentoCard(
                    shape = MuseShapes.cardLarge,
                    containerColor = MuseColors.SurfaceWhite,
                    borderColor = MuseColors.BorderSubtle
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Belum ada grup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "Kelompokkan akun aktif untuk menjalankan estafet diskusi atau mode tanya jawab satu putaran.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(groups, key = { it.id }, contentType = { "group_card" }) { group ->
                val members = accounts.filter { it.id in group.memberIds }
                val lastMessage = messages.lastOrNull { it.groupId == group.id }
                val isRunning = relayRunningGroupId == group.id || autoRunningGroupId == group.id
                GroupCard(
                    group = group,
                    members = members,
                    lastMessage = lastMessage,
                    isSelected = selectedGroupId == group.id,
                    isRunning = isRunning,
                    onClick = { onOpenGroup(group) },
                    menuExpanded = menuGroup?.id == group.id,
                    onToggleMenu = {
                        menuGroup = if (menuGroup?.id == group.id) null else group
                    },
                    onPinClick = { onToggleGroupPin(group) },
                    onEditClick = { editGroup = group }
                )
            }
        }
    }

    editGroup?.let { target ->
        CreateGroupDialog(
            accounts = accounts,
            onDismiss = { editGroup = null },
            onCreate = { name, memberIds ->
                onUpdateGroup(target, name, memberIds)
                editGroup = null
            },
            initialName = target.name,
            initialSelectedIds = target.memberIds.toSet(),
            dialogTitle = "Ubah grup",
            confirmLabel = "Simpan"
        )
    }
}

@Composable
private fun GroupCard(
    group: LocalGroup,
    members: List<MuseAccount>,
    lastMessage: LocalGroupMessage?,
    isSelected: Boolean,
    isRunning: Boolean,
    onClick: () -> Unit,
    menuExpanded: Boolean,
    onToggleMenu: () -> Unit,
    onPinClick: () -> Unit,
    onEditClick: () -> Unit
) {
    BentoCard(
        onClick = onClick,
        shape = MuseShapes.cardLarge,
        containerColor = if (isSelected) MuseColors.SurfaceRaised else MuseColors.SurfaceWhite,
        borderColor = when {
            isRunning -> MuseColors.TealSoft
            isSelected -> MuseColors.BorderStrong
            else -> MuseColors.BorderSubtle
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MemberAvatarStack(members = members)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (group.pinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Disematkan",
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isRunning) {
                        MuseStatusTag(
                            text = "Berjalan",
                            dotColor = MuseColors.Teal,
                            containerColor = MuseColors.TealBg,
                            contentColor = MuseColors.TealInk
                        )
                    } else if (group.relayEnabled) {
                        MuseStatusTag(
                            text = if (group.qaMode) "Tanya jawab" else "Estafet",
                            containerColor = MuseColors.SurfaceSand,
                            contentColor = MuseColors.TealInk
                        )
                    }
                }

                Text(
                    text = "${members.size} anggota" +
                        (lastMessage?.let { " · ${formatTime(it.epochMs)}" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MuseColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = lastMessage?.let { "${it.senderLabel}: ${it.text}" } ?: "Belum ada percakapan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = onToggleMenu,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opsi grup ${group.name}",
                        tint = MuseColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = onToggleMenu,
                    containerColor = MuseColors.SurfaceMenu
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (group.pinned) "Lepas sematan" else "Sematkan di atas",
                                color = MuseColors.TextPrimary
                            )
                        },
                        onClick = {
                            onToggleMenu()
                            onPinClick()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = MuseColors.TextSecondary
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ubah nama & anggota", color = MuseColors.TextPrimary) },
                        onClick = {
                            onToggleMenu()
                            onEditClick()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MuseColors.TextSecondary
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberAvatarStack(members: List<MuseAccount>) {
    if (members.isEmpty()) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(MuseShapes.cardMedium)
                .background(MuseColors.SurfaceSand)
                .border(1.dp, MuseColors.BorderSubtle, MuseShapes.cardMedium),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = null,
                tint = MuseColors.Teal,
                modifier = Modifier.size(18.dp)
            )
        }
        return
    }

    val visibleMembers = members.take(3)
    val overflowCount = (members.size - visibleMembers.size).coerceAtLeast(0)

    Row(horizontalArrangement = Arrangement.spacedBy((-9).dp)) {
        visibleMembers.forEach { member ->
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MuseColors.SurfaceWhite)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(member.accentColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member.initials,
                    color = MuseColors.OnAccentAvatar,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }
        if (overflowCount > 0) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MuseColors.SurfaceWhite)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MuseColors.SurfaceRaised)
                    .border(1.dp, MuseColors.BorderStrong, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflowCount",
                    color = MuseColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupChatView(
    group: LocalGroup,
    accounts: List<MuseAccount>,
    messages: List<LocalGroupMessage>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onSend: (String, GroupAttachment?, LocalGroupMessage?) -> Unit,
    pendingAttachment: GroupAttachment?,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickFile: () -> Unit,
    onTakePhoto: () -> Unit,
    onClearPendingAttachment: () -> Unit,
    onOpenAttachment: (String) -> Unit,
    relayRunning: Boolean,
    relayStatusText: String,
    relayStageAccount: MuseAccount?,
    onToggleRelay: (Boolean, Int) -> Unit,
    onSetQaMode: (Boolean) -> Unit,
    onStopRelay: () -> Unit,
    autoRunning: Boolean,
    onSetAutoSettings: (Int, Int) -> Unit,
    onStartAutoMode: () -> Unit,
    onStopAutoMode: () -> Unit,
    onDownloadTranscript: () -> Unit,
    onShareTranscript: () -> Unit,
    onDownloadTechLog: () -> Unit,
    onShareTechLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val adaptive = LocalMuseAdaptive.current
    val members = remember(accounts, group.memberIds) {
        accounts.filter { it.id in group.memberIds }
    }
    var draft by remember(group.id) { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var replyTarget by remember(group.id) { mutableStateOf<LocalGroupMessage?>(null) }
    var relayPanelExpanded by rememberSaveable(group.id) { mutableStateOf(false) }
    var showRelayInfo by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, relayStageAccount?.id) {
        val typingVisible = relayRunning && relayStageAccount != null
        val lastIndex = messages.size - 1 + if (typingVisible) 1 else 0
        if (lastIndex >= 0 && (messages.isNotEmpty() || typingVisible)) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top header bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MuseColors.SurfaceWhite)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (showBackButton) 6.dp else 16.dp,
                        end = 12.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali ke daftar grup",
                            tint = MuseColors.TextPrimary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val modeText = when {
                        autoRunning -> "Mode otomatis berjalan"
                        relayRunning -> "Estafet sedang berjalan"
                        group.relayEnabled && group.qaMode -> "Mode tanya jawab · 1 putaran"
                        group.relayEnabled -> "Mode estafet · ${group.relayRounds} putaran"
                        else -> "Ruang pesan lokal"
                    }
                    Text(
                        text = "${members.size} anggota · $modeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (relayRunning || autoRunning) MuseColors.TealInk else MuseColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                MuseIconAction(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Pengaturan estafet grup",
                    onClick = { relayPanelExpanded = !relayPanelExpanded },
                    active = relayPanelExpanded || group.relayEnabled
                )
            }

            if (members.isNotEmpty() && !adaptive.isCompactHeight) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(members, key = { it.id }) { member ->
                        val isTurn = relayRunning && relayStageAccount?.id == member.id
                        Surface(
                            shape = MuseShapes.chip,
                            color = if (isTurn) MuseColors.TealBg else MuseColors.SurfaceSand,
                            border = BorderStroke(
                                1.dp,
                                if (isTurn) MuseColors.TealSoft else MuseColors.BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(member.accentColor)
                                )
                                Text(
                                    text = member.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isTurn) MuseColors.TealInk else MuseColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MuseColors.BorderSubtle)
            )
        }

        // Collapsible relay & automation configuration drawer
        AnimatedVisibility(visible = relayPanelExpanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .heightIn(max = if (adaptive.isCompactHeight) 210.dp else 340.dp),
                shape = MuseShapes.cardLarge,
                color = MuseColors.SurfaceWhite,
                border = BorderStroke(1.dp, MuseColors.BorderStrong)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (group.relayEnabled) MuseColors.Teal else MuseColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Estafet antar-akun",
                                style = MaterialTheme.typography.titleSmall,
                                color = MuseColors.TextPrimary
                            )
                            Text(
                                text = "Teruskan pesan ke sesi muse.ai tiap anggota secara bergiliran",
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { showRelayInfo = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Penjelasan mode estafet",
                                tint = MuseColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Switch(
                            checked = group.relayEnabled,
                            onCheckedChange = { enabled ->
                                if (!relayRunning) onToggleRelay(enabled, group.relayRounds)
                            },
                            colors = museSwitchColors()
                        )
                    }

                    if (group.relayEnabled) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MuseColors.BorderSubtle)
                        )

                        if (group.qaMode) {
                            Text(
                                text = "Putaran dikunci ke 1 saat Mode Tanya Jawab aktif (tiap anggota menjawab satu kali).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Jumlah putaran estafet",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MuseColors.TextSecondary
                                    )
                                    if (relayRunning) {
                                        TextButton(onClick = onStopRelay) {
                                            Text(
                                                text = "Hentikan giliran",
                                                color = MuseColors.DangerInk,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 2, 3, 5, 10).forEach { rounds ->
                                        SelectableSettingChip(
                                            label = "$rounds×",
                                            selected = group.relayRounds == rounds,
                                            enabled = !relayRunning,
                                            onClick = { onToggleRelay(true, rounds) }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode tanya jawab",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MuseColors.TextPrimary
                                )
                                Text(
                                    text = "Setiap anggota menjawab pertanyaan utama secara independen",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MuseColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = group.qaMode,
                                onCheckedChange = { enabled ->
                                    if (!relayRunning) onSetQaMode(enabled)
                                },
                                colors = museSwitchColors()
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Mode otomatis (otonom di latar)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MuseColors.TextPrimary
                            )
                            Text(
                                text = "Anggota terus saling menanggapi hingga batas giliran tercapai.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Maks giliran:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MuseColors.TextMuted,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                listOf(10, 25, 50, 100).forEach { maxTurns ->
                                    SelectableSettingChip(
                                        label = "$maxTurns",
                                        selected = group.autoMaxTurns == maxTurns,
                                        enabled = !relayRunning && !autoRunning,
                                        onClick = { onSetAutoSettings(maxTurns, group.autoDelaySec) }
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Jeda lari:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MuseColors.TextMuted,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                listOf(5, 15, 30).forEach { delaySec ->
                                    SelectableSettingChip(
                                        label = "${delaySec} dtk",
                                        selected = group.autoDelaySec == delaySec,
                                        enabled = !relayRunning && !autoRunning,
                                        onClick = { onSetAutoSettings(group.autoMaxTurns, delaySec) }
                                    )
                                }
                            }

                            if (autoRunning) {
                                MuseActionButton(
                                    label = "Hentikan mode otomatis",
                                    icon = Icons.Rounded.Stop,
                                    isPrimary = false,
                                    onClick = onStopAutoMode
                                )
                            } else {
                                MuseActionButton(
                                    label = "Mulai mode otomatis",
                                    icon = Icons.Rounded.PlayArrow,
                                    enabled = !relayRunning,
                                    onClick = onStartAutoMode
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MuseColors.BorderSubtle)
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MuseColors.TextMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Transkrip",
                                style = MaterialTheme.typography.labelMedium,
                                color = MuseColors.TextSecondary
                            )
                            TextButton(onClick = onDownloadTranscript) {
                                Text("Unduh", style = MaterialTheme.typography.labelMedium, color = MuseColors.TealInk)
                            }
                            TextButton(onClick = onShareTranscript) {
                                Text("Bagikan", style = MaterialTheme.typography.labelMedium, color = MuseColors.TealInk)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Log teknis",
                                style = MaterialTheme.typography.labelMedium,
                                color = MuseColors.TextSecondary
                            )
                            TextButton(onClick = onDownloadTechLog) {
                                Text("Unduh", style = MaterialTheme.typography.labelMedium, color = MuseColors.TextSecondary)
                            }
                            TextButton(onClick = onShareTechLog) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Bagikan log teknis",
                                    tint = MuseColors.TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MuseColors.DangerInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Hapus grup",
                                style = MaterialTheme.typography.labelLarge,
                                color = MuseColors.DangerInk
                            )
                        }
                    }
                }
            }
        }

        // Active relay status banner
        if (relayRunning || autoRunning) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = MuseShapes.cardSmall,
                color = MuseColors.TealBg,
                border = BorderStroke(1.dp, MuseColors.TealSoft)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = relayStatusText.ifBlank { "Mode otomatis sedang berjalan…" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MuseColors.TealInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = if (autoRunning) onStopAutoMode else onStopRelay
                    ) {
                        Text(
                            text = "Berhenti",
                            style = MaterialTheme.typography.labelMedium,
                            color = MuseColors.DangerInk
                        )
                    }
                }
            }
        }

        // Message stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item(key = "chat_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada pesan di grup ini. Tulis pesan pertama untuk memulai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            items(messages, key = { it.id }, contentType = { "group_message" }) { message ->
                MessageBubble(
                    message = message,
                    member = members.firstOrNull { it.id == message.senderId },
                    onOpenAttachment = onOpenAttachment,
                    onReply = { replyTarget = it }
                )
            }
            if (relayRunning && relayStageAccount != null) {
                item(key = "typing_indicator") {
                    TypingIndicator(member = relayStageAccount)
                }
            }
        }

        // Composer dock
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

            if (pendingAttachment != null) {
                PendingAttachmentChip(
                    attachment = pendingAttachment,
                    onRemove = onClearPendingAttachment,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
                )
            }

            replyTarget?.let { target ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                    shape = MuseShapes.cardSmall,
                    color = MuseColors.SurfaceSand,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .background(MuseColors.Teal, RoundedCornerShape(2.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Membalas ${target.senderLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MuseColors.TealInk
                            )
                            Text(
                                text = target.text.ifBlank { target.attachmentName ?: "Lampiran" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MuseColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { replyTarget = null },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Batalkan kutipan balasan",
                                tint = MuseColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    Surface(
                        onClick = { showAttachMenu = true },
                        shape = MuseShapes.cardMedium,
                        color = MuseColors.SurfaceSand,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "Lampirkan berkas",
                                tint = MuseColors.TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false },
                        containerColor = MuseColors.SurfaceMenu
                    ) {
                        DropdownMenuItem(
                            text = { Text("Kamera", color = MuseColors.TextPrimary) },
                            onClick = { showAttachMenu = false; onTakePhoto() }
                        )
                        DropdownMenuItem(
                            text = { Text("Foto", color = MuseColors.TextPrimary) },
                            onClick = { showAttachMenu = false; onPickPhoto() }
                        )
                        DropdownMenuItem(
                            text = { Text("Video", color = MuseColors.TextPrimary) },
                            onClick = { showAttachMenu = false; onPickVideo() }
                        )
                        DropdownMenuItem(
                            text = { Text("Berkas", color = MuseColors.TextPrimary) },
                            onClick = { showAttachMenu = false; onPickFile() }
                        )
                    }
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = {
                        Text(
                            text = "Tulis pesan grup…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    colors = museTextFieldColors(),
                    modifier = Modifier.weight(1f),
                    shape = MuseShapes.cardMedium,
                    maxLines = 4
                )

                val canSend = draft.isNotBlank() || pendingAttachment != null
                Surface(
                    onClick = {
                        val text = draft.trim()
                        if (text.isNotEmpty() || pendingAttachment != null) {
                            onSend(text, pendingAttachment, replyTarget)
                            draft = ""
                            replyTarget = null
                        }
                    },
                    enabled = canSend,
                    shape = MuseShapes.cardMedium,
                    color = if (canSend) MuseColors.Teal else MuseColors.SurfaceSand,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Kirim pesan",
                            tint = if (canSend) MuseColors.OnTeal else MuseColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            shape = MuseShapes.cardLarge,
            containerColor = MuseColors.SurfaceWhite,
            title = {
                Text(
                    text = "Hapus grup?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "Grup \"${group.name}\" beserta seluruh riwayat pesannya akan dihapus dari perangkat ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuseColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) {
                    Text("Hapus", color = MuseColors.DangerInk, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Batal", color = MuseColors.TextSecondary)
                }
            }
        )
    }

    if (showRelayInfo) {
        AlertDialog(
            onDismissRequest = { showRelayInfo = false },
            shape = MuseShapes.cardLarge,
            containerColor = MuseColors.SurfaceWhite,
            title = {
                Text(
                    text = "Cara kerja estafet antar-akun",
                    style = MaterialTheme.typography.titleMedium,
                    color = MuseColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = "Pesan yang Anda kirim diteruskan ke sesi muse.ai tiap akun anggota secara bergiliran, " +
                        "dan balasan mereka otomatis tampil pada ruang grup ini.\n\n" +
                        "• Mode Tanya Jawab: setiap anggota menjawab pertanyaan utama secara langsung dalam satu putaran tanpa saling menanggapi.\n\n" +
                        "• Mode Otomatis: anggota terus saling berdiskusi di latar belakang hingga batas giliran tercapai. Transkrip tersimpan otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showRelayInfo = false }) {
                    Text("Mengerti", color = MuseColors.Teal, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun SelectableSettingChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MuseShapes.chip,
        color = if (selected) MuseColors.Teal else MuseColors.SurfaceSand,
        border = BorderStroke(
            1.dp,
            if (selected) MuseColors.Teal else MuseColors.BorderSubtle
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = when {
                selected -> MuseColors.OnTeal
                !enabled -> MuseColors.TextMuted
                else -> MuseColors.TextPrimary
            }
        )
    }
}

@Composable
private fun TypingIndicator(member: MuseAccount) {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(member.accentColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = member.initials,
                color = MuseColors.OnAccentAvatar,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column {
            Text(
                text = member.label,
                style = MaterialTheme.typography.labelSmall,
                color = MuseColors.TextMuted,
                modifier = Modifier.padding(bottom = 2.dp, start = 2.dp)
            )
            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 14.dp,
                    bottomStart = 14.dp,
                    bottomEnd = 14.dp
                ),
                color = MuseColors.SurfaceWhite,
                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(3) { index ->
                        val dotAlpha by transition.animateFloat(
                            initialValue = 0.25f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(
                                    durationMillis = 480,
                                    delayMillis = index * 160
                                ),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "typingDot$index"
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(dotAlpha)
                                .clip(CircleShape)
                                .background(MuseColors.Teal)
                        )
                    }
                    Text(
                        text = "menyusun balasan…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun attachmentBitmap(context: Context, uriString: String): ImageBitmap? {
    return remember(uriString) {
        runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val largest = maxOf(bounds.outWidth, bounds.outHeight)
            while (largest / sample > 1024) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }?.asImageBitmap()
        }.getOrNull()
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun PendingAttachmentChip(
    attachment: GroupAttachment,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isImage = (attachment.mime ?: "").startsWith("image/")
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MuseShapes.cardSmall,
        color = MuseColors.SurfaceSand,
        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isImage) {
                val bitmap = attachmentBitmap(context, attachment.uri.toString())
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = attachment.name,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(MuseShapes.chip),
                        contentScale = ContentScale.Crop
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MuseColors.Teal,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatSize(attachment.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MuseColors.TextSecondary
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hapus lampiran",
                    tint = MuseColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun downloadAttachment(context: Context, uriString: String, fileName: String?) {
    Thread {
        val main = Handler(Looper.getMainLooper())
        try {
            val uri = Uri.parse(uriString)
            val base = (fileName?.takeIf { it.isNotBlank() } ?: "lampiran")
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val ext = base.substringAfterLast('.', "").lowercase()
            val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: context.contentResolver.getType(uri)
                ?: "application/octet-stream"
            val input = if (uri.scheme == "file") {
                FileInputStream(File(uri.path ?: throw IllegalStateException("path kosong")))
            } else {
                context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("tidak bisa membaca berkas")
            }
            val savedName: String
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, base)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("MediaStore gagal membuat berkas")
                input.use { src ->
                    resolver.openOutputStream(destUri)?.use { dst -> src.copyTo(dst) }
                        ?: throw IllegalStateException("tidak bisa menulis berkas")
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
                savedName = base
            } else {
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloads.exists()) downloads.mkdirs()
                var target = File(downloads, base)
                var n = 1
                while (target.exists()) {
                    val stem = base.substringBeforeLast('.', base)
                    val extPart = base.substringAfterLast('.', "")
                    target = File(
                        downloads,
                        if (extPart.isEmpty() || extPart == base) "$stem ($n)" else "$stem ($n).$extPart"
                    )
                    n++
                }
                input.use { src ->
                    FileOutputStream(target).use { dst -> src.copyTo(dst) }
                }
                MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(mimeType), null)
                savedName = target.name
            }
            DownloadHistoryRepository.record(
                context = context,
                fileName = savedName,
                source = "Grup",
                status = "Berhasil",
                detail = "Tersimpan di folder Download",
                mimeType = mimeType
            )
            main.post {
                Toast.makeText(context, "Tersimpan di Download: $savedName", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            DownloadHistoryRepository.record(
                context = context,
                fileName = fileName ?: "lampiran",
                source = "Grup",
                status = "Gagal",
                detail = e.message ?: "Gagal mengunduh"
            )
            main.post {
                Toast.makeText(context, "Gagal mengunduh: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }.start()
}

@Composable
private fun AttachmentView(message: LocalGroupMessage, onOpenAttachment: (String) -> Unit) {
    val uriString = message.attachmentUri ?: return
    val mime = message.attachmentMime ?: ""
    val isImage = mime.startsWith("image/")
    val isVideo = mime.startsWith("video/")
    val context = LocalContext.current
    Column(
        modifier = Modifier.widthIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (isImage) {
            val bitmap = attachmentBitmap(context, uriString)
            if (bitmap != null) {
                Box {
                    Surface(
                        onClick = { onOpenAttachment(uriString) },
                        shape = MuseShapes.cardMedium,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = message.attachmentName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                    IconButton(
                        onClick = { downloadAttachment(context, uriString, message.attachmentName) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(34.dp)
                            .background(MuseColors.SurfaceGlass, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Unduh lampiran",
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Surface(
            onClick = { onOpenAttachment(uriString) },
            shape = MuseShapes.cardSmall,
            color = MuseColors.SurfaceSand,
            border = BorderStroke(1.dp, MuseColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.PlayArrow else Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MuseColors.Teal,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = message.attachmentName ?: "Lampiran",
                        style = MaterialTheme.typography.labelLarge,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (message.attachmentSize > 0) {
                        Text(
                            text = formatSize(message.attachmentSize),
                            style = MaterialTheme.typography.labelSmall,
                            color = MuseColors.TextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = { downloadAttachment(context, uriString, message.attachmentName) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Unduh",
                        tint = MuseColors.Teal,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuoteBlock(label: String, text: String, onUserBubble: Boolean = false) {
    Row(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .padding(bottom = 4.dp)
            .background(
                if (onUserBubble) MuseColors.SurfaceRaised else MuseColors.SurfaceSand,
                MuseShapes.chip
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(26.dp)
                .background(MuseColors.Teal, RoundedCornerShape(2.dp))
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MuseColors.TealInk
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: LocalGroupMessage,
    member: MuseAccount?,
    onOpenAttachment: (String) -> Unit,
    onReply: (LocalGroupMessage) -> Unit
) {
    if (message.senderId == "system" || message.senderLabel == "Sistem") {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = MuseShapes.cardSmall,
                color = MuseColors.SurfaceWhite,
                border = BorderStroke(1.dp, MuseColors.BorderSubtle),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Text(
                    text = message.text,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    if (message.senderId != "user" || member != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = {}, onLongClick = { onReply(message) }),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(member?.accentColor ?: MuseColors.Teal),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member?.initials ?: "?",
                    color = MuseColors.OnAccentAvatar,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 540.dp)
            ) {
                Text(
                    text = "${message.senderLabel} · ${formatTime(message.epochMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MuseColors.TextMuted,
                    modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                )
                if (message.replyToText != null) {
                    QuoteBlock(
                        label = message.replyToLabel ?: "",
                        text = message.replyToText
                    )
                }
                if (message.text.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 4.dp,
                            topEnd = 14.dp,
                            bottomStart = 14.dp,
                            bottomEnd = 14.dp
                        ),
                        color = MuseColors.SurfaceWhite,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Text(
                            text = message.text,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextPrimary
                        )
                    }
                }
                if (message.attachmentUri != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    AttachmentView(message = message, onOpenAttachment = onOpenAttachment)
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { onReply(message) }),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(max = 540.dp)
        ) {
            if (message.replyToText != null) {
                QuoteBlock(
                    label = message.replyToLabel ?: "",
                    text = message.replyToText,
                    onUserBubble = true
                )
            }
            if (message.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = 14.dp,
                        bottomEnd = 4.dp
                    ),
                    color = MuseColors.TealBg,
                    border = BorderStroke(1.dp, MuseColors.TealSoft)
                ) {
                    Text(
                        text = message.text,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuseColors.TextPrimary
                    )
                }
            }
            if (message.attachmentUri != null) {
                Spacer(modifier = Modifier.height(4.dp))
                AttachmentView(message = message, onOpenAttachment = onOpenAttachment)
            }
            Text(
                text = "${message.senderLabel} · ${formatTime(message.epochMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MuseColors.TextMuted,
                modifier = Modifier.padding(top = 3.dp, end = 4.dp)
            )
        }
    }
}

@Composable
private fun CreateGroupDialog(
    accounts: List<MuseAccount>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit,
    initialName: String = "",
    initialSelectedIds: Set<String> = emptySet(),
    dialogTitle: String = "Buat grup baru",
    confirmLabel: String = "Buat grup"
) {
    val adaptive = LocalMuseAdaptive.current
    var name by remember { mutableStateOf(initialName) }
    var selectedIds by remember { mutableStateOf(initialSelectedIds) }

    val loginAccounts = accounts.filter { it.status == AccountStatus.ACTIVE }
    val pickerAccounts = remember(accounts, initialSelectedIds) {
        (accounts.filter { it.id in initialSelectedIds } + loginAccounts).distinctBy { it.id }
    }
    val listMaxHeight = (adaptive.height * 0.36f).coerceIn(130.dp, 260.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MuseShapes.cardLarge,
        containerColor = MuseColors.SurfaceWhite,
        title = {
            Text(
                text = dialogTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 48) name = it },
                    label = { Text("Nama grup") },
                    placeholder = { Text("Contoh: Tim Riset Produk") },
                    singleLine = true,
                    shape = MuseShapes.cardSmall,
                    colors = museTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Anggota (${selectedIds.size}/${pickerAccounts.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MuseColors.TextPrimary
                    )
                    if (pickerAccounts.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                selectedIds = if (selectedIds.size == pickerAccounts.size) {
                                    emptySet()
                                } else {
                                    pickerAccounts.map { it.id }.toSet()
                                }
                            }
                        ) {
                            Text(
                                text = if (selectedIds.size == pickerAccounts.size) "Kosongkan" else "Pilih semua",
                                style = MaterialTheme.typography.labelMedium,
                                color = MuseColors.TealInk
                            )
                        }
                    }
                }

                if (pickerAccounts.isEmpty()) {
                    Surface(
                        shape = MuseShapes.cardSmall,
                        color = MuseColors.SurfaceSand,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada profil berstatus Sesi Aktif. Buka dan login ke akun terlebih dahulu melalui tab Akun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = listMaxHeight),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(pickerAccounts, key = { it.id }) { account ->
                            val checked = account.id in selectedIds
                            Surface(
                                onClick = {
                                    selectedIds = if (checked) {
                                        selectedIds - account.id
                                    } else {
                                        selectedIds + account.id
                                    }
                                },
                                shape = MuseShapes.cardSmall,
                                color = if (checked) MuseColors.TealBg else MuseColors.SurfaceSand.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) MuseColors.TealSoft else MuseColors.BorderSubtle
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(account.accentColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (checked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MuseColors.OnAccentAvatar,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        } else {
                                            Text(
                                                text = account.initials,
                                                color = MuseColors.OnAccentAvatar,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = account.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        color = MuseColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedIds = if (isChecked) {
                                                selectedIds + account.id
                                            } else {
                                                selectedIds - account.id
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MuseColors.Teal,
                                            checkmarkColor = MuseColors.OnTeal,
                                            uncheckedColor = MuseColors.BorderStrong
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val enabled = name.isNotBlank() && selectedIds.isNotEmpty()
            TextButton(
                onClick = { onCreate(name.trim(), selectedIds.toList()) },
                enabled = enabled
            ) {
                Text(
                    text = confirmLabel,
                    color = if (enabled) MuseColors.Teal else MuseColors.TextMuted,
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

private fun formatTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date(epochMs))
}
