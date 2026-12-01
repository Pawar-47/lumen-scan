package com.lumenscan.app.imaging

import android.graphics.Bitmap
import android.graphics.Color
import com.lumenscan.app.data.prefs.Enhancement
import com.lumenscan.app.imaging.enhance.EnhancementOptions
import com.lumenscan.app.imaging.enhance.EnhancementPipeline

/**
 * Deterministic, dependency-free enhancement facade (IMG-003 … IMG-024).
 *
 * The maths lives in [EnhancementPipeline] and `imaging.enhance.GrayOps`; this object only decodes a
 * bitmap into one ARGB array and encodes the result, so no per-pixel `Bitmap` calls are made and peak
 * memory stays bounded (PERF-005, PERF-009). Originals are never overwritten (IMG-001, IMG-024).
 *
 * What changed, and why: the previous version finished every mode with a single global tone curve.
 * That cannot even out a page lit from one side, cannot lift faint print in one region without
 * crushing the rest, and its black-and-white mode used one global threshold, so any shadow across the
 * sheet became a grey wash. Each mode now runs the staged pipeline from the scanner architecture:
 * lighting estimate → shadow flattening → local contrast (CLAHE) → edge-preserving denoise → unsharp
 * mask → white point, with adaptive (Sauvola) thresholding for black and white. That is what makes
 * two shots of the same page come out looking like the same document.
 */
object ImageEnhancer {

    const val PREVIEW_MAX = 720
    const val EXPORT_MAX = 2600

    /**
     * Longest edge the staged pipeline runs at. The stages hold a few whole-frame planes, so a hard
     * working cap keeps peak memory predictable on low-end devices; the result is still about 265 dpi
     * on an A4 page.
     */
    const val ENHANCE_MAX = 2200

    /** Brightness slider travel, in output luma steps at full deflection. */
    private const val BRIGHTNESS_RANGE = 90f

    fun enhance(
        source: Bitmap,
        mode: Enhancement,
        brightness: Float = 0f,
        contrast: Float = 0f,
        maxDimension: Int = PREVIEW_MAX
    ): Bitmap {
        val scaled = if (maxOf(source.width, source.height) > maxDimension) {
            scaleTo(source, maxDimension)
        } else {
            source
        }

        val options = optionsFor(mode)
        if (mode == Enhancement.ORIGINAL && brightness == 0f && contrast == 0f) {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, true) ?: scaled
            if (scaled !== source && copy !== scaled) scaled.recycle()
            return copy
        }

        val working = if (maxOf(scaled.width, scaled.height) > ENHANCE_MAX) {
            scaleTo(scaled, ENHANCE_MAX)
        } else {
            scaled
        }
        // Never recycle the caller's bitmap: only an intermediate we created ourselves.
        if (working !== scaled && scaled !== source) scaled.recycle()

        val w = working.width
        val h = working.height
        if (w == 0 || h == 0) return working

        val pixels = IntArray(w * h)
        working.getPixels(pixels, 0, w, 0, 0, w, h)
        if (working !== source) working.recycle()

        val processed = EnhancementPipeline.apply(pixels, w, h, options, brightness, contrast)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(processed, 0, w, 0, 0, w, h)
        return out
    }

    /** Maps the user-facing enhancement setting onto a pipeline preset. */
    fun optionsFor(mode: Enhancement): EnhancementOptions = when (mode) {
        Enhancement.ORIGINAL -> EnhancementOptions.ORIGINAL
        Enhancement.AUTO -> EnhancementOptions.CLEAN_DOCUMENT
        Enhancement.COLOR -> EnhancementOptions.COLOR
        Enhancement.GRAYSCALE -> EnhancementOptions.GRAYSCALE
        Enhancement.BLACK_WHITE -> EnhancementOptions.HIGH_CONTRAST_BW
        Enhancement.DOCUMENT -> EnhancementOptions.DOCUMENT
    }

    fun scaleTo(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxDimension) return source
        val ratio = maxDimension.toFloat() / longest
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    /** Kept for callers that only need the threshold; the maths lives in [ToneCurve]. */
    fun otsuThreshold(luma: IntArray): Int = ToneCurve.otsuThreshold(luma)

    fun luminance(color: Int): Int =
        ((Color.red(color) * 77 + Color.green(color) * 151 + Color.blue(color) * 28) shr 8).coerceIn(0, 255)
}
