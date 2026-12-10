package com.museai.container.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAccountSheet(
    suggestedLabel: String,
    onDismiss: () -> Unit,
    onCreateAndOpen: (label: String, accentId: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var label by remember(suggestedLabel) { mutableStateOf(suggestedLabel) }
    var selectedAccent by remember { mutableStateOf(AccentPreset.TEAL) }
    val trimmedLabel = label.trim()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 540.dp,
        containerColor = MuseColors.SurfaceWhite,
        contentColor = MuseColors.TextPrimary,
        shape = MuseShapes.sheetTop
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Tambah profil akun",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MuseColors.TextPrimary
                )
                Text(
                    text = "Setiap profil memiliki ruang cookie, cache, dan sesi WebView sendiri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.TextSecondary
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { if (it.length <= 32) label = it },
                singleLine = true,
                label = { Text("Nama profil") },
                placeholder = { Text("Contoh: Riset Utama, Studio B") },
                shape = MuseShapes.cardMedium,
                colors = museTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tag warna profil",
                    style = MaterialTheme.typography.labelLarge,
                    color = MuseColors.TextPrimary
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val isSelected = preset == selectedAccent
                        Surface(
                            shape = MuseShapes.cardSmall,
                            color = if (isSelected) {
                                preset.color.copy(alpha = 0.16f)
                            } else {
                                MuseColors.SurfaceSand
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) preset.color else MuseColors.BorderSubtle
                            ),
                            modifier = Modifier
                                .clip(MuseShapes.cardSmall)
                                .clickable(role = Role.RadioButton) {
                                    selectedAccent = preset
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(preset.color)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(1.dp, MuseColors.TextPrimary, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MuseColors.OnAccentAvatar,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) MuseColors.TextPrimary else MuseColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = MuseShapes.cardMedium,
                color = MuseColors.SurfaceSand,
                border = BorderStroke(1.dp, MuseColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MuseColors.Teal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sesi login terisolasi penuh dari akun lain di perangkat ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuseColors.TextSecondary
                    )
                }
            }

            Button(
                onClick = { onCreateAndOpen(trimmedLabel, selectedAccent.id) },
                enabled = trimmedLabel.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MuseShapes.cardMedium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MuseColors.Teal,
                    contentColor = MuseColors.OnTeal,
                    disabledContainerColor = MuseColors.SurfaceSand,
                    disabledContentColor = MuseColors.TextMuted
                )
            ) {
                Text(
                    text = "Buat & buka sesi",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
