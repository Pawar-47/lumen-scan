package com.lumenscan.app.imaging

import com.lumenscan.app.imaging.geometry.DocumentQuad
import com.lumenscan.app.imaging.geometry.QuadGeometry
import com.lumenscan.app.imaging.geometry.Vec2
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Automatic document outline detection (SCN-006 … SCN-009).
 *
 * Approach, in the order the references converge on:
 *
 * 1. **Denoise.** A small separable box blur removes sensor noise and JPEG blocking, which otherwise
 *    scatter Otsu's threshold and leave a ragged mask.
 * 2. **Segment the paper.** Otsu's threshold over the luminance grid, plus a few neighbours on both
 *    sides (a page in half shadow, or a grey desk under a white page, moves the histogram). The
 *    candidate that looks most like a *photographed page* wins, rather than the first one that
 *    survives the gates.
 * 3. **Take the largest solid blob.** Connected components on the bright mask; components that are
 *    tiny, hollow or degenerate are rejected.
 * 4. **Fit a quadrilateral.** Convex hull of the blob's boundary, reduced to four dominant corners,
 *    then each side is re-fitted by least squares and neighbouring lines intersected. That recovers a
 *    *tilted* page — the thing a projection-profile detector can never do.
 * 5. **Validate and score.** Convexity, angle, aspect, area and solidity gates, plus a check that
 *    each fitted side actually sits on a luminance edge. A blob whose sides are not edges is a
 *    shadow or a bright wall, not a page.
 * 6. **Report clipping.** A page whose outline reaches the frame border is only partly visible. The
 *    quad is still returned (it is the best crop available), but [Detection.clipped] is set so the
 *    camera never auto-captures half a sheet — the exact failure reported from a real phone.
 *
 * The whole routine is pure Kotlin over an `IntArray` luminance plane: no OpenCV, no JNI, no native
 * build, and unit-testable on the JVM (see `DocumentDetectorTest`).
 */
object DocumentDetector {

    /** Below this share of the frame a blob is a sticky note, not the page. */
    const val MIN_AREA_FRACTION = 0.08f

    /** Above this share the mask is the whole frame, which tells us nothing. */
    const val MAX_AREA_FRACTION = 0.97f

    /** Blob area over quad area; a real page is nearly filled by its own outline. */
    const val MIN_SOLIDITY = 0.72f

    /** A page corner is never this sharp. */
    const val MIN_ANGLE_DEGREES = 42f

    /** How close to the frame border (normalised) counts as "touching the edge". */
    const val BORDER_MARGIN = 0.02f

    /** Luma step across a side that counts as a real page edge. */
    private const val MIN_EDGE_STEP = 14

    /** Boundary points kept for hull fitting, after uniform subsampling. */
    private const val MAX_BOUNDARY_POINTS = 2400

    private const val MIN_WORK_SIZE = 32

    data class Detection(
        val quad: DocumentQuad,
        val coverage: Float,
        val score: Float,
        val clipped: Boolean
    )

    fun detectQuad(luma: IntArray, width: Int, height: Int): DocumentQuad? = detect(luma, width, height)?.quad

    fun detect(luma: IntArray, width: Int, height: Int): Detection? {
        if (width < MIN_WORK_SIZE || height < MIN_WORK_SIZE) return null
        if (luma.size < width * height) return null

        val smooth = boxBlur(luma, width, height)
        val otsu = otsuThreshold(smooth, width, height)
        if (otsu <= 4 || otsu >= 251) return null

        var best: Detection? = null
        // The ladder around the Otsu threshold is what makes this work on a real photo. A page that
        // is bright on one side and in shadow on the other splits into two blobs at a high threshold
        // and resolves into one page at a lower one; the candidate scoring below then decides which
        // of those is the actual sheet, instead of trusting a single threshold.
        val thresholds = intArrayOf(
            (otsu * 1.12f).toInt(),
            otsu,
            (otsu * 0.88f).toInt(),
            (otsu * 0.76f).toInt(),
            (otsu * 0.64f).toInt()
        )
        for (raw in thresholds) {
            val threshold = raw.coerceIn(6, 249)
            val candidate = detectWithThreshold(smooth, width, height, threshold) ?: continue
            if (best == null || candidate.score > best.score) best = candidate
        }
        return best
    }

