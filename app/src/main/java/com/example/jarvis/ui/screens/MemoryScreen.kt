package com.example.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarvis.data.ExecutionLogEntity
import com.example.jarvis.data.MemoryEntryEntity
import com.example.jarvis.ui.components.StatusPill
import com.example.ui.theme.LocalJarvisColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MEMORY_CATEGORIES = listOf("Preference", "Project", "Routine", "App", "Language")

@Composable
fun MemoryScreen(
    memoryEnabled: Boolean,
    memories: List<MemoryEntryEntity>,
    logs: List<ExecutionLogEntity>,
    onToggleMemoryEnabled: () -> Unit,
    onAddMemory: (category: String, key: String, value: String) -> Unit,
    onUpdateMemory: (MemoryEntryEntity) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    var showLogsTab by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryEntryEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        Text("MEMORY & LOGS", style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
        Text(
            "Control what Jarvis X remembers and audit every executed action.",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Personal Memory", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    Text(
                        if (memoryEnabled) "Enabled — approved facts personalize answers" else "Disabled — Jarvis will not recall saved facts",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = memoryEnabled,
                    onCheckedChange = { onToggleMemoryEnabled() },
                    modifier = Modifier.testTag("memory_master_switch"),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilterChip(
                selected = !showLogsTab,
                onClick = { showLogsTab = false },
                label = { Text("Memories (${memories.size})") },
                leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_memories"),
            )
            FilterChip(
                selected = showLogsTab,
                onClick = { showLogsTab = true },
                label = { Text("Action Logs (${logs.size})") },
                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_logs"),
            )
            Spacer(Modifier.weight(1f))
            if (!showLogsTab) {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_memory_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add memory", tint = cs.primary)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (!showLogsTab) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (memories.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(20.dp),
                            ) {
                                Text("No memories saved yet.", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Tap + or tell Jarvis: \"Remember my main project is Jarvis X\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(memories, key = { it.id }) { mem ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StatusPill(text = mem.category.uppercase(), accent = cs.primary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(mem.key, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(mem.value, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                }
                                IconButton(
                                    onClick = { editingMemory = mem },
                                    modifier = Modifier.testTag("edit_memory_${mem.id}"),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit memory", tint = cs.primary)
                                }
                                IconButton(
                                    onClick = { onDeleteMemory(mem.id) },
                                    modifier = Modifier.testTag("delete_memory_${mem.id}"),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", tint = cs.error)
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { confirmClearHistory = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_chat_history_button"),
                    ) {
                        Text("Clear Conversation History", color = cs.error)
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (logs.isEmpty()) {
                    item {
                        Text(
                            "No executed actions logged yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        val color = when (log.resultStatus) {
                            "SUCCESS" -> ext.verified
                            "FAILED" -> cs.error
                            "CANCELLED", "UNSUPPORTED" -> cs.onSurfaceVariant
                            else -> ext.warning
                        }
                        val time = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(log.timestamp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    StatusPill(text = "${log.toolName} • ${log.resultStatus}", accent = color)
                                    Text(time, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                Text(log.command, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(log.detail, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        TextButton(onClick = onClearLogs, modifier = Modifier.fillMaxWidth()) {
                            Text("Clear Audit Logs", color = cs.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MemoryEditorDialog(
            title = "Add Approved Memory",
            initialCategory = "Preference",
            initialKey = "",
            initialValue = "",
            onDismiss = { showAddDialog = false },
            onSave = { cat, k, v ->
                onAddMemory(cat, k, v)
                showAddDialog = false
            },
        )
    }

    editingMemory?.let { mem ->
        MemoryEditorDialog(
            title = "Edit Memory",
            initialCategory = mem.category,
            initialKey = mem.key,
            initialValue = mem.value,
            onDismiss = { editingMemory = null },
            onSave = { cat, k, v ->
                onUpdateMemory(mem.copy(category = cat, key = k, value = v))
                editingMemory = null
            },
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear conversation history?") },
            text = { Text("This removes all saved chat turns from this device. Your saved memories and tasks remain intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        confirmClearHistory = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                ) { Text("Clear") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    title: String,
    initialCategory: String,
    initialKey: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onSave: (category: String, key: String, value: String) -> Unit,
) {
    var category by remember { mutableStateOf(initialCategory) }
    var key by remember { mutableStateOf(initialKey) }
    var value by remember { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    MEMORY_CATEGORIES.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Label (e.g., Favorite IDE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Value") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (key.isNotBlank() && value.isNotBlank()) onSave(category, key, value)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
