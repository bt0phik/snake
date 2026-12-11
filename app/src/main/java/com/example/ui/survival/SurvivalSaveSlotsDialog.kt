package com.example.ui.survival

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.survival.data.SurvivalSlotSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SurvivalSaveSlotsDialog(
    slots: List<SurvivalSlotSummary>,
    onDismiss: () -> Unit,
    onPlaySlot: (Int) -> Unit,
    onCreateSlot: (slotName: String, seedInput: String) -> Unit,
    onRenameSlot: (slotId: Int, newName: String) -> Unit,
    onDeleteSlot: (slotId: Int) -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var showCreateForm by remember(slots.isEmpty()) { mutableStateOf(slots.isEmpty()) }
    var newNameInput by remember { mutableStateOf("") }
    var newSeedInput by remember { mutableStateOf("") }
    var renamingSlot by remember { mutableStateOf<SurvivalSlotSummary?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingSlot by remember { mutableStateOf<SurvivalSlotSummary?>(null) }
    var copiedSeedLabel by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .heightIn(max = 680.dp)
                .testTag("save_slots_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Миры выживания",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Переименовывайте сохранения и задавайте свой сид мира",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("slots_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                copiedSeedLabel?.let { copied ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2B6E57).copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Сид $copied скопирован в буфер обмена",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF2B6E57),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (slots.isNotEmpty() && !showCreateForm) {
                    val latest = slots.first()
                    Button(
                        onClick = { onPlaySlot(latest.slotId) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("continue_latest_slot_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Продолжить: ${latest.slotName} (Ур. ${latest.level})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showCreateForm) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Public, contentDescription = null, tint = Color(0xFF2B6E57))
                                Text(
                                    text = "Создать новый мир",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            OutlinedTextField(
                                value = newNameInput,
                                onValueChange = { newNameInput = it.take(24) },
                                label = { Text("Название слота") },
                                placeholder = { Text("Например: Лесная база") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_slot_name_field")
                            )
                            OutlinedTextField(
                                value = newSeedInput,
                                onValueChange = { newSeedInput = it.take(32) },
                                label = { Text("Сид мира (число или слово)") },
                                placeholder = { Text("Оставьте пустым для случайного сида") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_slot_seed_field")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (slots.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { showCreateForm = false },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Отмена")
                                    }
                                }
                                Button(
                                    onClick = {
                                        onCreateSlot(newNameInput, newSeedInput)
                                        newNameInput = ""
                                        newSeedInput = ""
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6E57)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("create_slot_confirm_button")
                                ) {
                                    Text("Создать и играть")
                                }
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showCreateForm = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_create_slot_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Новый слот с выбором сида")
                    }
                }

                if (slots.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "Сохранённые слоты (${slots.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(slots, key = { it.slotId }) { slot ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slot.slotName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Уровень ${slot.level} • ${formatSlotDate(slot.updatedAtMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Сид: ${slot.seed}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(slot.seed.toString()))
                                                copiedSeedLabel = slot.seed.toString()
                                            },
                                            modifier = Modifier.size(48.dp).testTag("slot_copy_seed_${slot.slotId}")
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать сид")
                                        }
                                        IconButton(
                                            onClick = {
                                                renamingSlot = slot
                                                renameText = slot.slotName
                                            },
                                            modifier = Modifier.size(48.dp).testTag("slot_rename_button_${slot.slotId}")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Переименовать")
                                        }
                                        IconButton(
                                            onClick = { deletingSlot = slot },
                                            modifier = Modifier.size(48.dp).testTag("slot_delete_button_${slot.slotId}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Удалить слот",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { onPlaySlot(slot.slotId) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("slot_play_button_${slot.slotId}")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Играть в этом мире")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingSlot?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingSlot = null },
            title = { Text("Переименовать слот") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(24) },
                    label = { Text("Новое название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_slot_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameSlot(target.slotId, renameText)
                        renamingSlot = null
                    },
                    enabled = renameText.isNotBlank(),
                    modifier = Modifier.testTag("rename_slot_confirm")
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingSlot = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    deletingSlot?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSlot = null },
            title = { Text("Удалить сохранение?") },
            text = { Text("Мир «${target.slotName}» (Уровень ${target.level}) будет удалён без возможности восстановления.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSlot(target.slotId)
                        deletingSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("delete_slot_confirm")
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSlot = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

private fun formatSlotDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Новое"
    return SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(timestampMs))
}
