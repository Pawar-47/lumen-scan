package com.lumenscan.app.ui.scanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumenscan.app.imaging.AutoCaptureScorer
import com.lumenscan.app.imaging.FrameQuality
import com.lumenscan.app.imaging.FrameScoring
import com.lumenscan.app.imaging.Quad
import com.lumenscan.app.imaging.QuadDetector
import com.lumenscan.app.imaging.toQuad
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/**
 * CAM-001 … CAM-020 and SCN-010 … SCN-014: CameraX preview, still capture and frame analysis.
 *
 * Binding and unbinding are lifecycle-scoped, so the camera is released when the scanner leaves the
 * composition (CAM-018), and a failure to bind surfaces as visible text instead of a black frame
 * (CAM-015). [captureSignal] is a monotonically increasing counter: incrementing it takes one photo.
 *
 * [flashEnabled] drives the camera **torch** while the scanner is open (CAM-011). It is deliberately
 * not just a capture flash mode: the user wants light on the page to frame it, not a burst at the
 * moment of capture, and a torch also makes the preview and the analysis stream bright enough for the
 * detector to work in a dim room. A lens without a flash unit reports failure, which is ignored.
 *
 * When [autoCaptureEnabled] is on, an [ImageAnalysis] stream scores every frame for sharpness,
 * steadiness and page coverage; [onQuality] reports that score for the shutter UI and [onAutoCapture]
 * fires once a page has been framed steadily for [AutoCaptureScorer.REQUIRED_STABLE_FRAMES] frames,
 * with a repeat guard so a single held page cannot produce a burst of photographs. A page that is
 * only partly in shot never qualifies.
 *
 * The preview and the analysis stream are both pinned to 4:3, so the outline drawn over the
 * viewfinder lands exactly on the page it came from instead of drifting with a different crop.
 */
@Composable
fun CameraPane(
    captureSignal: Int,
    lensFacing: Int,
    flashEnabled: Boolean,
    autoCaptureEnabled: Boolean,
    nextOutputFile: () -> File,
    onCaptured: (File) -> Unit,
    onAutoCapture: () -> Unit,
    onQuality: (FrameQuality) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val captureHolder = remember { arrayOfNulls<ImageCapture>(1) }
    val analysisHolder = remember { arrayOfNulls<ImageAnalysis>(1) }
    val cameraHolder = remember { mutableStateOf<Camera?>(null) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scorer = remember { AutoCaptureScorer() }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
    val qualityState = remember { mutableStateOf(FrameQuality()) }

    // Callbacks and the preference can change while the analyzer is alive; these keep it current.
    val currentCaptured by rememberUpdatedState(onCaptured)
    val currentAutoCapture by rememberUpdatedState(onAutoCapture)
    val currentQuality by rememberUpdatedState(onQuality)
    val currentError by rememberUpdatedState(onError)
    val currentAutoEnabled by rememberUpdatedState(autoCaptureEnabled)

    val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    DisposableEffect(Unit) {
        onDispose {
            analysisHolder[0]?.clearAnalyzer()
            runCatching { cameraHolder.value?.cameraControl?.enableTorch(false) }
            executor.shutdown()
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(lensFacing, hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        cameraHolder.value = null
        try {
            val provider = ProcessCameraProvider.getInstance(context).await(context)
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            if (!provider.hasCamera(selector)) {
                onError("No camera available for this direction")
                return@LaunchedEffect
            }
            val preview = Preview.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build()
            val analysis = ImageAnalysis.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(
                        analysisExecutor,
                        FrameAnalyzer(
                            scorer = scorer,
                            autoCaptureEnabled = { currentAutoEnabled },
                            onQuality = { quality ->
                                qualityState.value = quality
                                currentQuality(quality)
                            },
                            onAutoCapture = { currentAutoCapture() },
                            onError = { message -> currentError(message) },
                            mainExecutor = mainExecutor
                        )
                    )
                }
            provider.unbindAll()
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, analysis)
            captureHolder[0] = imageCapture
            analysisHolder[0] = analysis
            cameraHolder.value = camera
        } catch (error: Throwable) {
            onError(error.message ?: "Camera could not start")
        }
    }

    // CAM-011: keep the torch in sync with the UI toggle, and drop it when the camera is rebound.
    LaunchedEffect(flashEnabled, lensFacing) {
        val camera = cameraHolder.value ?: return@LaunchedEffect
        runCatching { camera.cameraControl.enableTorch(flashEnabled) }
    }
    LaunchedEffect(cameraHolder.value) {
        val camera = cameraHolder.value ?: return@LaunchedEffect
        runCatching { camera.cameraControl.enableTorch(flashEnabled) }
    }

    LaunchedEffect(captureSignal) {
        if (captureSignal == 0) return@LaunchedEffect
        val capture = captureHolder[0] ?: return@LaunchedEffect
        val target = nextOutputFile()
        val options = ImageCapture.OutputFileOptions.Builder(target).build()
        try {
            capture.takePicture(
                options,
                executor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        onCaptured(target)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onError(exception.message ?: "Capture failed")
                    }
                }
            )
        } catch (error: Throwable) {
            onError(error.message ?: "Capture failed")
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        DetectionOverlay(
            quality = qualityState.value,
            modifier = Modifier.fillMaxSize()
        )
        if (!hasPermission) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Camera permission is required to scan", color = Color.White)
            }
        }
    }
}

/**
 * Draws the detected page outline over the viewfinder.
 *
 * The preview uses [PreviewView.ScaleType.FILL_CENTER], so the 4:3 camera image is scaled to cover
 * the view and centre-cropped. Reproducing that transform here is what keeps the outline on the page
 * instead of drifting sideways on a tall screen.
 */
