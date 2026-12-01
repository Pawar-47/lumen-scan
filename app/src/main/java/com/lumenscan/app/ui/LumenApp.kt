package com.lumenscan.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lumenscan.app.data.prefs.AppSettings
import com.lumenscan.app.data.repo.PageDraft
import com.lumenscan.app.di.AppContainer
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.screens.DocumentScreen
import com.lumenscan.app.ui.screens.FoldersScreen
import com.lumenscan.app.ui.screens.HomeScreen
import com.lumenscan.app.ui.screens.LibraryScreen
import com.lumenscan.app.ui.screens.OnboardingScreen
import com.lumenscan.app.ui.screens.PdfViewerScreen
import com.lumenscan.app.ui.screens.SettingsScreen
import com.lumenscan.app.ui.screens.SignatureScreen
import com.lumenscan.app.ui.screens.ToolsScreen
import com.lumenscan.app.ui.scanner.ScannerScreen
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LIBRARY = "library"
    const val FOLDERS = "folders"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"
    const val SCANNER = "scanner"
    const val DOCUMENT = "document/{id}"
    const val PDF = "pdf/{id}"
    const val SIGNATURE = "signature"

    fun document(id: String) = "document/$id"
    fun pdf(id: String) = "pdf/$id"
}

/** UI-NAV-001 … UI-NAV-014: one NavHost, one glass tab bar, modal screens push on top. */
@Composable
fun LumenRoot(container: AppContainer, settings: AppSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val documentsViewModel: DocumentsViewModel = viewModel(factory = DocumentsViewModel.factory(container))
    val state by documentsViewModel.state.collectAsState()

    var importError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val temp = File(context.cacheDir, "import-${UUID.randomUUID()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("The selected file could not be read")
                    container.documents.importImage(temp)
                }.getOrThrow()
            }
            result.onSuccess { id -> navController.navigate(Routes.document(id)) }
                .onFailure { importError = it.message ?: "Import failed" }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val temp = File(context.cacheDir, "import-${UUID.randomUUID()}.pdf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("The selected file could not be read")
                    container.documents.importPdf(temp)
                }.getOrThrow()
            }
            result.onSuccess { id -> navController.navigate(Routes.document(id)) }
                .onFailure { importError = it.message ?: "Import failed" }
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = if (settings.onboardingCompleted) Routes.HOME else Routes.ONBOARDING,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onFinish = {
                    scope.launch { container.settings.setOnboardingCompleted() }
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                })
            }
            composable(Routes.HOME) {
                HomeScreen(
                    state = state,
                    fileStore = container.fileStore,
                    onOpenDocument = { id -> navController.navigate(Routes.document(id)) },
                    onScan = { navController.navigate(Routes.SCANNER) },
                    onImport = { documentPicker.launch(arrayOf("image/*", "application/pdf")) },
                    onSearch = { navController.navigate(Routes.LIBRARY) },
                    onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                    onOpenTools = { navController.navigate(Routes.TOOLS) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    state = state,
                    fileStore = container.fileStore,
                    onQuery = documentsViewModel::setQuery,
                    onSort = documentsViewModel::setSort,
                    onToggleOrder = documentsViewModel::toggleAscending,
                    onFilter = documentsViewModel::setFilter,
                    onLayout = documentsViewModel::setLayout,
                    onOpenDocument = { id -> navController.navigate(Routes.document(id)) },
                    onToggleSelection = documentsViewModel::toggleSelection,
                    onDelete = documentsViewModel::delete,
                    onSelectAll = documentsViewModel::selectAll,
                    onCreateFolder = documentsViewModel::createFolder,
                    onMoveTo = documentsViewModel::moveTo
                )
            }
            composable(Routes.FOLDERS) {
                FoldersScreen(
                    folders = state.folders,
                    onCreateFolder = documentsViewModel::createFolder,
                    onDeleteFolder = documentsViewModel::deleteFolder,
                    onOpenFolder = { }
                )
            }
            composable(Routes.TOOLS) {
                ToolsScreen(
                    onScanMode = { navController.navigate(Routes.SCANNER) },
                    onSignatures = { navController.navigate(Routes.SIGNATURE) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    onAppearance = { scope.launch { container.settings.setAppearance(it) } },
                    onLayout = { scope.launch { container.settings.setLayout(it) } },
                    onEnhancement = { scope.launch { container.settings.setDefaultEnhancement(it) } },
                    onPageSize = { scope.launch { container.settings.setDefaultPageSize(it) } },
                    onAutoCapture = { scope.launch { container.settings.setAutoCapture(it) } },
                    onSearchablePdf = { scope.launch { container.settings.setSearchablePdf(it) } },
                    onClearCache = {
                        scope.launch(Dispatchers.IO) {
                            container.fileStore.clearScratch()
                            com.lumenscan.app.imaging.Thumbnails.clear()
                        }
                    }
                )
            }
            composable(Routes.SCANNER) {
                ScannerScreen(
                    container = container,
                    autoCapture = settings.autoCapture,
                    defaultEnhancement = settings.defaultEnhancement,
                    onFinished = { documentId ->
                        navController.popBackStack()
                        navController.navigate(Routes.document(documentId))
                    },
                    onClose = { navController.popBackStack() }
                )
            }
            composable(Routes.DOCUMENT) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                DocumentScreen(
                    container = container,
                    documentId = id,
                    pageSize = settings.defaultPageSize,
                    ocrLanguage = settings.ocrLanguage,
                    textLayer = settings.searchablePdf,
                    onBack = { navController.popBackStack() },
                    onOpenPdf = { docId -> navController.navigate(Routes.pdf(docId)) }
                )
            }
            composable(Routes.PDF) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                PdfViewerScreen(container = container, documentId = id, onBack = { navController.popBackStack() })
            }
            composable(Routes.SIGNATURE) {
                SignatureScreen(container = container, onBack = { navController.popBackStack() })
            }
        }

        val backStackEntry by navController.currentBackStackEntryAsState()
        val route = backStackEntry?.destination?.route
        if (route in setOf(Routes.HOME, Routes.LIBRARY, Routes.FOLDERS, Routes.TOOLS, Routes.SETTINGS)) {
            GlassTabBar(
                currentRoute = route,
                onSelect = { target ->
                    navController.navigate(target) {
                        popUpTo(Routes.HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    importError?.let { message ->
        AlertDialog(
            onDismissRequest = { importError = null },
            title = { Text("Import failed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { importError = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun GlassTabBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LumenTheme.palette
    val items = listOf(
        TabItem(Routes.HOME, "Home", Icons.Rounded.Home),
        TabItem(Routes.LIBRARY, "Library", Icons.Rounded.PhotoLibrary),
        TabItem(Routes.FOLDERS, "Folders", Icons.Rounded.Folder),
        TabItem(Routes.TOOLS, "Tools", Icons.Rounded.Apps),
        TabItem(Routes.SETTINGS, "Settings", Icons.Rounded.Settings)
    )

    GlassSurface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        strong = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val active = currentRoute == item.route
                val tint by animateColorAsState(
                    if (active) palette.accent else palette.textTertiary,
                    tween(180),
                    label = "tab-tint"
                )
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelect(item.route) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(item.label, style = MaterialTheme.typography.labelMedium, color = tint)
                    Spacer(
                        Modifier
                            .height(2.dp)
                            .size(width = 14.dp, height = 2.dp)
                            .then(
                                if (active) Modifier.background(palette.accent, RoundedCornerShape(2.dp))
                                else Modifier.background(Color.Transparent, RoundedCornerShape(2.dp))
                            )
                    )
                }
            }
        }
    }
}

private data class TabItem(val route: String, val label: String, val icon: ImageVector)
