@file:OptIn(ExperimentalMaterial3Api::class)

package com.patschgoo.apphider.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patschgoo.apphider.data.AppEntry
import com.patschgoo.apphider.shizuku.ShizukuStatus

@Composable
fun AppListScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmRestoreAll by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = if (message.undo != null) "Undo" else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
        }
    }

    val ready = status == ShizukuStatus.READY

    Scaffold(
        topBar = {
            TopBar(
                hiddenCount = state.hiddenCount,
                showProtected = state.showProtected,
                onRefresh = {
                    viewModel.refreshShizuku()
                    viewModel.reload()
                },
                onToggleProtected = { viewModel.setShowProtected(!state.showProtected) },
                onRestoreAll = { confirmRestoreAll = true },
                canRestore = ready,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(query = state.query, onQueryChange = viewModel::setQuery)
            FilterChips(selected = state.filter, onSelect = viewModel::setFilter)

            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                AppList(
                    state = state,
                    status = status,
                    viewModel = viewModel,
                )
            }
        }
    }

    if (confirmRestoreAll) {
        AlertDialog(
            onDismissRequest = { confirmRestoreAll = false },
            title = { Text("Restore all apps?") },
            text = { Text("This shows every app that AppHider hid. Apps you hid some other way are left alone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestoreAll = false
                    viewModel.restoreAll()
                }) { Text("Restore all") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestoreAll = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AppList(state: UiState, status: ShizukuStatus, viewModel: MainViewModel) {
    val ready = status == ShizukuStatus.READY
    val apps = state.visibleApps
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (!ready) {
            item(key = "shizuku-status") {
                ShizukuStatusCard(
                    status = status,
                    onRequestPermission = viewModel::requestShizukuPermission,
                    onCheckAgain = viewModel::refreshShizuku,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        if (state.restoring) {
            item(key = "restoring") {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Restoring apps...", Modifier.padding(start = 12.dp))
                }
            }
        }
        if (apps.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = if (state.query.isBlank()) "No apps here." else "No apps match \"${state.query}\".",
                    modifier = Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(apps, key = { it.packageName }) { app ->
            AppRow(
                app = app,
                enabled = ready && !state.restoring,
                busy = app.packageName in state.busy,
                onSetHidden = { hidden -> viewModel.setHidden(app, hidden) },
                onSetUserProtected = { protect -> viewModel.setUserProtected(app, protect) },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun TopBar(
    hiddenCount: Int,
    showProtected: Boolean,
    onRefresh: () -> Unit,
    onToggleProtected: () -> Unit,
    onRestoreAll: () -> Unit,
    canRestore: Boolean,
) {
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        title = {
            Column {
                Text("AppHider")
                Text(
                    "$hiddenCount hidden",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        actions = {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (showProtected) "Hide protected apps from list" else "Show protected apps in list") },
                        onClick = {
                            menuOpen = false
                            onToggleProtected()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Restore all hidden apps") },
                        enabled = canRestore,
                        onClick = {
                            menuOpen = false
                            onRestoreAll()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text("Search apps or package names") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
    )
}

@Composable
private fun FilterChips(selected: AppFilter, onSelect: (AppFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label) },
            )
        }
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    enabled: Boolean,
    busy: Boolean,
    onSetHidden: (Boolean) -> Unit,
    onSetUserProtected: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        ListItem(
            modifier = Modifier.clickable { menuOpen = true },
            leadingContent = { AppIcon(app.packageName, dimmed = app.isHidden) },
            headlineContent = {
                Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            supportingContent = {
                Column {
                    Text(
                        app.packageName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    when {
                        app.isHidden -> Text(
                            "Hidden",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        app.protectedReason != null -> Text(
                            "Protected: ${app.protectedReason}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
            trailingContent = {
                when {
                    busy -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    // A protected app that is already hidden can still be restored.
                    app.isProtected && !app.isHidden -> Icon(
                        Icons.Filled.Lock,
                        contentDescription = "Protected",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    else -> Switch(
                        checked = app.isHidden,
                        onCheckedChange = onSetHidden,
                        enabled = enabled,
                    )
                }
            },
        )

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (!app.isProtected || app.isHidden) {
                DropdownMenuItem(
                    text = { Text(if (app.isHidden) "Show app" else "Hide app") },
                    enabled = enabled && !busy,
                    onClick = {
                        menuOpen = false
                        onSetHidden(!app.isHidden)
                    },
                )
            }
            if (app.isUserProtected) {
                DropdownMenuItem(
                    text = { Text("Remove from don't-touch list") },
                    onClick = {
                        menuOpen = false
                        onSetUserProtected(false)
                    },
                )
            } else if (!app.isProtected) {
                DropdownMenuItem(
                    text = { Text("Add to don't-touch list") },
                    onClick = {
                        menuOpen = false
                        onSetUserProtected(true)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("App info") },
                onClick = {
                    menuOpen = false
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.parse("package:${app.packageName}"))
                        )
                    }
                },
            )
        }
    }
}
