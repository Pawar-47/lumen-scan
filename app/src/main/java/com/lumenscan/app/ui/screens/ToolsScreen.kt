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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lumenscan.app.R
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.theme.LumenTheme

/** REF-UI-007 tools directory. Only tools that are wired are enabled; the rest say so. */
@Composable
fun ToolsScreen(
    onScanMode: (String) -> Unit,
    onSignatures: () -> Unit
) {
    val palette = LumenTheme.palette

    val tools = listOf(
        Tool(Icons.Rounded.PictureAsPdf, stringResource(R.string.tools_pdf), "Merge, split, compress", available = false),
        Tool(Icons.Rounded.Badge, stringResource(R.string.tools_id), "Front and back in one sheet", available = true, mode = "ID_CARD"),
        Tool(Icons.Rounded.Receipt, stringResource(R.string.tools_receipt), "Long receipts, boosted text", available = true, mode = "RECEIPT"),
        Tool(Icons.Rounded.CreditCard, stringResource(R.string.tools_card), "Fits a card, reads text", available = true, mode = "BUSINESS_CARD"),
        Tool(Icons.Rounded.Book, stringResource(R.string.tools_book), "Facing pages, high resolution", available = true, mode = "BOOK"),
        Tool(Icons.Rounded.Inventory2, stringResource(R.string.tools_whiteboard), "Boards with glare control", available = true, mode = "WHITEBOARD"),
        Tool(Icons.Rounded.Draw, stringResource(R.string.tools_signature), "Draw, save and reuse", available = true, signature = true),
        Tool(Icons.Rounded.TextFields, stringResource(R.string.tools_ocr), "Searchable text from pages", available = true, note = "From a document"),
        Tool(Icons.Rounded.VisibilityOff, stringResource(R.string.tools_redact), "Irreversible redaction", available = false)
    )

    LumenBackground {
        Column(modifier = Modifier.statusBarsPadding().fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.tools_title),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.textPrimary
            )
            Text(
                text = "Specialised capture and document utilities.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 120.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(tools) { tool ->
                    GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                        Column(
                            modifier = Modifier
                                .then(
                                    if (tool.available) {
                                        Modifier.clickableNoRipple {
                                            when {
                                                tool.signature -> onSignatures()
                                                tool.mode != null -> onScanMode(tool.mode)
                                                else -> Unit
                                            }
                                        }
                                    } else Modifier
                                )
                                .padding(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .then(Modifier)
                                    .padding(0.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    tool.icon,
                                    contentDescription = null,
                                    tint = if (tool.available) palette.accent else palette.textTertiary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                tool.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (tool.available) palette.textPrimary else palette.textSecondary
                            )
                            Text(
                                tool.caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary
                            )
                            if (!tool.available) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Not in this build",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textTertiary,
                                    modifier = Modifier
                                        .then(Modifier)
                                        .padding(0.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Tool(
    val icon: ImageVector,
    val title: String,
    val caption: String,
    val available: Boolean,
    val mode: String? = null,
    val signature: Boolean = false,
    val note: String? = null
)