@Composable
private fun DetectionOverlay(quality: FrameQuality, modifier: Modifier = Modifier) {
    val quad = quality.quad
    Canvas(modifier = modifier) {
        if (quad == null) return@Canvas
        val frameAspect = 4f / 3f
        val scale = max(size.width / frameAspect, size.height)
        val drawnWidth = frameAspect * scale
        val drawnHeight = scale
        val offsetX = (size.width - drawnWidth) / 2f
        val offsetY = (size.height - drawnHeight) / 2f

        fun point(at: Int): Offset {
            val corner = quad.corners[at]
            return Offset(offsetX + corner.x * drawnWidth, offsetY + corner.y * drawnHeight)
        }

        val path = Path().apply {
            val first = point(0)
            moveTo(first.x, first.y)
            for (index in 1 until 4) {
                val next = point(index)
                lineTo(next.x, next.y)
            }
            close()
        }

        // Amber while the page is cut off or too far away, white once it is a good shot.
        val good = quality.documentFill >= FrameScoring.FILL_GOOD && !quality.clipped
        val colour = if (good) Color(0xFF7CE3B1) else Color(0xFFFFC24B)
        drawPath(path, colour.copy(alpha = 0.10f))
        drawPath(path, colour, style = Stroke(width = 2.5f))
        for (index in 0 until 4) {
            val corner = point(index)
            drawCircle(colour, radius = 5f, center = corner)
        }
    }
}

/**
 * Scores the luminance plane of every analysed frame. The grid is deliberately small (≤160 px on the
 * long edge) so a 30 fps stream costs a few hundred microseconds; the page outline is only redrawn
 * every third frame and reused in between.
 */
private class FrameAnalyzer(
    private val scorer: AutoCaptureScorer,
    private val autoCaptureEnabled: () -> Boolean,
    private val onQuality: (FrameQuality) -> Unit,
    private val onAutoCapture: () -> Unit,
    private val onError: (String) -> Unit,
    private val mainExecutor: Executor
) : ImageAnalysis.Analyzer {

    private var frameIndex = 0
    private var lastAutoCaptureAt = 0L
    private var measuredFill = 0f
    private var measuredClipped = false
    private var measuredQuad: Quad? = null

    override fun analyze(image: ImageProxy) {
        try {
            val grid = luminanceGrid(image)
            if (grid == null) {
                image.close()
                return
            }
            frameIndex++
            val detectNow = frameIndex == 1 || frameIndex % 3 == 0
            if (detectNow) {
                val detection = runCatching {
                    // Straight from the luminance grid: the old path built and recycled a Bitmap for
                    // every third frame, which is tens of megabytes a minute of pure garbage.
                    QuadDetector.detectDetailed(grid.luma, grid.width, grid.height)
                }.getOrNull()
                if (detection != null) {
                    measuredFill = detection.coverage
                    measuredClipped = detection.clipped
                    measuredQuad = detection.quad.toQuad()
                } else {
                    // No page, no fill, no outline: a stale outline would keep auto-capture armed.
                    measuredFill = 0f
                    measuredClipped = false
                    measuredQuad = null
                }
            }

            val quality = scorer.evaluate(
                luma = grid.luma,
                width = grid.width,
                height = grid.height,
                measuredFill = if (detectNow) measuredFill else null,
                clipped = measuredClipped,
                quad = measuredQuad
            )

            if (frameIndex % 2 == 0) {
                val snapshot = quality
                mainExecutor.execute { onQuality(snapshot) }
            }

            val now = System.currentTimeMillis()
            if (quality.ready && autoCaptureEnabled() && now - lastAutoCaptureAt > AUTO_REPEAT_MS) {
                lastAutoCaptureAt = now
                scorer.disarm()
                mainExecutor.execute { onAutoCapture() }
            }
        } catch (error: Throwable) {
            mainExecutor.execute { onError(error.message ?: "Frame analysis failed") }
        } finally {
            image.close()
        }
    }

    private companion object {
        /** Minimum gap between two automatic captures. */
        const val AUTO_REPEAT_MS = 2_500L
    }
}

private class LumaGrid(val luma: IntArray, val width: Int, val height: Int)

/** Samples the Y plane into a small grid, honouring row and pixel stride (no colour conversion). */
private fun luminanceGrid(image: ImageProxy): LumaGrid? {
    val plane = image.planes.getOrNull(0) ?: return null
    val sourceWidth = image.width
    val sourceHeight = image.height
    if (sourceWidth <= 0 || sourceHeight <= 0) return null

    val stepX = (sourceWidth / TARGET_LONG_EDGE).coerceAtLeast(1)
    val stepY = (sourceHeight / TARGET_LONG_EDGE).coerceAtLeast(1)
    val width = (sourceWidth + stepX - 1) / stepX
    val height = (sourceHeight + stepY - 1) / stepY
    if (width < 8 || height < 8) return null

    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val limit = buffer.limit()
    val luma = IntArray(width * height)

    var row = 0
    var y = 0
    while (row < height) {
        val rowStart = y * rowStride
        var column = 0
        var x = 0
        while (column < width) {
            val index = rowStart + x * pixelStride
            luma[row * width + column] = if (index < limit) buffer.get(index).toInt() and 0xFF else 0
            column++
            x += stepX
        }
        row++
        y += stepY
    }
    return LumaGrid(luma, width, height)
}

private const val TARGET_LONG_EDGE = 160

private suspend fun <T> com.google.common.util.concurrent.ListenableFuture<T>.await(context: Context): T =
    suspendCancellableCoroutine { continuation ->
        addListener(
            {
                try {
                    continuation.resume(get())
                } catch (error: Throwable) {
                    continuation.resumeWithException(error)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }
