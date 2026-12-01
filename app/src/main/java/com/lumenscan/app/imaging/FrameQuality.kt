package com.lumenscan.app.imaging


/**
 * SCN-004 / SCN-010 … SCN-014: per-frame capture readiness.
 *
 * Three independent measurements decide whether a frame is worth keeping:
 *
 *  - **sharpness** — variance of the Laplacian over a small luminance grid. Defocus and motion blur
 *    both collapse high-frequency energy, so one number covers both.
 *  - **motion** — mean absolute luma difference against the previous frame. A sharp frame taken while
 *    the phone is sweeping past the page is still useless, so steadiness is measured separately.
 *  - **document fill** — the share of the frame covered by the detected page outline, which stops the
 *    shutter firing on a sharp, steady shot of the desk.
 *
 * [AutoCaptureScorer] additionally requires [REQUIRED_STABLE_FRAMES] *consecutive* good frames before
 * it reports [FrameQuality.ready], because the single crisp frame in the middle of a pan is exactly
 * the frame nobody wants.
 *
 * [clipped] is the fix for the phone report "sometimes only half the page": a page whose outline
 * reaches the frame border is not fully in shot, and auto-capture must not fire on it. [quad] carries
 * the detected outline so the viewfinder can draw it.
 */
data class FrameQuality(
    val sharpness: Float = 0f,
    val motion: Float = 1f,
    val documentFill: Float = 0f,
    val stableRun: Int = 0,
    val ready: Boolean = false,
    val progress: Float = 0f,
    val clipped: Boolean = false,
    val quad: Quad? = null
)

/** Pure measurements over a luminance grid; no Android state, so they stay testable. */
object FrameScoring {

    /** Sharpness at or above this reads as a focused page. */
    const val SHARPNESS_GOOD = 0.30f

    /** Mean luma change above this means the phone is moving. */
    const val MOTION_LIMIT = 0.035f

    /**
     * Fraction of the frame the page must cover before it is worth capturing. 32 % (the old value)
     * accepted a page that was barely a third of the shot, which is how half-sheets were captured.
     */
    const val FILL_GOOD = 0.50f

    /** Laplacian variance that maps to a sharpness score of 1. */
    private const val SHARPNESS_VARIANCE = 900.0

    /** Normalised focus measure: variance of the 4-neighbour Laplacian, clamped to 0…1. */
    fun sharpness(luma: IntArray, width: Int, height: Int): Float {
        if (width < 3 || height < 3 || luma.size < width * height) return 0f
        var sum = 0.0
        var squares = 0.0
        var count = 0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val i = row + x
                val laplacian = 4 * luma[i] - luma[i - 1] - luma[i + 1] - luma[i - width] - luma[i + width]
                sum += laplacian
                squares += laplacian.toDouble() * laplacian
                count++
            }
        }
        if (count == 0) return 0f
        val mean = sum / count
        val variance = squares / count - mean * mean
        return (variance / SHARPNESS_VARIANCE).toFloat().coerceIn(0f, 1f)
    }

    /** Mean absolute luma change against the previous frame, sampled every fourth pixel. */
    fun motion(current: IntArray, previous: IntArray?): Float {
        if (previous == null || previous.size != current.size) return 1f
        var total = 0L
        var count = 0
        var i = 0
        while (i < current.size) {
            total += kotlin.math.abs(current[i] - previous[i])
            count++
            i += 4
        }
        if (count == 0) return 1f
        return (total.toFloat() / count / 255f).coerceIn(0f, 1f)
    }

    /**
     * Page area as a share of the frame. This is the quad's real polygon area: the old version
     * multiplied the top edge by the left edge, which over-reports every tilted page and made the
     * fill gate fire while the paper was still half out of frame.
     */
    fun fillOf(quad: Quad?): Float {
        if (quad == null) return 0f
        return quad.area().coerceIn(0f, 1f)
    }
}

/** Stateful half: remembers the previous frame and the run of good ones. Not thread-safe by design. */
class AutoCaptureScorer {

    private var previous: IntArray? = null
    private var fill = 0f
    private var run = 0

    /**
     * Scores one frame. [measuredFill] is null on frames where the page detector was skipped; the
     * last measurement then decays slowly so a page that leaves the frame stops counting as filled.
     */
    fun evaluate(
        luma: IntArray,
        width: Int,
        height: Int,
        measuredFill: Float?,
        clipped: Boolean = false,
        quad: Quad? = null
    ): FrameQuality {
        val sharpness = FrameScoring.sharpness(luma, width, height)
        val motion = FrameScoring.motion(luma, previous)
        fill = if (measuredFill != null) measuredFill else (fill - 0.01f).coerceAtLeast(0f)
        previous = luma

        val good = sharpness >= FrameScoring.SHARPNESS_GOOD &&
            motion <= FrameScoring.MOTION_LIMIT &&
            fill >= FrameScoring.FILL_GOOD &&
            !clipped
        run = if (good) run + 1 else 0
        val ready = run >= REQUIRED_STABLE_FRAMES

        val quality = (
            0.35f * (sharpness / FrameScoring.SHARPNESS_GOOD).coerceIn(0f, 1f) +
                0.25f * (1f - (motion / FrameScoring.MOTION_LIMIT)).coerceIn(0f, 1f) +
                0.40f * (fill / FrameScoring.FILL_GOOD).coerceIn(0f, 1f)
            ) * (run.toFloat() / REQUIRED_STABLE_FRAMES).coerceIn(0f, 1f)

        return FrameQuality(
            sharpness = sharpness,
            motion = motion,
            documentFill = fill,
            stableRun = run,
            ready = ready,
            progress = if (ready) 1f else quality,
            clipped = clipped,
            quad = quad
        )
    }

    /** Forces the run to start over, so one capture cannot immediately trigger the next. */
    fun disarm() {
        run = 0
    }

    companion object {
        /** About 200 ms of steadiness at 30 fps. */
        const val REQUIRED_STABLE_FRAMES = 6
    }
}
