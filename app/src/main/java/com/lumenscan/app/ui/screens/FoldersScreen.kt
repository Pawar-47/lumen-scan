package com.lumenscan.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import com.lumenscan.app.data.db.FolderWithCount
import com.lumenscan.app.ui.components.EmptyState
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.GlassSearchField
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.theme.LumenTheme

/** FLD-001 … FLD-018. Folders are a flat-plus-parent tree; deletion never deletes documents. */
@Composable
fun FoldersScreen(
    folders: List<FolderWithCount>,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onOpenFolder: (String) -> Unit
) {
    val palette = LumenTheme.palette
    var showCreate by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<FolderWithCount?>(null) }

    LumenBackground {
        Column(modifier = Modifier.statusBarsPadding().fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.nav_folders),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    icon = Icons.Rounded.CreateNewFolder,
                    contentDescription = "New folder",
                    onClick = { showCreate = true }
                )
            }
            Spacer(Modifier.height(16.dp))

            if (folders.isEmpty()) {
                EmptyState(
                    title = "No folders yet",
                    body = "Group scans into folders to keep long-term projects tidy.",
                    icon = Icons.Rounded.Folder,
                    actionLabel = "Create folder",
                    onAction = { showCreate = true }
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                            Row(
                                modifier = Modifier
                                    .clickableNoRipple { onOpenFolder(folder.id) }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text(
                                        "${folder.documentCount} document(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.danger,
                                    modifier = Modifier
                                        .clickableNoRipple { pendingDelete = folder }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New folder") },
            text = { GlassSearchField(value = name, onValueChange = { name = it }, placeholder = "Folder name") },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(name)
                    name = ""
                    showCreate = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    pendingDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete \"${folder.name}\"?") },
            text = { Text("The folder is removed. Documents inside stay in your library.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFolder(folder.id)
                    pendingDelete = null
                }) { Text(stringResource(R.string.action_delete), color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
