package com.lumenscan.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import com.lumenscan.app.data.db.OcrBlockEntity
import com.lumenscan.app.data.db.PageEntity
import com.lumenscan.app.di.AppContainer
import com.lumenscan.app.imaging.ImageOrient
import com.lumenscan.app.imaging.Thumbnails
import com.lumenscan.app.ocr.OcrOutcome
import com.lumenscan.app.pdf.PdfBuilder
import com.lumenscan.app.pdf.PdfTextItem
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.GlassPrimaryButton
import com.lumenscan.app.ui.components.GlassSearchField
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LoadingState
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** EDT-001 … EDT-033, PDF-001 … PDF-026, OCR-012 … OCR-032 and SHR-001 … SHR-011. */
@Composable
fun DocumentScreen(
    container: AppContainer,
    documentId: String,
    pageSize: com.lumenscan.app.data.prefs.PageSize,
    ocrLanguage: String,
    textLayer: Boolean,
    onBack: () -> Unit,
    onOpenPdf: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LumenTheme.palette

    val document by container.documents.observeDocument(documentId).collectAsState(null)
    val pages by container.documents.observePages(documentId).collectAsState(emptyList())

    // Repairs documents saved by a build that kept scan pages in a session scratch folder, so their
    // covers, size and deletion behave like a freshly saved scan. Idempotent.
    LaunchedEffect(documentId) { container.documents.normaliseStorage(documentId) }

    // PAG-003: a drag only reorders a local copy, so a cancelled drag can never scramble the document.
    val gridState = rememberLazyGridState()
    val haptics = LocalHapticFeedback.current
    val pageIds = pages.map { it.id }
    val dragState = remember(gridState) {
        PageDragState(gridState) { ordered ->
            scope.launch { container.documents.reorderPages(documentId, ordered) }
        }
    }
    LaunchedEffect(pageIds) { dragState.sync(pageIds) }
    val displayPages = remember(pages, dragState.order) {
        if (dragState.order.isEmpty()) {
            pages
        } else {
            pages.sortedBy { page ->
                val index = dragState.order.indexOf(page.id)
                if (index < 0) Int.MAX_VALUE else index
            }
        }
    }

    var renameOpen by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var ocrText by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    // Opening a saved page full-screen. Before this existed, tapping a document showed thumbnails
    // and nothing in the app could display an actual page: the "cannot open saved documents" report.
    var viewingPageId by remember { mutableStateOf<String?>(null) }

    // PAG-007 / SCP-019: picked images become pages of this document, appended in pick order.
    val addPagesPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    uris.forEach { uri ->
                        val temp = File(context.cacheDir, "add-${UUID.randomUUID()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            temp.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("A selected image could not be read")
                        container.documents.addPageFromImage(documentId, temp).getOrThrow()
                        temp.delete()
                    }
                }
            }
            busy = false
            outcome.onFailure { message = it.message ?: "Could not add the page" }
        }
    }

    fun exportPdf(openAfter: Boolean) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                val target = container.fileStore.pdfFile(documentId)
                val temp = File(target.parentFile, target.name + ".tmp")
                runCatching {
                    // Every page is resolved at export time, preferring the enhanced file but falling
                    // back to the untouched capture when a derivative is missing.
                    val sources = pages.map { page ->
                        val processed = page.processedPath?.let { File(it) }
                        if (processed != null && processed.exists() && processed.length() > 0) {
                            processed
                        } else {
                            File(page.originalPath)
                        }
                    }
                    require(sources.isNotEmpty()) { "This document has no pages to export" }
                    val options = PdfBuilder.Options(pageSize = pageSize)
                    var recognisedPages = 0

                    if (textLayer) {
                        // PDF-027/PDF-028: one OCR pass per page, written straight into the text
                        // layer. Pages the recogniser cannot read are still exported as images.
                        PdfBuilder.buildSearchable(
                            images = sources,
                            target = temp,
                            options = options,
                            title = document?.name,
                            textFor = { index, bitmap ->
                            when (val outcome = container.ocr.recognize(bitmap, ocrLanguage, index)) {
                                is OcrOutcome.Success -> {
                                    recognisedPages++
                                    outcome.lines.map { line ->
                                        PdfTextItem(
                                            text = line.text,
                                            left = line.box.left.toFloat(),
                                            top = line.box.top.toFloat(),
                                            right = line.box.right.toFloat(),
                                            bottom = line.box.bottom.toFloat()
                                        )
                                    }
                                }
                                else -> emptyList()
                            }
                            }
                        )
                        // No page produced text: redo it as a plain image PDF rather than shipping
                        // an export the user cannot search after paying for the OCR pass.
                        if (recognisedPages == 0) {
                            temp.delete()
                            PdfBuilder.build(sources, temp, options)
                        }
                    } else {
                        PdfBuilder.build(sources, temp, options)
                    }

                    if (target.exists()) target.delete()
                    temp.renameTo(target)
                    target
                }.onFailure { runCatching { temp.delete() } }
            }
            busy = false
            result.onSuccess { pdf ->
                container.documents.attachPdf(documentId, pdf)
                if (openAfter) onOpenPdf(documentId) else shareFile(context, pdf)
            }.onFailure { message = it.message ?: "Could not build the PDF" }
        }
    }

    fun runOcr() {
        scope.launch {
            busy = true
            container.documents.clearOcr(documentId)
            val blocks = mutableListOf<OcrBlockEntity>()
            val texts = mutableListOf<String>()
            var failure: String? = null
            withContext(Dispatchers.IO) {
                pages.forEach { page ->
                    val bitmap = ImageOrient.decodeUpright(File(page.processedPath ?: page.originalPath), 1600)
                    if (bitmap == null) {
                        failure = "Page ${page.position + 1} could not be read"
                        return@forEach
                    }
                    when (val outcome = runBlockingRecognize(container, bitmap, ocrLanguage, page.position)) {
                        is OcrOutcome.Success -> {
                            texts.add(outcome.text)
                            outcome.lines.forEach { line ->
                                blocks.add(
                                    OcrBlockEntity(
                                        id = UUID.randomUUID().toString(),
                                        documentId = documentId,
                                        pagePosition = page.position,
                                        text = line.text,
                                        left = line.box.left,
                                        top = line.box.top,
                                        right = line.box.right,
                                        bottom = line.box.bottom,
                                        languageTag = ocrLanguage,
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                        is OcrOutcome.Unavailable -> failure = outcome.reason
                        is OcrOutcome.Failure -> failure = outcome.message
                    }
                    bitmap.recycle()
                }
                if (blocks.isNotEmpty()) container.documents.saveOcrBlocks(blocks)
            }
            busy = false
            if (texts.isEmpty()) {
                message = failure ?: "No text was found on these pages"
            } else {
                ocrText = texts.joinToString("\n\n")
            }
        }
    }

    LumenBackground {
        Column(modifier = Modifier.statusBarsPadding().fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = document?.name ?: "Document",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "${pages.size} pages · ${document?.type ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                GlassIconButton(
                    icon = if (document?.isFavorite == true) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "Favorite",
                    onClick = {
                        scope.launch { container.documents.setFavorite(documentId, document?.isFavorite != true) }
                    }
                )
                Spacer(Modifier.width(8.dp))
                GlassIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete document",
                    tint = palette.danger,
                    onClick = { confirmDelete = true }
                )
            }

            Spacer(Modifier.height(14.dp))
            if (pages.isEmpty()) {
                com.lumenscan.app.ui.components.EmptyState(
                    title = "No pages",
                    body = "This document has no page images. Import a PDF or scan new pages.",
                    actionLabel = "Rename",
                    onAction = {
                        renameValue = document?.name ?: ""
                        renameOpen = true
                    }
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 132.dp),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 160.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(displayPages, key = { it.id }) { page ->
                        PageTile(
                            page = page,
                            modifier = Modifier
                                .zIndex(if (dragState.draggingId == page.id) 1f else 0f)
                                .graphicsLayer {
                                    val shift = dragState.translationFor(page.id)
                                    translationX = shift.x
                                    translationY = shift.y
                                    shadowElevation = if (dragState.draggingId == page.id) 16f else 0f
                                }
                                .pointerInput(page.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            dragState.start(page.id)
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragState.drag(amount)
                                        },
                                        onDragEnd = { dragState.commit() },
                                        onDragCancel = { dragState.cancel() }
                                    )
                                },
                            onOpen = { viewingPageId = page.id },
                            onRotate = { direction ->
                                scope.launch {
                                    container.documents.updatePage(page.copy(rotationDegrees = ((page.rotationDegrees + direction) + 360) % 360))
                                }
                            },
                            onDelete = {
                                scope.launch { container.documents.deletePage(documentId, page.id) }
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassPrimaryButton(
                    text = "PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    modifier = Modifier.weight(1f),
                    onClick = { exportPdf(openAfter = true) }
                )
                GlassIconButton(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = "Add page from gallery",
                    size = 50.dp,
                    onClick = { addPagesPicker.launch("image/*") }
                )
                GlassIconButton(icon = Icons.Rounded.TextFields, contentDescription = "Extract text", size = 50.dp, onClick = { runOcr() })
                GlassIconButton(icon = Icons.Rounded.Share, contentDescription = "Share PDF", size = 50.dp, onClick = { exportPdf(openAfter = false) })
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    val viewerPages = displayPages
    val viewerIndex = viewerPages.indexOfFirst { it.id == viewingPageId }
    if (viewerIndex >= 0) {
        PageViewer(
            page = viewerPages[viewerIndex],
            position = viewerIndex,
            total = viewerPages.size,
            onPrevious = { viewingPageId = viewerPages[(viewerIndex - 1 + viewerPages.size) % viewerPages.size].id },
            onNext = { viewingPageId = viewerPages[(viewerIndex + 1) % viewerPages.size].id },
            onClose = { viewingPageId = null }
        )
    }

    if (busy) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) { LoadingState(label = "Working…") }
    }

    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("Rename document") },
            text = { GlassSearchField(value = renameValue, onValueChange = { renameValue = it }, placeholder = "Document name") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.documents.renameDocument(documentId, renameValue) }
                    renameOpen = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameOpen = false }) { Text("Cancel") } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this document?") },
            text = { Text("Its pages, PDF and recognised text are removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        container.documents.delete(listOf(documentId))
                        onBack()
                    }
                }) { Text("Delete", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }

    ocrText?.let { text ->
        AlertDialog(
            onDismissRequest = { ocrText = null },
            title = { Text("Recognised text") },
            text = {
                Column {
                    Text(
                        text = text.take(1200),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Lumen OCR", text))
                    ocrText = null
                    message = "Text copied to the clipboard"
                }) { Text("Copy") }
            },
            dismissButton = { TextButton(onClick = { ocrText = null }) { Text("Close") } }
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Lumen") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun PageTile(
    page: PageEntity,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onRotate: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LumenTheme.palette
    val bitmap by produceState<Bitmap?>(null, page.id, page.rotationDegrees, page.processedPath) {
        value = withContext(Dispatchers.IO) {
            val file = File(page.processedPath ?: page.originalPath)
            Thumbnails.load(file, 360)
        }
    }

    Column(modifier = modifier) {
        GlassSurface(modifier = Modifier.fillMaxWidth().aspectRatio(0.74f), shape = MaterialTheme.shapes.medium) {
            Box(
                Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onOpen),
                contentAlignment = Alignment.Center
            ) {
                val image = bitmap
                if (image != null) {
                    androidx.compose.foundation.Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = "Page ${page.position + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = page.rotationDegrees.toFloat() }
                            .clip(MaterialTheme.shapes.medium)
                    )
                } else {
                    Text("${page.position + 1}", style = MaterialTheme.typography.labelMedium, color = palette.textTertiary)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.RotateLeft,
                contentDescription = "Rotate left",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp).clip(CircleShape).then(clickableMod { onRotate(-90) })
            )
            Icon(
                Icons.Rounded.RotateRight,
                contentDescription = "Rotate right",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp).clip(CircleShape).then(clickableMod { onRotate(90) })
            )
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Rounded.Delete,
                contentDescription = "Delete page",
                tint = palette.danger,
                modifier = Modifier.size(20.dp).clip(CircleShape).then(clickableMod(onDelete))
            )
        }
    }
}

