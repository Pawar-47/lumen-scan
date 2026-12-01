package com.lumenscan.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FolderEntity::class,
        DocumentEntity::class,
        PageEntity::class,
        OcrBlockEntity::class,
        SignatureEntity::class
    ],
    version = LumenDatabase.VERSION,
    exportSchema = true
)
abstract class LumenDatabase : RoomDatabase() {

    abstract fun documentDao(): DocumentDao
    abstract fun pageDao(): PageDao
    abstract fun ocrDao(): OcrDao
    abstract fun folderDao(): FolderDao
    abstract fun signatureDao(): SignatureDao

    companion object {
        const val VERSION = 1

        /**
         * Every schema change appends a Migration here. Destructive fallback is deliberately
         * not enabled: REL-005 requires a failing migration to be reported, not silently applied.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var instance: LumenDatabase? = null

        fun build(context: Context): LumenDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LumenDatabase::class.java,
                    "lumen.db"
                )
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
    }
}
