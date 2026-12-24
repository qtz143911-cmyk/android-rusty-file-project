package com.rustyfiles.android

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.TextStyle
import com.rustyfiles.android.network.FerryManager
import com.rustyfiles.android.storage.CleanerModule
import com.rustyfiles.android.storage.CleanerScanResult
import com.rustyfiles.android.storage.DirectoryAnalysis
import com.rustyfiles.android.storage.FileTransferManager
import com.rustyfiles.android.storage.StorageAnalyzer
import com.rustyfiles.android.storage.StorageVolumeInfo
import com.rustyfiles.android.storage.StorageVolumes
import com.rustyfiles.android.storage.TagsAndPinsStore
import com.rustyfiles.android.storage.TransferClipboard
import com.rustyfiles.android.storage.TransferMode
import com.rustyfiles.android.storage.TransferProgress
import com.rustyfiles.android.storage.VolumeAnalysis
import com.rustyfiles.android.storage.VolumeKind
import com.rustyfiles.android.ui.AppCardRadius
import com.rustyfiles.android.ui.BrowserTab
import com.rustyfiles.android.ui.FerrySettingsDialogContent
import com.rustyfiles.android.ui.FileBadgeIcon
import com.rustyfiles.android.ui.FileThumbnailOrBadge
import com.rustyfiles.android.ui.FolderColorOptions
import com.rustyfiles.android.ui.FolderGlyph
import com.rustyfiles.android.ui.FolderTabBar
import com.rustyfiles.android.ui.ImageThumbnailCache
import com.rustyfiles.android.ui.RustAmber
import com.rustyfiles.android.ui.RustOrange
import com.rustyfiles.android.ui.RustyFilesTheme
import com.rustyfiles.android.ui.SearchGlyph
import com.rustyfiles.android.ui.SkyAccent
import com.rustyfiles.android.ui.SkyDeep
import com.rustyfiles.android.ui.categorizeFile
import com.rustyfiles.android.ui.dualToneGradient
import com.rustyfiles.android.ui.AppBottomNavBar
import com.rustyfiles.android.ui.ShareItemsDialog
import com.rustyfiles.android.ui.AppTab
import com.rustyfiles.android.ui.AppThemeMode
import com.rustyfiles.android.ui.CleanDashboardScreen
import com.rustyfiles.android.ui.FullSettingsScreen
import com.rustyfiles.android.ui.GlassFloatingDock
import com.rustyfiles.android.ui.HomeDashboardScreen
import com.rustyfiles.android.ui.ToolboxScreen
import com.rustyfiles.android.ui.VaultDashboardScreen
import androidx.compose.runtime.mutableLongStateOf
import com.rustyfiles.android.ui.CategoryFilesScreen
import com.rustyfiles.android.storage.MediaCategory
import com.rustyfiles.android.storage.CategoryScanSummary
import com.rustyfiles.android.storage.CategoryScanner
import com.rustyfiles.android.ui.folderColorById
import com.rustyfiles.android.utils.FileHashes
import com.rustyfiles.android.utils.FileOpener
import com.rustyfiles.android.utils.HashCalculator
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SortMode(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date");

    fun next(): SortMode = entries[(ordinal + 1) % entries.size]
}

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    private val bridge: RustCoreBridge by lazy { createDefaultBridge() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("rustyfiles_prefs", Context.MODE_PRIVATE)
        setContent {
            var themeMode by remember {
                mutableStateOf(AppThemeMode.fromId(prefs.getString("theme_mode", "dark")))
            }
            var materialYou by remember { mutableStateOf(prefs.getBoolean("material_you", false)) }
            var accentColorId by remember {
                mutableStateOf(prefs.getString("folder_color", "indigo") ?: "indigo")
            }
            var fontScale by remember {
                mutableFloatStateOf(prefs.getFloat("font_scale", 1.0f).coerceIn(0.85f, 1.25f))
            }
            val isDarkTheme = themeMode != AppThemeMode.LIGHT
            RustyFilesTheme(
                themeMode = themeMode,
                accentColor = folderColorById(accentColorId),
                fontScale = fontScale
            ) {
                RustyFilesScreen(
                    bridge = bridge,
                    resumeTick = resumeTick,
                    isDarkTheme = isDarkTheme,
                    themeMode = themeMode,
                    materialYou = materialYou,
                    accentColorId = accentColorId,
                    fontScale = fontScale,
                    onSelectThemeMode = { next ->
                        themeMode = next
                        prefs.edit().putString("theme_mode", next.id).apply()
                    },
                    onToggleMaterialYou = { next ->
                        materialYou = next
                        prefs.edit().putBoolean("material_you", next).apply()
                    },
                    onSelectAccentColor = { next ->
                        accentColorId = next
                        prefs.edit().putString("folder_color", next).apply()
                    },
                    onChangeFontScale = { next ->
                        fontScale = next
                        prefs.edit().putFloat("font_scale", next).apply()
                    },
                    onToggleTheme = {
                        val next = if (themeMode == AppThemeMode.LIGHT) AppThemeMode.DARK else AppThemeMode.LIGHT
                        themeMode = next
                        prefs.edit().putString("theme_mode", next.id).apply()
                    },
                    onExitApp = { finishAffinity() },
                    hasPermission = { StoragePermissionHelper.hasAllFilesAccess(this) },
                    onOpenAllFilesSettings = {
                        try {
                            startActivity(StoragePermissionHelper.buildAllFilesAccessIntent(this))
                        } catch (_: Exception) {
                            startActivity(StoragePermissionHelper.buildFallbackAllFilesAccessIntent())
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RustyFilesScreen(
    bridge: RustCoreBridge,
    resumeTick: Int,
    isDarkTheme: Boolean,
    themeMode: AppThemeMode,
    materialYou: Boolean,
    accentColorId: String,
    fontScale: Float,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleMaterialYou: (Boolean) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onToggleTheme: () -> Unit,
    onExitApp: () -> Unit,
    hasPermission: () -> Boolean,
    onOpenAllFilesSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fallbackRoot = remember {
        Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
    }

    var granted by remember(resumeTick) { mutableStateOf(hasPermission()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    // Discover Internal (System) Storage + External SD Card / USB volumes off the UI thread
    var volumes by remember { mutableStateOf<List<StorageVolumeInfo>>(emptyList()) }
    LaunchedEffect(granted, resumeTick, refreshTick) {
        volumes = if (granted) {
            withContext(Dispatchers.IO) { StorageVolumes.listVolumes(context) }
        } else {
            emptyList()
        }
    }
    var activeVolumePath by remember { mutableStateOf(fallbackRoot) }
    val activeVolume = remember(volumes, activeVolumePath) {
        volumes.find { it.rootPath == activeVolumePath } ?: volumes.firstOrNull()
    }
    val activeRootPath = activeVolume?.rootPath ?: fallbackRoot

    var currentPath by remember { mutableStateOf(fallbackRoot) }
    var tabs by remember { mutableStateOf(listOf(BrowserTab(id = "tab_0", path = fallbackRoot))) }
    var activeTabId by remember { mutableStateOf("tab_0") }

    // Keep the active tab's path in sync with currentPath
    LaunchedEffect(currentPath, activeTabId) {
        tabs = tabs.map { if (it.id == activeTabId) it.copy(path = currentPath) else it }
    }

    // Initialize Ferry service once
    LaunchedEffect(Unit) {
        FerryManager.init(context)
    }
    val ferryEnabled by FerryManager.enabled.collectAsState()
    val ferryIncoming by FerryManager.incomingRequest.collectAsState()

    var pinnedPaths by remember { mutableStateOf(TagsAndPinsStore.loadPins(context)) }

    var showFerryDialog by remember { mutableStateOf(false) }
    var ferrySendTarget by remember { mutableStateOf<File?>(null) }

    var showHidden by remember { mutableStateOf(false) }
    var sortAsc by remember { mutableStateOf(true) }
    var sortMode by remember { mutableStateOf(SortMode.NAME) }
    var gridView by remember { mutableStateOf(true) }
    var deepSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    var rows by remember { mutableStateOf<List<FileRow>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    // Details / actions sheet, long-press list dialog & permanent delete confirm state
    var selectedItem by remember { mutableStateOf<FileRow?>(null) }
    var longPressedItem by remember { mutableStateOf<FileRow?>(null) }
    var permanentDeleteTarget by remember { mutableStateOf<FileRow?>(null) }
    var deleting by remember { mutableStateOf(false) }

    // Multi-select (persists across nested subfolders so folders within folders can be selected together)
    var browseSelectMode by remember { mutableStateOf(false) }
    var browseSelectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var shareTargets by remember { mutableStateOf<List<File>>(emptyList()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    val toggleBrowseSelect: (String) -> Unit = { path ->
        val next = browseSelectedPaths.toMutableSet()
        if (!next.add(path)) next.remove(path)
        browseSelectedPaths = next
        browseSelectMode = next.isNotEmpty()
    }

    // Copy & Cut module state (supports single and multi-file category batches)
    var clipboard by remember { mutableStateOf<TransferClipboard?>(null) }
    var batchClipboardFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var batchClipboardMode by remember { mutableStateOf(TransferMode.COPY) }
    var transferActive by remember { mutableStateOf(false) }
    var transferProgress by remember { mutableStateOf<TransferProgress?>(null) }

    // Persisted folder icon color (synced with Settings Accent color) & grid density
    val prefs = remember { context.getSharedPreferences("rustyfiles_prefs", Context.MODE_PRIVATE) }
    var folderColorId by remember(accentColorId) { mutableStateOf(accentColorId) }
    val activeFolderColor = remember(accentColorId) { folderColorById(accentColorId) }
    var folderIconSizeDp by remember {
        mutableFloatStateOf(prefs.getFloat("folder_icon_size", 44f).coerceIn(32f, 72f))
    }
    var gridColumns by remember {
        mutableIntStateOf(prefs.getInt("grid_columns", 4).coerceIn(3, 6))
    }
    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var activeCategory by remember { mutableStateOf<MediaCategory?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var categoryScanSummary by remember { mutableStateOf(CategoryScanSummary()) }
    LaunchedEffect(granted, activeRootPath, refreshTick) {
        if (granted) {
            categoryScanSummary = withContext(Dispatchers.IO) {
                CategoryScanner.scan(activeRootPath)
            }
        }
    }

    // Settings/Developer dialog, Cleaner & Storage Analysis dialog state
    var showSettings by remember { mutableStateOf(false) }
    var showCleaner by remember { mutableStateOf(false) }
    var cleanerScanning by remember { mutableStateOf(false) }
    var cleanerResult by remember { mutableStateOf<CleanerScanResult?>(null) }
    var cleanTemp by remember { mutableStateOf(true) }
    var cleanZeroByte by remember { mutableStateOf(true) }
    var cleanEmptyFolders by remember { mutableStateOf(true) }

    var showAnalyzer by remember { mutableStateOf(false) }
    var analyzerLoading by remember { mutableStateOf(false) }
    var analyzerVolume by remember { mutableStateOf<StorageVolumeInfo?>(null) }
    var analyzerPath by remember { mutableStateOf("") }
    var analyzerDirResult by remember { mutableStateOf<DirectoryAnalysis?>(null) }
    var selectedAnalyzerPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var analyzerDeleting by remember { mutableStateOf(false) }

    val loadAnalyzerPath: (String) -> Unit = { targetPath ->
        analyzerPath = targetPath
        analyzerLoading = true
        selectedAnalyzerPaths = emptySet()
        scope.launch {
            val res = withContext(Dispatchers.IO) { StorageAnalyzer.analyzeDirectory(targetPath) }
            analyzerDirResult = res
            analyzerLoading = false
        }
    }

    // Archive preview state
    var archivePreviewTarget by remember { mutableStateOf<FileRow?>(null) }
    var archiveItems by remember { mutableStateOf<List<FileRow>>(emptyList()) }
    var archiveLoading by remember { mutableStateOf(false) }
    var archiveError by remember { mutableStateOf<String?>(null) }
    var extracting by remember { mutableStateOf(false) }

    val legacyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        granted = hasPermission()
        refreshTick++
    }

    LaunchedEffect(currentPath, showHidden, query, sortAsc, sortMode, deepSearch, granted, refreshTick) {
        if (!granted) {
            rows = emptyList()
            return@LaunchedEffect
        }
        loading = true
        val fetched = withContext(Dispatchers.IO) {
            try {
                val base = if (deepSearch && query.isNotBlank()) {
                    bridge.search(currentPath, query.trim(), showHidden)
                } else {
                    bridge.listDir(currentPath, showHidden, query, sortAsc)
                }
                sortRows(base, sortMode, sortAsc)
            } catch (_: Exception) {
                emptyList()
            }
        }
        rows = fetched
        loading = false
    }

    val startTransfer: (TransferClipboard, String, String) -> Unit = { clip, destDirPath, destLabel ->
        transferActive = true
        transferProgress = null
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    FileTransferManager.executeTransfer(
                        clipboard = clip,
                        destDirPath = destDirPath,
                        onProgress = { prog -> transferProgress = prog }
                    )
                }
            }
            transferActive = false
            transferProgress = null
            res.onSuccess { done ->
                val verb = if (clip.mode == TransferMode.CUT) "Moved" else "Copied"
                Toast.makeText(
                    context,
                    "$verb ${done.filesTransferred} item(s) to $destLabel",
                    Toast.LENGTH_SHORT
                ).show()
                if (clip.mode == TransferMode.CUT && clipboard?.sourcePath == clip.sourcePath) {
                    clipboard = null
                }
                refreshTick++
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.message ?: "Transfer failed",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val isAtRoot = currentPath == activeRootPath
    val canGoUp = granted && !isAtRoot && currentPath != "/"
    val navigateBack: () -> Unit = {
        val parent = File(currentPath).parentFile
        if (parent != null) {
            currentPath = parent.absolutePath
            query = ""
            deepSearch = false
        }
    }

    // Subsidiary Back Gesture:
    // 1. Single back gesture -> Back action (close Settings / close Category / parent folder / Home tab)
    // 2. Double back gesture (within 2s at Home) -> Exit app
    BackHandler(enabled = true) {
        when {
            showSettings -> showSettings = false
            activeCategory != null -> activeCategory = null
            activeTab == AppTab.BROWSE && canGoUp -> navigateBack()
            activeTab != AppTab.HOME -> activeTab = AppTab.HOME
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    onExitApp()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val folderCount = remember(rows) { rows.count { it.isDir } }
    val fileCount = remember(rows) { rows.count { !it.isDir } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (!showSettings && activeCategory == null && activeTab == AppTab.BROWSE) {
                Column {
                    AppHeader(
                        backendName = bridge.backendName,
                        granted = granted,
                        canGoUp = canGoUp,
                        gridView = gridView,
                        isDarkTheme = isDarkTheme,
                        onUp = navigateBack,
                        onHome = {
                            currentPath = activeRootPath
                            query = ""
                            deepSearch = false
                            refreshTick++
                        },
                        onToggleView = { gridView = !gridView },
                        onRefresh = {
                            refreshTick++
                            Toast.makeText(context, "Refreshed", Toast.LENGTH_SHORT).show()
                        },
                        onToggleTheme = onToggleTheme,
                        onOpenCleaner = { activeTab = AppTab.CLEAN },
                        onOpenAnalyzer = {
                            val avail = volumes.ifEmpty { StorageVolumes.listVolumes(context) }
                            val initialVol = avail.find { it.rootPath == activeRootPath } ?: avail.firstOrNull()
                            analyzerVolume = initialVol
                            showAnalyzer = true
                            if (initialVol != null) {
                                loadAnalyzerPath(initialVol.rootPath)
                            } else {
                                analyzerDirResult = null
                                analyzerLoading = false
                            }
                        },
                        onOpenSettings = { showSettings = true },
                        onExit = onExitApp
                    )
                }
            }
        },
        bottomBar = {
            if (!showSettings && activeCategory == null && granted) {
                Column {
                    AnimatedVisibility(
                        visible = activeTab == AppTab.BROWSE && (browseSelectMode || browseSelectedPaths.isNotEmpty())
                    ) {
                        val allCurrentPaths = remember(rows, currentPath) {
                            rows.map { File(currentPath, it.name).absolutePath }.toSet()
                        }
                        val allCurrentSelected = allCurrentPaths.isNotEmpty() && allCurrentPaths.all { it in browseSelectedPaths }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 4.dp,
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${browseSelectedPaths.size} selected (across folders)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = if (allCurrentSelected) "Deselect folder" else "Select all here",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.clickable {
                                                browseSelectedPaths = if (allCurrentSelected) {
                                                    browseSelectedPaths - allCurrentPaths
                                                } else {
                                                    browseSelectedPaths + allCurrentPaths
                                                }
                                                browseSelectMode = true
                                            }
                                        )
                                        Text(
                                            text = "Done",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.clickable {
                                                browseSelectedPaths = emptySet()
                                                browseSelectMode = false
                                            }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val selFiles = browseSelectedPaths.map { File(it) }.filter { it.exists() }
                                    val actionBtn: @Composable (String, Color, () -> Unit) -> Unit = { label, bg, onClick ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selFiles.isNotEmpty()) bg else bg.copy(alpha = 0.35f))
                                                .clickable(enabled = selFiles.isNotEmpty()) { onClick() }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    actionBtn("Share", Color(0xFF16A34A)) {
                                        shareTargets = selFiles
                                    }
                                    actionBtn("Copy", Color(0xFF2563EB)) {
                                        batchClipboardFiles = selFiles
                                        batchClipboardMode = TransferMode.COPY
                                        val first = selFiles.first()
                                        clipboard = TransferClipboard(
                                            first.absolutePath,
                                            "${selFiles.size} item(s)",
                                            first.isDirectory,
                                            TransferMode.COPY
                                        )
                                        browseSelectedPaths = emptySet()
                                        browseSelectMode = false
                                        Toast.makeText(context, "Copy ready: ${selFiles.size} item(s)", Toast.LENGTH_SHORT).show()
                                    }
                                    actionBtn("Cut", Color(0xFF7C3AED)) {
                                        batchClipboardFiles = selFiles
                                        batchClipboardMode = TransferMode.CUT
                                        val first = selFiles.first()
                                        clipboard = TransferClipboard(
                                            first.absolutePath,
                                            "${selFiles.size} item(s)",
                                            first.isDirectory,
                                            TransferMode.CUT
                                        )
                                        browseSelectedPaths = emptySet()
                                        browseSelectMode = false
                                        Toast.makeText(context, "Cut ready: ${selFiles.size} item(s)", Toast.LENGTH_SHORT).show()
                                    }
                                    actionBtn("Delete", Color(0xFFDC2626)) {
                                        confirmBatchDelete = true
                                    }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = clipboard != null) {
                        clipboard?.let { clip ->
                            ClipboardPasteBar(
                                clipboard = clip,
                                destLabel = activeVolume?.label ?: "Storage",
                                enabled = !transferActive,
                                onPaste = {
                                    val label = File(currentPath).name.ifEmpty { activeVolume?.label ?: "destination" }
                                    startTransfer(clip, currentPath, label)
                                },
                                onCancel = { clipboard = null }
                            )
                        }
                    }
                    AppBottomNavBar(
                        activeTab = activeTab,
                        onSelectTab = {
                            activeCategory = null
                            activeTab = it
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (!granted) {
            PermissionGate(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                onRequest = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        onOpenAllFilesSettings()
                    } else {
                        legacyLauncher.launch(StoragePermissionHelper.legacyPermissions())
                    }
                },
                onRecheck = {
                    granted = hasPermission()
                    refreshTick++
                }
            )
        } else if (showSettings) {
            FullSettingsScreen(
                themeMode = themeMode,
                materialYou = materialYou,
                accentColorId = accentColorId,
                gridColumns = gridColumns,
                folderIconSizeDp = folderIconSizeDp,
                fontScale = fontScale,
                gridViewDefault = gridView,
                onSelectThemeMode = onSelectThemeMode,
                onToggleMaterialYou = onToggleMaterialYou,
                onSelectAccentColor = { id ->
                    folderColorId = id
                    onSelectAccentColor(id)
                },
                onChangeGridColumns = { cols ->
                    gridColumns = cols
                    prefs.edit().putInt("grid_columns", cols).apply()
                },
                onChangeFolderSize = { next ->
                    folderIconSizeDp = next
                    prefs.edit().putFloat("folder_icon_size", next).apply()
                },
                onChangeFontScale = onChangeFontScale,
                onToggleGridViewDefault = { gridView = it },
                onOpenFerry = {
                    ferrySendTarget = null
                    showFerryDialog = true
                },
                onBack = { showSettings = false },
                modifier = Modifier.padding(innerPadding)
            )
        } else if (activeCategory != null) {
            val cat = activeCategory!!
            CategoryFilesScreen(
                category = cat,
                files = categoryScanSummary.filesByCategory[cat] ?: emptyList(),
                clipboardLabel = clipboard?.let { "${it.mode.label}: ${it.name}" },
                onBack = { activeCategory = null },
                onCopyFiles = { selected ->
                    val first = selected.firstOrNull() ?: return@CategoryFilesScreen
                    batchClipboardFiles = selected
                    batchClipboardMode = TransferMode.COPY
                    clipboard = TransferClipboard(
                        sourcePath = first.absolutePath,
                        name = if (selected.size == 1) first.name else "${selected.size} files",
                        isDir = false,
                        mode = TransferMode.COPY
                    )
                    Toast.makeText(
                        context,
                        "Copied ${if (selected.size == 1) first.name else "${selected.size} files"} — tap Paste or open Browse",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onCutFiles = { selected ->
                    val first = selected.firstOrNull() ?: return@CategoryFilesScreen
                    batchClipboardFiles = selected
                    batchClipboardMode = TransferMode.CUT
                    clipboard = TransferClipboard(
                        sourcePath = first.absolutePath,
                        name = if (selected.size == 1) first.name else "${selected.size} files",
                        isDir = false,
                        mode = TransferMode.CUT
                    )
                    Toast.makeText(
                        context,
                        "Cut ${if (selected.size == 1) first.name else "${selected.size} files"} — tap Paste or open Browse",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onPasteHere = {
                    val destDir = if (cat.targetFolder.isNotBlank()) {
                        File(activeRootPath, cat.targetFolder).apply { mkdirs() }
                    } else File(activeRootPath)
                    val batch = batchClipboardFiles
                    if (batch.size > 1) {
                        val mode = batchClipboardMode
                        scope.launch {
                            var done = 0
                            withContext(Dispatchers.IO) {
                                batch.forEach { src ->
                                    runCatching {
                                        FileTransferManager.executeTransfer(
                                            TransferClipboard(src.absolutePath, src.name, src.isDirectory, mode),
                                            destDir.absolutePath
                                        )
                                        done++
                                    }
                                }
                            }
                            batchClipboardFiles = emptyList()
                            clipboard = null
                            categoryScanSummary = withContext(Dispatchers.IO) { CategoryScanner.scan(activeRootPath) }
                            refreshTick++
                            Toast.makeText(context, "${mode.label}: $done file(s) to ${destDir.name}", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val clip = clipboard ?: return@CategoryFilesScreen
                        batchClipboardFiles = emptyList()
                        startTransfer(clip, destDir.absolutePath, destDir.name.ifBlank { "Storage" })
                    }
                },
                onDeleteFiles = { toDelete ->
                    scope.launch {
                        val deletedCount = withContext(Dispatchers.IO) {
                            var count = 0
                            toDelete.forEach { file ->
                                if (deletePermanentlyNoResidue(context, file) > 0) count++
                            }
                            count
                        }
                        val updated = withContext(Dispatchers.IO) { CategoryScanner.scan(activeRootPath) }
                        categoryScanSummary = updated
                        refreshTick++
                        Toast.makeText(context, "Deleted $deletedCount file(s)", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.padding(innerPadding)
            )
        } else if (activeTab == AppTab.HOME) {
            HomeDashboardScreen(
                primaryVolume = activeVolume,
                scanSummary = categoryScanSummary,
                onOpenSettings = { showSettings = true },
                onSearchClick = {
                    activeTab = AppTab.BROWSE
                    deepSearch = true
                },
                onOpenStorage = {
                    activeTab = AppTab.BROWSE
                },
                onOpenFolder = { folderPath ->
                    currentPath = folderPath
                    query = ""
                    deepSearch = false
                    activeTab = AppTab.BROWSE
                },
                onOpenCategory = { cat ->
                    activeCategory = cat
                },
                onOpenClean = { activeTab = AppTab.CLEAN },
                onOpenVault = { activeTab = AppTab.VAULT },
                onOpenToolbox = { activeTab = AppTab.TOOLS },
                onOpenFerry = {
                    ferrySendTarget = null
                    showFerryDialog = true
                },
                onOpenScanner = {
                    try {
                        context.startActivity(Intent("com.google.android.gms.mlkit.vision.BARCODE_SCANNER"))
                    } catch (_: Exception) {
                        activeTab = AppTab.TOOLS
                    }
                },
                modifier = Modifier.padding(innerPadding)
            )
        } else if (activeTab == AppTab.CLEAN) {
            CleanDashboardScreen(
                scanSummary = categoryScanSummary,
                cleanerResult = cleanerResult,
                scanning = cleanerScanning,
                onRunSmartScan = {
                    cleanerScanning = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) { CleanerModule.scan(activeRootPath) }
                        val cat = withContext(Dispatchers.IO) { CategoryScanner.scan(activeRootPath) }
                        cleanerResult = res
                        categoryScanSummary = cat
                        cleanerScanning = false
                    }
                },
                onCleanNow = {
                    val res = cleanerResult ?: return@CleanDashboardScreen
                    scope.launch {
                        val summary = withContext(Dispatchers.IO) {
                            CleanerModule.clean(res, deleteTemp = true, deleteZeroByte = true, deleteEmptyFolders = true)
                        }
                        cleanerResult = CleanerScanResult()
                        refreshTick++
                        Toast.makeText(
                            context,
                            "Cleaned ${summary.deletedFiles} files & ${summary.deletedFolders} folders",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onSearchClick = { activeTab = AppTab.BROWSE },
                modifier = Modifier.padding(innerPadding)
            )
        } else if (activeTab == AppTab.VAULT) {
            VaultDashboardScreen(
                onOpenVaultFolder = { path ->
                    currentPath = path
                    query = ""
                    deepSearch = false
                    activeTab = AppTab.BROWSE
                },
                modifier = Modifier.padding(innerPadding)
            )
        } else if (activeTab == AppTab.TOOLS) {
            ToolboxScreen(
                rootPath = activeRootPath,
                onBack = { activeTab = AppTab.HOME },
                onRefreshStorage = { refreshTick++ },
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Multi-folder Tab Bar modeled after RustyFiles desktop tabs
                FolderTabBar(
                    tabs = tabs,
                    activeTabId = activeTabId,
                    onSelectTab = { tab ->
                        activeTabId = tab.id
                        currentPath = tab.path
                        query = ""
                        deepSearch = false
                    },
                    onCloseTab = { tab ->
                        if (tabs.size > 1) {
                            val remaining = tabs.filterNot { it.id == tab.id }
                            tabs = remaining
                            if (activeTabId == tab.id) {
                                activeTabId = remaining.last().id
                                currentPath = remaining.last().path
                            }
                        }
                    },
                    onAddTab = {
                        val newId = "tab_${UUID.randomUUID().toString().take(6)}"
                        tabs = tabs + BrowserTab(id = newId, path = activeRootPath)
                        activeTabId = newId
                        currentPath = activeRootPath
                        query = ""
                        deepSearch = false
                    },
                    ferryOn = ferryEnabled,
                    onOpenFerry = {
                        ferrySendTarget = null
                        showFerryDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )

                // Storage Volume Switcher (compact single-line bar)
                if (volumes.isNotEmpty() && query.isBlank()) {
                    StorageVolumeSwitcher(
                        volumes = volumes,
                        activeRootPath = activeRootPath,
                        onSelectVolume = { vol ->
                            activeVolumePath = vol.rootPath
                            currentPath = vol.rootPath
                            query = ""
                            deepSearch = false
                        }
                    )
                }

                // Pinned favorite folders strip
                if (pinnedPaths.isNotEmpty() && query.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        pinnedPaths.forEach { pinPath ->
                            val pinName = File(pinPath).name.ifBlank { "Root" }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        currentPath = pinPath
                                        query = ""
                                        deepSearch = false
                                    },
                                color = if (currentPath == pinPath) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "★ $pinName",
                                    fontSize = 10.5.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Quick shortcuts when at root & not searching
                AnimatedVisibility(visible = isAtRoot && query.isBlank()) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                        QuickShortcutsRow(
                            rootPath = activeRootPath,
                            onNavigate = { target ->
                                currentPath = target
                                query = ""
                            }
                        )
                    }
                }

                // Breadcrumb path navigation
                BreadcrumbBar(
                    rootLabel = if (activeVolume?.kind == VolumeKind.SD_CARD) activeVolume.label else "Internal",
                    rootPath = activeRootPath,
                    currentPath = currentPath,
                    onSelectPath = {
                        currentPath = it
                        query = ""
                        deepSearch = false
                    }
                )

                // Search bar
                SearchBarBox(
                    query = query,
                    deepSearch = deepSearch,
                    onQueryChange = { query = it },
                    onClear = {
                        query = ""
                        deepSearch = false
                    },
                    onToggleDeep = { deepSearch = !deepSearch }
                )

                // Compact Filter & Sort pills row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { sortMode = sortMode.next() },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Sort: ${sortMode.label}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { sortAsc = !sortAsc },
                        shape = RoundedCornerShape(8.dp),
                        color = if (!sortAsc) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = if (sortAsc) "Asc ↑" else "Desc ↓",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showHidden = !showHidden },
                        shape = RoundedCornerShape(8.dp),
                        color = if (showHidden) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = if (showHidden) "Hidden •" else "Hidden",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "$folderCount dirs · $fileCount files",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (loading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                AnimatedContent(
                    targetState = Triple(currentPath, gridView, (!loading && rows.isEmpty())),
                    transitionSpec = {
                        (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)))
                            .togetherWith(fadeOut(tween(150)))
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "browser_content_transition"
                ) { (_, isGrid, isEmpty) ->
                    if (isEmpty) {
                        EmptyFolderState(query = query)
                    } else if (isGrid) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val cellMinWidth = (folderIconSizeDp + 22f).coerceAtLeast(56f)
                            val maxSafeCols = ((maxWidth.value - 12f) / cellMinWidth).toInt().coerceIn(3, 6)
                            val cols = gridColumns.coerceIn(3, maxSafeCols)
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(rows, key = { "${it.isDir}:${it.name}" }) { item ->
                                    val itemPath = File(currentPath, item.name).absolutePath
                                    val isSel = itemPath in browseSelectedPaths
                                    FileGridCard(
                                        item = item,
                                        fullPath = itemPath,
                                        folderTint = activeFolderColor,
                                        iconSizeDp = folderIconSizeDp,
                                        selectMode = browseSelectMode || browseSelectedPaths.isNotEmpty(),
                                        selected = isSel,
                                        modifier = Modifier.animateItem(),
                                        onClick = {
                                            if (browseSelectMode || browseSelectedPaths.isNotEmpty()) {
                                                toggleBrowseSelect(itemPath)
                                            } else if (item.isDir) {
                                                currentPath = itemPath
                                                query = ""
                                                deepSearch = false
                                            } else {
                                                selectedItem = item
                                            }
                                        },
                                        onOpenFolder = if (item.isDir) {
                                            {
                                                currentPath = itemPath
                                                query = ""
                                                deepSearch = false
                                            }
                                        } else null,
                                        onLongClick = { longPressedItem = item }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(rows, key = { "${it.isDir}:${it.name}" }) { item ->
                                val itemPath = File(currentPath, item.name).absolutePath
                                val isSel = itemPath in browseSelectedPaths
                                FileListCard(
                                    item = item,
                                    fullPath = itemPath,
                                    folderTint = activeFolderColor,
                                    iconSizeDp = (folderIconSizeDp * 0.78f).coerceIn(28f, 52f),
                                    selectMode = browseSelectMode || browseSelectedPaths.isNotEmpty(),
                                    selected = isSel,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (browseSelectMode || browseSelectedPaths.isNotEmpty()) {
                                            toggleBrowseSelect(itemPath)
                                        } else if (item.isDir) {
                                            currentPath = itemPath
                                            query = ""
                                            deepSearch = false
                                        } else {
                                            selectedItem = item
                                        }
                                    },
                                    onOpenFolder = if (item.isDir) {
                                        {
                                            currentPath = itemPath
                                            query = ""
                                            deepSearch = false
                                        }
                                    } else null,
                                    onLongClick = { longPressedItem = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Item details + Inspector (Thumbnail, Color Tags, Hash, Ferry, Recycle Bin)
    selectedItem?.let { item ->
        val fullPath = File(currentPath, item.name).absolutePath
        val isArch = remember(fullPath, item.isDir) { !item.isDir && bridge.isArchive(fullPath) }
        val isImage = remember(item.isDir, item.ext) { ImageThumbnailCache.isSupportedImage(item.isDir, item.ext) }
        var imageDims by remember(fullPath) { mutableStateOf<String?>(null) }
        var hashResult by remember(fullPath) { mutableStateOf<FileHashes?>(null) }
        var hashing by remember(fullPath) { mutableStateOf(false) }
        val isPinned = pinnedPaths.contains(fullPath)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        LaunchedEffect(fullPath, isImage) {
            if (isImage) {
                imageDims = withContext(Dispatchers.IO) {
                    try { ImageThumbnailCache.readImageDimensions(fullPath) } catch (_: Exception) { null }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { selectedItem = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FileThumbnailOrBadge(
                        path = fullPath,
                        isDir = item.isDir,
                        ext = item.ext,
                        size = 64.dp,
                        folderTint = activeFolderColor,
                        decodePx = 320
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (item.isDir) "Folder"
                            else "${categorizeFile(false, item.ext).label} · ${formatSize(item.size)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DetailRow("Storage", activeVolume?.label ?: "Storage")
                DetailRow("Path", fullPath)
                if (!item.isDir) {
                    DetailRow("Size", "${formatSize(item.size)} (${item.size} bytes)")
                }
                if (imageDims != null) {
                    DetailRow("Dimensions", imageDims!!)
                }
                DetailRow("Modified", formatDate(item.modifiedMs))
                DetailRow("Hidden", if (item.isHidden) "Yes" else "No")

                // Calculate Hash (MD5, SHA-1, SHA-256) matching RustyFiles Inspector
                if (!item.isDir) {
                    if (hashResult != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Checksums", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SkyAccent)
                            Text("MD5: ${hashResult!!.md5}", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("SHA-1: ${hashResult!!.sha1}", fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("SHA-256: ${hashResult!!.sha256}", fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !hashing,
                            onClick = {
                                hashing = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching { HashCalculator.compute(File(fullPath)) }
                                    }
                                    hashing = false
                                    res.onSuccess { hashResult = it }
                                        .onFailure { Toast.makeText(context, it.message ?: "Hash failed", Toast.LENGTH_SHORT).show() }
                                }
                            }
                        ) {
                            Text(if (hashing) "Calculating hashes…" else "Calculate hash (MD5, SHA-1, SHA-256)")
                        }
                    }
                }

                // Send with Ferry & Pin/Recycle Bin quick actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (item.isDir) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                pinnedPaths = TagsAndPinsStore.togglePin(context, fullPath)
                                Toast.makeText(
                                    context,
                                    if (pinnedPaths.contains(fullPath)) "Pinned ${item.name}" else "Unpinned ${item.name}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            Text(if (isPinned) "Unpin" else "Pin Folder")
                        }
                    } else {
                        Button(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RustOrange),
                            onClick = {
                                ferrySendTarget = File(fullPath)
                                selectedItem = null
                                showFerryDialog = true
                            }
                        ) {
                            Text("Send with Ferry", maxLines = 1, fontSize = 12.sp)
                        }
                    }
                }

                // Copy & Cut buttons (cross-storage ready)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            clipboard = TransferClipboard(
                                sourcePath = fullPath,
                                name = item.name,
                                isDir = item.isDir,
                                mode = TransferMode.COPY
                            )
                            selectedItem = null
                            Toast.makeText(context, "Copied: ${item.name} — navigate & Paste", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Copy")
                    }
                    Button(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SkyDeep),
                        onClick = {
                            clipboard = TransferClipboard(
                                sourcePath = fullPath,
                                name = item.name,
                                isDir = item.isDir,
                                mode = TransferMode.CUT
                            )
                            selectedItem = null
                            Toast.makeText(context, "Cut: ${item.name} — navigate & Paste", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Cut")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (item.isDir) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                selectedItem = null
                                currentPath = fullPath
                                query = ""
                                deepSearch = false
                            }
                        ) {
                            Text("Open Folder")
                        }
                    } else {
                        Button(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyDeep),
                            onClick = { FileOpener.openWithChooser(context, fullPath) }
                        ) {
                            Text("Open With App", maxLines = 1)
                        }
                    }
                    if (isArch) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val target = item
                                selectedItem = null
                                archivePreviewTarget = target
                                archiveLoading = true
                                archiveError = null
                                archiveItems = emptyList()
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching { bridge.listArchive(fullPath, null) }
                                    }
                                    archiveLoading = false
                                    result.onSuccess { archiveItems = it }
                                        .onFailure { archiveError = it.message ?: "Failed to read archive" }
                                }
                            }
                        ) {
                            Text("Archive", maxLines = 1)
                        }
                    }
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { selectedItem = null }
                ) {
                    Text("Close")
                }
            }
        }
    }

    // Long-press Action Dialog (Clean Ordered List Form):
    // Copy, Cut, Paste, Permanent Delete, Open With, Send to Other Storage, File Info
    if (shareTargets.isNotEmpty()) {
        ShareItemsDialog(
            targets = shareTargets,
            onDismiss = { shareTargets = emptyList() }
        )
    }

    if (confirmBatchDelete && browseSelectedPaths.isNotEmpty()) {
        val count = browseSelectedPaths.size
        AlertDialog(
            onDismissRequest = { if (!deleting) confirmBatchDelete = false },
            title = { Text("Delete $count selected item(s)?") },
            text = { Text("Selected folders (including contents) and files will be permanently deleted.") },
            confirmButton = {
                Button(
                    enabled = !deleting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        val targets = browseSelectedPaths.toList()
                        deleting = true
                        scope.launch {
                            var ok = 0
                            withContext(Dispatchers.IO) {
                                targets.forEach { p ->
                                    if (deletePermanentlyNoResidue(context, File(p)) > 0) ok++
                                }
                            }
                            deleting = false
                            confirmBatchDelete = false
                            browseSelectedPaths = emptySet()
                            browseSelectMode = false
                            refreshTick++
                            Toast.makeText(context, "Deleted $ok item(s)", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text(if (deleting) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                OutlinedButton(enabled = !deleting, onClick = { confirmBatchDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    longPressedItem?.let { item ->
        val fullPath = File(currentPath, item.name).absolutePath
        val otherVolumes = volumes.filter { it.rootPath != activeRootPath }
        val pasteTargetDir = if (item.isDir) fullPath else currentPath
        val pasteTargetLabel = if (item.isDir) item.name else (File(currentPath).name.ifEmpty { activeVolume?.label ?: "folder" })

        AlertDialog(
            onDismissRequest = { longPressedItem = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FileBadgeIcon(isDir = item.isDir, ext = item.ext, size = 40.dp, folderTint = activeFolderColor)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (item.isDir) "Folder · ${activeVolume?.label ?: "Storage"}"
                            else "${formatSize(item.size)} · ${formatDateShort(item.modifiedMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DialogActionRow(
                        label = "Select (Multi-select)",
                        subtitle = if (item.isDir) "Select multiple folders & subfolders together" else "Select multiple files or folders together",
                        accentColor = Color(0xFF8B5CF6),
                        onClick = {
                            toggleBrowseSelect(fullPath)
                            longPressedItem = null
                        }
                    )
                    DialogActionRow(
                        label = "Share",
                        subtitle = if (item.isDir) "Share folder or files inside to WhatsApp, Instagram, etc." else "Share to WhatsApp, Instagram, Telegram & more",
                        accentColor = Color(0xFF16A34A),
                        onClick = {
                            shareTargets = listOf(File(fullPath))
                            longPressedItem = null
                        }
                    )
                    DialogActionRow(
                        label = "Copy",
                        subtitle = "Prepare to copy to any folder or storage",
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            clipboard = TransferClipboard(fullPath, item.name, item.isDir, TransferMode.COPY)
                            longPressedItem = null
                            Toast.makeText(context, "Copy ready: ${item.name}", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DialogActionRow(
                        label = "Cut",
                        subtitle = "Prepare to move to another folder or storage",
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            clipboard = TransferClipboard(fullPath, item.name, item.isDir, TransferMode.CUT)
                            longPressedItem = null
                            Toast.makeText(context, "Cut ready: ${item.name}", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DialogActionRow(
                        label = if (item.isDir) "Paste Inside" else "Paste Here",
                        subtitle = clipboard?.let { "${it.mode.label}: ${it.name}" } ?: "Clipboard is empty",
                        enabled = clipboard != null && !transferActive,
                        accentColor = Color(0xFF4ADE80),
                        onClick = {
                            val clip = clipboard
                            longPressedItem = null
                            if (clip != null) {
                                startTransfer(clip, pasteTargetDir, pasteTargetLabel)
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    DialogActionRow(
                        label = "Permanent Delete",
                        subtitle = "Remove completely with zero residue",
                        accentColor = Color(0xFFF87171),
                        onClick = {
                            longPressedItem = null
                            permanentDeleteTarget = item
                        }
                    )
                    if (!item.isDir) {
                        DialogActionRow(
                            label = "Open With App",
                            subtitle = "MX Player, VLC, Adobe Reader, Gallery, etc.",
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                longPressedItem = null
                                FileOpener.openWithChooser(context, fullPath)
                            }
                        )
                    }
                    otherVolumes.forEach { targetVol ->
                        DialogActionRow(
                            label = "Copy → ${targetVol.label}",
                            subtitle = "Send directly to ${targetVol.label}",
                            accentColor = Color(0xFF38BDF8),
                            enabled = !transferActive,
                            onClick = {
                                val clip = TransferClipboard(fullPath, item.name, item.isDir, TransferMode.COPY)
                                longPressedItem = null
                                startTransfer(clip, targetVol.rootPath, targetVol.label)
                            }
                        )
                        DialogActionRow(
                            label = "Move → ${targetVol.label}",
                            subtitle = "Cut & transfer directly to ${targetVol.label}",
                            accentColor = Color(0xFFFF9248),
                            enabled = !transferActive,
                            onClick = {
                                val clip = TransferClipboard(fullPath, item.name, item.isDir, TransferMode.CUT)
                                longPressedItem = null
                                startTransfer(clip, targetVol.rootPath, targetVol.label)
                            }
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    DialogActionRow(
                        label = "File Info",
                        subtitle = "Path, size, bytes, modified date",
                        accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            longPressedItem = null
                            selectedItem = item
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { longPressedItem = null }) {
                    Text("Close")
                }
            }
        )
    }

    // Permanent Delete confirmation dialog (zero residue + MediaStore cleanup)
    permanentDeleteTarget?.let { target ->
        val fullPath = File(currentPath, target.name).absolutePath
        AlertDialog(
            onDismissRequest = { if (!deleting) permanentDeleteTarget = null },
            title = { Text("Permanent Delete?") },
            text = {
                Text(
                    "\"${target.name}\" will be permanently deleted with no residue or recycle bin backup. This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    enabled = !deleting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        deleting = true
                        scope.launch {
                            val removedCount = withContext(Dispatchers.IO) {
                                deletePermanentlyNoResidue(context, File(fullPath))
                            }
                            deleting = false
                            permanentDeleteTarget = null
                            if (clipboard?.sourcePath == fullPath) {
                                clipboard = null
                            }
                            if (removedCount > 0) {
                                Toast.makeText(
                                    context,
                                    "Permanently deleted ($removedCount item(s))",
                                    Toast.LENGTH_SHORT
                                ).show()
                                refreshTick++
                            } else {
                                Toast.makeText(
                                    context,
                                    "Could not delete ${target.name}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(if (deleting) "Deleting..." else "Delete Forever", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = { permanentDeleteTarget = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Live cross-storage Copy / Move progress dialog
    if (transferActive) {
        val prog = transferProgress
        val frac = if (prog != null && prog.totalBytes > 0L) {
            (prog.copiedBytes.toFloat() / prog.totalBytes.toFloat()).coerceIn(0f, 1f)
        } else null
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    if (clipboard?.mode == TransferMode.CUT) "Moving files..." else "Copying files..."
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = prog?.currentFile?.ifEmpty { "Preparing..." } ?: "Preparing...",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (frac != null) {
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${formatSize(prog?.copiedBytes ?: 0L)} / ${formatSize(prog?.totalBytes ?: 0L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(frac * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Speed: ${prog?.formattedSpeed() ?: "0 KB/s"}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF4ADE80)
                            )
                            Text(
                                text = "ETA: ${prog?.formattedEta() ?: "--:--"}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Cleaner Module Dialog (Temp/Junk, 0-byte files, Empty folders)
    if (showCleaner) {
        AlertDialog(
            onDismissRequest = { if (!cleanerScanning) showCleaner = false },
            title = {
                Column {
                    Text("Storage Cleaner")
                    Text(
                        activeVolume?.label ?: "Storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                val res = cleanerResult
                if (cleanerScanning || res == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        Text("Scanning temporary, 0-byte files & empty folders...")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanerCheckRow(
                            checked = cleanTemp,
                            onCheckedChange = { cleanTemp = it },
                            title = "Temporary / Junk files",
                            subtitle = "${res.tempFiles.size} files · ${formatSize(res.tempBytes)}"
                        )
                        CleanerCheckRow(
                            checked = cleanZeroByte,
                            onCheckedChange = { cleanZeroByte = it },
                            title = "0-byte empty files",
                            subtitle = "${res.zeroByteFiles.size} files"
                        )
                        CleanerCheckRow(
                            checked = cleanEmptyFolders,
                            onCheckedChange = { cleanEmptyFolders = it },
                            title = "Empty folders",
                            subtitle = "${res.emptyFolders.size} folders"
                        )
                        if (res.totalCount == 0) {
                            Text(
                                "Storage is already clean!",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF4ADE80)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val res = cleanerResult
                Button(
                    enabled = !cleanerScanning && res != null && res.totalCount > 0 && (cleanTemp || cleanZeroByte || cleanEmptyFolders),
                    colors = ButtonDefaults.buttonColors(containerColor = SkyDeep),
                    onClick = {
                        if (res != null) {
                            scope.launch {
                                val summary = withContext(Dispatchers.IO) {
                                    CleanerModule.clean(res, cleanTemp, cleanZeroByte, cleanEmptyFolders)
                                }
                                Toast.makeText(
                                    context,
                                    "Cleaned ${summary.deletedFiles} files & ${summary.deletedFolders} folders (${formatSize(summary.freedBytes)})",
                                    Toast.LENGTH_LONG
                                ).show()
                                showCleaner = false
                                refreshTick++
                            }
                        }
                    }
                ) {
                    Text("Clean Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleaner = false }) { Text("Close") }
            }
        )
    }

    // Storage Analysis Dialog: Separate Internal & External tabs, sub-folder drill-down,
    // and multi-select checkboxes with Cut / Copy / Permanent Delete.
    if (showAnalyzer) {
        val availVolumes = volumes.ifEmpty { StorageVolumes.listVolumes(context) }
        val currentVol = analyzerVolume ?: availVolumes.firstOrNull()
        val canAnalyzerGoBack = currentVol != null && analyzerPath.isNotEmpty() && analyzerPath != currentVol.rootPath

        AlertDialog(
            onDismissRequest = { if (!analyzerDeleting) showAnalyzer = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canAnalyzerGoBack) {
                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val parent = File(analyzerPath).parentFile?.absolutePath
                                    if (parent != null) loadAnalyzerPath(parent)
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("←", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Storage Analysis")
                        Text(
                            text = if (currentVol != null)
                                "${formatGb(currentVol.usedBytes)} / ${formatGb(currentVol.totalBytes)} · ${formatGb(currentVol.freeBytes)} free"
                            else "Select storage",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(430.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Separate Internal & External storage selector tabs
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availVolumes, key = { it.rootPath }) { vol ->
                            val isSelected = currentVol?.rootPath == vol.rootPath
                            val tag = when (vol.kind) {
                                VolumeKind.INTERNAL -> "Internal"
                                VolumeKind.SD_CARD -> "SD Card"
                                VolumeKind.USB_OR_OTHER -> "External"
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    analyzerVolume = vol
                                    loadAnalyzerPath(vol.rootPath)
                                },
                                shape = RoundedCornerShape(10.dp),
                                label = { Text(tag) }
                            )
                        }
                    }

                    // Current analyzed folder path bar
                    if (currentVol != null && analyzerPath.isNotEmpty()) {
                        val relPath = if (analyzerPath == currentVol.rootPath) {
                            "${currentVol.label} (Root)"
                        } else {
                            analyzerPath.removePrefix(currentVol.rootPath).trimStart('/')
                        }
                        Text(
                            text = relPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Selection action bar for Cut / Copy / Permanent Delete on selected folders
                    AnimatedVisibility(visible = selectedAnalyzerPaths.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedAnalyzerPaths.size} sel",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                onClick = {
                                    val first = selectedAnalyzerPaths.firstOrNull() ?: return@TextButton
                                    val f = File(first)
                                    clipboard = TransferClipboard(f.absolutePath, f.name, f.isDirectory, TransferMode.CUT)
                                    Toast.makeText(context, "Cut ready: ${f.name} — navigate & Paste", Toast.LENGTH_SHORT).show()
                                    selectedAnalyzerPaths = emptySet()
                                    showAnalyzer = false
                                }
                            ) { Text("Cut") }
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                onClick = {
                                    val first = selectedAnalyzerPaths.firstOrNull() ?: return@TextButton
                                    val f = File(first)
                                    clipboard = TransferClipboard(f.absolutePath, f.name, f.isDirectory, TransferMode.COPY)
                                    Toast.makeText(context, "Copy ready: ${f.name} — navigate & Paste", Toast.LENGTH_SHORT).show()
                                    selectedAnalyzerPaths = emptySet()
                                    showAnalyzer = false
                                }
                            ) { Text("Copy") }
                            TextButton(
                                enabled = !analyzerDeleting,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                onClick = {
                                    val targets = selectedAnalyzerPaths.toList()
                                    analyzerDeleting = true
                                    scope.launch {
                                        val totalRemoved = withContext(Dispatchers.IO) {
                                            targets.sumOf { p -> deletePermanentlyNoResidue(context, File(p)) }
                                        }
                                        analyzerDeleting = false
                                        selectedAnalyzerPaths = emptySet()
                                        Toast.makeText(
                                            context,
                                            "Deleted $totalRemoved item(s) permanently",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        refreshTick++
                                        loadAnalyzerPath(analyzerPath)
                                    }
                                }
                            ) {
                                Text(
                                    if (analyzerDeleting) "..." else "Delete",
                                    color = Color(0xFFF87171),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val analysis = analyzerDirResult
                        if (analyzerLoading) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    "Scanning sub-folders...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (analysis == null || (analysis.folders.isEmpty() && analysis.looseFilesCount == 0L)) {
                            Text(
                                "No sub-folders or files here.",
                                modifier = Modifier.align(Alignment.Center),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val badgeColor = when (currentVol?.kind) {
                                VolumeKind.SD_CARD -> Color(0xFF4ADE80)
                                VolumeKind.USB_OR_OTHER -> Color(0xFFFBBF24)
                                else -> SkyAccent
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(analysis.folders, key = { it.path }) { folder ->
                                    val checked = folder.path in selectedAnalyzerPaths
                                    val pct = (folder.percentOfVolume * 100).toInt()
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { loadAnalyzerPath(folder.path) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { isChecked ->
                                                        selectedAnalyzerPaths = if (isChecked) {
                                                            selectedAnalyzerPaths + folder.path
                                                        } else {
                                                            selectedAnalyzerPaths - folder.path
                                                        }
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                FolderGlyph(tint = activeFolderColor, size = 20.dp)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = folder.name,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${folder.fileCount} files · ${folder.folderCount} sub-folders",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = formatSizeGbPreferred(folder.totalBytes),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "$pct%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = badgeColor
                                                    )
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { folder.percentOfVolume },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(4.dp)),
                                                color = badgeColor,
                                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                        }
                                    }
                                }

                                if (analysis.looseFilesCount > 0L) {
                                    item {
                                        Text(
                                            text = "Files in this folder: ${analysis.looseFilesCount} · ${formatSizeGbPreferred(analysis.looseFilesBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !analyzerLoading && currentVol != null,
                    onClick = {
                        if (currentVol != null) {
                            activeVolumePath = currentVol.rootPath
                            currentPath = analyzerPath.ifEmpty { currentVol.rootPath }
                            query = ""
                            deepSearch = false
                            showAnalyzer = false
                        }
                    }
                ) {
                    Text("Open Here")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        enabled = !analyzerLoading && analyzerPath.isNotEmpty(),
                        onClick = { loadAnalyzerPath(analyzerPath) }
                    ) { Text("Rescan") }
                    TextButton(onClick = { showAnalyzer = false }) { Text("Close") }
                }
            }
        )
    }

    // Ferry (LAN P2P Sharing) Dialog
    if (showFerryDialog) {
        AlertDialog(
            onDismissRequest = { showFerryDialog = false },
            title = { Text("Ferry • Local Sharing") },
            text = {
                FerrySettingsDialogContent(
                    sendTarget = ferrySendTarget,
                    onClose = {
                        showFerryDialog = false
                        ferrySendTarget = null
                    }
                )
            },
            confirmButton = {}
        )
    }

    // Incoming Ferry Transfer Request Dialog
    ferryIncoming?.let { req ->
        AlertDialog(
            onDismissRequest = { FerryManager.respondIncoming(false) },
            title = { Text("Incoming Ferry Transfer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${req.senderName} wants to send you:")
                    Text(req.fileName, fontWeight = FontWeight.Bold, color = RustAmber)
                    Text("Size: ${formatSize(req.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Saved to Downloads/Ferry after SHA-256 verification.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RustOrange),
                    onClick = { FerryManager.respondIncoming(true) }
                ) {
                    Text("Accept")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { FerryManager.respondIncoming(false) }) {
                    Text("Decline")
                }
            }
        )
    }

    // Archive viewer dialog powered by rf-archive
    archivePreviewTarget?.let { target ->
        val fullPath = File(currentPath, target.name).absolutePath
        AlertDialog(
            onDismissRequest = { if (!extracting) archivePreviewTarget = null },
            title = {
                Column {
                    Text(target.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${archiveItems.size} entries · rf-archive",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                ) {
                    when {
                        archiveLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        archiveError != null -> Text(
                            text = archiveError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        archiveItems.isEmpty() -> Text(
                            text = "Archive is empty",
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(archiveItems.take(200)) { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FileBadgeIcon(isDir = entry.isDir, ext = entry.ext, size = 30.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            entry.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!entry.isDir) {
                                            Text(
                                                formatSize(entry.size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !archiveLoading && archiveError == null && !extracting,
                    onClick = {
                        extracting = true
                        val outDir = File(
                            currentPath,
                            target.name.substringBeforeLast('.', target.name + "_extracted")
                        ).absolutePath
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching { bridge.extractArchive(fullPath, outDir, null) }
                            }
                            extracting = false
                            res.onSuccess { count ->
                                Toast.makeText(context, "Extracted $count files", Toast.LENGTH_SHORT).show()
                                archivePreviewTarget = null
                                refreshTick++
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Extract failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Text(if (extracting) "Extracting..." else "Extract Here")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !extracting,
                    onClick = { archivePreviewTarget = null }
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun StorageVolumeSwitcher(
    volumes: List<StorageVolumeInfo>,
    activeRootPath: String,
    onSelectVolume: (StorageVolumeInfo) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 3.dp, bottom = 2.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(volumes, key = { it.rootPath }) { vol ->
            val selected = vol.rootPath == activeRootPath
            val ratio = if (vol.totalBytes > 0L) {
                (vol.usedBytes.toFloat() / vol.totalBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val pct = (ratio * 100).toInt()
            val badgeText = when (vol.kind) {
                VolumeKind.INTERNAL -> "INT"
                VolumeKind.SD_CARD -> "SD"
                VolumeKind.USB_OR_OTHER -> "EXT"
            }
            val badgeColor = when (vol.kind) {
                VolumeKind.INTERNAL -> Color(0xFF7C3AED)
                VolumeKind.SD_CARD -> Color(0xFF10B981)
                VolumeKind.USB_OR_OTHER -> Color(0xFF2563EB)
            }

            Card(
                modifier = Modifier
                    .then(
                        if (volumes.size == 1) Modifier.fillParentMaxWidth(0.95f)
                        else Modifier.fillParentMaxWidth(0.80f)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectVolume(vol) },
                shape = RoundedCornerShape(14.dp),
                border = if (selected) BorderStroke(1.5.dp, badgeColor.copy(alpha = 0.85f)) else null,
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) badgeColor.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.24f)
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor
                            )
                        }
                        Text(
                            text = vol.label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${formatSize(vol.freeBytes)} free · $pct%",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color(0xFF3B82F6) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = badgeColor,
                        trackColor = Color(0xFF2563EB).copy(alpha = 0.20f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipboardPasteBar(
    clipboard: TransferClipboard,
    destLabel: String,
    enabled: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FileBadgeIcon(
                isDir = clipboard.isDir,
                ext = if (clipboard.isDir) "" else clipboard.name.substringAfterLast('.', ""),
                size = 36.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${clipboard.mode.label}: ${clipboard.name}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Paste into $destLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                enabled = enabled,
                onClick = onPaste,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SkyDeep)
            ) {
                Text("Paste")
            }
            TextButton(enabled = enabled, onClick = onCancel) {
                Text("×", fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun CleanerCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FolderColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = if (selected) 0.30f else 0.14f))
            .clickable(onClick = onClick)
            .then(
                if (selected) Modifier.background(color.copy(alpha = 0.25f)) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        FolderGlyph(tint = color, size = 26.dp)
    }
}

@Composable
private fun DialogActionRow(
    label: String,
    subtitle: String,
    accentColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "›",
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun deletePermanentlyNoResidue(context: Context, target: File): Int {
    val deletedPaths = mutableListOf<String>()
    val visited = HashSet<String>()
    var count = 0

    fun removeRec(file: File): Boolean {
        val canon = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
        if (!visited.add(canon)) return false
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                removeRec(child)
            }
        }
        val path = file.absolutePath
        val ok = !file.exists() || file.delete()
        if (ok) {
            deletedPaths.add(path)
            count++
        }
        return ok
    }

    removeRec(target)

    // Clear Android MediaStore / Gallery thumbnail cache entries so zero ghost residue remains
    if (deletedPaths.isNotEmpty()) {
        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                deletedPaths.toTypedArray(),
                null,
                null
            )
        } catch (_: Exception) {
        }
    }
    return count
}

@Composable
private fun QuickControlBar(
    canGoBack: Boolean,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onExit: () -> Unit
) {
    GlassFloatingDock(
        canGoBack = canGoBack,
        isDarkTheme = isDarkTheme,
        onBack = onBack,
        onHome = onHome,
        onRefresh = onRefresh,
        onToggleTheme = onToggleTheme,
        onExit = onExit
    )
}

@Composable
private fun VolumeAnalysisCard(
    analysis: VolumeAnalysis,
    folderTint: Color,
    isDarkTheme: Boolean,
    onOpenFolder: (String, String) -> Unit
) {
    val vol = analysis.volume
    val badgeColor = when (vol.kind) {
        VolumeKind.INTERNAL -> SkyAccent
        VolumeKind.SD_CARD -> Color(0xFF4ADE80)
        VolumeKind.USB_OR_OTHER -> Color(0xFFFBBF24)
    }
    val badgeLabel = when (vol.kind) {
        VolumeKind.INTERNAL -> "INTERNAL"
        VolumeKind.SD_CARD -> "SD CARD"
        VolumeKind.USB_OR_OTHER -> "EXTERNAL"
    }
    val volUsedRatio = if (vol.totalBytes > 0L) {
        (vol.usedBytes.toFloat() / vol.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = badgeLabel,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = badgeColor
                        )
                    }
                    Text(
                        text = vol.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${formatGb(vol.usedBytes)} / ${formatGb(vol.totalBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(volUsedRatio)
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(dualToneGradient(isDarkTheme))
                )
            }

            Text(
                text = "Scanned: ${analysis.scannedFiles} files · ${formatGb(analysis.scannedBytes)} · ${formatGb(vol.freeBytes)} free",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (analysis.folders.isEmpty() && analysis.rootFilesCount == 0L) {
                Text(
                    "Empty or inaccessible storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                analysis.folders.forEach { folder ->
                    val pct = (folder.percentOfVolume * 100).toInt()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenFolder(vol.rootPath, folder.path) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FolderGlyph(tint = folderTint, size = 18.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${folder.fileCount} files · ${folder.folderCount} folders",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatSizeGbPreferred(folder.totalBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { folder.percentOfVolume },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = badgeColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }

                if (analysis.rootFilesCount > 0L) {
                    Text(
                        text = "Root files: ${analysis.rootFilesCount} files · ${formatSizeGbPreferred(analysis.rootFilesBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

private fun formatGb(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return String.format(Locale.US, "%.2f GB", gb)
}

private fun formatSizeGbPreferred(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 0.01) String.format(Locale.US, "%.2f GB", gb) else formatSize(bytes)
}

@Composable
private fun AppHeader(
    backendName: String,
    granted: Boolean,
    canGoUp: Boolean,
    gridView: Boolean,
    isDarkTheme: Boolean,
    onUp: () -> Unit,
    onHome: () -> Unit,
    onToggleView: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenSettings: () -> Unit,
    onExit: () -> Unit
) {
    val cardBg = if (isDarkTheme) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val cardBorder = if (isDarkTheme) MaterialTheme.colorScheme.outlineVariant else Color(0xFFE7ECF3)
    val sparkleTint = Color(0xFFFFFFFF)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 12.dp, end = 12.dp, top = 36.dp, bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top row: Gradient squircle folder icon + RustyFiles title + status dot/subtitle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF5B73F5), Color(0xFF06B6D4))
                            )
                        )
                        .then(if (canGoUp) Modifier.clickable(onClick = onUp) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    if (canGoUp) {
                        Text(
                            text = "←",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        FolderGlyph(tint = Color.White, size = 24.dp)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RustyFiles",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (backendName.startsWith("Rust")) Color(0xFF10B981)
                                    else Color(0xFFF59E0B)
                                )
                        )
                        Text(
                            text = backendName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Combined single-row dock: Back · Home · Refresh · Theme | Grid · Analyzer · Clean · Settings | Exit
            if (granted) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF5B78F6),
                                    Color(0xFF9167E8),
                                    Color(0xFFEC5DA8)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderDockIcon("←", enabled = canGoUp, tint = Color.White, onClick = onUp)
                    HeaderDockIcon("⌂", enabled = true, tint = Color.White, onClick = onHome)
                    HeaderDockIcon("↻", enabled = true, tint = Color.White, onClick = onRefresh)
                    HeaderDockIcon(if (isDarkTheme) "☾" else "☀", enabled = true, tint = Color.White, onClick = onToggleTheme)
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                    HeaderDockIcon(if (gridView) "≡" else "⊞", enabled = true, tint = Color.White, onClick = onToggleView)
                    HeaderDockIcon("◔", enabled = true, tint = Color.White, onClick = onOpenAnalyzer)
                    HeaderDockIcon("✦", enabled = true, tint = sparkleTint, onClick = onOpenCleaner)
                    HeaderDockIcon("⚙", enabled = true, tint = Color.White, onClick = onOpenSettings)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable(onClick = onExit),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⇥",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderDockIcon(
    symbol: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(31.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = tint
        )
    }
}

@Composable
private fun HeaderActionChip(
    symbol: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
private fun QuickShortcutsRow(rootPath: String, onNavigate: (String) -> Unit) {
    val shortcuts = remember(rootPath) {
        listOf("Download", "Pictures", "DCIM", "Music", "Documents", "Movies")
            .mapNotNull { name ->
                val f = File(rootPath, name)
                if (f.exists() && f.isDirectory) name to f.absolutePath else null
            }
    }
    if (shortcuts.isEmpty()) return

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(shortcuts) { (name, path) ->
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onNavigate(path) },
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(9.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FolderGlyph(tint = MaterialTheme.colorScheme.primary, size = 14.dp)
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbBar(
    rootLabel: String,
    rootPath: String,
    currentPath: String,
    onSelectPath: (String) -> Unit
) {
    val crumbs = remember(rootLabel, rootPath, currentPath) {
        if (currentPath.startsWith(rootPath)) {
            val rel = currentPath.removePrefix(rootPath).trim('/')
            val list = mutableListOf(rootLabel to rootPath)
            var acc = rootPath
            if (rel.isNotEmpty()) {
                for (part in rel.split('/')) {
                    acc = "$acc/$part"
                    list.add(part to acc)
                }
            }
            list
        } else {
            val list = mutableListOf("/" to "/")
            var acc = ""
            for (part in currentPath.split('/').filter { it.isNotEmpty() }) {
                acc = "$acc/$part"
                list.add(part to acc)
            }
            list
        }
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(crumbs.size) { index ->
            val (label, path) = crumbs[index]
            val isLast = index == crumbs.lastIndex
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .clickable { onSelectPath(path) },
                color = if (isLast) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(7.dp)
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isLast) {
                Text(
                    text = "›",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchBarBox(
    query: String,
    deepSearch: Boolean,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onToggleDeep: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(
                    width = 1.dp,
                    color = if (query.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchGlyph(tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 15.dp)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = if (deepSearch) "Deep search subfolders..." else "Filter folder...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = "×",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { onClear() }
                        .padding(horizontal = 2.dp)
                )
            }
        }
        Surface(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onToggleDeep() },
            shape = RoundedCornerShape(10.dp),
            color = if (deepSearch) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (deepSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Deep",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (deepSearch) FontWeight.Bold else FontWeight.Medium,
                    color = if (deepSearch) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListCard(
    item: FileRow,
    fullPath: String,
    folderTint: Color,
    iconSizeDp: Float = 36f,
    selectMode: Boolean = false,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onOpenFolder: (() -> Unit)? = null,
    onLongClick: () -> Unit
) {
    val animatedSize by animateFloatAsState(
        targetValue = iconSizeDp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "list_icon_size"
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (item.isHidden) 0.6f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) folderTint else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) folderTint.copy(alpha = 0.14f)
            else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectMode) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (selected) folderTint else Color.Transparent)
                        .border(
                            1.5.dp,
                            if (selected) folderTint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Text("✓", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
            if (item.isDir) {
                FolderGlyph(
                    tint = folderTint,
                    size = animatedSize.dp
                )
            } else {
                FileThumbnailOrBadge(
                    path = fullPath,
                    isDir = false,
                    ext = item.ext,
                    size = animatedSize.dp,
                    folderTint = folderTint
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.isDir) item.name.uppercase() else item.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (item.isDir) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.isDir) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = buildString {
                            append(formatSize(item.size))
                            if (item.modifiedMs > 0L) {
                                append(" · ")
                                append(formatDateShort(item.modifiedMs))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (item.isDir) {
                if (selectMode && onOpenFolder != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = folderTint.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenFolder() }
                    ) {
                        Text(
                            text = "Open ›",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = folderTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        text = "›",
                        fontSize = 18.sp,
                        color = folderTint,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    item: FileRow,
    fullPath: String,
    folderTint: Color,
    iconSizeDp: Float = 44f,
    selectMode: Boolean = false,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onOpenFolder: (() -> Unit)? = null,
    onLongClick: () -> Unit
) {
    val animatedSize by animateFloatAsState(
        targetValue = iconSizeDp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "grid_icon_size"
    )
    val labelSp = (animatedSize * 0.20f).coerceIn(8.0f, 11.0f).sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (item.isHidden) 0.6f else 1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) folderTint.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) folderTint else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 2.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (item.isDir) {
                FolderGlyph(
                    tint = folderTint,
                    size = animatedSize.dp
                )
            } else {
                FileThumbnailOrBadge(
                    path = fullPath,
                    isDir = false,
                    ext = item.ext,
                    size = (animatedSize * 0.92f).dp,
                    folderTint = folderTint,
                    cornerRadius = 10.dp,
                    decodePx = 160
                )
            }
            if (selectMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (selected) folderTint else Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Text("✓", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.name.uppercase(),
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = labelSp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                lineHeight = (labelSp.value + 1.5f).sp,
                textAlign = TextAlign.Center
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        if (!item.isDir) {
            Text(
                text = formatSize(item.size),
                fontSize = 7.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                lineHeight = 9.sp
            )
        } else if (selectMode && onOpenFolder != null) {
            Text(
                text = "Open ›",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = folderTint,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onOpenFolder() }
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun EmptyFolderState(query: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            FolderGlyph(tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 34.dp)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (query.isNotBlank()) "No matches for \"$query\"" else "This folder is empty",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (query.isNotBlank()) "Try toggling Deep search or clearing filters" else "Files you add or paste here will appear instantly",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PermissionGate(
    modifier: Modifier,
    onRequest: () -> Unit,
    onRecheck: () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(SkyDeep, SkyAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    FolderGlyph(tint = Color.White, size = 36.dp)
                }
                Text(
                    "Storage Access Required",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        "Grant All Files Access (MANAGE_EXTERNAL_STORAGE) to browse Internal Storage & SD Card, transfer files, and extract archives."
                    } else {
                        "Grant storage permission so RustyFiles can browse files on this device."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = onRequest,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SkyDeep)
                    ) {
                        Text("Grant Access")
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onRecheck,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Check Again")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun sortRows(items: List<FileRow>, mode: SortMode, asc: Boolean): List<FileRow> {
    val comparator = when (mode) {
        SortMode.NAME -> if (asc) {
            compareBy<FileRow>({ !it.isDir }, { it.name.lowercase() })
        } else {
            compareBy<FileRow>({ !it.isDir }).thenByDescending { it.name.lowercase() }
        }
        SortMode.SIZE -> if (asc) {
            compareBy<FileRow>({ !it.isDir }, { it.size }, { it.name.lowercase() })
        } else {
            compareBy<FileRow>({ !it.isDir }).thenByDescending { it.size }.thenBy { it.name.lowercase() }
        }
        SortMode.DATE -> if (asc) {
            compareBy<FileRow>({ !it.isDir }, { it.modifiedMs }, { it.name.lowercase() })
        } else {
            compareBy<FileRow>({ !it.isDir }).thenByDescending { it.modifiedMs }.thenBy { it.name.lowercase() }
        }
    }
    return items.sortedWith(comparator)
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

private fun formatDate(ms: Long): String {
    if (ms <= 0L) return "Unknown"
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(ms))
}

private fun formatDateShort(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(ms))
}
