package com.lumenscan.app.imaging.enhance

import com.lumenscan.app.imaging.ToneCurve

/**
 * A document enhancement preset (IMG-003, IMG-007, IMG-017, IMG-021).
 *
 * The old code had one global tone curve per mode and nothing else, so a page lit from the side kept
 * its shadow, a page lit evenly got its contrast stretched to clipping, and the black-and-white mode
 * used a single global threshold that turned any shadowed half of the sheet into a grey smear.
 *
 * The stages below are the ones a phone scanner actually needs, each with an independent strength:
 * flatten the lighting, lift local contrast, denoise without eating letters, sharpen, then set the
 * white point. [binarize] switches the last step to adaptive thresholding.
 */
data class EnhancementOptions(
    /** How much of the lighting correction to apply, 0…1. */
    val flatten: Float = 0f,
    /** CLAHE clip limit; 0 disables local contrast. */
    val localContrast: Float = 0f,
    /** Edge-preserving denoise strength, 0…1. */
    val denoise: Float = 0f,
    /** Unsharp mask amount. */
    val sharpen: Float = 0f,
    /** Which tone curve finishes the job. */
    val tone: Tone = Tone.NONE,
    /** Force a grey output (the colour of a stamp is kept only in the colour presets). */
    val grayscale: Boolean = false,
    /** Adaptive threshold to pure black and white. */
    val binarize: Boolean = false
) {
    enum class Tone { NONE, AUTO, DOCUMENT }

    companion object {
        /** The document's "Original": the capture itself, no correction. */
        val ORIGINAL = EnhancementOptions()

        /** Light touch: shadows pulled down, nothing else pushed. */
        val COLOR = EnhancementOptions(
            flatten = 0.35f,
            localContrast = 1.6f,
            denoise = 0.35f,
            sharpen = 0.25f,
            tone = Tone.AUTO
        )

        /** "Clean Document": even paper, readable print, colours of stamps intact. */
        val CLEAN_DOCUMENT = EnhancementOptions(
            flatten = 0.65f,
            localContrast = 2.5f,
            denoise = 0.5f,
            sharpen = 0.35f,
            tone = Tone.AUTO
        )

        /** Document with a harder curve: whiter paper, darker ink. */
        val DOCUMENT = EnhancementOptions(
            flatten = 0.8f,
            localContrast = 3.2f,
            denoise = 0.5f,
            sharpen = 0.45f,
            tone = Tone.DOCUMENT
        )

        /** Grey output using the same stages. */
        val GRAYSCALE = EnhancementOptions(
            flatten = 0.65f,
            localContrast = 2.5f,
            denoise = 0.5f,
            sharpen = 0.35f,
            tone = Tone.DOCUMENT,
            grayscale = true
        )

        /** "High-contrast B&W": adaptive threshold, for text-first pages and receipts. */
        val HIGH_CONTRAST_BW = EnhancementOptions(
            flatten = 0.8f,
            localContrast = 2.0f,
            denoise = 0.45f,
            sharpen = 0f,
            tone = Tone.NONE,
            grayscale = true,
            binarize = true
        )
    }
}

/**
 * Applies an [EnhancementOptions] pipeline to an ARGB pixel array in place-free style: nothing is
 * written back into the caller's array, and each stage reads the previous stage's output.
 *
 * Luminance does the structural work; colour comes back as a *delta* on the original red, green and
 * blue channels, so hue is preserved pixel by pixel. Scaling channels independently is what produced
 * the "burnt colour" report: a saturated pixel's channels clip at different points and the result
 * turns into a flat blob.
 */
object EnhancementPipeline {

    /** Above this many pixels the denoise pass is skipped; it is the most expensive stage. */
    const val DENOISE_PIXEL_BUDGET = 4_000_000

    fun apply(
        pixels: IntArray,
        width: Int,
        height: Int,
        options: EnhancementOptions,
        brightness: Float = 0f,
        contrast: Float = 0f
    ): IntArray {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return pixels.copyOf()

        val luma = IntArray(width * height)
        for (i in luma.indices) luma[i] = luminance(pixels[i])

        val hasWork = options.flatten > 0f || options.localContrast > 0f || options.denoise > 0f ||
            options.sharpen > 0f || options.tone != EnhancementOptions.Tone.NONE ||
            options.binarize || options.grayscale || brightness != 0f || contrast != 0f
        if (!hasWork) return pixels.copyOf()

        var plane = luma
        if (options.flatten > 0f) {
            val light = GrayOps.illumination(luma, width, height)
            plane = GrayOps.flatten(luma, light, options.flatten)
        }
        if (options.localContrast > 0f) {
            plane = GrayOps.clahe(plane, width, height, tiles = 8, clipLimit = options.localContrast)
        }
        if (options.denoise > 0f && plane.size <= DENOISE_PIXEL_BUDGET) {
            plane = GrayOps.denoise(plane, width, height, options.denoise)
        }
        if (options.sharpen > 0f) {
            plane = GrayOps.unsharp(plane, width, height, options.sharpen)
        }

        if (options.binarize) {
            val radius = (minOf(width, height) / 32).coerceIn(8, 96)
            val binary = GrayOps.sauvola(plane, width, height, radius)
            plane = GrayOps.despeckle(binary, width, height)
        }

        val curve: IntArray? = if (options.binarize) {
            null
        } else {
            when (options.tone) {
                EnhancementOptions.Tone.AUTO -> ToneCurve.auto(plane)
                EnhancementOptions.Tone.DOCUMENT -> ToneCurve.document(plane)
                EnhancementOptions.Tone.NONE -> null
            }
        }

        val brightnessOffset = (brightness * BRIGHTNESS_RANGE).toInt()
        val contrastAmount = (contrast * 100f).coerceIn(-100f, 100f)
        // Normalised so contrast 0 is an identity (factor 1.0); the /255 is the part that was
        // missing when a zero-contrast scan came out fully crushed to black and white.
        val contrastFactor = (259.0 * (contrastAmount + 255.0)) / (255.0 * (259.0 - contrastAmount))

        val out = IntArray(width * height)
        for (i in out.indices) {
            val source = pixels[i]
            val original = luma[i]
            val target = when {
                options.binarize -> plane[i]
                curve != null -> curve[plane[i].coerceIn(0, 255)]
                else -> plane[i]
            }

            var r: Int
            var g: Int
            var b: Int
            if (options.grayscale || options.binarize) {
                r = target
                g = target
                b = target
            } else {
                val delta = target - original
                r = ((source shr 16) and 0xFF) + delta
                g = ((source shr 8) and 0xFF) + delta
                b = (source and 0xFF) + delta
            }

            r = (((r - 128) * contrastFactor) + 128 + brightnessOffset).toInt().coerceIn(0, 255)
            g = (((g - 128) * contrastFactor) + 128 + brightnessOffset).toInt().coerceIn(0, 255)
            b = (((b - 128) * contrastFactor) + 128 + brightnessOffset).toInt().coerceIn(0, 255)

            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    /** Plain luminance, matching the weighting used elsewhere in the pipeline. */
    fun luminance(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (r * 77 + g * 151 + b * 28) shr 8
    }

    private const val BRIGHTNESS_RANGE = 90f
}
