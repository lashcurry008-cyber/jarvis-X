package com.example.jarvis.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.jarvis.data.AppAliasEntity
import com.example.jarvis.launcher.InstalledAppInfo
import com.example.jarvis.ui.components.StatusPill
import com.example.jarvis.viewmodel.ResearchUiState
import com.example.ui.theme.LocalJarvisColors

@Composable
fun AppsAndResearchScreen(
    installedApps: List<InstalledAppInfo>,
    aliases: List<AppAliasEntity>,
    researchState: ResearchUiState,
    onRefreshApps: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddAlias: (alias: String, packageName: String, urlOrUri: String) -> Unit,
    onDeleteAlias: (Long) -> Unit,
    onRunSearch: (String) -> Unit,
    onSummarizeUrl: (String) -> Unit,
    onOpenBrowserSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    var showResearchTab by remember { mutableStateOf(false) }
    var appFilter by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf(researchState.query) }
    var urlInput by remember { mutableStateOf("") }
    var showAddAlias by remember { mutableStateOf(false) }

    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(appFilter, ignoreCase = true) ||
                it.packageName.contains(appFilter, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        Text("APPS & WEB", style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
        Text(
            "Launch detected apps, manage custom aliases, or research the live web.",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilterChip(
                selected = !showResearchTab,
                onClick = { showResearchTab = false },
                label = { Text("Launcher (${installedApps.size})") },
                leadingIcon = { Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
                selected = showResearchTab,
                onClick = { showResearchTab = true },
                label = { Text("Web Research") },
                leadingIcon = { Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            Spacer(Modifier.weight(1f))
            if (!showResearchTab) {
                IconButton(onClick = { showAddAlias = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add custom alias", tint = cs.primary)
                }
                IconButton(onClick = onRefreshApps) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh installed apps", tint = cs.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (!showResearchTab) {
            OutlinedTextField(
                value = appFilter,
                onValueChange = { appFilter = it },
                placeholder = { Text("Filter installed apps…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (aliases.isNotEmpty()) {
                    item {
                        Text(
                            "CUSTOM ALIASES",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(aliases, key = { "alias_${it.id}" }) { alias ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (alias.urlOrUri.isNotBlank()) onOpenUrl(alias.urlOrUri)
                                    else onLaunchApp(InstalledAppInfo(alias.alias, alias.packageName))
                                },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, tint = cs.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alias.alias, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        alias.urlOrUri.ifBlank { alias.packageName },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onDeleteAlias(alias.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete alias", tint = cs.error)
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "INSTALLED APPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                items(filteredApps, key = { it.packageName }) { app ->
                    val bitmap: Bitmap? = remember(app.packageName) {
                        runCatching { app.icon?.toBitmap(width = 96, height = 96) }.getOrNull()
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLaunchApp(app) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = app.label,
                                    modifier = Modifier.size(36.dp),
                                )
                            } else {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = cs.primary, modifier = Modifier.size(36.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { onLaunchApp(app) }) {
                                Text("Open")
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f),
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Live Web Search", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search DuckDuckGo & Wikipedia…") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onRunSearch(searchQuery) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Search")
                                }
                                OutlinedButton(
                                    onClick = { if (searchQuery.isNotBlank()) onOpenBrowserSearch(searchQuery) },
                                ) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Summarize a Webpage", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                placeholder = { Text("https://example.com/article") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onSummarizeUrl(urlInput) }, modifier = Modifier.weight(1f)) {
                                    Text("Fetch & Summarize")
                                }
                                OutlinedButton(onClick = { if (urlInput.isNotBlank()) onOpenUrl(urlInput) }) {
                                    Text("Open")
                                }
                            }
                        }
                    }
                }

                if (researchState.isLoading) {
                    item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }

                if (!researchState.errorMessage.isNullOrBlank()) {
                    item {
                        StatusPill(text = researchState.errorMessage, accent = cs.error)
                    }
                }

                if (!researchState.statusMessage.isNullOrBlank()) {
                    item {
                        Text(researchState.statusMessage, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    }
                }

                if (researchState.summary.isNotBlank()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                StatusPill(text = "GEMINI SUMMARY", accent = ext.verified)
                                Spacer(Modifier.height(6.dp))
                                Text(researchState.summary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                items(researchState.hits, key = { it.url }) { hit ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(hit.url) },
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(text = hit.source.uppercase(), accent = cs.primary)
                            Text(hit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(hit.snippet, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Text(hit.url, style = MaterialTheme.typography.labelSmall, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (showAddAlias) {
        var aliasName by remember { mutableStateOf("") }
        var aliasUrl by remember { mutableStateOf("") }
        var aliasPkg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAlias = false },
            title = { Text("Add App or Site Alias") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Map phrases like \"Spark AI\" or \"Siddhartha Labs\" to a real app package or HTTPS website.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = aliasName,
                        onValueChange = { aliasName = it },
                        label = { Text("Voice Alias Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = aliasUrl,
                        onValueChange = { aliasUrl = it },
                        label = { Text("Website URL (optional)") },
                        placeholder = { Text("https://…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = aliasPkg,
                        onValueChange = { aliasPkg = it },
                        label = { Text("App Package Name (optional)") },
                        placeholder = { Text("com.example.app") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (aliasName.isNotBlank() && (aliasUrl.isNotBlank() || aliasPkg.isNotBlank())) {
                            onAddAlias(aliasName, aliasPkg, aliasUrl)
                            showAddAlias = false
                        }
                    },
                ) { Text("Save Alias") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAlias = false }) { Text("Cancel") }
            },
        )
    }
}
