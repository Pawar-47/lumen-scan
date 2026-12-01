package com.lumenscan.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lumenscan.app.R
import com.lumenscan.app.data.prefs.LibraryLayout
import com.lumenscan.app.data.storage.FileStore
import com.lumenscan.app.ui.LibraryFilter
import com.lumenscan.app.ui.LibraryState
import com.lumenscan.app.ui.SortOrder
import com.lumenscan.app.ui.components.DocumentCard
import com.lumenscan.app.ui.components.DocumentRow
import com.lumenscan.app.ui.components.EmptyState
import com.lumenscan.app.ui.components.GlassChip
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.GlassSearchField
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.theme.LumenTheme

/** DOC-001 … DOC-040, plus multi-selection (DOC-027 … DOC-032). */
@Composable
fun LibraryScreen(
    state: LibraryState,
    fileStore: FileStore,
    onQuery: (String) -> Unit,
    onSort: (SortOrder) -> Unit,
    onToggleOrder: () -> Unit,
    onFilter: (LibraryFilter) -> Unit,
    onLayout: (LibraryLayout) -> Unit,
    onOpenDocument: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onDelete: (List<String>) -> Unit,
    onSelectAll: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onMoveTo: (List<String>, String?) -> Unit
) {
    val palette = LumenTheme.palette
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showFolderDialog by remember { mutableStateOf(false) }

    LumenBackground {
        Column(modifier = Modifier.statusBarsPadding().fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    icon = if (state.layout == LibraryLayout.GRID) Icons.Rounded.GridView else Icons.Rounded.Checklist,
                    contentDescription = "Toggle layout",
                    onClick = { onLayout(if (state.layout == LibraryLayout.GRID) LibraryLayout.LIST else LibraryLayout.GRID) }
                )
            }
            Spacer(Modifier.height(12.dp))
            GlassSearchField(value = state.query, onValueChange = onQuery)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { option ->
                    GlassChip(label = option.name.lowercase().replaceFirstChar { it.uppercase() }, selected = state.filter == option) { onFilter(option) }
                }
                GlassChip(label = "Sort: ${state.sort.name.lowercase().replaceFirstChar { it.uppercase() }}", selected = false) {
                    val next = SortOrder.entries[(state.sort.ordinal + 1) % SortOrder.entries.size]
                    onSort(next)
                }
                GlassChip(label = if (state.ascending) "Ascending" else "Descending", selected = false) { onToggleOrder() }
            }

            if (state.selected.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${state.selected.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(icon = Icons.Rounded.Checklist, contentDescription = "Select all", size = 40.dp, onClick = onSelectAll)
                    GlassIconButton(icon = Icons.Rounded.Star, contentDescription = "Favorite", size = 40.dp) { }
                    GlassIconButton(icon = Icons.Rounded.DriveFileMove, contentDescription = "Move to folder", size = 40.dp) { showMoveDialog = true }
                    GlassIconButton(icon = Icons.Rounded.Delete, contentDescription = "Delete", size = 40.dp, tint = palette.danger) { showDeleteDialog = true }
                }
            }

            Spacer(Modifier.height(12.dp))
            when {
                state.loading -> com.lumenscan.app.ui.components.LoadingState()
                state.visible.isEmpty() -> EmptyState(
                    title = if (state.query.isBlank()) stringResource(R.string.home_empty_title) else "No matches",
                    body = if (state.query.isBlank()) stringResource(R.string.home_empty_body) else "Try a different search term.",
                    actionLabel = if (state.query.isBlank()) stringResource(R.string.action_scan) else null,
                    onAction = { }
                )
                state.layout == LibraryLayout.GRID -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 132.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.visible, key = { it.id }) { document ->
                        DocumentCard(
                            document = document,
                            fileStoreRoot = fileStore,
                            selected = state.selected.contains(document.id),
                            onOpen = {
                                if (state.selected.isEmpty()) onOpenDocument(document.id) else onToggleSelection(document.id)
                            },
                            onLongPress = { onToggleSelection(document.id) }
                        )
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.visible, key = { it.id }) { document ->
                        DocumentRow(
                            document = document,
                            fileStoreRoot = fileStore,
                            selected = state.selected.contains(document.id),
                            onOpen = {
                                if (state.selected.isEmpty()) onOpenDocument(document.id) else onToggleSelection(document.id)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${state.selected.size} document(s)?") },
            text = { Text("This removes the files from this device and cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(state.selected.toList())
                    showDeleteDialog = false
                }) { Text("Delete", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showMoveDialog) {
        // DOC-032 / FLD-008: every row here moves the selection for real, including back to the root.
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move to folder") },
            text = {
                Column {
                    Text(
                        text = "Library root",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clickableNoRipple {
                                onMoveTo(state.selected.toList(), null)
                                showMoveDialog = false
                            }
                    )
                    state.folders.forEach { folder ->
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clickableNoRipple {
                                    onMoveTo(state.selected.toList(), folder.id)
                                    showMoveDialog = false
                                }
                        )
                    }
                    if (state.folders.isEmpty()) {
                        Text("No folders yet — create one below.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveDialog = false; showFolderDialog = true }) { Text("New folder") }
            },
            dismissButton = { TextButton(onClick = { showMoveDialog = false }) { Text("Close") } }
        )
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text(stringResource(R.string.action_rename).let { "New folder" }) },
            text = {
                GlassSearchField(value = newFolderName, onValueChange = { newFolderName = it }, placeholder = "Folder name")
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(newFolderName)
                    newFolderName = ""
                    showFolderDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showFolderDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    Box(Modifier.width(0.dp).height(0.dp))
}
