package com.lumenscan.app.ui.scanner

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumenscan.app.imaging.Quad
import android.graphics.PointF
import kotlin.math.hypot

/**
 * SCN-016: drag the four corners. Coordinates live in normalised image space so the result is
 * independent of the preview size, and the whole editor is one Canvas with nearest-corner hit
 * testing — no per-handle composables to keep in sync.
 */
@Composable
fun CropEditor(
    bitmap: Bitmap,
    quad: Quad,
    onQuadChange: (Quad) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var activeCorner by remember { mutableStateOf(-1) }

    val handleRadius = 18f

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(bitmap, quad) {
                    detectDragGestures(
                        onDragStart = { position ->
                            if (canvasSize.width == 0 || canvasSize.height == 0) return@detectDragGestures
                            val placed = fitRect(bitmap.width, bitmap.height, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                            var closest = -1
                            var best = Float.MAX_VALUE
                            quad.corners.forEachIndexed { index, corner ->
                                val px = placed.left + corner.x * placed.width
                                val py = placed.top + corner.y * placed.height
                                val distance = hypot((position.x - px).toDouble(), (position.y - py).toDouble())
                                if (distance < best) {
                                    best = distance.toFloat()
                                    closest = index
                                }
                            }
                            activeCorner = if (best <= handleRadius * 3f) closest else -1
                        },
                        onDragEnd = { activeCorner = -1 },
                        onDragCancel = { activeCorner = -1 },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (activeCorner < 0 || canvasSize.width == 0) return@detectDragGestures
                            val placed = fitRect(bitmap.width, bitmap.height, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                            val corners = quad.corners.toMutableList()
                            val current = corners[activeCorner]
                            val nx = (current.x + dragAmount.x / placed.width).coerceIn(0f, 1f)
                            val ny = (current.y + dragAmount.y / placed.height).coerceIn(0f, 1f)
                            corners[activeCorner] = PointF(nx, ny)
                            onQuadChange(Quad(corners))
                        }
                    )
                }
        ) {
            val placed = fitRect(bitmap.width, bitmap.height, size.width, size.height)
            val image = bitmap.asImageBitmap()
            drawImage(
                image = image,
                dstOffset = androidx.compose.ui.unit.IntOffset(placed.left.toInt(), placed.top.toInt()),
                dstSize = IntSize(placed.width.toInt(), placed.height.toInt())
            )

            val points = quad.corners.map { corner ->
                Offset(placed.left + corner.x * placed.width, placed.top + corner.y * placed.height)
            }

            val outline = Path().apply {
                moveTo(points[0].x, points[0].y)
                lineTo(points[1].x, points[1].y)
                lineTo(points[2].x, points[2].y)
                lineTo(points[3].x, points[3].y)
                close()
            }
            drawPath(outline, color = Color.White, style = Stroke(width = 2.5f))
            drawPath(outline, color = Color(0x332F6BFF))

            points.forEach { point ->
                drawCircle(color = Color.White, radius = 9f, center = point)
                drawCircle(color = Color(0xFF2F6BFF), radius = 6f, center = point)
            }
        }
    }
}

/** Letterboxes [imageWidth]×[imageHeight] inside the canvas, preserving aspect ratio. */
private fun fitRect(imageWidth: Int, imageHeight: Int, canvasWidth: Float, canvasHeight: Float): RectLike {
    if (imageWidth <= 0 || imageHeight <= 0) return RectLike(0f, 0f, 0f, 0f)
    val scale = minOf(canvasWidth / imageWidth, canvasHeight / imageHeight)
    val width = imageWidth * scale
    val height = imageHeight * scale
    return RectLike((canvasWidth - width) / 2f, (canvasHeight - height) / 2f, width, height)
}

private data class RectLike(val left: Float, val top: Float, val width: Float, val height: Float)
