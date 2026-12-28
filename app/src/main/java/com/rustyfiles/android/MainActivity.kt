package com.rustyfiles.android

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.TextStyle
import com.rustyfiles.android.network.NearbyShareManager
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
import com.rustyfiles.android.ui.NearbyShareDialogContent
import com.rustyfiles.android.ui.FileBadgeIcon
import com.rustyfiles.android.ui.FileThumbnailOrBadge
import com.rustyfiles.android.ui.FloatingFileActionWindow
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
import com.rustyfiles.android.ui.AnalyzerBottomLeftDock
import com.rustyfiles.android.ui.NearbyShareBottomDockButton
import com.rustyfiles.android.ui.AppBottomNavBar
import com.rustyfiles.android.ui.RefinedTopDock
import com.rustyfiles.android.ui.ShareItemsDialog
import com.rustyfiles.android.ui.StorageAnalyzerPieDialog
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
import com.rustyfiles.android.utils.RefreshRateHelper
import com.rustyfiles.android.utils.VaultStorageHelper
import com.rustyfiles.android.utils.SearchSuggestion
import com.rustyfiles.android.utils.SmartSearchSuggester
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
        // Prevent screenshots, screen recording, and Recents thumbnail capture
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("rustyfiles_prefs", Context.MODE_PRIVATE)
        val initialRefreshRate = RefreshRateHelper.normalizePreset(
            prefs.getInt(RefreshRateHelper.PREF_KEY_REFRESH_RATE, RefreshRateHelper.RATE_AUTO)
        )
        window.decorView.post {
            RefreshRateHelper.applyRefreshRate(this, initialRefreshRate)
        }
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
            var refreshRateHz by remember { mutableIntStateOf(initialRefreshRate) }
            var appliedRefreshRateHz by remember { mutableFloatStateOf(0f) }
            var supportedRefreshRates by remember { mutableStateOf<List<Int>>(emptyList()) }
            LaunchedEffect(resumeTick, refreshRateHz) {
                supportedRefreshRates = RefreshRateHelper.getSupportedRefreshRates(this@MainActivity)
                appliedRefreshRateHz = RefreshRateHelper.applyRefreshRate(this@MainActivity, refreshRateHz)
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
                    refreshRateHz = refreshRateHz,
                    appliedRefreshRateHz = appliedRefreshRateHz,
                    supportedRefreshRates = supportedRefreshRates,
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
                    onSelectRefreshRate = { nextHz ->
                        val normalized = RefreshRateHelper.normalizePreset(nextHz)
                        refreshRateHz = normalized
                        prefs.edit().putInt(RefreshRateHelper.PREF_KEY_REFRESH_RATE, normalized).apply()
                        appliedRefreshRateHz = RefreshRateHelper.applyRefreshRate(this@MainActivity, normalized)
                        supportedRefreshRates = RefreshRateHelper.getSupportedRefreshRates(this@MainActivity)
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
        val prefs = getSharedPreferences("rustyfiles_prefs", Context.MODE_PRIVATE)
        val savedHz = RefreshRateHelper.normalizePreset(
            prefs.getInt(RefreshRateHelper.PREF_KEY_REFRESH_RATE, RefreshRateHelper.RATE_AUTO)
        )
        RefreshRateHelper.applyRefreshRate(this, savedHz)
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
    refreshRateHz: Int,
    appliedRefreshRateHz: Float,
    supportedRefreshRates: List<Int>,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleMaterialYou: (Boolean) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onSelectRefreshRate: (Int) -> Unit,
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

    // Initialize Nearby Share provider lookup once
    LaunchedEffect(Unit) {
        NearbyShareManager.refreshState(context)
    }

    var pinnedPaths by remember { mutableStateOf(TagsAndPinsStore.loadPins(context)) }

    var showNearbyDialog by remember { mutableStateOf(false) }
    var nearbySendTarget by remember { mutableStateOf<File?>(null) }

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

    // Selection state: ONLY activated via long press (Single Select or Multi-Select)
    var browseSelectMode by remember { mutableStateOf(false) }
    var browseMultiSelect by remember { mutableStateOf(false) }
    var browseSelectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var shareTargets by remember { mutableStateOf<List<File>>(emptyList()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var renameTargetFile by remember { mutableStateOf<File?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }
    var selectionInfoFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var selectionInfoSizeBytes by remember { mutableLongStateOf(0L) }
    var selectionInfoLoading by remember { mutableStateOf(false) }
    val toggleBrowseSelect: (String) -> Unit = { path ->
        val next = if (!browseMultiSelect) {
            if (browseSelectedPaths == setOf(path)) emptySet() else setOf(path)
        } else {
            val copy = browseSelectedPaths.toMutableSet()
            if (!copy.add(path)) copy.remove(path)
            copy
        }
        browseSelectedPaths = next
        if (next.isEmpty()) {
            browseSelectMode = false
            browseMultiSelect = false
        } else {
            browseSelectMode = true
        }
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
        mutableFloatStateOf(prefs.getFloat("folder_icon_size", 72f).coerceIn(72f, 100f))
    }
    var gridColumns by remember {
        mutableIntStateOf(prefs.getInt("grid_columns", 4).coerceIn(3, 6))
    }
    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var searchSuggestions by remember { mutableStateOf<List<SearchSuggestion>>(emptyList()) }
    var showSearchDropdown by remember { mutableStateOf(false) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var addFolderError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query, currentPath, activeRootPath, showHidden, deepSearch, rows) {
        val q = query.trim()
        if (q.isEmpty()) {
            searchSuggestions = emptyList()
            showSearchDropdown = false
            return@LaunchedEffect
        }
        delay(90)
        val found = withContext(Dispatchers.IO) {
            SmartSearchSuggester.findSuggestions(
                rootPath = activeRootPath,
                currentPath = currentPath,
                currentRows = rows,
                query = q,
                includeHidden = showHidden,
                deepSearch = deepSearch,
                maxResults = 8
            )
        }
        searchSuggestions = found
        showSearchDropdown = found.isNotEmpty()
    }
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
    var analyzerOpenVault by remember { mutableStateOf(false) }
    val openStorageAnalyzer: () -> Unit = {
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
            activeTab == AppTab.BROWSE && browseSelectMode -> {
                browseSelectedPaths = emptySet()
                browseSelectMode = false
                browseMultiSelect = false
            }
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
            if (!showSettings && activeCategory == null && granted && activeTab == AppTab.BROWSE) {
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
    ) { innerPadding ->
        val topOnlyPadding = innerPadding.calculateTopPadding()
        Box(modifier = Modifier.fillMaxSize()) {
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
                refreshRateHz = refreshRateHz,
                appliedRefreshRateHz = appliedRefreshRateHz,
                supportedRefreshRates = supportedRefreshRates,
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
                onSelectRefreshRate = onSelectRefreshRate,
                onOpenNearbyShare = {
                    nearbySendTarget = null
                    showNearbyDialog = true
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
                volumes = volumes,
                scanSummary = categoryScanSummary,
                onOpenSettings = { showSettings = true },
                onSearchClick = {
                    activeTab = AppTab.BROWSE
                    deepSearch = true
                },
                onOpenStorage = {
                    activeTab = AppTab.BROWSE
                },
                onOpenVolume = { vol ->
                    activeVolumePath = vol.rootPath
                    currentPath = vol.rootPath
                    query = ""
                    deepSearch = false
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
                onOpenVault = {
                    analyzerOpenVault = true
                    openStorageAnalyzer()
                },
                onOpenToolbox = { activeTab = AppTab.TOOLS },
                onOpenNearbyShare = {
                    nearbySendTarget = null
                    showNearbyDialog = true
                },
                onOpenScanner = {
                    try {
                        context.startActivity(Intent("com.google.android.gms.mlkit.vision.BARCODE_SCANNER"))
                    } catch (_: Exception) {
                        activeTab = AppTab.TOOLS
                    }
                },
                modifier = Modifier.padding(top = topOnlyPadding)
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
                modifier = Modifier.padding(top = topOnlyPadding)
            )
        } else if (activeTab == AppTab.VAULT) {
            VaultDashboardScreen(
                onOpenVaultFolder = { path ->
                    currentPath = path
                    query = ""
                    deepSearch = false
                    activeTab = AppTab.BROWSE
                },
                modifier = Modifier.padding(top = topOnlyPadding)
            )
        } else if (activeTab == AppTab.TOOLS) {
            ToolboxScreen(
                rootPath = activeRootPath,
                onBack = { activeTab = AppTab.HOME },
                onRefreshStorage = { refreshTick++ },
                modifier = Modifier.padding(top = topOnlyPadding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topOnlyPadding)
            ) {
                // Search Bar directly below the top theme/refresh panel with smart dropdown suggestions
                if (!browseSelectMode && browseSelectedPaths.isEmpty()) {
                    SearchBarBox(
                        query = query,
                        deepSearch = deepSearch,
                        onQueryChange = {
                            query = it
                            if (it.isBlank()) showSearchDropdown = false
                        },
                        onClear = {
                            query = ""
                            deepSearch = false
                            searchSuggestions = emptyList()
                            showSearchDropdown = false
                        },
                        onToggleDeep = { deepSearch = !deepSearch }
                    )
                    if (showSearchDropdown && query.isNotBlank() && searchSuggestions.isNotEmpty()) {
                        SearchSuggestionsDropdown(
                            query = query,
                            suggestions = searchSuggestions,
                            onSelectSuggestion = { sug ->
                                showSearchDropdown = false
                                searchSuggestions = emptyList()
                                if (sug.isDir) {
                                    currentPath = sug.path
                                    query = ""
                                    deepSearch = false
                                } else {
                                    val targetFile = File(sug.path)
                                    currentPath = sug.parentPath
                                    query = ""
                                    deepSearch = false
                                    selectedItem = FileRow(
                                        name = targetFile.name,
                                        ext = targetFile.extension.lowercase(Locale.US),
                                        isDir = false,
                                        size = targetFile.length(),
                                        modifiedMs = targetFile.lastModified(),
                                        isHidden = targetFile.name.startsWith(".")
                                    )
                                }
                            },
                            onDismiss = { showSearchDropdown = false }
                        )
                    }
                }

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
                    onOpenNearby = {
                        nearbySendTarget = null
                        showNearbyDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )

                // Storage Volume Switcher (stays visible above Search Bar so Internal Storage is always anchored)
                if (volumes.isNotEmpty()) {
                    StorageVolumeSwitcher(
                        volumes = volumes,
                        activeRootPath = activeRootPath,
                        onSelectVolume = { vol ->
                            activeVolumePath = vol.rootPath
                            currentPath = vol.rootPath
                            query = ""
                            deepSearch = false
                            showSearchDropdown = false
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

                // Breadcrumb path navigation
                BreadcrumbBar(
                    rootLabel = if (activeVolume?.kind == VolumeKind.SD_CARD) activeVolume.label else "Internal Storage",
                    rootPath = activeRootPath,
                    currentPath = currentPath,
                    onSelectPath = {
                        currentPath = it
                        query = ""
                        deepSearch = false
                    }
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
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                newFolderName = ""
                                addFolderError = null
                                showAddFolderDialog = true
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "+ New Folder",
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
                                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 156.dp),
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
                                        selectMode = browseSelectMode,
                                        selected = isSel,
                                        modifier = Modifier.animateItem(),
                                        onClick = {
                                            if (browseSelectMode) {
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
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 156.dp),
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
                                    selectMode = browseSelectMode,
                                    selected = isSel,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (browseSelectMode) {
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

            // Transparent floating overlay: screen content fills edge-to-edge behind Nearby & bottom dock
            if (!showSettings && activeCategory == null && granted) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    // Compact floating Action Chips toolbar (visible strictly when a file or folder is selected in Browse)
                    val allCurrentPaths = remember(rows, currentPath) {
                        rows.map { File(currentPath, it.name).absolutePath }.toSet()
                    }
                    val allCurrentSelected = allCurrentPaths.isNotEmpty() && allCurrentPaths.all { it in browseSelectedPaths }
                    val hasAnyClipboard = clipboard != null || batchClipboardFiles.isNotEmpty()
                    val selFilesList = browseSelectedPaths.map { File(it) }.filter { it.exists() }
                    val destFolderLabel = File(currentPath).name.ifEmpty { activeVolume?.label ?: "Storage" }
                    val runPaste: () -> Unit = {
                        val batch = batchClipboardFiles
                        val single = clipboard
                        if (batch.size > 1) {
                            val mode = batchClipboardMode
                            batchClipboardFiles = emptyList()
                            clipboard = null
                            scope.launch {
                                var ok = 0
                                withContext(Dispatchers.IO) {
                                    batch.forEach { src ->
                                        if (src.exists()) {
                                            runCatching {
                                                FileTransferManager.executeTransfer(
                                                    TransferClipboard(src.absolutePath, src.name, src.isDirectory, mode),
                                                    currentPath
                                                )
                                                ok++
                                            }
                                        }
                                    }
                                }
                                refreshTick++
                                Toast.makeText(context, "Pasted $ok/${batch.size} item(s)", Toast.LENGTH_SHORT).show()
                            }
                        } else if (single != null) {
                            batchClipboardFiles = emptyList()
                            startTransfer(single, currentPath, destFolderLabel)
                        }
                    }

                    FloatingFileActionWindow(
                        visible = activeTab == AppTab.BROWSE && browseSelectedPaths.isNotEmpty(),
                        selectedCount = browseSelectedPaths.size,
                        allCurrentSelected = allCurrentSelected,
                        isMultiSelect = browseMultiSelect,
                        pasteEnabled = hasAnyClipboard && !transferActive,
                        canMoveToVault = selFilesList.any {
                            VaultStorageHelper.canMoveIntoVault(it.absolutePath, VaultStorageHelper.getVaultDir().absolutePath)
                        },
                        canRename = selFilesList.size == 1,
                        onToggleMultiSelect = { multi ->
                            browseMultiSelect = multi
                            if (!multi && browseSelectedPaths.size > 1) {
                                browseSelectedPaths = setOf(browseSelectedPaths.first())
                            }
                        },
                        onToggleSelectAll = {
                            browseSelectedPaths = if (allCurrentSelected) {
                                browseSelectedPaths - allCurrentPaths
                            } else {
                                browseSelectedPaths + allCurrentPaths
                            }
                            browseMultiSelect = true
                            browseSelectMode = true
                        },
                        onCut = {
                            if (selFilesList.isNotEmpty()) {
                                batchClipboardFiles = selFilesList
                                batchClipboardMode = TransferMode.CUT
                                val first = selFilesList.first()
                                clipboard = TransferClipboard(
                                    first.absolutePath,
                                    if (selFilesList.size == 1) first.name else "${selFilesList.size} item(s)",
                                    first.isDirectory,
                                    TransferMode.CUT
                                )
                                browseSelectedPaths = emptySet()
                                browseSelectMode = false
                                browseMultiSelect = false
                                Toast.makeText(context, "Cut ready — open destination & tap Paste", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCopy = {
                            if (selFilesList.isNotEmpty()) {
                                batchClipboardFiles = selFilesList
                                batchClipboardMode = TransferMode.COPY
                                val first = selFilesList.first()
                                clipboard = TransferClipboard(
                                    first.absolutePath,
                                    if (selFilesList.size == 1) first.name else "${selFilesList.size} item(s)",
                                    first.isDirectory,
                                    TransferMode.COPY
                                )
                                browseSelectedPaths = emptySet()
                                browseSelectMode = false
                                browseMultiSelect = false
                                Toast.makeText(context, "Copy ready — open destination & tap Paste", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPaste = runPaste,
                        onMoveToVault = {
                            if (selFilesList.isNotEmpty()) {
                                val targets = selFilesList.toList()
                                browseSelectedPaths = emptySet()
                                browseSelectMode = false
                                browseMultiSelect = false
                                scope.launch {
                                    val vaultDir = VaultStorageHelper.getVaultDir()
                                    val res = withContext(Dispatchers.IO) {
                                        VaultStorageHelper.moveTargetsToVault(targets, vaultDir)
                                    }
                                    if (res.movedFromPaths.isNotEmpty()) {
                                        MediaScannerConnection.scanFile(
                                            context,
                                            res.movedFromPaths.toTypedArray(),
                                            null,
                                            null
                                        )
                                    }
                                    refreshTick++
                                    val msg = when {
                                        res.movedCount > 0 && res.skippedCount > 0 ->
                                            "Moved ${res.movedCount} item(s) to Vault (${res.skippedCount} skipped)"
                                        res.movedCount > 0 ->
                                            "Moved ${res.movedCount} item(s) to Vault"
                                        else ->
                                            "Cannot move selected item(s) into Vault"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onRename = {
                            val single = selFilesList.singleOrNull()
                            if (single != null) {
                                renameTargetFile = single
                                renameInputText = single.name
                                renameError = null
                            }
                        },
                        onPermanentDelete = {
                            if (selFilesList.isNotEmpty()) {
                                confirmBatchDelete = true
                            }
                        },
                        onFileInfo = {
                            if (selFilesList.size == 1) {
                                val f = selFilesList.first()
                                browseSelectedPaths = emptySet()
                                browseSelectMode = false
                                browseMultiSelect = false
                                selectedItem = FileRow(
                                    name = f.name,
                                    ext = if (f.isDirectory) "" else f.extension.lowercase(Locale.US),
                                    isDir = f.isDirectory,
                                    size = if (f.isDirectory) 0L else f.length(),
                                    modifiedMs = f.lastModified(),
                                    isHidden = f.name.startsWith(".")
                                )
                            } else if (selFilesList.isNotEmpty()) {
                                val snapshot = selFilesList.toList()
                                selectionInfoFiles = snapshot
                                selectionInfoLoading = true
                                selectionInfoSizeBytes = 0L
                                scope.launch {
                                    val totalBytes = withContext(Dispatchers.IO) {
                                        var sum = 0L
                                        fun walk(file: File) {
                                            if (file.isFile) sum += file.length()
                                            else file.listFiles()?.forEach { walk(it) }
                                        }
                                        snapshot.forEach { walk(it) }
                                        sum
                                    }
                                    selectionInfoSizeBytes = totalBytes
                                    selectionInfoLoading = false
                                }
                            }
                        },
                        onDoneSelection = {
                            browseSelectedPaths = emptySet()
                            browseSelectMode = false
                            browseMultiSelect = false
                        }
                    )

                    // Floating Nearby Share dock button + tiny Paste chip only when clipboard has items & nothing is selected
                    if (!browseSelectMode && browseSelectedPaths.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NearbyShareBottomDockButton(
                                onClick = {
                                    nearbySendTarget = null
                                    showNearbyDialog = true
                                }
                            )
                            if (activeTab == AppTab.BROWSE && hasAnyClipboard) {
                                val clipLabel = if (batchClipboardFiles.size > 1) {
                                    "Paste (${batchClipboardFiles.size})"
                                } else {
                                    "Paste"
                                }
                                Row(
                                    modifier = Modifier
                                        .shadow(8.dp, RoundedCornerShape(50))
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFF0F172A))
                                        .border(1.dp, Color(0xFF0D9488), RoundedCornerShape(50))
                                        .clickable(enabled = !transferActive) { runPaste() }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = clipLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF5EEAD4),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "×",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFCBD5E1),
                                        modifier = Modifier.clickable {
                                            clipboard = null
                                            batchClipboardFiles = emptyList()
                                        }
                                    )
                                }
                            }
                        }
                    }
                    AppBottomNavBar(
                        activeTab = activeTab,
                        onSelectTab = { nextTab ->
                            activeCategory = null
                            if (nextTab == AppTab.ANALYZE) {
                                analyzerOpenVault = false
                                openStorageAnalyzer()
                            } else {
                                activeTab = nextTab
                            }
                        }
                    )
                }
            }

        }
    }

    if (showAddFolderDialog) {
        val parentLabel = File(currentPath).name.let {
            if (currentPath == activeRootPath || it.isBlank() || it == "0") {
                activeVolume?.label?.takeIf { lbl -> lbl.isNotBlank() && lbl != "0" } ?: "Internal Storage"
            } else it
        }
        AlertDialog(
            onDismissRequest = { showAddFolderDialog = false },
            title = { Text("Add Folder", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Creating inside: $parentLabel",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = {
                            newFolderName = it
                            addFolderError = null
                        },
                        label = { Text("Folder name") },
                        singleLine = true,
                        isError = addFolderError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    addFolderError?.let { err ->
                        Text(
                            text = err,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newFolderName.trim()
                        val validationError = when {
                            trimmed.isEmpty() -> "Enter a folder name"
                            trimmed == "." || trimmed == ".." || trimmed.contains('/') || trimmed.contains('\\') ->
                                "Folder name cannot contain / or \\"
                            File(currentPath, trimmed).exists() -> "A file or folder named \"$trimmed\" already exists"
                            else -> null
                        }
                        if (validationError != null) {
                            addFolderError = validationError
                            return@Button
                        }
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching { File(currentPath, trimmed).mkdirs() }.getOrDefault(false)
                            }
                            if (ok) {
                                showAddFolderDialog = false
                                newFolderName = ""
                                refreshTick++
                                Toast.makeText(context, "Created folder: $trimmed", Toast.LENGTH_SHORT).show()
                            } else {
                                addFolderError = "Could not create folder here. Check storage permission."
                            }
                        }
                    }
                ) {
                    Text("Create", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Item details + Inspector (Thumbnail, Color Tags, Hash, Nearby Share, Recycle Bin)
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

                // Send with Nearby Share & Pin/Recycle Bin quick actions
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
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            onClick = {
                                nearbySendTarget = File(fullPath)
                                selectedItem = null
                                showNearbyDialog = true
                            }
                        ) {
                            Text("Send via Nearby Share", maxLines = 1, fontSize = 12.sp)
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
                val vaultRoot = remember { VaultStorageHelper.getVaultDir() }
                if (VaultStorageHelper.canMoveIntoVault(fullPath, vaultRoot.absolutePath)) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                        onClick = {
                            val targetFile = File(fullPath)
                            val targetName = item.name
                            selectedItem = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    VaultStorageHelper.moveTargetsToVault(listOf(targetFile), vaultRoot)
                                }
                                if (res.movedFromPaths.isNotEmpty()) {
                                    MediaScannerConnection.scanFile(
                                        context,
                                        res.movedFromPaths.toTypedArray(),
                                        null,
                                        null
                                    )
                                }
                                refreshTick++
                                Toast.makeText(
                                    context,
                                    if (res.movedCount > 0) "Moved $targetName to Vault"
                                    else "Could not move $targetName to Vault",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) {
                        Text("🔒 Move to Vault", maxLines = 1, fontWeight = FontWeight.Bold)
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
            onSendWithNearby = { files ->
                shareTargets = emptyList()
                val res = NearbyShareManager.sendFiles(context, files, preferDirectNearby = true)
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            },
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
                            browseMultiSelect = false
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

    renameTargetFile?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTargetFile = null },
            title = { Text("Rename", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renameInputText,
                        onValueChange = {
                            renameInputText = it
                            renameError = null
                        },
                        label = { Text("New name") },
                        singleLine = true,
                        isError = renameError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    renameError?.let { err ->
                        Text(
                            text = err,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInputText.trim()
                        val parentDir = target.parentFile
                        val dest = if (parentDir != null) File(parentDir, trimmed) else null
                        val err = when {
                            trimmed.isEmpty() -> "Enter a name"
                            trimmed == "." || trimmed == ".." || trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000') ->
                                "Name cannot contain / or \\"
                            trimmed == target.name -> "Enter a different name"
                            dest == null -> "Invalid destination folder"
                            dest.exists() && !dest.absolutePath.equals(target.absolutePath, ignoreCase = false) ->
                                "An item named \"$trimmed\" already exists"
                            else -> null
                        }
                        if (err != null) {
                            renameError = err
                            return@Button
                        }
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching { target.renameTo(dest!!) }.getOrDefault(false)
                            }
                            if (ok) {
                                MediaScannerConnection.scanFile(
                                    context,
                                    arrayOf(target.absolutePath, dest!!.absolutePath),
                                    null,
                                    null
                                )
                                renameTargetFile = null
                                browseSelectedPaths = emptySet()
                                browseSelectMode = false
                                browseMultiSelect = false
                                refreshTick++
                                Toast.makeText(context, "Renamed to $trimmed", Toast.LENGTH_SHORT).show()
                            } else {
                                renameError = "Rename failed. Check storage permission."
                            }
                        }
                    }
                ) {
                    Text("Rename", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { renameTargetFile = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (selectionInfoFiles.isNotEmpty()) {
        val dirCount = selectionInfoFiles.count { it.isDirectory }
        val fCount = selectionInfoFiles.size - dirCount
        AlertDialog(
            onDismissRequest = { selectionInfoFiles = emptyList() },
            title = { Text("Selection Info", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailRow("Selected", "${selectionInfoFiles.size} item(s)")
                    DetailRow("Folders", "$dirCount")
                    DetailRow("Files", "$fCount")
                    DetailRow(
                        "Total Size",
                        if (selectionInfoLoading) "Calculating..." else formatSize(selectionInfoSizeBytes)
                    )
                }
            },
            confirmButton = {
                Button(onClick = { selectionInfoFiles = emptyList() }) {
                    Text("Close")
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
                        label = "Single Select",
                        subtitle = "Select this item only (tap another to switch)",
                        accentColor = Color(0xFF0EA5E9),
                        onClick = {
                            browseMultiSelect = false
                            browseSelectedPaths = setOf(fullPath)
                            browseSelectMode = true
                            longPressedItem = null
                        }
                    )
                    DialogActionRow(
                        label = "Multi-Select",
                        subtitle = if (item.isDir) "Select multiple folders & subfolders together" else "Select multiple files or folders together",
                        accentColor = Color(0xFF8B5CF6),
                        onClick = {
                            browseMultiSelect = true
                            browseSelectedPaths = browseSelectedPaths + fullPath
                            browseSelectMode = true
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

    // Storage Analysis Dialog: Powered by native Rust engine with Canvas Pie & subfolder bar,
    // multi-select checkboxes for files & folders, and tabular Cut/Copy/Move/Paste/Delete.
    if (showAnalyzer) {
        val availVolumes = volumes.ifEmpty { StorageVolumes.listVolumes(context) }
        val currentVol = analyzerVolume ?: availVolumes.firstOrNull()
        val hasAnyClip = clipboard != null || batchClipboardFiles.isNotEmpty()
        val clipSummary = when {
            batchClipboardFiles.isNotEmpty() -> "${batchClipboardFiles.size} item(s) ready to ${batchClipboardMode.name.lowercase()}"
            clipboard != null -> "${clipboard!!.name} ready to ${clipboard!!.mode.name.lowercase()}"
            else -> null
        }
        StorageAnalyzerPieDialog(
            volume = currentVol,
            volumes = availVolumes,
            onSelectVolume = { nextVol ->
                analyzerVolume = nextVol
                loadAnalyzerPath(nextVol.rootPath)
            },
            currentPath = analyzerPath,
            result = analyzerDirResult,
            loading = analyzerLoading,
            hasClipboard = hasAnyClip,
            clipboardSummary = clipSummary,
            initialShowVault = analyzerOpenVault,
            onOpenVaultFolder = { vaultPath ->
                showAnalyzer = false
                analyzerOpenVault = false
                currentPath = vaultPath
                query = ""
                deepSearch = false
                activeTab = AppTab.BROWSE
            },
            onDrillDown = { nextPath -> loadAnalyzerPath(nextPath) },
            onNavigateUp = {
                val parent = File(analyzerPath).parentFile?.absolutePath
                if (parent != null) loadAnalyzerPath(parent)
            },
            onOpenFile = { file -> FileOpener.openWithChooser(context, file.absolutePath) },
            onCopySelected = { files ->
                if (files.size == 1) {
                    val f = files.first()
                    clipboard = TransferClipboard(f.absolutePath, f.name, f.isDirectory, TransferMode.COPY)
                    batchClipboardFiles = emptyList()
                } else if (files.isNotEmpty()) {
                    batchClipboardFiles = files
                    batchClipboardMode = TransferMode.COPY
                    clipboard = null
                }
                Toast.makeText(context, "Copied ${files.size} item(s)", Toast.LENGTH_SHORT).show()
            },
            onCutSelected = { files ->
                if (files.size == 1) {
                    val f = files.first()
                    clipboard = TransferClipboard(f.absolutePath, f.name, f.isDirectory, TransferMode.CUT)
                    batchClipboardFiles = emptyList()
                } else if (files.isNotEmpty()) {
                    batchClipboardFiles = files
                    batchClipboardMode = TransferMode.CUT
                    clipboard = null
                }
                Toast.makeText(context, "Cut ${files.size} item(s)", Toast.LENGTH_SHORT).show()
            },
            onMoveSelected = { files ->
                if (files.size == 1) {
                    val f = files.first()
                    clipboard = TransferClipboard(f.absolutePath, f.name, f.isDirectory, TransferMode.CUT)
                    batchClipboardFiles = emptyList()
                } else if (files.isNotEmpty()) {
                    batchClipboardFiles = files
                    batchClipboardMode = TransferMode.CUT
                    clipboard = null
                }
                Toast.makeText(context, "Ready to move ${files.size} item(s) — open destination & tap Paste", Toast.LENGTH_SHORT).show()
            },
            onPasteHere = {
                val destDir = File(analyzerPath)
                if (destDir.exists() && destDir.isDirectory) {
                    val destLabel = destDir.name.ifBlank { currentVol?.label ?: "Storage" }
                    val single = clipboard
                    if (single != null) {
                        startTransfer(single, destDir.absolutePath, destLabel)
                        if (single.mode == TransferMode.CUT) clipboard = null
                        loadAnalyzerPath(analyzerPath)
                    } else if (batchClipboardFiles.isNotEmpty()) {
                        val toPaste = batchClipboardFiles
                        val mode = batchClipboardMode
                        batchClipboardFiles = emptyList()
                        scope.launch {
                            var ok = 0
                            withContext(Dispatchers.IO) {
                                toPaste.forEach { src ->
                                    if (src.exists()) {
                                        runCatching {
                                            FileTransferManager.executeTransfer(
                                                TransferClipboard(src.absolutePath, src.name, src.isDirectory, mode),
                                                destDir.absolutePath
                                            )
                                            ok++
                                        }
                                    }
                                }
                            }
                            Toast.makeText(context, "Pasted $ok/${toPaste.size} item(s)", Toast.LENGTH_SHORT).show()
                            refreshTick++
                            loadAnalyzerPath(analyzerPath)
                        }
                    }
                }
            },
            onDeleteSelected = { files ->
                scope.launch {
                    var ok = 0
                    withContext(Dispatchers.IO) {
                        files.forEach { f ->
                            if (deletePermanentlyNoResidue(context, f) > 0) ok++
                        }
                    }
                    Toast.makeText(context, "Permanently deleted $ok item(s)", Toast.LENGTH_SHORT).show()
                    refreshTick++
                    loadAnalyzerPath(analyzerPath)
                }
            },
            onRescan = { loadAnalyzerPath(analyzerPath) },
            onDismiss = { showAnalyzer = false }
        )
    }

    // Android Original Nearby Share / Quick Share Dialog
    if (showNearbyDialog) {
        AlertDialog(
            onDismissRequest = {
                showNearbyDialog = false
                nearbySendTarget = null
            },
            title = { Text("Nearby Share • Quick Share") },
            text = {
                NearbyShareDialogContent(
                    sendTarget = nearbySendTarget,
                    onDismiss = {
                        showNearbyDialog = false
                        nearbySendTarget = null
                    }
                )
            },
            confirmButton = {}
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
    @Composable
    fun VolumeCardItem(vol: StorageVolumeInfo, modifier: Modifier) {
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
            modifier = modifier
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.24f)
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor
                            )
                        }
                        Text(
                            text = vol.label,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatSize(vol.usedBytes)} used",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatSize(vol.freeBytes)} free · $pct%",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color(0xFF3B82F6) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.5.dp),
                    color = badgeColor,
                    trackColor = badgeColor.copy(alpha = 0.20f)
                )
            }
        }
    }

    if (volumes.size <= 2) {
        // Exact 50-50 split for Internal Storage & SD Card (or full width if only 1 volume)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            volumes.forEach { vol ->
                VolumeCardItem(vol = vol, modifier = Modifier.weight(1f))
            }
        }
    } else {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 3.dp, bottom = 2.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(volumes, key = { it.rootPath }) { vol ->
                VolumeCardItem(vol = vol, modifier = Modifier.fillParentMaxWidth(0.48f))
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
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val cardRadius = if (isLandscape) 16.dp else 18.dp
    val iconSize = if (isLandscape) 30.dp else 36.dp
    val iconRadius = if (isLandscape) 9.dp else 11.dp
    val titleSp = if (isLandscape) 14.sp else 15.5.sp
    val subtitleSp = if (isLandscape) 9.5.sp else 10.sp
    val innerVerticalPad = if (isLandscape) 5.dp else 8.dp
    val sectionGap = if (isLandscape) 4.dp else 6.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = if (isLandscape) 4.dp else 6.dp, bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(cardRadius))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(cardRadius))
                .padding(horizontal = 12.dp, vertical = innerVerticalPad),
            verticalArrangement = Arrangement.spacedBy(sectionGap)
        ) {
            // Medium orientation-aware application name bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape(iconRadius))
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
                            fontSize = if (isLandscape) 16.sp else 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        FolderGlyph(tint = Color.White, size = if (isLandscape) 17.dp else 20.dp)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AS FILE EXPLORER",
                        fontSize = titleSp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (backendName.startsWith("Rust") || backendName.contains("Ready")) Color(0xFF10B981)
                                    else Color(0xFFF59E0B)
                                )
                        )
                        Text(
                            text = "$backendName · Ver 11.2",
                            fontSize = subtitleSp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Refined & Harmonious gradient top dock (matches screenshot)
            if (granted) {
                RefinedTopDock(
                    canGoUp = canGoUp,
                    gridView = gridView,
                    isDarkTheme = isDarkTheme,
                    onBack = onUp,
                    onHome = onHome,
                    onRefresh = onRefresh,
                    onToggleTheme = onToggleTheme,
                    onToggleMenu = onToggleView,
                    onOpenAnalyzer = onOpenAnalyzer,
                    onOpenCleaner = onOpenCleaner,
                    onOpenSettings = onOpenSettings,
                    onExit = onExit
                )
            }
        }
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
                    fontWeight = if (isLast || index == 0) FontWeight.ExtraBold else FontWeight.SemiBold,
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
    val highlightBorder = Brush.horizontalGradient(
        colors = listOf(Color(0xFF38BDF8), Color(0xFF818CF8))
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = Color(0xFF38BDF8).copy(alpha = 0.25f),
                    spotColor = Color(0xFF818CF8).copy(alpha = 0.30f)
                )
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF172554), Color(0xFF1E1B4B))
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = highlightBorder,
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SearchGlyph(tint = Color(0xFF7DD3FC), size = 17.dp)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = if (deepSearch) "Deep search all subfolders..." else "Search files or folders...",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFCBD5E1)
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    ),
                    cursorBrush = SolidColor(Color(0xFF38BDF8)),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable { onClear() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "×",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .height(44.dp)
                .shadow(
                    elevation = if (deepSearch) 10.dp else 4.dp,
                    shape = RoundedCornerShape(22.dp)
                )
                .clip(RoundedCornerShape(22.dp))
                .background(
                    if (deepSearch) Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF4F46E5)))
                    else Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E1B4B)))
                )
                .border(
                    width = 1.4.dp,
                    brush = highlightBorder,
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable { onToggleDeep() }
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (deepSearch) "Deep •" else "Deep",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (deepSearch) Color.White else Color(0xFFE2E8F0)
            )
        }
    }
}

@Composable
private fun SearchSuggestionsDropdown(
    query: String,
    suggestions: List<SearchSuggestion>,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onDismiss: () -> Unit
) {
    val qLower = remember(query) { query.trim().lowercase(Locale.US) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0F172A),
        shadowElevation = 12.dp,
        border = BorderStroke(
            1.2.dp,
            Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF818CF8)))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Matching files & folders (${suggestions.size})",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF7DD3FC)
                )
                Text(
                    text = "Close ×",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.clickable(onClick = onDismiss)
                )
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            suggestions.forEach { sug ->
                val badgeColor = when (sug.matchKind) {
                    "Exact" -> Color(0xFF34D399)
                    "Prefix" -> Color(0xFF38BDF8)
                    "Match" -> Color(0xFFA78BFA)
                    else -> Color(0xFFFBBF24)
                }
                val highlighted = remember(sug.name, qLower) {
                    buildAnnotatedString {
                        val lower = sug.name.lowercase(Locale.US)
                        val idx = if (qLower.isNotEmpty()) lower.indexOf(qLower) else -1
                        if (idx >= 0) {
                            append(sug.name.substring(0, idx))
                            withStyle(SpanStyle(color = Color(0xFF38BDF8), fontWeight = FontWeight.ExtraBold)) {
                                append(sug.name.substring(idx, idx + qLower.length))
                            }
                            append(sug.name.substring(idx + qLower.length))
                        } else {
                            append(sug.name)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSuggestion(sug) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    FileBadgeIcon(
                        isDir = sug.isDir,
                        ext = if (sug.isDir) "" else sug.name.substringAfterLast('.', ""),
                        size = 28.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = highlighted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF8FAFC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (sug.isDir) "Folder · ${sug.parentLabel}"
                            else "${formatSize(sug.sizeBytes)} · ${sug.parentLabel}",
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = 0.20f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = sug.matchKind,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }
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
                        "Grant storage permission so AS FILE EXPLORER can browse files on this device."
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
