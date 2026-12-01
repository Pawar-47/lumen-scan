package com.lumenscan.app.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

/**
 * CAM-013 / CAM-014: CameraX sensors report orientation in EXIF, which BitmapFactory ignores.
 * Every captured frame is therefore baked upright once, on read from disk, before any other
 * processing touches it — so rotation is applied exactly once and never compounds.
 */
object ImageOrient {

    fun readRotation(file: File): Int = runCatching {
        when (ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    fun decodeUpright(file: File, maxEdge: Int = 0): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null

        var sample = 1
        if (maxEdge > 0) {
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        }

        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        ) ?: return null

        val rotation = readRotation(file)
        if (rotation == 0) return bitmap

        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    /** Writes [bitmap] as JPEG to [target] through a temp sibling, so a crash cannot truncate it. */
    fun writeJpeg(bitmap: Bitmap, target: File, quality: Int = 92): Boolean = runCatching {
        writeWith(bitmap, target) { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out) }
    }.getOrDefault(false)

    fun writePng(bitmap: Bitmap, target: File): Boolean = runCatching {
        writeWith(bitmap, target) { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }.getOrDefault(false)

    private inline fun writeWith(bitmap: Bitmap, target: File, compress: (FileOutputStream) -> Boolean): Boolean {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        val written = FileOutputStream(temp).use { out ->
            val result = compress(out)
            out.fd.sync()
            result
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) error("Could not finalise ${target.name}")
        return written
    }
}
