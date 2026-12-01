package com.lumenscan.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** A recognised line of text with its pixel bounding box (OCR-011, RTM OCR-001). */
data class OcrLine(
    val text: String,
    val box: Rect,
    val pagePosition: Int
)

sealed interface OcrOutcome {
    data class Success(val text: String, val lines: List<OcrLine>) : OcrOutcome
    data class Unavailable(val reason: String) : OcrOutcome
    data class Failure(val message: String) : OcrOutcome
}

interface OcrEngine {
    val supportedLanguages: Set<String>
    suspend fun recognize(bitmap: Bitmap, languageTag: String, pagePosition: Int): OcrOutcome
    fun close()
}

/**
 * OCR-001 / OCR-025: the only engine shipped in this build is ML Kit's bundled Latin recogniser.
 * It is offline after install and needs no account. Scripts it cannot read (Urdu, Arabic, CJK) are
 * reported as UNSUPPORTED rather than silently returning empty text — no false advertising.
 */
class MlKitOcrEngine(context: Context) : OcrEngine {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override val supportedLanguages: Set<String> = setOf(
        "en", "es", "fr", "de", "it", "pt", "nl", "tr", "pl", "ro", "id", "vi", "sv", "da", "fi", "no", "cs", "hu"
    )

    override suspend fun recognize(bitmap: Bitmap, languageTag: String, pagePosition: Int): OcrOutcome {
        val base = languageTag.substringBefore('-').lowercase()
        if (base !in supportedLanguages) {
            return OcrOutcome.Unavailable(
                "The bundled recogniser reads Latin script only. '$languageTag' needs a model that " +
                    "is not installed in this build."
            )
        }
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = suspendCancellableCoroutine { continuation ->
                recognizer.process(image)
                    .addOnSuccessListener { text -> if (continuation.isActive) continuation.resume(text) }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resumeWith(Result.failure(error))
                    }
            }
            val lines = result.textBlocks.flatMap { block ->
                block.lines.mapNotNull { line ->
                    val box = line.boundingBox ?: return@mapNotNull null
                    OcrLine(line.text, box, pagePosition)
                }
            }
            OcrOutcome.Success(result.text, lines)
        } catch (error: Throwable) {
            OcrOutcome.Failure(error.message ?: "Recognition failed")
        }
    }

    override fun close() {
        runCatching { recognizer.close() }
    }
}

/** In-memory cache so the same page is never recognised twice (OCR-029). */
class OcrService(private val engine: OcrEngine) {

    private val cache = mutableMapOf<String, OcrOutcome>()

    val supportedLanguages: Set<String> get() = engine.supportedLanguages

    suspend fun recognize(bitmap: Bitmap, languageTag: String, pagePosition: Int, cacheKey: String = ""): OcrOutcome {
        if (cacheKey.isNotEmpty()) {
            cache[cacheKey]?.let { return it }
        }
        val outcome = engine.recognize(bitmap, languageTag, pagePosition)
        if (cacheKey.isNotEmpty() && outcome is OcrOutcome.Success) cache[cacheKey] = outcome
        return outcome
    }

    fun invalidate(cacheKey: String) {
        cache.remove(cacheKey)
    }

    fun close() = engine.close()
}
