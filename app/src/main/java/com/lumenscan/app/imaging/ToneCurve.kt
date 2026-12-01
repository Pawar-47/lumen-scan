package com.lumenscan.app.imaging

import kotlin.math.exp
import kotlin.math.pow

/**
 * Pure tone mapping for the enhancement pipeline (IMG-003, IMG-007, IMG-017).
 *
 * The previous curves stretched the 2nd and 90th percentiles straight to 0 and 255 and then applied
 * the result by *multiplying each colour channel*, which did two things a scanner must never do:
 * every bright pixel became pure white (detail destroyed) and every tinted pixel had its channels
 * amplified at different rates until it clipped to a saturated blob. That is the "over-exposed and
 * colour-burned" result reported from a real phone.
 *
 * This version keeps the same *shape* of correction but safe at the top end:
 *
 *  - the highlight knee is a smooth shoulder, so values near white approach 255 instead of jumping
 *    to it — paper texture, faint pencil and light greys stay visible;
 *  - the curve is monotonic by construction, so it can never invert a gradient;
 *  - a nearly flat histogram (a blank wall, a close-up of plain paper) returns the identity instead
 *    of stretching noise into black.
 *
 * The curve is applied to luminance, and only the *difference* is added to each channel by the
 * caller, which keeps hue and chroma intact. No channel-specific gain means no colour burn.
 */
object ToneCurve {

    /** Luma above this is compressed into the shoulder rather than clipped. */
    const val HIGHLIGHT_KNEE = 204f

    /** AUTO: gentle stretch that leaves highlights usable. */
    fun auto(luma: IntArray): IntArray = stretch(luma, 0.01, 0.985, HIGHLIGHT_KNEE, 1f)

    /** DOCUMENT: whiter paper, darker ink, still with a highlight shoulder (IMG-007). */
    fun document(luma: IntArray): IntArray = stretch(luma, 0.05, 0.90, 188f, 1.05f)

    /**
     * Builds a 256-entry lookup table mapping luma to a corrected luma in `0..255`.
     *
     * [lowFraction] and [highFraction] are histogram percentiles: everything darker than the low
     * percentile becomes black, everything brighter than the high percentile approaches white.
     * [knee] is where the soft shoulder starts, in output luma.
     */
    fun stretch(
        luma: IntArray,
        lowFraction: Double,
        highFraction: Double,
        knee: Float = HIGHLIGHT_KNEE,
        gamma: Float = 1f
    ): IntArray {
        val histogram = IntArray(256)
        for (value in luma) if (value in 0..255) histogram[value]++
        val total = luma.size.coerceAtLeast(1)
        val low = percentile(histogram, total, lowFraction)
        val high = percentile(histogram, total, highFraction)

        // A flat histogram carries no information about where black and white are; stretching it
        // would turn sensor noise into a full-range image.
        if (high - low < 16) return IntArray(256) { it }

        val span = (high - low).toFloat()
        val safeKnee = knee.coerceIn(64f, 248f)
        val shoulder = (255f - safeKnee).coerceAtLeast(1f)
        val normaliser = 1f - exp(-1.6f)
        val curve = IntArray(256)
        for (value in 0..255) {
            val normalised = ((value - low) / span).coerceIn(0f, 1f)
            var out = 255f * normalised.toDouble().pow(gamma.toDouble()).toFloat()
            if (out > safeKnee) {
                val t = ((out - safeKnee) / shoulder).coerceIn(0f, 1f)
                out = safeKnee + shoulder * ((1f - exp(-1.6f * t)) / normaliser)
            }
            curve[value] = out.toInt().coerceIn(0, 255)
        }
        // Clamp to monotonic: a shoulder that ever stepped backwards would invert local contrast.
        for (value in 1..255) {
            if (curve[value] < curve[value - 1]) curve[value] = curve[value - 1]
        }
        return curve
    }

    /** Otsu's method: a derived threshold rather than a magic constant. */
    fun otsuThreshold(luma: IntArray): Int {
        val histogram = IntArray(256)
        for (value in luma) if (value in 0..255) histogram[value]++
        val total = luma.size.coerceAtLeast(1)
        var sum = 0.0
        for (value in 0..255) sum += value.toDouble() * histogram[value]
        var sumBackground = 0.0
        var weightBackground = 0
        var best = 0.0
        var threshold = 128
        for (value in 0..255) {
            weightBackground += histogram[value]
            if (weightBackground == 0) continue
            val weightForeground = total - weightBackground
            if (weightForeground == 0) break
            sumBackground += value.toDouble() * histogram[value]
            val meanBackground = sumBackground / weightBackground
            val meanForeground = (sum - sumBackground) / weightForeground
            val between = weightBackground.toDouble() * weightForeground *
                (meanBackground - meanForeground) * (meanBackground - meanForeground)
            if (between > best) {
                best = between
                threshold = value
            }
        }
        return threshold
    }

    private fun percentile(histogram: IntArray, total: Int, fraction: Double): Int {
        val target = (total * fraction).toInt()
        var running = 0
        for (value in 0..255) {
            running += histogram[value]
            if (running >= target) return value
        }
        return 255
    }
}