    private fun detectWithThreshold(luma: IntArray, width: Int, height: Int, threshold: Int): Detection? {
        val count = width * height
        val mask = BooleanArray(count)
        var covered = 0
        for (index in 0 until count) {
            if (luma[index] > threshold) {
                mask[index] = true
                covered++
            }
        }
        val coverage = covered.toFloat() / count
        if (coverage < MIN_AREA_FRACTION || coverage > MAX_AREA_FRACTION) return null

        val labels = IntArray(count)
        var bestLabel = 0
        var bestCount = 0
        var bestBounds = IntArray(4)
        val stack = IntArray(count)
        var label = 0
        for (start in 0 until count) {
            if (!mask[start] || labels[start] != 0) continue
            label++
            var top = 0
            stack[top++] = start
            labels[start] = label
            var componentCount = 0
            var minX = width
            var maxX = 0
            var minY = height
            var maxY = 0
            while (top > 0) {
                val current = stack[--top]
                val y = current / width
                val x = current - y * width
                componentCount++
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (x > 0 && mask[current - 1] && labels[current - 1] == 0) {
                    labels[current - 1] = label
                    stack[top++] = current - 1
                }
                if (x < width - 1 && mask[current + 1] && labels[current + 1] == 0) {
                    labels[current + 1] = label
                    stack[top++] = current + 1
                }
                if (y > 0 && mask[current - width] && labels[current - width] == 0) {
                    labels[current - width] = label
                    stack[top++] = current - width
                }
                if (y < height - 1 && mask[current + width] && labels[current + width] == 0) {
                    labels[current + width] = label
                    stack[top++] = current + width
                }
            }
            if (componentCount > bestCount) {
                bestCount = componentCount
                bestLabel = label
                bestBounds = intArrayOf(minX, minY, maxX, maxY)
            }
        }
        if (bestLabel == 0) return null

        val areaFraction = bestCount.toFloat() / count
        if (areaFraction < MIN_AREA_FRACTION) return null
        if (areaFraction > MAX_AREA_FRACTION) return null

        val boundary = boundaryPoints(labels, bestLabel, width, height, bestBounds)
        if (boundary.size < 12) return null

        val hull = QuadGeometry.convexHull(boundary)
        if (hull.size < 4) return null
        val simplified = QuadGeometry.simplifyToQuad(hull) ?: return null
        val ordered = DocumentQuad.ordered(simplified) ?: return null
        val refined = QuadGeometry.refine(hull, ordered.corners, tolerance = 0.12f) ?: ordered.corners
        val quad = DocumentQuad.ordered(refined) ?: return null

        return validate(quad, areaFraction, luma, width, height)
    }

    private fun boundaryPoints(
        labels: IntArray,
        label: Int,
        width: Int,
        height: Int,
        bounds: IntArray
    ): List<Vec2> {
        val minX = (bounds[0] - 1).coerceAtLeast(0)
        val minY = (bounds[1] - 1).coerceAtLeast(0)
        val maxX = (bounds[2] + 1).coerceAtMost(width - 1)
        val maxY = (bounds[3] + 1).coerceAtMost(height - 1)
        val points = ArrayList<Vec2>(256)
        for (y in minY..maxY) {
            val row = y * width
            for (x in minX..maxX) {
                val index = row + x
                if (labels[index] != label) continue
                val edge = x == 0 || y == 0 || x == width - 1 || y == height - 1 ||
                    labels[index - 1] != label || labels[index + 1] != label ||
                    labels[index - width] != label || labels[index + width] != label
                if (edge) points.add(Vec2(x.toFloat() / width, y.toFloat() / height))
            }
        }
        if (points.size <= MAX_BOUNDARY_POINTS) return points
        val stride = (points.size / MAX_BOUNDARY_POINTS).coerceAtLeast(1)
        val sampled = ArrayList<Vec2>(MAX_BOUNDARY_POINTS)
        var index = 0
        while (index < points.size) {
            sampled.add(points[index])
            index += stride
        }
        return sampled
    }

    private fun validate(
        quad: DocumentQuad,
        blobFraction: Float,
        luma: IntArray,
        width: Int,
        height: Int
    ): Detection? {
        if (!quad.isConvex()) return null
        val area = quad.area()
        if (area < MIN_AREA_FRACTION || area > MAX_AREA_FRACTION) return null
        if (quad.minInteriorAngle() < MIN_ANGLE_DEGREES) return null
        val aspect = quad.aspectRatio()
        if (aspect > 4.5f) return null
        val solidity = blobFraction / area
        if (solidity < MIN_SOLIDITY) return null

        // A page has edges. Without this, a bright patch of desk or wall passes every geometric
        // gate and gets cropped as if it were paper.
        val support = edgeSupport(luma, width, height, quad)
        if (support < 0.35f) return null

        val coverage = area.coerceIn(0f, 1f)
        val shape = shapeFactor(quad)
        val score = sqrt(coverage) * solidity * shape * (0.55f + 0.45f * support)
        return Detection(
            quad = quad,
            coverage = coverage,
            score = score,
            clipped = touchesBorder(quad, BORDER_MARGIN)
        )
    }

