package com.lumenscan.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppearanceMode { SYSTEM, LIGHT, DARK }
enum class LibraryLayout { GRID, LIST }
enum class Enhancement { ORIGINAL, AUTO, COLOR, GRAYSCALE, BLACK_WHITE, DOCUMENT }
enum class PageSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008),
    A5("A5", 420, 595)
}

data class AppSettings(
    val appearance: AppearanceMode = AppearanceMode.SYSTEM,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val defaultEnhancement: Enhancement = Enhancement.AUTO,
    val defaultPageSize: PageSize = PageSize.A4,
    val ocrLanguage: String = "en",
    val autoCapture: Boolean = true,
    val searchablePdf: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumen_settings")

/** SET-001…SET-019. Every preference is a single typed DataStore key; no preference is UI-only. */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val APPEARANCE = stringPreferencesKey("appearance")
        val LAYOUT = stringPreferencesKey("library_layout")
        val ENHANCEMENT = stringPreferencesKey("default_enhancement")
        val PAGE_SIZE = stringPreferencesKey("default_page_size")
        val OCR_LANGUAGE = stringPreferencesKey("ocr_language")
        val AUTO_CAPTURE = booleanPreferencesKey("auto_capture")
        val SEARCHABLE_PDF = booleanPreferencesKey("searchable_pdf")
        val ONBOARDED = booleanPreferencesKey("onboarding_completed")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            appearance = prefs[Keys.APPEARANCE]?.let { runCatching { AppearanceMode.valueOf(it) }.getOrNull() }
                ?: AppearanceMode.SYSTEM,
            layout = prefs[Keys.LAYOUT]?.let { runCatching { LibraryLayout.valueOf(it) }.getOrNull() }
                ?: LibraryLayout.GRID,
            defaultEnhancement = prefs[Keys.ENHANCEMENT]
                ?.let { runCatching { Enhancement.valueOf(it) }.getOrNull() } ?: Enhancement.AUTO,
            defaultPageSize = prefs[Keys.PAGE_SIZE]
                ?.let { name -> PageSize.entries.firstOrNull { it.name == name } } ?: PageSize.A4,
            ocrLanguage = prefs[Keys.OCR_LANGUAGE] ?: "en",
            autoCapture = prefs[Keys.AUTO_CAPTURE] ?: true,
            searchablePdf = prefs[Keys.SEARCHABLE_PDF] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDED] ?: false,
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC] ?: false
        )
    }

    suspend fun setAppearance(mode: AppearanceMode) = edit { it[Keys.APPEARANCE] = mode.name }
    suspend fun setLayout(layout: LibraryLayout) = edit { it[Keys.LAYOUT] = layout.name }
    suspend fun setDefaultEnhancement(value: Enhancement) = edit { it[Keys.ENHANCEMENT] = value.name }
    suspend fun setDefaultPageSize(value: PageSize) = edit { it[Keys.PAGE_SIZE] = value.name }
    suspend fun setOcrLanguage(tag: String) = edit { it[Keys.OCR_LANGUAGE] = tag }
    suspend fun setAutoCapture(enabled: Boolean) = edit { it[Keys.AUTO_CAPTURE] = enabled }
    suspend fun setSearchablePdf(enabled: Boolean) = edit { it[Keys.SEARCHABLE_PDF] = enabled }
    suspend fun setOnboardingCompleted() = edit { it[Keys.ONBOARDED] = true }
    suspend fun setPinEnabled(enabled: Boolean) = edit { it[Keys.PIN_ENABLED] = enabled }
    suspend fun setBiometricEnabled(enabled: Boolean) = edit { it[Keys.BIOMETRIC] = enabled }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { block(it) }
    }
}
