package com.lumenscan.app.imaging

import android.graphics.Bitmap
import android.graphics.PointF
import com.lumenscan.app.imaging.geometry.DocumentQuad

/** A detected or user-adjusted document outline, in normalised (0..1) image coordinates. */
data class Quad(val corners: List<PointF>) {

    init {
        require(corners.size == 4) { "A quad needs exactly four corners" }
    }

    val topLeft get() = corners[0]
    val topRight get() = corners[1]
    val bottomRight get() = corners[2]
    val bottomLeft get() = corners[3]

    fun scaledTo(width: Int, height: Int): List<PointF> =
        corners.map { PointF(it.x * width, it.y * height) }

    /** True when the outline reaches the frame border, i.e. the page is only partly in shot. */
    fun touchesBorder(margin: Float = 0.02f): Boolean = corners.any {
        it.x <= margin || it.x >= 1f - margin || it.y <= margin || it.y >= 1f - margin
    }

    fun isValid(): Boolean {
        val top = distance(topLeft, topRight)
        val bottom = distance(bottomLeft, bottomRight)
        val left = distance(topLeft, bottomLeft)
        val right = distance(topRight, bottomRight)
        if (minOf(top, bottom) < 0.12f || minOf(left, right) < 0.12f) return false
        if (maxOf(top, bottom) / minOf(top, bottom) > 2.2f) return false
        if (maxOf(left, right) / minOf(left, right) > 2.2f) return false
        return area() > 0.12f
    }

    /** Shoelace area, so a tilted page measures less than its bounding box (SCN-010, SCN-014). */
    fun area(): Float {
        var total = 0f
        for (i in corners.indices) {
            val a = corners[i]
            val b = corners[(i + 1) % corners.size]
            total += a.x * b.y - b.x * a.y
        }
        return kotlin.math.abs(total) / 2f
    }

    private fun distance(a: PointF, b: PointF): Float =
        kotlin.math.hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

    fun toJson(): String = corners.joinToString(";") { "${it.x},${it.y}" }

    companion object {
        val FULL = Quad(listOf(PointF(0f, 0f), PointF(1f, 0f), PointF(1f, 1f), PointF(0f, 1f)))

        fun fromJson(json: String): Quad? = runCatching {
            val points = json.split(";").map { pair ->
                val (x, y) = pair.split(",")
                PointF(x.toFloat(), y.toFloat())
            }
            Quad(points).takeIf { points.size == 4 }
        }.getOrNull()
    }
}

fun DocumentQuad.toQuad(): Quad = Quad(corners.map { PointF(it.x, it.y) })

fun Quad.toDocumentQuad(): DocumentQuad = DocumentQuad.ordered(
    corners.map { com.lumenscan.app.imaging.geometry.Vec2(it.x, it.y) }
) ?: DocumentQuad.FULL

/**
 * Android adapter around [DocumentDetector] (SCN-006 … SCN-009).
 *
 * The detection maths lives in `imaging.geometry` and is unit-tested on the JVM; this object only
 * bridges `Bitmap` / `PointF` to it. It also offers an `IntArray` entry point so the live camera
 * analyser can score frames without allocating a `Bitmap` every time — the previous version did, and
 * a 30 fps stream therefore churned several megabytes a second through the collector.
 */
object QuadDetector {

    /**
     * Working resolution for a still. 400 px on the long edge is the point where corner precision
     * stops improving on a phone-sized page but the cost stays a few milliseconds.
     */
    private const val WORK_SIZE = 400

    /** Detects the page outline in a still. Returns null when nothing convincing was found. */
    fun detect(bitmap: Bitmap): Quad? {
        val work = ImageEnhancer.scaleTo(bitmap, WORK_SIZE)
        val width = work.width
        val height = work.height
        if (width < 32 || height < 32) {
            if (work !== bitmap) work.recycle()
            return null
        }
        val pixels = IntArray(width * height)
        work.getPixels(pixels, 0, width, 0, 0, width, height)
        if (work !== bitmap) work.recycle()
        val luma = IntArray(pixels.size) { ImageEnhancer.luminance(pixels[it]) }
        return detect(luma, width, height)
    }

    /** Detects from an already-downsampled luminance plane (no Bitmap, no allocation per frame). */
    fun detect(luma: IntArray, width: Int, height: Int): Quad? =
        DocumentDetector.detectQuad(luma, width, height)?.toQuad()

    /** Detects and keeps the diagnostics the camera needs: coverage and whether the page is cut off. */
    fun detectDetailed(luma: IntArray, width: Int, height: Int): DocumentDetector.Detection? =
        DocumentDetector.detect(luma, width, height)

    fun coverage(quad: Quad?): Float = quad?.area() ?: 0f
}
