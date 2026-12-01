package com.lumenscan.app.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lumenscan.app.data.prefs.Enhancement
import com.lumenscan.app.data.repo.PageDraft
import com.lumenscan.app.di.AppContainer
import com.lumenscan.app.imaging.FrameQuality
import com.lumenscan.app.imaging.ImageEnhancer
import com.lumenscan.app.imaging.ImageOrient
import com.lumenscan.app.imaging.PerspectiveCorrector
import com.lumenscan.app.imaging.Quad
import com.lumenscan.app.imaging.QuadDetector
import com.lumenscan.app.ui.components.GlassChip
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.GlassPrimaryButton
import com.lumenscan.app.ui.components.GlassSearchField
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** One captured page before it becomes a database row (SCP-013 … SCP-020). */
data class SessionPage(
    val id: String,
    val file: File,
    val quad: Quad,
    val enhancement: Enhancement,
    val brightness: Float = 0f,
    val contrast: Float = 0f
)

/**
 * SCP-001 … SCP-020, SCN-001 … SCN-025.
 *
 * A scan session is pure in-memory state over files in the original directory. Nothing reaches the
 * database until the user confirms, so cancelling a session can never corrupt an existing document
 * (SCP-016 / NAV-010). Pages are processed on the way out, not on the way in, which keeps capture
 * latency low and lets the user change their mind about an enhancement per page.
 */