/**
 * Full-screen reader for one saved page (PAG-001, PAG-009). Fills the screen, keeps the page in
 * proportion, and steps through the document with the arrows. Tap the background or the close button
 * to return to the grid.
 */
@Composable
private fun PageViewer(
    page: PageEntity,
    position: Int,
    total: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LumenTheme.palette
    val bitmap by produceState<Bitmap?>(null, page.id, page.rotationDegrees) {
        value = withContext(Dispatchers.IO) {
            Thumbnails.load(File(page.processedPath ?: page.originalPath), 1400)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0D12))
            .statusBarsPadding()
    ) {
        val image = bitmap
        if (image != null) {
            androidx.compose.foundation.Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Page ${position + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 56.dp)
                    .graphicsLayer { rotationZ = page.rotationDegrees.toFloat() }
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingState(label = "Opening page…")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(icon = Icons.Rounded.Close, contentDescription = "Close page", onClick = onClose)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${position + 1} of $total",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary
            )
        }

        if (total > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(icon = Icons.Rounded.ChevronLeft, contentDescription = "Previous page", onClick = onPrevious)
                GlassIconButton(icon = Icons.Rounded.ChevronRight, contentDescription = "Next page", onClick = onNext)
            }
        }
    }
}

private fun clickableMod(onClick: () -> Unit): Modifier =
    Modifier.clickable(interactionSource = null, indication = null, onClick = onClick)

