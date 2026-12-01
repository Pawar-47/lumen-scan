package com.lumenscan.app.di

import android.content.Context
import com.lumenscan.app.data.db.LumenDatabase
import com.lumenscan.app.data.prefs.SettingsRepository
import com.lumenscan.app.data.repo.DocumentRepository
import com.lumenscan.app.data.storage.FileStore
import com.lumenscan.app.ocr.MlKitOcrEngine
import com.lumenscan.app.ocr.OcrService

/**
 * Manual dependency container (E5). Deliberately not Hilt: one graph, plain constructors, no
 * annotation processor beyond Room, and everything stays constructible in a unit test.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: LumenDatabase by lazy { LumenDatabase.build(appContext) }
    val fileStore: FileStore by lazy { FileStore(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }

    val documents: DocumentRepository by lazy {
        DocumentRepository(
            documents = database.documentDao(),
            pages = database.pageDao(),
            ocr = database.ocrDao(),
            folders = database.folderDao(),
            signatures = database.signatureDao(),
            fileStore = fileStore
        )
    }

    val ocr: OcrService by lazy { OcrService(MlKitOcrEngine(appContext)) }
}
