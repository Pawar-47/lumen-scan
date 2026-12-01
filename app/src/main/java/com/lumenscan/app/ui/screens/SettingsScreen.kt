package com.lumenscan.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lumenscan.app.BuildConfig
import com.lumenscan.app.R
import com.lumenscan.app.data.prefs.AppSettings
import com.lumenscan.app.data.prefs.AppearanceMode
import com.lumenscan.app.data.prefs.Enhancement
import com.lumenscan.app.data.prefs.LibraryLayout
import com.lumenscan.app.data.prefs.PageSize
import com.lumenscan.app.ui.components.GlassChip
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.components.SectionTitle
import com.lumenscan.app.ui.theme.LumenTheme

/** SET-001 … SET-019. Each control writes straight through to DataStore. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onAppearance: (AppearanceMode) -> Unit,
    onLayout: (LibraryLayout) -> Unit,
    onEnhancement: (Enhancement) -> Unit,
    onPageSize: (PageSize) -> Unit,
    onAutoCapture: (Boolean) -> Unit,
    onSearchablePdf: (Boolean) -> Unit,
    onClearCache: () -> Unit
) {
    val palette = LumenTheme.palette

    LumenBackground {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(18.dp))

            GroupLabel(stringResource(R.string.settings_appearance))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AppearanceMode.entries.forEach { mode ->
                    GlassChip(
                        label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = settings.appearance == mode
                    ) { onAppearance(mode) }
                }
            }

            Spacer(Modifier.height(20.dp))
            GroupLabel("Library layout default")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryLayout.entries.forEach { layout ->
                    GlassChip(
                        label = layout.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = settings.layout == layout
                    ) { onLayout(layout) }
                }
            }

            Spacer(Modifier.height(20.dp))
            GroupLabel(stringResource(R.string.settings_scan))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(Enhancement.AUTO, Enhancement.DOCUMENT, Enhancement.GRAYSCALE, Enhancement.BLACK_WHITE).forEach { value ->
                    GlassChip(label = value.name.lowercase().replace('_', ' '), selected = settings.defaultEnhancement == value) {
                        onEnhancement(value)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = if (settings.autoCapture) "Auto-capture on" else "Auto-capture off", selected = settings.autoCapture) {
                    onAutoCapture(!settings.autoCapture)
                }
            }

            Spacer(Modifier.height(20.dp))
            GroupLabel(stringResource(R.string.settings_pdf))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageSize.entries.forEach { size ->
                    GlassChip(label = size.label, selected = settings.defaultPageSize == size) { onPageSize(size) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = if (settings.searchablePdf) "Text layer built in" else "Image-only PDF",
                    selected = settings.searchablePdf
                ) {
                    onSearchablePdf(!settings.searchablePdf)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "A text layer makes the export searchable and copyable in any PDF reader. It costs one " +
                    "on-device OCR pass per page while the PDF is written.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Spacer(Modifier.height(20.dp))
            GroupLabel(stringResource(R.string.settings_ocr))
            GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "Latin script · on-device",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "The bundled recogniser reads English and other Latin-script languages offline. " +
                            "Arabic, Urdu and CJK models are not installed in this build and are never offered as if they were.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            GroupLabel(stringResource(R.string.settings_privacy))
            GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "Your documents stay on this device",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        "Lumen has no account, no analytics and no upload. Scans, OCR text and PDFs live in " +
                            "app-private storage until you export or share them yourself.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassChip(label = "Clear cache", selected = false) { onClearCache() }
                }
            }

            Spacer(Modifier.height(20.dp))
            GroupLabel(stringResource(R.string.settings_about))
            GlassSurface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(14.dp)) {
                    Text("Lumen Scan", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Text(
                        "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Third-party components: AndroidX, CameraX, Room, DataStore, ML Kit, Kotlin coroutines. " +
                            "Licences are listed in THIRD_PARTY_LICENSES.md.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    SectionTitle(title = text)
    Spacer(Modifier.height(8.dp))
}