    /** Fraction of the four sides that lie on a luminance step of at least [MIN_EDGE_STEP]. */
    fun edgeSupport(luma: IntArray, width: Int, height: Int, quad: DocumentQuad): Float {
        val corners = quad.corners
        val steps = 40
        var supported = 0
        var total = 0
        for (side in 0 until 4) {
            val a = corners[side]
            val b = corners[(side + 1) % 4]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val length = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
            if (length < 1e-4f) continue
            val nx = -dy / length
            val ny = dx / length
            for (step in 1 until steps) {
                val t = step / steps.toFloat()
                val px = a.x + dx * t
                val py = a.y + dy * t
                val ox = nx * 2.5f / width
                val oy = ny * 2.5f / height
                val first = sample(luma, width, height, px + ox, py + oy)
                val second = sample(luma, width, height, px - ox, py - oy)
                if (abs(first - second) >= MIN_EDGE_STEP) supported++
                total++
            }
        }
        if (total == 0) return 0f
        return supported.toFloat() / total
    }

    /** True when any corner is within [margin] of the frame edge: the page is only partly in shot. */
    fun touchesBorder(quad: DocumentQuad, margin: Float = BORDER_MARGIN): Boolean =
        quad.corners.any {
            it.x <= margin || it.x >= 1f - margin || it.y <= margin || it.y >= 1f - margin
        }

    /** Rewards a page-like aspect ratio and near-square corners. */
    private fun shapeFactor(quad: DocumentQuad): Float {
        val aspect = quad.aspectRatio()
        val aspectScore = when {
            aspect in 1.15f..2.05f -> 1f
            aspect in 0.85f..2.4f -> 0.92f
            else -> 0.8f
        }
        val angleScore = if (quad.minInteriorAngle() >= 60f) 1f else 0.9f
        return aspectScore * angleScore
    }

    private fun sample(luma: IntArray, width: Int, height: Int, x: Float, y: Float): Int {
        val ix = (x * width).toInt().coerceIn(0, width - 1)
        val iy = (y * height).toInt().coerceIn(0, height - 1)
        return luma[iy * width + ix]
    }

    /** Separable box blur, radius scaled to the grid, edges clamped. */
    private fun boxBlur(luma: IntArray, width: Int, height: Int): IntArray {
        if (width < 8 || height < 8) return luma
        val radius = (minOf(width, height) / 120).coerceIn(1, 3)
        val window = radius * 2 + 1
        val horizontal = IntArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            var sum = 0
            for (offset in -radius..radius) sum += luma[row + offset.coerceIn(0, width - 1)]
            for (x in 0 until width) {
                horizontal[row + x] = sum / window
                sum += luma[row + (x + radius + 1).coerceAtMost(width - 1)]
                sum -= luma[row + (x - radius).coerceAtLeast(0)]
            }
        }
        val out = IntArray(width * height)
        for (x in 0 until width) {
            var sum = 0
            for (offset in -radius..radius) sum += horizontal[offset.coerceIn(0, height - 1) * width + x]
            for (y in 0 until height) {
                out[y * width + x] = sum / window
                sum += horizontal[(y + radius + 1).coerceAtMost(height - 1) * width + x]
                sum -= horizontal[(y - radius).coerceAtLeast(0) * width + x]
            }
        }
        return out
    }

    /** Otsu's threshold over the plane; the same maths the enhancement pipeline uses. */
    fun otsuThreshold(luma: IntArray, width: Int, height: Int): Int {
        val count = width * height
        if (count == 0) return 0
        val histogram = IntArray(256)
        for (index in 0 until count) {
            val value = luma[index]
            if (value in 0..255) histogram[value]++
        }
        var totalSum = 0.0
        for (value in 0..255) totalSum += value.toDouble() * histogram[value]
        var backgroundSum = 0.0
        var backgroundWeight = 0
        var best = 0.0
        var threshold = 0
        for (value in 0..255) {
            backgroundWeight += histogram[value]
            if (backgroundWeight == 0) continue
            val foregroundWeight = count - backgroundWeight
            if (foregroundWeight == 0) break
            backgroundSum += value.toDouble() * histogram[value]
            val meanBackground = backgroundSum / backgroundWeight
            val meanForeground = (totalSum - backgroundSum) / foregroundWeight
            val between = backgroundWeight.toDouble() * foregroundWeight *
                (meanBackground - meanForeground) * (meanBackground - meanForeground)
            if (between > best) {
                best = between
                threshold = value
            }
        }
        return threshold
    }

    /** Fraction of the frame inside [quad]; used for the auto-capture fill gate. */
    fun coverageOf(quad: DocumentQuad?): Float = quad?.area() ?: 0f

    /** Smallest corner-to-corner error between two quads, for tests and diagnostics. */
    fun cornerError(expected: DocumentQuad, actual: DocumentQuad): Float {
        var worst = 0f
        for (index in 0 until 4) {
            val dx = abs(expected.corners[index].x - actual.corners[index].x)
            val dy = abs(expected.corners[index].y - actual.corners[index].y)
            if (dx > worst) worst = dx
            if (dy > worst) worst = dy
        }
        return worst
    }
}
