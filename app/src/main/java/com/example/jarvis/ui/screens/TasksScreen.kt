package com.example.jarvis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.jarvis.data.TaskItemEntity
import com.example.jarvis.data.TaskType
import com.example.jarvis.ui.components.StatusPill
import com.example.ui.theme.LocalJarvisColors

@Composable
fun TasksScreen(
    tasks: List<TaskItemEntity>,
    onAddTask: (title: String, details: String, type: TaskType) -> Unit,
    onToggleTask: (TaskItemEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onAskJarvis: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    var selectedFilter by remember { mutableStateOf<TaskType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TaskItemEntity?>(null) }

    val filtered = remember(tasks, selectedFilter) {
        if (selectedFilter == null) tasks else tasks.filter { it.type == selectedFilter?.name }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = cs.primary,
                contentColor = cs.onPrimary,
                modifier = Modifier.testTag("add_task_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add task or note")
            }
        },
        modifier = modifier,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Text("PRODUCTIVITY", style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
            Text(
                "Notes, to-dos, reminders, and study plans stored locally.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All (${tasks.size})") },
                    modifier = Modifier.testTag("task_filter_all"),
                )
                TaskType.entries.forEach { t ->
                    FilterChip(
                        selected = selectedFilter == t,
                        onClick = { selectedFilter = t },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("task_filter_${t.name.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            tint = cs.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "No items here yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap + or tell Jarvis: \"Remind me to study Kotlin at 8 PM\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val type = TaskType.entries.firstOrNull { it.name == item.type } ?: TaskType.TODO
                        val icon = when (type) {
                            TaskType.NOTE -> Icons.Rounded.NoteAlt
                            TaskType.TODO -> Icons.Rounded.TaskAlt
                            TaskType.REMINDER -> Icons.Rounded.NotificationsActive
                            TaskType.ALARM -> Icons.Rounded.Alarm
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                IconButton(
                                    onClick = { onToggleTask(item) },
                                    modifier = Modifier.testTag("toggle_task_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (item.isCompleted) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = "Toggle completion",
                                        tint = if (item.isCompleted) ext.verified else cs.primary,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                                        StatusPill(text = type.label.uppercase(), accent = cs.primary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else null,
                                        color = if (item.isCompleted) cs.onSurfaceVariant else cs.onSurface,
                                    )
                                    if (item.details.isNotBlank()) {
                                        Text(
                                            text = item.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onAskJarvis("Help me plan or complete this ${type.label}: ${item.title}. ${item.details}") },
                                    modifier = Modifier.testTag("ask_task_${item.id}"),
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Plan with Jarvis", tint = cs.primary)
                                }
                                IconButton(
                                    onClick = { pendingDelete = item },
                                    modifier = Modifier.testTag("delete_task_${item.id}"),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete item", tint = cs.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(selectedFilter ?: TaskType.TODO) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Productivity Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        TaskType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_title_input"),
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Details / time / notes") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_details_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddTask(title, details, type)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_task_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ${item.type.lowercase()}?") },
            text = { Text("Remove \"${item.title}\" permanently from local storage?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTask(item.id)
                        pendingDelete = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = cs.error),
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}
