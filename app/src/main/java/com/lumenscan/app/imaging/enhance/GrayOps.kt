package com.lumenscan.app.imaging.enhance

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin single-plane operators for the enhancement pipeline (IMG-003 … IMG-024).
 *
 * The old pipeline applied one global tone curve, which cannot fix the two things that actually make
 * a phone scan look bad: the page is lit unevenly (a shadow across one corner) and the ink-to-paper
 * contrast is low. A global curve moves every pixel of the same brightness the same way, so a page
 * shot under a lamp keeps its bright corner blown out and its shadowed corner muddy, and the same
 * page shot twice under slightly different light comes out looking like two different scans.
 *
 * These operators are local instead:
 *
 *  - [illumination] estimates the lighting as a very blurred, coarse copy of the page;
 *  - [flatten] divides by that estimate, so a shadow and a lit corner land on the same paper white;
 *  - [clahe] lifts local contrast in tiles, so faint print in one area is not held back by strong
 *    print in another;
 *  - [denoise] averages only neighbours of similar brightness, so paper grain goes and letter edges stay;
 *  - [unsharp] restores the crispness that blur and resampling took away;
 *  - [sauvola] thresholds each neighbourhood against its own local mean, which is what makes black and
 *    white output survive uneven light (a global threshold cannot).
 *
 * Everything here is plain Kotlin over an `IntArray` so it runs identically in JVM unit tests and on
 * device, and so no external computer-vision library is needed (dependency budget: none).
 */
object GrayOps {

