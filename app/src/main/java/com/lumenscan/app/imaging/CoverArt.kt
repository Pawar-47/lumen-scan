package com.lumenscan.app.imaging

import com.lumenscan.app.data.storage.FileStore
import java.io.File

/**
 * Resolves the image used as a document's cover without a dedicated column: the oldest file in the
 * document's original directory. Deterministic, survives database-only restores, and a missing
 * directory simply yields null so the card falls back to its placeholder (REL-007).
 */
object CoverArt {

    fun coverFile(fileStore: FileStore, documentId: String): File? {
        val directory = fileStore.documentDir(FileStore.KIND_ORIGINAL, documentId)
        return directory.listFiles()
            ?.filter { it.isFile && it.extension.equals("jpg", true) }
            ?.minByOrNull { it.name }
    }
}
