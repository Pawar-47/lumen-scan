package com.lumenscan.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumenscan.app.data.db.DocumentEntity
import com.lumenscan.app.imaging.CoverArt
import com.lumenscan.app.imaging.Thumbnails
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** UI-COMP-007 / UI-COMP-009: one card design used by Home, Library and Folders. */
@Composable
fun DocumentCard(
    document: DocumentEntity,
    fileStoreRoot: com.lumenscan.app.data.storage.FileStore,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onOpen: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val palette = LumenTheme.palette

    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, document.id, document.updatedAt) {
        value = withContext(Dispatchers.IO) {
            val cover = CoverArt.coverFile(fileStoreRoot, document.id)
            cover?.let { Thumbnails.load(it, 420)?.asImageBitmap() }
        }
    }

    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        strong = selected
    ) {
        Column(
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.74f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (palette.isDark) Color(0xFF1B1F2A) else Color(0xFFF2F4FA)),
                contentAlignment = Alignment.Center
            ) {
                val image = bitmap
                if (image != null) {
                    androidx.compose.foundation.Image(
                        bitmap = image,
                        contentDescription = document.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(0.74f)
                    )
                } else {
                    Text(
                        text = document.type.take(3),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textTertiary
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (document.isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = document.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Text(
                text = "${document.pageCount} pg · ${formatDate(document.updatedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** DOC-009: compact list row. */
@Composable
fun DocumentRow(
    document: DocumentEntity,
    fileStoreRoot: com.lumenscan.app.data.storage.FileStore,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onOpen: () -> Unit
) {
    val palette = LumenTheme.palette
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, document.id, document.updatedAt) {
        value = withContext(Dispatchers.IO) {
            val cover = CoverArt.coverFile(fileStoreRoot, document.id)
            cover?.let { Thumbnails.load(it, 180)?.asImageBitmap() }
        }
    }

    GlassSurface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), strong = selected) {
        Row(
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (palette.isDark) Color(0xFF1B1F2A) else Color(0xFFF2F4FA)),
                contentAlignment = Alignment.Center
            ) {
                val image = bitmap
                if (image != null) {
                    androidx.compose.foundation.Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(58.dp)
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    document.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${document.pageCount} pages · ${formatDate(document.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            if (document.isFavorite) {
                Icon(Icons.Rounded.Star, contentDescription = "Favorite", tint = palette.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

fun formatDate(epochMillis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(epochMillis))

fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%d KB", bytes / 1024)
    else -> "$bytes B"
}