    /** Box blur with edge clamping, separable: two O(n) passes, no allocation per pixel. */
    fun boxBlur(src: IntArray, width: Int, height: Int, radius: Int): IntArray {
        if (radius < 1 || width < 2 || height < 2 || src.size < width * height) return src.copyOf()
        val window = 2 * radius + 1
        val horizontal = IntArray(width * height)

        for (y in 0 until height) {
            val row = y * width
            var sum = 0
            for (x in -radius..radius) sum += src[row + x.coerceIn(0, width - 1)]
            for (x in 0 until width) {
                horizontal[row + x] = sum / window
                sum -= src[row + (x - radius).coerceIn(0, width - 1)]
                sum += src[row + (x + radius + 1).coerceIn(0, width - 1)]
            }
        }

        val out = IntArray(width * height)
        for (x in 0 until width) {
            var sum = 0
            for (y in -radius..radius) sum += horizontal[y.coerceIn(0, height - 1) * width + x]
            for (y in 0 until height) {
                out[y * width + x] = sum / window
                sum -= horizontal[(y - radius).coerceIn(0, height - 1) * width + x]
                sum += horizontal[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            }
        }
        return out
    }

    /**
     * Estimates the lighting field over the page.
     *
     * The estimate is built on a coarse grid (about [gridLongEdge] pixels on the long side) and then
     * interpolated back up, so a shadow under a lamp is smooth rather than following the letters it
     * crosses. Warping the letters themselves would carve halos around the text.
     */
    fun illumination(luma: IntArray, width: Int, height: Int, gridLongEdge: Int = 96): IntArray {
        if (width < 4 || height < 4 || luma.size < width * height) return IntArray(luma.size) { 255 }
        val step = max(1, max(width, height) / gridLongEdge.coerceAtLeast(16))
        if (step == 1) return boxBlur(luma, width, height, max(2, min(width, height) / 12))

        val smallWidth = max(1, width / step)
        val smallHeight = max(1, height / step)
        val small = IntArray(smallWidth * smallHeight)

        for (sy in 0 until smallHeight) {
            val y0 = sy * step
            val y1 = min(height, y0 + step)
            for (sx in 0 until smallWidth) {
                val x0 = sx * step
                val x1 = min(width, x0 + step)
                var sum = 0L
                var count = 0
                for (y in y0 until y1) {
                    val row = y * width
                    for (x in x0 until x1) {
                        sum += luma[row + x]
                        count++
                    }
                }
                small[sy * smallWidth + sx] = if (count == 0) 255 else (sum / count).toInt()
            }
        }

        val blurred = boxBlur(small, smallWidth, smallHeight, 2)
        val out = IntArray(width * height)
        val maxX = (smallWidth - 1).toFloat()
        val maxY = (smallHeight - 1).toFloat()

        for (y in 0 until height) {
            val gy = ((y + 0.5f) / step - 0.5f).coerceIn(0f, maxY)
            val y0 = gy.toInt().coerceIn(0, smallHeight - 1)
            val y1 = min(smallHeight - 1, y0 + 1)
            val fy = gy - y0
            for (x in 0 until width) {
                val gx = ((x + 0.5f) / step - 0.5f).coerceIn(0f, maxX)
                val x0 = gx.toInt().coerceIn(0, smallWidth - 1)
                val x1 = min(smallWidth - 1, x0 + 1)
                val fx = gx - x0
                val a = blurred[y0 * smallWidth + x0]
                val b = blurred[y0 * smallWidth + x1]
                val c = blurred[y1 * smallWidth + x0]
                val d = blurred[y1 * smallWidth + x1]
                val top = a + (b - a) * fx
                val bottom = c + (d - c) * fx
                out[y * width + x] = (top + (bottom - top) * fy).toInt().coerceIn(0, 255)
            }
        }
        return out
    }

    /**
     * Divides the page by its lighting estimate, flattening shadows and hot spots.
     *
     * `strength` is how much of the correction to keep: 0 leaves the frame alone, 1 makes the paper
     * uniform. A near-black estimate is left alone, because dividing by it would turn noise into
     * bright speckle.
     */
    fun flatten(luma: IntArray, background: IntArray, strength: Float): IntArray {
        val amount = strength.coerceIn(0f, 1f)
        if (amount <= 0f) return luma.copyOf()
        val out = IntArray(luma.size)
        for (i in luma.indices) {
            val value = luma[i]
            val light = background.getOrElse(i) { 255 }
            if (light < 24) {
                out[i] = value
                continue
            }
            val corrected = (value * 255f / light).coerceIn(0f, 255f)
            out[i] = (value + (corrected - value) * amount).toInt().coerceIn(0, 255)
        }
        return out
    }

    /**
     * Contrast Limited Adaptive Histogram Equalisation.
     *
     * The plane is split into [tiles] x [tiles] cells, each cell gets its own equalisation curve, and
     * pixels read their curve from the four surrounding cells with bilinear weights. Clipping each
     * cell histogram at [clipLimit] × (cell area / 256) stops a blank patch of paper from being
     * stretched into visible noise, which is the usual failure of plain histogram equalisation on a
     * document.
     */
    fun clahe(
        luma: IntArray,
        width: Int,
        height: Int,
        tiles: Int = 8,
        clipLimit: Float = 2.5f
    ): IntArray {
        val cells = tiles.coerceIn(2, 16)
        if (width < cells * 4 || height < cells * 4 || luma.size < width * height) return luma.copyOf()

        val tileWidth = width / cells
        val tileHeight = height / cells
        if (tileWidth < 2 || tileHeight < 2) return luma.copyOf()

        val cellArea = tileWidth * tileHeight
        val clip = max(1, (clipLimit.coerceAtLeast(1f) * cellArea / 256f).toInt())
        val curves = Array(cells * cells) { IntArray(256) }

        for (ty in 0 until cells) {
            for (tx in 0 until cells) {
                val histogram = IntArray(256)
                val x0 = tx * tileWidth
                val y0 = ty * tileHeight
                for (y in y0 until y0 + tileHeight) {
                    val row = y * width
                    for (x in x0 until x0 + tileWidth) {
                        histogram[luma[row + x].coerceIn(0, 255)]++
                    }
                }

                var excess = 0
                for (i in 0..255) {
                    if (histogram[i] > clip) {
                        excess += histogram[i] - clip
                        histogram[i] = clip
                    }
                }
                if (excess > 0) {
                    val even = excess / 256
                    val remainder = excess % 256
                    for (i in 0..255) histogram[i] += even
                    for (i in 0 until remainder) histogram[i]++
                }

                var running = 0
                val cumulative = IntArray(256)
                for (i in 0..255) {
                    running += histogram[i]
                    cumulative[i] = running
                }
                val total = cumulative[255].coerceAtLeast(1)
                val curve = curves[ty * cells + tx]
                for (i in 0..255) curve[i] = ((cumulative[i] * 255) / total).coerceIn(0, 255)
            }
        }

        val out = IntArray(width * height)
        val maxCell = (cells - 1).toFloat()
        for (y in 0 until height) {
            val gy = ((y + 0.5f) / tileHeight - 0.5f).coerceIn(0f, maxCell)
            val ty0 = gy.toInt().coerceIn(0, cells - 1)
            val ty1 = min(cells - 1, ty0 + 1)
            val fy = gy - ty0
            for (x in 0 until width) {
                val gx = ((x + 0.5f) / tileWidth - 0.5f).coerceIn(0f, maxCell)
                val tx0 = gx.toInt().coerceIn(0, cells - 1)
                val tx1 = min(cells - 1, tx0 + 1)
                val fx = gx - tx0
                val value = luma[y * width + x].coerceIn(0, 255)
                val a = curves[ty0 * cells + tx0][value]
                val b = curves[ty0 * cells + tx1][value]
                val c = curves[ty1 * cells + tx0][value]
                val d = curves[ty1 * cells + tx1][value]
                val top = a + (b - a) * fx
                val bottom = c + (d - c) * fx
                out[y * width + x] = (top + (bottom - top) * fy).toInt().coerceIn(0, 255)
            }
        }
        return out
    }

    /**
     * Edge-preserving smoothing: a neighbour only contributes if it is within [strength]-scaled
     * brightness of the centre pixel. Paper grain and sensor noise go; the step from paper to ink
     * stays, so letters do not smear.
     */
    fun denoise(luma: IntArray, width: Int, height: Int, strength: Float): IntArray {
        val amount = strength.coerceIn(0f, 1f)
        if (amount <= 0f || width < 3 || height < 3) return luma.copyOf()
        val tolerance = (amount * 48f).toInt().coerceAtLeast(1)
        val out = IntArray(luma.size)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val centre = luma[index]
                var sum = centre
                var count = 1
                for (dy in -1..1) {
                    val ny = y + dy
                    if (ny < 0 || ny >= height) continue
                    val row = ny * width
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        if (nx < 0 || nx >= width) continue
                        val neighbour = luma[row + nx]
                        if (abs(neighbour - centre) <= tolerance) {
                            sum += neighbour
                            count++
                        }
                    }
                }
                out[index] = sum / count
            }
        }
        return out
    }

    /** Unsharp mask: adds back a fraction of what a small blur removed. */
    fun unsharp(luma: IntArray, width: Int, height: Int, amount: Float): IntArray {
        if (amount <= 0f || width < 3 || height < 3) return luma.copyOf()
        val blurred = boxBlur(luma, width, height, 1)
        val out = IntArray(luma.size)
        for (i in luma.indices) {
            out[i] = (luma[i] + amount * (luma[i] - blurred[i])).toInt().coerceIn(0, 255)
        }
        return out
    }

    /**
     * Sauvola adaptive threshold: each pixel is compared with the mean of its own neighbourhood,
     * lowered by how much that neighbourhood varies. Uniformly lit paper (low variation) thresholds
     * just under its own brightness and stays white; text (high variation) pushes the threshold up and
     * turns black. This is why it survives a shadow that a global threshold splits in half.
     */
    fun sauvola(
        luma: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        k: Float = 0.25f
    ): IntArray {
        val window = radius.coerceIn(4, 200)
        val mean = boxBlur(luma, width, height, window)
        val meanSquares = meanOfSquares(luma, width, height, window)
        val out = IntArray(luma.size)
        val factor = k.coerceIn(0.05f, 0.5f)

        for (i in luma.indices) {
            val local = mean[i]
            val variance = (meanSquares[i] - local * local).coerceAtLeast(0)
            val deviation = sqrt(variance.toDouble()).toFloat()
            val threshold = local * (1.0 + factor * (deviation / 128.0 - 1.0))
            out[i] = if (luma[i] < threshold) 0 else 255
        }
        return out
    }

    /** Local mean of squared values, computed in one pass so the squared plane is never kept. */
    private fun meanOfSquares(luma: IntArray, width: Int, height: Int, radius: Int): IntArray {
        val squares = IntArray(luma.size) { val v = luma[it].coerceIn(0, 255); v * v }
        return boxBlur(squares, width, height, radius)
    }

    /**
     * Removes single-pixel specks from a black-and-white plane. Only a pixel with seven or more equal
     * neighbours is flipped, so thin strokes and small characters are left alone.
     */
    fun despeckle(binary: IntArray, width: Int, height: Int): IntArray {
        if (width < 3 || height < 3) return binary.copyOf()
        val out = IntArray(binary.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val value = binary[index]
                var white = 0
                var total = 0
                for (dy in -1..1) {
                    val ny = y + dy
                    if (ny < 0 || ny >= height) continue
                    val row = ny * width
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        if (nx < 0 || nx >= width) continue
                        if (binary[row + nx] >= 128) white++
                        total++
                    }
                }
                out[index] = when {
                    value < 128 && total - white >= 7 -> 0
                    value >= 128 && white >= 7 -> 255
                    value < 128 && white >= 7 -> 255
                    value >= 128 && total - white >= 7 -> 0
                    else -> value
                }
            }
        }
        return out
    }
}
