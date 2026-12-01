package com.lumenscan.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumenscan.app.R
import com.lumenscan.app.data.prefs.LibraryLayout
import com.lumenscan.app.data.storage.FileStore
import com.lumenscan.app.ui.LibraryState
import com.lumenscan.app.ui.components.DocumentCard
import com.lumenscan.app.ui.components.EmptyState
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.GlassSearchField
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.components.SectionTitle
import com.lumenscan.app.ui.theme.LumenTheme

/** HOM-001 … HOM-022. */
@Composable
fun HomeScreen(
    state: LibraryState,
    fileStore: FileStore,
    onOpenDocument: (String) -> Unit,
    onScan: () -> Unit,
    onImport: () -> Unit,
    onSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LumenTheme.palette
    val recent = state.documents.take(8)
    val favorites = state.documents.filter { it.isFavorite }.take(8)

    LumenBackground {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Lumen",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                GlassIconButton(icon = Icons.Rounded.Apps, contentDescription = "Tools", onClick = onOpenTools)
                Spacer(Modifier.width(8.dp))
                GlassIconButton(icon = Icons.Rounded.Settings, contentDescription = "Settings", onClick = onOpenSettings)
            }

            Spacer(Modifier.height(18.dp))
            GlassSearchField(value = "", onValueChange = { }, enabled = false, placeholder = "Search documents and text", modifier = Modifier.clip(CircleShape).padding(0.dp))

            Spacer(Modifier.height(16.dp))
            HeroScanCard(onScan = onScan, onImport = onImport)

            Spacer(Modifier.height(22.dp))
            SectionTitle(
                title = stringResource(R.string.home_recent),
                action = if (state.documents.isNotEmpty()) "See all" else null,
                onAction = { if (state.documents.isNotEmpty()) onOpenLibrary() }
            )
            Spacer(Modifier.height(10.dp))

            when {
                state.loading -> com.lumenscan.app.ui.components.LoadingState()
                recent.isEmpty() -> EmptyState(
                    title = stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    icon = Icons.Rounded.Add,
                    actionLabel = stringResource(R.string.action_scan),
                    onAction = onScan
                )
                else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.id }) { document ->
                        DocumentCard(
                            document = document,
                            fileStoreRoot = fileStore,
                            modifier = Modifier.width(150.dp),
                            onOpen = { onOpenDocument(document.id) }
                        )
                    }
                }
            }

            if (favorites.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                SectionTitle(title = stringResource(R.string.home_favorites))
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favorites, key = { it.id }) { document ->
                        DocumentCard(
                            document = document,
                            fileStoreRoot = fileStore,
                            modifier = Modifier.width(150.dp),
                            onOpen = { onOpenDocument(document.id) }
                        )
                    }
                }
            }

            if (state.folders.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                SectionTitle(title = stringResource(R.string.home_folders), action = "Manage", onAction = onOpenLibrary)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.folders.take(4).forEach { folder ->
                        GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${folder.documentCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(110.dp))
        }
    }
}

@Composable
private fun HeroScanCard(onScan: () -> Unit, onImport: () -> Unit) {
    val palette = LumenTheme.palette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)))
            .padding(20.dp)
    ) {
        Column {
            Text(
                text = "Ready when you are",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Text(
                text = "Capture a page, or bring in a photo or PDF you already have.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 4.dp, end = 40.dp)
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickableNoRipple(onScan)
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_scan),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickableNoRipple(onImport)
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_import),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

internal fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick
        )
    )
