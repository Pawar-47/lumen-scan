package com.lumenscan.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumenscan.app.di.AppContainer
import com.lumenscan.app.imaging.ImageOrient
import com.lumenscan.app.ui.components.GlassIconButton
import com.lumenscan.app.ui.components.GlassPrimaryButton
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * SIG-001 … SIG-007.
 *
 * Strokes are kept as platform paths and rendered through `drawIntoCanvas`, so the preview and the
 * saved PNG share exactly one geometry pipeline — what is drawn on screen is what is written to
 * disk. SIG-015 is honoured in the copy: this is a visible signature image, not a cryptographic
 * digital signature.
 */
@Composable
fun SignatureScreen(container: AppContainer, onBack: () -> Unit) {
    val palette = LumenTheme.palette
    val scope = rememberCoroutineScope()
    val signatures by container.documents.observeSignatures().collectAsState(emptyList())

    val strokes = remember { mutableStateListOf<AndroidPath>() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    fun saveSignature() {
        if (strokes.isEmpty()) {
            savedMessage = "Draw a signature first"
            return
        }
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                val width = canvasSize.width.coerceAtLeast(1)
                val height = canvasSize.height.coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bitmap)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.BLACK
                    style = Paint.Style.STROKE
                    strokeWidth = 5f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                strokes.forEach { canvas.drawPath(it, paint) }
                val target = File(container.fileStore.exportDir(), "signature-${UUID.randomUUID()}.png")
                ImageOrient.writePng(bitmap, target)
                bitmap.recycle()
                target
            }
            container.documents.saveSignature("Signature", path)
            strokes.clear()
            savedMessage = "Signature saved to this device"
        }
    }

    LumenBackground {
        Column(modifier = Modifier.statusBarsPadding().fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(icon = Icons.Rounded.ArrowBack, contentDescription = "Back", onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Signature", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        "A visible signature image — not a cryptographic digital signature.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Undo,
                    contentDescription = "Undo stroke",
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }
                )
            }

            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color.White)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { start ->
                                strokes.add(AndroidPath().apply { moveTo(start.x, start.y) })
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                strokes.lastOrNull()?.lineTo(change.position.x, change.position.y)
                            }
                        )
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawIntoCanvas { nativeCanvas ->
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.WHITE
                            style = Paint.Style.STROKE
                            strokeWidth = 3.4f
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }
                        strokes.forEach { nativeCanvas.nativeCanvas.drawPath(it, paint) }
                    }
                    if (strokes.isEmpty()) {
                        drawLine(
                            color = Color(0x22000000),
                            start = Offset(24f, size.height - 40f),
                            end = Offset(size.width - 24f, size.height - 40f),
                            strokeWidth = 1.5f
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPrimaryButton(text = "Save signature", modifier = Modifier.weight(1f), onClick = { saveSignature() })
                GlassIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Clear",
                    size = 50.dp,
                    onClick = { strokes.clear() }
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("Saved signatures", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(signatures, key = { it.id }) { signature ->
                    GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                signature.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Remove",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.danger,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .then(
                                        Modifier.clickable(
                                            interactionSource = null,
                                            indication = null,
                                            onClick = {
                                                scope.launch {
                                                    container.documents.deleteSignature(signature.id, signature.path)
                                                }
                                            }
                                        )
                                    )
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(60.dp)) }
            }
        }
    }

    savedMessage?.let { text ->
        AlertDialog(
            onDismissRequest = { savedMessage = null },
            title = { Text("Signature") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { savedMessage = null }) { Text("OK") } }
        )
    }
}