@Composable
fun ScannerScreen(
    container: AppContainer,
    autoCapture: Boolean,
    defaultEnhancement: Enhancement,
    onFinished: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LumenTheme.palette

    val sessionId = remember { "session-${UUID.randomUUID()}" }
    val sessionDir = remember { File(container.fileStore.originalDir(), sessionId).apply { mkdirs() } }
    val pages = remember { mutableStateListOf<SessionPage>() }

    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        granted = result
    }
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var captureSignal by remember { mutableIntStateOf(0) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flash by remember { mutableStateOf(false) }
    var reviewMode by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var documentName by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var frameQuality by remember { mutableStateOf(FrameQuality()) }

    fun addPage(file: File) {
        scope.launch {
            val page = withContext(Dispatchers.IO) {
                val bitmap = ImageOrient.decodeUpright(file, 1600)
                val quad = bitmap?.let { QuadDetector.detect(it) } ?: Quad.FULL
                bitmap?.recycle()
                SessionPage(
                    id = file.nameWithoutExtension,
                    file = file,
                    quad = quad,
                    enhancement = defaultEnhancement
                )
            }
            pages.add(page)
            selectedIndex = pages.lastIndex
            reviewMode = true
        }
    }

    fun updatePage(transform: (SessionPage) -> SessionPage) {
        if (selectedIndex !in pages.indices) return
        pages[selectedIndex] = transform(pages[selectedIndex])
    }

    fun save() {
        if (pages.isEmpty()) return
        scope.launch {
            saving = true
            val result = withContext(Dispatchers.IO) {
                val drafts = pages.mapIndexed { index, page ->
                    val source = ImageOrient.decodeUpright(page.file, ImageEnhancer.EXPORT_MAX)
                        ?: error("Could not read page ${index + 1}")
                    val flattened = if (page.quad.isValid() && page.quad != Quad.FULL) {
                        PerspectiveCorrector.correct(source, page.quad)
                    } else source
                    val enhanced = ImageEnhancer.enhance(
                        source = flattened,
                        mode = page.enhancement,
                        brightness = page.brightness,
                        contrast = page.contrast,
                        maxDimension = ImageEnhancer.EXPORT_MAX
                    )
                    val target = File(sessionDir, "${page.id}-processed.jpg")
                    // A silently failed write used to leave a page row pointing at nothing, which
                    // made the document look empty and produced an empty PDF.
                    check(ImageOrient.writeJpeg(enhanced, target)) {
                        "Page ${index + 1} could not be written to storage"
                    }
                    if (enhanced !== source) enhanced.recycle()
                    if (flattened !== source) flattened.recycle()
                    source.recycle()
                    PageDraft(
                        id = page.id,
                        originalPath = page.file.absolutePath,
                        processedPath = target.absolutePath,
                        enhancement = page.enhancement,
                        cornersJson = page.quad.toJson(),
                        width = 0,
                        height = 0
                    )
                }
                container.documents.saveScan(documentName, drafts)
            }
            saving = false
            result.onSuccess { documentId ->
                // The repository copied every page into the document's own directory, so the
                // session scratch files are no longer referenced by anything.
                sessionDir.deleteRecursively()
                onFinished(documentId)
            }.onFailure { errorMessage = it.message ?: "Could not save this scan" }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (!reviewMode) {
            if (granted) {
                CameraPane(
                    captureSignal = captureSignal,
                    lensFacing = lensFacing,
                    flashEnabled = flash,
                    autoCaptureEnabled = autoCapture,
                    nextOutputFile = { File(sessionDir, "${UUID.randomUUID()}.jpg") },
                    onCaptured = { file -> addPage(file) },
                    onAutoCapture = { if (!saving) captureSignal++ },
                    onQuality = { frameQuality = it },
                    onError = { errorMessage = it },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(icon = Icons.Rounded.Close, contentDescription = "Close scanner", onClick = {
                        sessionDir.deleteRecursively()
                        onClose()
                    })
                    Spacer(Modifier.weight(1f))
                    GlassChip(label = if (autoCapture) "Auto-framing" else "Manual", selected = true) { }
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(
                        icon = if (flash) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Toggle flash",
                        onClick = { flash = !flash }
                    )
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch camera",
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = when {
                            !autoCapture && frameQuality.clipped -> "Move back — the page is cut off"
                            !autoCapture -> "Align the page, then capture"
                            frameQuality.ready -> "Capturing — hold still"
                            frameQuality.clipped -> "Move back — the page is cut off"
                            frameQuality.stableRun > 0 -> "Hold still…"
                            else -> "Align the page — it captures when the shot is sharp"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    if (autoCapture) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier
                                .width(160.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(frameQuality.progress.coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .background(if (frameQuality.ready) palette.accent else Color.White.copy(alpha = 0.85f))
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (pages.isNotEmpty()) {
                                GlassChip(label = "Review ${pages.size}", selected = false) {
                                    reviewMode = true
                                    selectedIndex = pages.lastIndex
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .then(
                                    Modifier.clickableNoRippleCamera {
                                        if (!saving) captureSignal++
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(if (autoCapture && frameQuality.ready) palette.accent else Color(0xFF2F6BFF))
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            if (pages.isEmpty()) {
                                Text(
                                    text = "Single page",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            ReviewStage(
                pages = pages,
                selectedIndex = selectedIndex,
                saving = saving,
                onSelect = { selectedIndex = it },
                onQuad = { quad -> updatePage { it.copy(quad = quad) } },
                onEnhancement = { value -> updatePage { it.copy(enhancement = value) } },
                onBrightness = { value -> updatePage { it.copy(brightness = value) } },
                onContrast = { value -> updatePage { it.copy(contrast = value) } },
                onAddPage = { reviewMode = false },
                onDelete = {
                    val page = pages.getOrNull(selectedIndex) ?: return@ReviewStage
                    pages.removeAt(selectedIndex)
                    page.file.delete()
                    selectedIndex = selectedIndex.coerceAtMost(pages.lastIndex.coerceAtLeast(0))
                    if (pages.isEmpty()) reviewMode = false
                },
                onReviewDone = {
                    if (pages.isEmpty()) {
                        reviewMode = false
                    } else {
                        documentName = ""
                        showSaveDialog = true
                    }
                },
                onBack = { reviewMode = false }
            )
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save ${pages.size} page scan") },
            text = {
                GlassSearchField(
                    value = documentName,
                    onValueChange = { documentName = it },
                    placeholder = "Name (optional)"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSaveDialog = false
                    save()
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }

    if (saving) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            com.lumenscan.app.ui.components.LoadingState(label = "Processing pages…")
        }
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Scan problem") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun ReviewStage(
    pages: List<SessionPage>,
    selectedIndex: Int,
    saving: Boolean,
    onSelect: (Int) -> Unit,
    onQuad: (Quad) -> Unit,
    onEnhancement: (Enhancement) -> Unit,
    onBrightness: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onAddPage: () -> Unit,
    onDelete: () -> Unit,
    onReviewDone: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LumenTheme.palette
    val page = pages.getOrNull(selectedIndex) ?: return
    var cropMode by remember { mutableStateOf(false) }

    val preview by produceState<Bitmap?>(null, page.file, page.enhancement, page.brightness, page.contrast, page.quad) {
        value = withContext(Dispatchers.Default) {
            val upright = ImageOrient.decodeUpright(page.file, ImageEnhancer.PREVIEW_MAX) ?: return@withContext null
            val flattened = if (page.quad.isValid() && page.quad != Quad.FULL) {
                PerspectiveCorrector.correct(upright, page.quad)
            } else upright
            ImageEnhancer.enhance(
                source = flattened,
                mode = page.enhancement,
                brightness = page.brightness,
                contrast = page.contrast,
                maxDimension = ImageEnhancer.PREVIEW_MAX
            )
        }
    }

    val rawPreview by produceState<Bitmap?>(null, page.file, cropMode) {
        if (!cropMode) return@produceState
        value = withContext(Dispatchers.IO) { ImageOrient.decodeUpright(page.file, 1200) }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(icon = Icons.Rounded.Close, contentDescription = "Back to camera", onClick = onBack)
            Spacer(Modifier.weight(1f))
            GlassChip(label = "Crop", selected = cropMode) { cropMode = true }
            Spacer(Modifier.width(8.dp))
            GlassChip(label = "Look", selected = !cropMode) { cropMode = false }
            Spacer(Modifier.weight(1f))
            GlassIconButton(
                icon = Icons.Rounded.Check,
                contentDescription = "Done",
                tint = palette.accent,
                onClick = { if (!saving) onReviewDone() }
            )
        }

        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(MaterialTheme.shapes.large)
                .background(Color(0xFF101218)),
            contentAlignment = Alignment.Center
        ) {
            if (cropMode) {
                val raw = rawPreview
                if (raw != null) {
                    CropEditor(bitmap = raw, quad = page.quad, onQuadChange = onQuad, modifier = Modifier.fillMaxSize())
                } else {
                    com.lumenscan.app.ui.components.LoadingState()
                }
            } else {
                val image = preview
                if (image != null) {
                    androidx.compose.foundation.Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = "Page preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    com.lumenscan.app.ui.components.LoadingState()
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Enhancement.entries) { option ->
                GlassChip(
                    label = option.name.lowercase().replace('_', ' '),
                    selected = page.enhancement == option
                ) { onEnhancement(option) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bright", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.width(54.dp))
            Slider(value = page.brightness, onValueChange = onBrightness, valueRange = -0.5f..0.5f, modifier = Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Contrast", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.width(54.dp))
            Slider(value = page.contrast, onValueChange = onContrast, valueRange = -0.5f..0.5f, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassIconButton(icon = Icons.Rounded.Add, contentDescription = "Add page", onClick = onAddPage)
            Text(
                text = "${selectedIndex + 1} of ${pages.size}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.75f)
            )
            Spacer(Modifier.weight(1f))
            GlassPrimaryButton(text = "Save scan", onClick = { if (!saving) onReviewDone() })
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Remove this page",
            style = MaterialTheme.typography.labelMedium,
            color = palette.danger,
            modifier = Modifier.clickableNoRippleCamera(onDelete).padding(6.dp)
        )
    }
}

private fun Modifier.clickableNoRippleCamera(onClick: () -> Unit): Modifier =
    this.then(
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick
        )
    )
