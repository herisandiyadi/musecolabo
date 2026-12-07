package com.museai.container.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    modifier: Modifier = Modifier
) {
    var openGroupId by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    val openGroup = groups.firstOrNull { it.id == openGroupId }

    if (openGroup != null) {
        GroupChatView(
            group = openGroup,
            accounts = accounts,
            messages = messages.filter { it.groupId == openGroup.id },
            onBack = { openGroupId = null },
            onDelete = {
                onDeleteGroup(openGroup)
                openGroupId = null
            },
            onSend = { text, attachment, replyTo -> onSendMessage(openGroup, text, attachment, replyTo) },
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
        GroupListView(
            accounts = accounts,
            groups = groups,
            messages = messages,
            onOpenGroup = { openGroupId = it.id },
            onCreateClick = { showCreate = true },
            onToggleGroupPin = onToggleGroupPin,
            onUpdateGroup = onUpdateGroup,
            modifier = modifier
        )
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
private fun GroupListView(
    accounts: List<MuseAccount>,
    groups: List<LocalGroup>,
    messages: List<LocalGroupMessage>,
    onOpenGroup: (LocalGroup) -> Unit,
    onCreateClick: () -> Unit,
    onToggleGroupPin: (LocalGroup) -> Unit,
    onUpdateGroup: (LocalGroup, String, List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuGroup by remember { mutableStateOf<LocalGroup?>(null) }
    var editGroup by remember { mutableStateOf<LocalGroup?>(null) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 112.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "groups_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "MUSE MULTI • GRUP LOKAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MuseColors.TextMuted,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grup",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "Papan chat lokal per kelompok akun",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuseColors.TextSecondary
                        )
                    }
                    Surface(
                        onClick = onCreateClick,
                        shape = RoundedCornerShape(18.dp),
                        color = MuseColors.Teal,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Buat Grup",
                                tint = MuseColors.OnTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Buat Grup",
                                color = MuseColors.OnTeal,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MuseColors.LavenderBg,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                ) {
                    Text(
                        text = "Pesan grup tersimpan lokal di HP kamu. Buka grup lalu aktifkan ⚡ Estafet antar-akun supaya akun-akun anggotanya benar-benar saling membalas lewat sesi muse.ai mereka.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                }
            }
        }

        if (groups.isEmpty()) {
            item(key = "groups_empty", contentType = "empty") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MuseColors.SurfaceWhite,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Belum ada grup",
                            fontWeight = FontWeight.Bold,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = "Tekan Buat Grup, beri nama, lalu pilih akun anggotanya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MuseColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            items(groups, key = { it.id }, contentType = { "group_card" }) { group ->
                val members = accounts.filter { it.id in group.memberIds }
                val lastMessage = messages.lastOrNull { it.groupId == group.id }
                GroupCard(
                    group = group,
                    members = members,
                    lastMessage = lastMessage,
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

    if (editGroup != null) {
        val target = editGroup!!
        CreateGroupDialog(
            accounts = accounts,
            onDismiss = { editGroup = null },
            onCreate = { name, memberIds ->
                onUpdateGroup(target, name, memberIds)
                editGroup = null
            },
            initialName = target.name,
            initialSelectedIds = target.memberIds.toSet(),
            dialogTitle = "Edit Grup",
            confirmLabel = "Simpan"
        )
    }
}

@Composable
private fun GroupCard(
    group: LocalGroup,
    members: List<MuseAccount>,
    lastMessage: LocalGroupMessage?,
    onClick: () -> Unit,
    menuExpanded: Boolean,
    onToggleMenu: () -> Unit,
    onPinClick: () -> Unit,
    onEditClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MuseColors.SurfaceWhite,
        border = BorderStroke(1.dp, MuseColors.BorderSubtle),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MemberAvatarStack(members = members)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (group.pinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Disematkan",
                            tint = MuseColors.Teal,
                            modifier = Modifier
                                .size(14.dp)
                                .padding(end = 2.dp)
                        )
                    }
                    Text(
                        text = group.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "${members.size} anggota" +
                        (lastMessage?.let { " • ${formatTime(it.epochMs)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextMuted
                )
                Text(
                    text = lastMessage?.let { "${it.senderLabel}: ${it.text}" } ?: "Belum ada pesan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = onToggleMenu) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opsi grup",
                        tint = MuseColors.TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = onToggleMenu
                ) {
                    DropdownMenuItem(
                        text = { Text(if (group.pinned) "Lepas sematan" else "Sematkan") },
                        onClick = { onToggleMenu(); onPinClick() },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = MuseColors.TextSecondary
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit nama & anggota") },
                        onClick = { onToggleMenu(); onEditClick() },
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
    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
        if (members.isEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MuseColors.Teal),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = MuseColors.OnTeal,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            members.take(10).forEach { member ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(member.accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = member.initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
            if (members.size > 10) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MuseColors.SurfaceSand),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+${members.size - 10}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupChatView(
    group: LocalGroup,
    accounts: List<MuseAccount>,
    messages: List<LocalGroupMessage>,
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
    val members = accounts.filter { it.id in group.memberIds }
    var draft by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<LocalGroupMessage?>(null) }
    var relayPanelExpanded by remember { mutableStateOf(false) }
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
            .statusBarsPadding()
            .padding(bottom = 96.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = MuseColors.TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${members.size} anggota • " +
                        (if (group.relayEnabled) "⚡ mode estafet" else "grup lokal"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextMuted
                )
            }
            IconButton(onClick = { relayPanelExpanded = !relayPanelExpanded }) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Pengaturan estafet",
                    tint = MuseColors.TextPrimary
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(members, key = { it.id }) { member ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MuseColors.SurfaceWhite,
                    border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(member.accentColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = member.initials,
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = member.label,
                            fontSize = 12.sp,
                            color = MuseColors.TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (relayPanelExpanded) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (group.relayEnabled) MuseColors.YellowBg else MuseColors.SurfaceWhite,
            border = BorderStroke(1.dp, MuseColors.BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "⚡ Estafet antar-akun",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MuseColors.TextPrimary
                        )
                        Text(
                            text = if (group.relayEnabled) {
                                "Pesan diteruskan ke sesi muse.ai tiap anggota bergiliran"
                            } else {
                                "Akun anggota saling membalas beneran, bukan cuma papan lokal"
                            },
                            fontSize = 11.sp,
                            color = MuseColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = group.relayEnabled,
                        onCheckedChange = { enabled ->
                            if (!relayRunning) onToggleRelay(enabled, group.relayRounds)
                        }
                    )
                    IconButton(onClick = { showRelayInfo = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Tentang estafet",
                            tint = MuseColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (group.relayEnabled) {
                    if (group.qaMode) {
                        // Tanya Jawab selalu satu putaran: tiap anggota jawab sekali.
                        Text(
                            text = "Putaran: 1 — Tanya Jawab selalu satu putaran (tiap anggota jawab sekali)",
                            fontSize = 11.sp,
                            color = MuseColors.TextSecondary
                        )
                    } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Putaran:",
                            fontSize = 11.sp,
                            color = MuseColors.TextSecondary
                        )
                        listOf(1, 2, 3, 5, 10).forEach { rounds ->
                            val selected = group.relayRounds == rounds
                            Surface(
                                onClick = {
                                    if (!relayRunning) onToggleRelay(true, rounds)
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) MuseColors.Teal else MuseColors.SurfaceWhite,
                                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "$rounds",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MuseColors.OnTeal else MuseColors.TextPrimary
                                )
                            }
                        }
                        if (relayRunning) {
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = onStopRelay) {
                                Text("Berhenti", color = MuseColors.DangerInk, fontSize = 12.sp)
                            }
                        }
                    }
                    }
                }
                if (group.relayEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "❓ Mode Tanya Jawab",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MuseColors.TextPrimary
                            )
                            Text(
                                text = "Tiap anggota jawab pertanyaanmu langsung, bukan nimbrungin jawaban lain",
                                fontSize = 11.sp,
                                color = MuseColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = group.qaMode,
                            onCheckedChange = { enabled ->
                                if (!relayRunning) onSetQaMode(enabled)
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "🤖 Mode Otomatis",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MuseColors.TextPrimary
                    )
                    Text(
                        text = "Akun anggota terus saling membalas sendiri di latar belakang (riset). " +
                            "Tiap giliran anggota dihitung ke maks giliran; berhenti otomatis bila cap tercapai atau ada error.",
                        fontSize = 11.sp,
                        color = MuseColors.TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Maks giliran:",
                            fontSize = 11.sp,
                            color = MuseColors.TextSecondary
                        )
                        listOf(10, 25, 50, 100).forEach { maxTurns ->
                            val selected = group.autoMaxTurns == maxTurns
                            Surface(
                                onClick = {
                                    if (!relayRunning && !autoRunning) {
                                        onSetAutoSettings(maxTurns, group.autoDelaySec)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) MuseColors.Teal else MuseColors.SurfaceWhite,
                                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "$maxTurns",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MuseColors.OnTeal else MuseColors.TextPrimary
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Jeda antar lari:",
                            fontSize = 11.sp,
                            color = MuseColors.TextSecondary
                        )
                        listOf(5, 15, 30).forEach { delaySec ->
                            val selected = group.autoDelaySec == delaySec
                            Surface(
                                onClick = {
                                    if (!relayRunning && !autoRunning) {
                                        onSetAutoSettings(group.autoMaxTurns, delaySec)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) MuseColors.Teal else MuseColors.SurfaceWhite,
                                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "${delaySec} dtk",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MuseColors.OnTeal else MuseColors.TextPrimary
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (autoRunning) {
                            Text(
                                text = "Mode Otomatis berjalan…",
                                fontSize = 11.sp,
                                color = MuseColors.TealInk,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onStopAutoMode) {
                                Text("Berhenti", color = MuseColors.DangerInk, fontSize = 12.sp)
                            }
                        } else {
                            Surface(
                                onClick = { if (!relayRunning) onStartAutoMode() },
                                shape = RoundedCornerShape(50),
                                color = if (relayRunning) MuseColors.SurfaceSand else MuseColors.Teal,
                                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                            ) {
                                Text(
                                    text = "▶ Mulai Otomatis",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (relayRunning) MuseColors.TextMuted else MuseColors.OnTeal
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "📄 Log percakapan (log.txt)",
                        fontSize = 11.sp,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDownloadTranscript) {
                        Text("Unduh", fontSize = 12.sp)
                    }
                    TextButton(onClick = onShareTranscript) {
                        Text("Bagikan", fontSize = 12.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🔧 Log teknis estafet",
                        fontSize = 11.sp,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDownloadTechLog) {
                        Text("Unduh", fontSize = 12.sp)
                    }
                    TextButton(onClick = onShareTechLog) {
                        Text("Bagikan", fontSize = 12.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(1.dp)
                        .background(MuseColors.BorderSubtle)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(
                            "Hapus grup",
                            fontSize = 12.sp,
                            color = MuseColors.DangerInk,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        }

        if (relayRunning || autoRunning) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MuseColors.TealBg
            ) {
                Text(
                    text = relayStatusText.ifBlank { "🤖 Mode Otomatis berjalan…" },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    fontSize = 12.sp,
                    color = MuseColors.TealInk,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Panggung estafet tidak lagi di sini (v1.7.0): WebView giliran
        // tinggal di RelayStageHost di root Activity, supaya pindah tab atau
        // tutup layar grup tidak melepasnya dari jendela. Di sini tinggal
        // indikator mengetik di bawah.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item(key = "chat_empty") {
                    Text(
                        text = "Belum ada pesan. Tulis pesan pertama di bawah.",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextMuted
                    )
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

        if (pendingAttachment != null) {
            PendingAttachmentChip(
                attachment = pendingAttachment,
                onRemove = onClearPendingAttachment,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        if (replyTarget != null) {
            val target = replyTarget!!
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = MuseColors.SurfaceSand
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Membalas ${target.senderLabel}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MuseColors.Teal
                        )
                        Text(
                            text = target.text.ifBlank { target.attachmentName ?: "Lampiran" },
                            fontSize = 12.sp,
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
                            contentDescription = "Batalkan balasan",
                            tint = MuseColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                IconButton(
                    onClick = { showAttachMenu = true }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Lampirkan",
                        tint = MuseColors.Teal,
                        modifier = Modifier.size(26.dp)
                    )
                }
                DropdownMenu(
                    expanded = showAttachMenu,
                    onDismissRequest = { showAttachMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Kamera") },
                        onClick = { showAttachMenu = false; onTakePhoto() }
                    )
                    DropdownMenuItem(
                        text = { Text("Foto") },
                        onClick = { showAttachMenu = false; onPickPhoto() }
                    )
                    DropdownMenuItem(
                        text = { Text("Video") },
                        onClick = { showAttachMenu = false; onPickVideo() }
                    )
                    DropdownMenuItem(
                        text = { Text("File") },
                        onClick = { showAttachMenu = false; onPickFile() }
                    )
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = {
                    Text("Tulis pesan grup...")
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                maxLines = 4
            )
            Surface(
                onClick = {
                    val text = draft.trim()
                    if (text.isNotEmpty() || pendingAttachment != null) {
                        onSend(text, pendingAttachment, replyTarget)
                        draft = ""
                        replyTarget = null
                    }
                },
                shape = CircleShape,
                color = if (draft.isBlank() && pendingAttachment == null) {
                    MuseColors.TextMuted
                } else {
                    MuseColors.Teal
                },
                shadowElevation = 3.dp
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Kirim",
                        tint = if (draft.isBlank() && pendingAttachment == null) {
                            Color.White
                        } else {
                            MuseColors.OnTeal
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus grup?") },
            text = { Text("Grup \"${group.name}\" dan semua pesannya akan dihapus dari perangkat ini.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) {
                    Text("Hapus", color = MuseColors.DangerInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showRelayInfo) {
        AlertDialog(
            onDismissRequest = { showRelayInfo = false },
            title = { Text("Estafet antar-akun") },
            text = {
                Text(
                    "Pesan yang kamu kirim diteruskan ke sesi muse.ai tiap akun anggota secara bergiliran, " +
                        "dan balasan mereka muncul di sini. Tetap di halaman grup ini selama estafet berjalan.\n\n" +
                        "❓ Mode Tanya Jawab: tiap anggota menjawab pertanyaanmu langsung (satu putaran, tiap anggota jawab sekali), " +
                        "tanpa menanggapi jawaban anggota lain.\n\n" +
                        "🤖 Mode Otomatis: akun anggota terus saling membalas sendiri di latar belakang (riset) " +
                        "sampai batas giliran tercapai. Transkrip tersimpan otomatis di log.txt."
                )
            },
            confirmButton = {
                TextButton(onClick = { showRelayInfo = false }) {
                    Text("Tutup")
                }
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
                .size(30.dp)
                .clip(CircleShape)
                .background(member.accentColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = member.initials,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.label,
                fontSize = 10.sp,
                color = MuseColors.TextMuted,
                modifier = Modifier.padding(bottom = 2.dp, start = 2.dp)
            )
            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = MuseColors.SurfaceWhite,
                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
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
                                .size(7.dp)
                                .alpha(dotAlpha)
                                .clip(CircleShape)
                                .background(MuseColors.TextSecondary)
                        )
                    }
                    Text(
                        text = "sedang mengetik…",
                        fontSize = 12.sp,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.padding(start = 5.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(32.dp))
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
        shape = RoundedCornerShape(14.dp),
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MuseColors.Teal,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatSize(attachment.size),
                    fontSize = 11.sp,
                    color = MuseColors.TextSecondary
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hapus lampiran",
                    tint = MuseColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Menyalin lampiran grup ke folder Unduhan publik (di thread latar) agar
 * pemilik bisa membuka/melihatnya dari aplikasi lain. Nama dibuat unik bila
 * sudah ada file dengan nama yang sama.
 */
private fun downloadAttachment(context: Context, uriString: String, fileName: String?) {
    Thread {
        val main = Handler(Looper.getMainLooper())
        try {
            val uri = Uri.parse(uriString)
            val base = (fileName?.takeIf { it.isNotBlank() } ?: "lampiran")
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloads.exists()) downloads.mkdirs()
            var target = File(downloads, base)
            var n = 1
            while (target.exists()) {
                val stem = base.substringBeforeLast('.', base)
                val ext = base.substringAfterLast('.', "")
                target = File(
                    downloads,
                    if (ext.isEmpty() || ext == base) "$stem ($n)" else "$stem ($n).$ext"
                )
                n++
            }
            val input = if (uri.scheme == "file") {
                FileInputStream(File(uri.path ?: throw IllegalStateException("path kosong")))
            } else {
                context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("tidak bisa membaca file")
            }
            input.use { src ->
                FileOutputStream(target).use { dst -> src.copyTo(dst) }
            }
            main.post {
                Toast.makeText(context, "Tersimpan di Unduhan: ${target.name}", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (isImage) {
            val bitmap = attachmentBitmap(context, uriString)
            if (bitmap != null) {
                Box {
                    Surface(
                        onClick = { onOpenAttachment(uriString) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = message.attachmentName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                    IconButton(
                        onClick = { downloadAttachment(context, uriString, message.attachmentName) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(36.dp)
                            .background(MuseColors.SurfaceWhite, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Unduh",
                            tint = MuseColors.Teal,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        Surface(
            onClick = { onOpenAttachment(uriString) },
            shape = RoundedCornerShape(12.dp),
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
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = message.attachmentName ?: "Lampiran",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (message.attachmentSize > 0) {
                        Text(
                            text = formatSize(message.attachmentSize),
                            fontSize = 11.sp,
                            color = MuseColors.TextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = { downloadAttachment(context, uriString, message.attachmentName) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Unduh",
                        tint = MuseColors.Teal,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuoteBlock(label: String, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .background(MuseColors.SurfaceSand, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .background(MuseColors.Teal, RoundedCornerShape(2.dp))
        )
        Column {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MuseColors.Teal
            )
            Text(
                text = text,
                fontSize = 12.sp,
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
                shape = RoundedCornerShape(50),
                color = MuseColors.SurfaceSand
            ) {
                Text(
                    text = message.text,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    fontSize = 11.sp,
                    color = MuseColors.TextSecondary
                )
            }
        }
        return
    }

    if (message.senderId != "user" || member != null) {
        // Balasan akun anggota estafet: rata kiri dengan identitas akun.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = {}, onLongClick = { onReply(message) }),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(member?.accentColor ?: MuseColors.Teal),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member?.initials ?: "?",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${message.senderLabel} • ${formatTime(message.epochMs)}",
                    fontSize = 10.sp,
                    color = MuseColors.TextMuted,
                    modifier = Modifier.padding(bottom = 2.dp, start = 2.dp)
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
                            topEnd = 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 18.dp
                        ),
                        color = MuseColors.SurfaceWhite,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Text(
                            text = message.text,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            color = MuseColors.TextPrimary,
                            fontSize = 14.sp
                        )
                    }
                }
                if (message.attachmentUri != null) {
                    AttachmentView(message = message, onOpenAttachment = onOpenAttachment)
                }
            }
            Spacer(modifier = Modifier.width(32.dp))
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { onReply(message) }),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(horizontalAlignment = Alignment.End) {
            if (message.replyToText != null) {
                QuoteBlock(
                    label = message.replyToLabel ?: "",
                    text = message.replyToText
                )
            }
            if (message.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 4.dp
                    ),
                    color = MuseColors.Teal
                ) {
                    Text(
                        text = message.text,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        color = MuseColors.OnTeal,
                        fontSize = 14.sp
                    )
                }
            }
            if (message.attachmentUri != null) {
                AttachmentView(message = message, onOpenAttachment = onOpenAttachment)
            }
            Text(
                text = "${message.senderLabel} • ${formatTime(message.epochMs)}",
                fontSize = 10.sp,
                color = MuseColors.TextMuted,
                modifier = Modifier.padding(top = 2.dp, end = 4.dp)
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
    dialogTitle: String = "Buat Grup Lokal",
    confirmLabel: String = "Buat Grup"
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIds by remember { mutableStateOf(initialSelectedIds) }
    // Anggota grup = semua akun yang sudah login (status Sesi Aktif), tanpa batas jumlah.
    val loginAccounts = accounts.filter { it.status == AccountStatus.ACTIVE }
    // Anggota lama tetap terlihat walau sesinya sedang tidak aktif.
    val pickerAccounts = remember(accounts, initialSelectedIds) {
        (accounts.filter { it.id in initialSelectedIds } + loginAccounts).distinctBy { it.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama grup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Pilih anggota:",
                    fontWeight = FontWeight.Bold,
                    color = MuseColors.TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { selectedIds = pickerAccounts.map { it.id }.toSet() },
                        shape = RoundedCornerShape(50),
                        color = MuseColors.TealBg,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Text(
                            text = "Pilih semua",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MuseColors.TextPrimary
                        )
                    }
                    Text(
                        text = "${selectedIds.size} dipilih dari ${pickerAccounts.size} akun",
                        fontSize = 11.sp,
                        color = MuseColors.TextSecondary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                if (pickerAccounts.isEmpty()) {
                    Text(
                        text = "Belum ada akun yang login. Buka akun dulu di tab Akun sampai statusnya Sesi Aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) MuseColors.TealBg else Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text(
                                                text = account.initials,
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = account.label,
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
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name.trim(), selectedIds.toList()) },
                enabled = name.isNotBlank() && selectedIds.isNotEmpty()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun formatTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date(epochMs))
}
