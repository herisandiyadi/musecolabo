package com.museai.container.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.museai.container.DownloadStatus
import com.museai.container.DownloadTaskState
import com.museai.container.MuseDownloadController

@Composable
fun DownloadProgressOverlay(
    tasks: List<DownloadTaskState>,
    onCancel: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onOpenFile: (DownloadTaskState) -> Unit,
    modifier: Modifier = Modifier
) {
    var cachedTasks by remember { mutableStateOf<List<DownloadTaskState>>(emptyList()) }
    if (tasks.isNotEmpty()) {
        cachedTasks = tasks
    }
    val visibleList = if (tasks.isNotEmpty()) tasks else cachedTasks

    AnimatedVisibility(
        visible = tasks.isNotEmpty(),
        enter = slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = slideOutVertically(
            targetOffsetY = { it / 2 },
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 150)),
        modifier = modifier
    ) {
        Surface(
            shape = MuseShapes.cardLarge,
            color = MuseColors.SurfaceGlass,
            border = BorderStroke(1.dp, MuseColors.BorderStrong),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val displayed = visibleList.takeLast(2).asReversed()
                displayed.forEachIndexed { index, task ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MuseColors.BorderSubtle)
                        )
                    }
                    DownloadProgressTaskRow(
                        task = task,
                        onCancel = { onCancel(task.id) },
                        onDismiss = { onDismiss(task.id) },
                        onOpenFile = { onOpenFile(task) }
                    )
                }

                if (visibleList.size > 2) {
                    Text(
                        text = "+${visibleList.size - 2} unduhan lainnya",
                        style = MaterialTheme.typography.labelSmall,
                        color = MuseColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressTaskRow(
    task: DownloadTaskState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenFile: () -> Unit
) {
    val statusIcon = when (task.status) {
        DownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
        DownloadStatus.FAILED, DownloadStatus.CANCELED -> Icons.Rounded.ErrorOutline
        DownloadStatus.RUNNING -> Icons.Rounded.Download
    }
    val statusTint = when (task.status) {
        DownloadStatus.COMPLETED, DownloadStatus.RUNNING -> MuseColors.Teal
        DownloadStatus.FAILED, DownloadStatus.CANCELED -> MuseColors.Pink
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (task.status == DownloadStatus.FAILED) MuseColors.PinkBg else MuseColors.TealBg
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = task.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when (task.status) {
                    DownloadStatus.RUNNING -> task.detail.ifBlank {
                        MuseDownloadController.formatProgressDetail(task.downloadedBytes, task.totalBytes)
                    }
                    DownloadStatus.COMPLETED -> task.detail.ifBlank { "Selesai diunduh" }
                    DownloadStatus.FAILED -> task.detail.ifBlank { "Unduhan gagal" }
                    DownloadStatus.CANCELED -> "Dibatalkan"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (task.status == DownloadStatus.FAILED) MuseColors.PinkDeep else MuseColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (task.status == DownloadStatus.COMPLETED && task.savedUri != null) {
                Surface(
                    shape = MuseShapes.pill,
                    color = MuseColors.TealBg,
                    border = BorderStroke(1.dp, MuseColors.TealSoft),
                    modifier = Modifier
                        .clip(MuseShapes.pill)
                        .clickable(onClick = onOpenFile)
                ) {
                    Text(
                        text = "Buka",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MuseColors.TealInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            IconButton(
                onClick = if (task.status == DownloadStatus.RUNNING) onCancel else onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = if (task.status == DownloadStatus.RUNNING) {
                        "Batalkan unduhan"
                    } else {
                        "Tutup"
                    },
                    tint = MuseColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        when (task.status) {
            DownloadStatus.RUNNING -> {
                val fraction = task.progressFraction
                if (fraction != null) {
                    val animatedProgress by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(durationMillis = 120),
                        label = "download_progress_anim"
                    )
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MuseColors.Teal,
                        trackColor = MuseColors.SurfaceSand,
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MuseColors.Teal,
                        trackColor = MuseColors.SurfaceSand,
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            DownloadStatus.COMPLETED -> {
                LinearProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = MuseColors.Teal,
                    trackColor = MuseColors.SurfaceSand,
                    strokeCap = StrokeCap.Round
                )
            }

            DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                Spacer(modifier = Modifier.height(1.dp))
            }
        }
    }
}