/**
 * PAG-003 drag-to-reorder.
 *
 * The grid geometry is snapshotted when the drag begins, so the target cell is decided from stable
 * viewport rectangles while the pages themselves are reordered behind the finger. The dragged tile is
 * then translated by the difference between where it started and where its new slot now draws, which
 * keeps it under the finger instead of jumping cell by cell.
 */
private class PageDragState(
    private val gridState: LazyGridState,
    private val onCommit: (List<String>) -> Unit
) {
    private class Cell(val key: String, val index: Int, val offset: Offset, val size: IntSize)

    var order by mutableStateOf<List<String>>(emptyList())
    var draggingId by mutableStateOf<String?>(null)
        private set

    private var translation by mutableStateOf(Offset.Zero)
    private var cells: List<Cell> = emptyList()
    private var orderAtStart: List<String> = emptyList()

    fun sync(ids: List<String>) {
        if (draggingId == null && order != ids) order = ids
    }

    fun start(id: String) {
        cells = gridState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
            val key = info.key as? String ?: return@mapNotNull null
            Cell(
                key = key,
                index = info.index,
                offset = Offset(info.offset.x.toFloat(), info.offset.y.toFloat()),
                size = info.size
            )
        }
        orderAtStart = order
        draggingId = id
        translation = Offset.Zero
    }

    fun drag(delta: Offset) {
        val id = draggingId ?: return
        translation += delta
        val origin = cells.firstOrNull { it.key == id } ?: return
        val pointer = Offset(
            origin.offset.x + origin.size.width / 2f + translation.x,
            origin.offset.y + origin.size.height / 2f + translation.y
        )
        val target = cells.firstOrNull { cell ->
            pointer.x >= cell.offset.x && pointer.x <= cell.offset.x + cell.size.width &&
                pointer.y >= cell.offset.y && pointer.y <= cell.offset.y + cell.size.height
        } ?: return
        val from = order.indexOf(id)
        val to = order.indexOf(target.key)
        if (from < 0 || to < 0 || from == to) return
        val next = order.toMutableList()
        next.removeAt(from)
        next.add(to.coerceIn(0, next.size), id)
        order = next
    }

    fun translationFor(id: String): Offset {
        if (draggingId != id) return Offset.Zero
        val origin = cells.firstOrNull { it.key == id } ?: return Offset.Zero
        val slot = cells.firstOrNull { it.index == order.indexOf(id) } ?: return translation
        return translation + (origin.offset - slot.offset)
    }

    fun commit() {
        val ids = order
        draggingId = null
        translation = Offset.Zero
        cells = emptyList()
        if (ids.isNotEmpty()) onCommit(ids)
    }

    fun cancel() {
        draggingId = null
        translation = Offset.Zero
        cells = emptyList()
        order = orderAtStart
    }
}

private suspend fun runBlockingRecognize(
    container: AppContainer,
    bitmap: Bitmap,
    language: String,
    pagePosition: Int
): OcrOutcome = container.ocr.recognize(bitmap, language, pagePosition)

private fun shareFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF"))
    }
}
