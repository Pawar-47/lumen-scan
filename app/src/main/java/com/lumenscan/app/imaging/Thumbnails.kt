package com.lumenscan.app.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream

/**
 * Bounded thumbnail decoding and caching (PERF-005 … PERF-008).
 *
 * Decoding always uses inSampleSize so a 12 MP capture never enters memory at full size just to
 * draw a 120 dp card. The thumbnail cache is capped at 1/8 of the heap, and a missing or corrupt
 * thumbnail always falls back to the original rather than failing the row (REL-006).
 */
object Thumbnails {

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun maxCacheBytes(): Int =
        (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(48L * 1024 * 1024).toInt()

    fun load(file: File, targetPx: Int): Bitmap? {
        if (!file.exists()) return null
        val key = "${file.absolutePath}@$targetPx"
        cache.get(key)?.let { return it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx) sample *= 2

        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
        ) ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    fun write(file: File, source: Bitmap, targetPx: Int = 300): File? = runCatching {
        val scale = targetPx.toFloat() / maxOf(source.width, source.height)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true)
        } else source
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(temp).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out) }
        if (file.exists()) file.delete()
        temp.renameTo(file)
        if (bitmap !== source) bitmap.recycle()
        file
    }.getOrNull()

    fun clear() = cache.evictAll()
}
