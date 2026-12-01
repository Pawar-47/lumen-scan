package com.lumenscan.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.lumenscan.app.di.AppContainer
import com.lumenscan.app.imaging.Thumbnails
import com.lumenscan.app.pdf.PdfPageRenderer
import com.lumenscan.app.ui.components.ErrorState
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.LoadingState
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.components.formatBytes
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface PdfOpenState {
    data object Loading : PdfOpenState
    data class Ready(val pageCount: Int) : PdfOpenState
    data class Failed(val message: String) : PdfOpenState
}

/**
 * PDF-V-001 … PDF-V-016. Pages render one at a time as the list scrolls, and the renderer is closed
 * as soon as the screen leaves composition, so an 800-page file never holds more than one bitmap
 * (PDF-V-013, PERF-012).
 */
@Composable
fun PdfViewerScreen(
    container: AppContainer,
    documentId: String,
    onBack: () -> Unit
) {
    val palette = LumenTheme.palette
    val pdfFile = remember(documentId) { container.fileStore.pdfFile(documentId) }
    var error by remember { mutableStateOf<String?>(null) }
    // A missing or empty file used to show "Rendering pages…" forever, which reads as "the app
    // cannot open my document". Now the three outcomes are distinguishable.
    val openState by produceState<PdfOpenState>(PdfOpenState.Loading, pdfFile) {
        value = withContext(Dispatchers.IO) {
            when {
                !pdfFile.exists() || pdfFile.length() == 0L ->
                    PdfOpenState.Failed("This PDF has not been created yet. Use the PDF button on the document to make it.")
                else -> runCatching { PdfPageRenderer.open(pdfFile).use { it.pageCount } }.fold(
                    onSuccess = { count ->
                        if (count > 0) PdfOpenState.Ready(count)
                        else PdfOpenState.Failed("This PDF contains no pages.")
                    },
                    onFailure = { PdfOpenState.Failed(it.message ?: "The file could not be read as a PDF.") }
                )
            }
        }
    }
    val pageCount = (openState as? PdfOpenState.Ready)?.pageCount ?: 0

    LumenBackground {
        Column(Modifier.statusBarsPadding().fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("PDF", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        "$pageCount pages · ${formatBytes(pdfFile.length())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            when {
                error != null -> ErrorState(
                    title = "This PDF could not be opened",
                    message = error ?: "",
                    retryLabel = "Close",
                    onRetry = onBack
                )
                openState is PdfOpenState.Failed -> ErrorState(
                    title = "This PDF could not be opened",
                    message = (openState as PdfOpenState.Failed).message,
                    retryLabel = "Close",
                    onRetry = onBack
                )
                openState is PdfOpenState.Loading -> LoadingState(label = "Rendering pages…")
                else -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(List(pageCount) { it }) { index, _ ->
                        PdfPageImage(pdfFile = pdfFile, index = index, onError = { error = it })
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PdfPageImage(pdfFile: File, index: Int, onError: (String) -> Unit) {
    val bitmap by produceState<Bitmap?>(null, index) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                PdfPageRenderer.open(pdfFile).use { renderer ->
                    val width = renderer.pageSize(index).first.coerceAtLeast(1)
                    renderer.render(index, width.coerceAtMost(1400))
                }
            }.onFailure { onError(it.message ?: "Page $index could not be rendered") }.getOrNull()
        }
    }

    Column {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Page ${index + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().height(240.dp).background(Color(0x11000000)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { LoadingState() }
        }
        Text(
            text = "Page ${index + 1}",
            style = MaterialTheme.typography.labelMedium,
            color = LumenTheme.palette.textTertiary,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    }
}
