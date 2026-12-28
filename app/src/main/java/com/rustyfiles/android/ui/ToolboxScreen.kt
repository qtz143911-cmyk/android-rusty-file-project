package com.rustyfiles.android.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.rustyfiles.android.toolbox.EnhancePreset
import com.rustyfiles.android.toolbox.PinnedToolsStore
import com.rustyfiles.android.toolbox.ToolCategory
import com.rustyfiles.android.toolbox.ToolRunResult
import com.rustyfiles.android.toolbox.ToolStatus
import com.rustyfiles.android.toolbox.ToolWeight
import com.rustyfiles.android.toolbox.ToolboxCatalog
import com.rustyfiles.android.toolbox.ToolboxEngine
import com.rustyfiles.android.toolbox.ToolboxItem
import com.rustyfiles.android.utils.FileOpener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ToolboxFilter(val baseLabel: String) {
    ALL("All"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy"),
    READY("Ready");

    fun displayLabel(): String = if (this == ALL) "All (${ToolboxCatalog.allTools.size})" else baseLabel
}

private data class ToolDarkPalette(
    val bgStart: Color,
    val bgEnd: Color,
    val border: Color,
    val accent: Color,
    val badgeBg: Color
)

private fun darkPaletteFor(category: ToolCategory): ToolDarkPalette = when (category) {
    ToolCategory.PDF -> ToolDarkPalette(Color(0xFF3E0F1B), Color(0xFF210912), Color(0xFFFB7185), Color(0xFFF43F5E), Color(0xFF5A1628))
    ToolCategory.VIDEO -> ToolDarkPalette(Color(0xFF063242), Color(0xFF071B26), Color(0xFF22D3EE), Color(0xFF06B6D4), Color(0xFF0B465B))
    ToolCategory.AUDIO -> ToolDarkPalette(Color(0xFF3E2206), Color(0xFF211205), Color(0xFFFBBF24), Color(0xFFF59E0B), Color(0xFF5C3209))
    ToolCategory.PHOTOS -> ToolDarkPalette(Color(0xFF28114A), Color(0xFF150A28), Color(0xFFC084FC), Color(0xFFA855F7), Color(0xFF3D1A6E))
    ToolCategory.TO_PDF -> ToolDarkPalette(Color(0xFF0D2354), Color(0xFF09132E), Color(0xFF60A5FA), Color(0xFF3B82F6), Color(0xFF153478))
    ToolCategory.PRIVACY -> ToolDarkPalette(Color(0xFF20134D), Color(0xFF110B2B), Color(0xFFA78BFA), Color(0xFF8B5CF6), Color(0xFF321E73))
    ToolCategory.CODES -> ToolDarkPalette(Color(0xFF063532), Color(0xFF061E1D), Color(0xFF2DD4BF), Color(0xFF14B8A6), Color(0xFF0B4D48))
    ToolCategory.DEVELOPER -> ToolDarkPalette(Color(0xFF19263B), Color(0xFF0E1624), Color(0xFF94A3B8), Color(0xFF38BDF8), Color(0xFF253754))
}

@Composable
fun ToolboxScreen(
    rootPath: String,
    initialFile: File? = null,
    onBack: () -> Unit,
    onRefreshStorage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ToolboxFilter.ALL) }
    var activeCategory by remember { mutableStateOf<ToolCategory?>(null) }
    var pinnedIds by remember { mutableStateOf(PinnedToolsStore.load(context)) }
    var startWithFile by remember(initialFile) { mutableStateOf(initialFile) }

    // Tool execution dialog state
    var activeTool by remember { mutableStateOf<ToolboxItem?>(null) }
    var pickedFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var showFilePicker by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var paramInput by remember { mutableStateOf("") }
    var targetSizeValue by remember { mutableStateOf("200") }
    var targetSizeUnit by remember { mutableStateOf("KB") }
    var enhancePreset by remember { mutableStateOf(EnhancePreset.FHD_1080P) }
    var enhanceSharpen by remember { mutableStateOf(true) }
    var enhanceDenoise by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var runResult by remember { mutableStateOf<ToolRunResult?>(null) }
    var pickForStartWithFile by remember { mutableStateOf(false) }

    val qrIntentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { }

    fun openTool(tool: ToolboxItem, prefill: List<File> = emptyList()) {
        if (tool.id == "code_scan") {
            val lens = Intent("com.google.android.gms.mlkit.vision.BARCODE_SCANNER")
            try {
                qrIntentLauncher.launch(lens)
            } catch (_: Exception) {
                try {
                    val cam = Intent("android.media.action.IMAGE_CAPTURE")
                    context.startActivity(cam)
                } catch (_: Exception) {
                    Toast.makeText(context, "No scanner/camera app available", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        activeTool = tool
        pickedFiles = prefill.ifEmpty { listOfNotNull(startWithFile).filter { f ->
            tool.extensions.isEmpty() || f.extension.lowercase() in tool.extensions
        } }
        passwordInput = ""
        targetSizeValue = "200"
        targetSizeUnit = "KB"
        enhancePreset = EnhancePreset.FHD_1080P
        enhanceSharpen = true
        enhanceDenoise = false
        paramInput = when (tool.id) {
            "pdf_rotate", "vid_rotate" -> "90"
            "pdf_crop" -> "10"
            "pdf_extract_pages", "pdf_delete_pages" -> "1"
            "vid_trim", "aud_trim" -> "0-30"
            "vid_convert" -> "mp4"
            "aud_convert" -> "mp3"
            "vid_compress" -> "28"
            "vid_speed", "aud_speed" -> "1.5x"
            "vid_volume", "aud_volume" -> "150%"
            "vid_fit_frame" -> "16:9"
            "vid_slideshow" -> "3s"
            "photos_to_gif" -> "500ms"
            "aud_add_music" -> "35%"
            else -> ""
        }
        runResult = null
        running = false
    }

    fun applyFilter(list: List<ToolboxItem>): List<ToolboxItem> {
        val q = query.trim().lowercase()
        return list.filter { t ->
            val matchQuery = q.isEmpty() ||
                t.name.lowercase().contains(q) ||
                t.description.lowercase().contains(q) ||
                t.category.label.lowercase().contains(q)
            val matchFilter = when (selectedFilter) {
                ToolboxFilter.ALL -> true
                ToolboxFilter.LIGHT -> t.weight == ToolWeight.LIGHT
                ToolboxFilter.MEDIUM -> t.weight == ToolWeight.MEDIUM
                ToolboxFilter.HEAVY -> t.weight == ToolWeight.HEAVY
                ToolboxFilter.READY -> t.status == ToolStatus.READY
            }
            matchQuery && matchFilter
        }
    }

    val activeDarkPalette = activeCategory?.let { darkPaletteFor(it) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFE6F3FF), Color(0xFFF3F8FF), Color(0xFFE0EFFD))
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.2.dp, (activeDarkPalette?.accent ?: Color(0xFF0284C7)).copy(alpha = 0.45f), CircleShape)
                    .clickable {
                        when {
                            activeCategory != null -> activeCategory = null
                            startWithFile != null -> startWithFile = null
                            else -> onBack()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("←", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        activeCategory != null -> activeCategory!!.label
                        startWithFile != null -> startWithFile!!.name
                        else -> "Toolbox"
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val readyCount = remember { ToolboxCatalog.allTools.count { it.status == ToolStatus.READY } }
                Text(
                    text = when {
                        activeCategory != null -> "${ToolboxCatalog.countByCategory(activeCategory!!)} tools · Hold to pin"
                        startWithFile != null -> "Matching tools for .${startWithFile!!.extension.uppercase()}"
                        else -> "${ToolboxCatalog.allTools.size} tools · $readyCount ready on-device"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569)
                )
            }
            if (activeCategory != null && activeDarkPalette != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(activeDarkPalette.badgeBg)
                        .border(1.dp, activeDarkPalette.border.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${ToolboxCatalog.countByCategory(activeCategory!!)}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = activeDarkPalette.border
                    )
                }
            }
        }

        // Modern highlighted search pill
        if (activeCategory == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(
                        1.4.dp,
                        Brush.horizontalGradient(colors = listOf(Color(0xFF0284C7), Color(0xFF6366F1))),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SearchGlyph(tint = Color(0xFF0284C7), size = 17.dp)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Search 75 tools...", fontSize = 13.sp, color = Color(0xFF64748B))
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFF0F172A)),
                        cursorBrush = SolidColor(Color(0xFF0284C7)),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Text(
                        "×", fontSize = 18.sp, color = Color(0xFF334155),
                        modifier = Modifier.clickable { query = "" }
                    )
                }
            }
        }

        // Weight / readiness filter chips crisp on light background
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ToolboxFilter.entries.forEach { f ->
                val selected = selectedFilter == f
                val chipColor = when (f) {
                    ToolboxFilter.ALL -> Color(0xFF0284C7)
                    ToolboxFilter.LIGHT -> Color(0xFF059669)
                    ToolboxFilter.MEDIUM -> Color(0xFFD97706)
                    ToolboxFilter.HEAVY -> Color(0xFFE11D48)
                    ToolboxFilter.READY -> Color(0xFF7C3AED)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) chipColor else Color.White)
                        .border(
                            width = if (selected) 1.4.dp else 1.dp,
                            color = if (selected) chipColor else Color(0xFFCBD5E1),
                            shape = RoundedCornerShape(50)
                        )
                        .clickable { selectedFilter = f }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = f.displayLabel(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else Color(0xFF1E293B)
                    )
                }
            }
        }

        // Category drill-down or "Start with a file" / search results
        val showingFilteredList = activeCategory != null || startWithFile != null || query.isNotBlank() || selectedFilter != ToolboxFilter.ALL

        if (showingFilteredList) {
            val baseList = when {
                activeCategory != null -> ToolboxCatalog.toolsByCategory(activeCategory!!)
                startWithFile != null -> ToolboxCatalog.toolsForFile(startWithFile!!)
                else -> ToolboxCatalog.allTools
            }
            val list = applyFilter(baseList)
            if (list.isEmpty()) {
                Text(
                    "No tools match this filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF475569),
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val grouped = list.groupBy { it.section }
                grouped.forEach { (sectionName, items) ->
                    if (sectionName.isNotBlank()) {
                        Text(
                            text = sectionName,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    items.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { tool ->
                                ToolPillCard(
                                    tool = tool,
                                    isPinned = tool.id in pinnedIds,
                                    modifier = Modifier.weight(1f),
                                    onClick = { openTool(tool) },
                                    onLongClick = {
                                        pinnedIds = PinnedToolsStore.toggle(context, tool.id)
                                        Toast.makeText(
                                            context,
                                            if (tool.id in pinnedIds) "Pinned ${tool.name}" else "Unpinned ${tool.name}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Text(
                text = "Weight legend:  L = Light  ·  M = Medium  ·  H = Heavy   |   Hold a tool to pin it",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF475569),
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            // "+ Start with a file" dark emerald/lime hero banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF0B3522), Color(0xFF1E4014), Color(0xFF102A3A))
                        )
                    )
                    .border(
                        1.4.dp,
                        Brush.horizontalGradient(colors = listOf(Color(0xFF34D399), Color(0xFFDCFA63))),
                        RoundedCornerShape(22.dp)
                    )
                    .clickable {
                        pickForStartWithFile = true
                        showFilePicker = true
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDCFA63).copy(alpha = 0.20f))
                        .border(1.2.dp, Color(0xFFDCFA63), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDCFA63))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Start with a file", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF8FAFC))
                    Text("Pick any file to see matching tools", fontSize = 12.sp, color = Color(0xFFBBF7D0))
                }
                Text("›", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDCFA63))
            }

            // Used most pinned row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Used most", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Hold a tool to pin it", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF475569))
            }
            val pinnedTools = remember(pinnedIds) {
                pinnedIds.mapNotNull { id -> ToolboxCatalog.allTools.find { it.id == id } }.take(4)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pinnedTools.forEach { tool ->
                    val pal = darkPaletteFor(tool.category)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.verticalGradient(listOf(pal.bgStart, pal.bgEnd)))
                            .border(1.dp, pal.border.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .clickable { openTool(tool) }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(pal.badgeBg)
                                .border(1.2.dp, pal.border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tool.category.glyph.take(3),
                                fontSize = if (tool.category.glyph.length > 2) 10.sp else 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = pal.border
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tool.name,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF1F5F9),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            lineHeight = 12.5.sp
                        )
                    }
                }
            }

            // All tools 2-column colorful DARK jewel-tone category cards popping against light background
            Text("All tools", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
            ToolCategory.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { cat ->
                        val count = ToolboxCatalog.countByCategory(cat)
                        val pal = darkPaletteFor(cat)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(pal.bgStart, pal.bgEnd)
                                    )
                                )
                                .border(1.2.dp, pal.border.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                                .clickable { activeCategory = cat }
                                .padding(horizontal = 13.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(pal.badgeBg)
                                    .border(1.2.dp, pal.border, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.glyph,
                                    fontSize = if (cat.glyph.length > 2) 9.5.sp else 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pal.border
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFF8FAFC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$count tools",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pal.border.copy(alpha = 0.90f)
                                )
                            }
                            Text(
                                text = "›",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = pal.border
                            )
                        }
                    }
                }
            }
            Text(
                text = "Pick a tool, then choose files. All 75 tools are active · Hold any tool to pin it.",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF475569),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(156.dp))
    }

    // In-app file picker dialog
    if (showFilePicker) {
        val toolExts = if (pickForStartWithFile) emptySet() else activeTool?.extensions ?: emptySet()
        InAppFilePickerDialog(
            rootPath = rootPath,
            allowedExts = toolExts,
            multiSelect = !pickForStartWithFile && (activeTool?.multiFile == true),
            initialSelected = if (pickForStartWithFile) emptyList() else pickedFiles,
            accentColor = activeTool?.category?.color ?: MaterialTheme.colorScheme.primary,
            onDismiss = {
                showFilePicker = false
                pickForStartWithFile = false
            },
            onSelected = { files ->
                showFilePicker = false
                if (pickForStartWithFile) {
                    startWithFile = files.firstOrNull()
                    pickForStartWithFile = false
                } else {
                    pickedFiles = files
                }
            }
        )
    }

    // Tool execution dialog
    activeTool?.let { tool ->
        var previewSelectedPath by remember(tool.id, pickedFiles) {
            mutableStateOf(pickedFiles.firstOrNull()?.absolutePath)
        }
        AlertDialog(
            onDismissRequest = { if (!running) activeTool = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(tool.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = tool.weight.color.copy(alpha = 0.2f)
                    ) {
                        Text(
                            tool.weight.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = tool.weight.color,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(tool.description, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Status: ${tool.status.label}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = tool.status.color
                    )

                    if (tool.status == ToolStatus.ENGINE_REQUIRED) {
                        Text(
                            text = tool.engineNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        if (tool.needsInputFile) {
                            if (pickedFiles.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Selected (${pickedFiles.size})",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap to preview · × remove",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pickedFiles.forEach { file ->
                                        val isFocused = previewSelectedPath == file.absolutePath
                                        Column(
                                            modifier = Modifier
                                                .width(78.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isFocused) tool.category.color.copy(alpha = 0.12f)
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                )
                                                .border(
                                                    width = if (isFocused) 1.5.dp else 1.dp,
                                                    color = if (isFocused) tool.category.color
                                                    else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    if (isFocused) {
                                                        FileOpener.openWithChooser(context, file.absolutePath)
                                                    } else {
                                                        previewSelectedPath = file.absolutePath
                                                    }
                                                }
                                                .padding(4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(modifier = Modifier.size(68.dp)) {
                                                ToolboxFileThumbnail(
                                                    file = file,
                                                    size = 68.dp,
                                                    accentColor = tool.category.color,
                                                    cornerRadius = 9.dp
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(3.dp)
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.68f))
                                                        .clickable {
                                                            pickedFiles = pickedFiles.filterNot { it.absolutePath == file.absolutePath }
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("×", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                }
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = file.name,
                                                fontSize = 9.5.sp,
                                                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = ToolboxEngine.formatBytesReadable(file.length()),
                                                fontSize = 8.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    pickForStartWithFile = false
                                    showFilePicker = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (pickedFiles.isEmpty()) "Choose file(s)..."
                                    else if (tool.multiFile) "Add / Change file(s)..."
                                    else "Change file...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (tool.needsPassword) {
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Password (min 4 chars)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (tool.id == "vid_enhance") {
                            Text(
                                text = "Output quality (preserves aspect ratio)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EnhancePreset.entries.forEach { preset ->
                                    val selected = enhancePreset == preset
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { enhancePreset = preset },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) tool.category.color else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = preset.shortLabel,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${preset.targetShortEdge}p",
                                                fontSize = 9.5.sp,
                                                color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { enhanceSharpen = !enhanceSharpen },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (enhanceSharpen) tool.category.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = if (enhanceSharpen) "✓ Sharpen ON" else "Sharpen OFF",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (enhanceSharpen) tool.category.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { enhanceDenoise = !enhanceDenoise },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (enhanceDenoise) tool.category.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = if (enhanceDenoise) "✓ Denoise ON" else "Denoise OFF",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (enhanceDenoise) tool.category.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                                    )
                                }
                            }
                            Text(
                                text = "FFmpeg Lanczos + H.264 (CRF ${enhancePreset.crf}) · AAC ${enhancePreset.audioBitrate}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (tool.id in setOf("vid_convert", "aud_convert", "vid_speed", "aud_speed", "vid_volume", "aud_volume", "vid_fit_frame")) {
                            val chips = when (tool.id) {
                                "vid_convert" -> listOf("mp4", "mkv", "mov", "webm", "avi")
                                "aud_convert" -> listOf("mp3", "m4a", "wav", "flac", "ogg")
                                "vid_speed", "aud_speed" -> listOf("0.5x", "1.25x", "1.5x", "2.0x")
                                "vid_volume", "aud_volume" -> listOf("50%", "100%", "150%", "200%")
                                else -> listOf("16:9", "9:16", "1:1")
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                chips.forEach { opt ->
                                    val active = paramInput.equals(opt, ignoreCase = true)
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { paramInput = opt },
                                        shape = RoundedCornerShape(50),
                                        color = if (active) tool.category.color else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = opt.uppercase(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (tool.id == "pho_compress") {
                            pickedFiles.firstOrNull()?.let { f ->
                                Text(
                                    text = "Original size: ${ToolboxEngine.formatBytesReadable(f.length())} (${f.length() / 1024L} KB)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = targetSizeValue,
                                    onValueChange = { raw ->
                                        targetSizeValue = raw.filter { ch -> ch.isDigit() || ch == '.' }
                                    },
                                    label = { Text("Target size") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("KB", "MB").forEach { unit ->
                                        val isUnitSelected = targetSizeUnit == unit
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (isUnitSelected) tool.category.color else Color.Transparent)
                                                .clickable {
                                                    if (targetSizeUnit != unit) {
                                                        val cur = targetSizeValue.toDoubleOrNull() ?: 200.0
                                                        val converted = if (unit == "MB") cur / 1024.0 else cur * 1024.0
                                                        targetSizeValue = if (unit == "MB") {
                                                            String.format(java.util.Locale.US, "%.2f", converted.coerceAtLeast(0.05))
                                                        } else {
                                                            converted.toInt().coerceAtLeast(10).toString()
                                                        }
                                                        targetSizeUnit = unit
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = unit,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isUnitSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            val presetItems = listOf(
                                "50 KB" to ("50" to "KB"),
                                "100 KB" to ("100" to "KB"),
                                "200 KB" to ("200" to "KB"),
                                "500 KB" to ("500" to "KB"),
                                "1 MB" to ("1" to "MB"),
                                "2 MB" to ("2" to "MB")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                presetItems.forEach { (label, pair) ->
                                    val active = targetSizeValue == pair.first && targetSizeUnit == pair.second
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                targetSizeValue = pair.first
                                                targetSizeUnit = pair.second
                                            },
                                        shape = RoundedCornerShape(50),
                                        color = if (active) tool.category.color else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            val currentBytes = ToolboxEngine.parseTargetSizeBytes("$targetSizeValue$targetSizeUnit")
                            val sliderKb = (currentBytes / 1024L).toFloat().coerceIn(20f, 2048f)
                            Slider(
                                value = sliderKb,
                                onValueChange = { kb ->
                                    val rounded = (kb.toInt() / 10) * 10
                                    if (targetSizeUnit == "MB") {
                                        targetSizeValue = String.format(java.util.Locale.US, "%.2f", rounded / 1024.0)
                                    } else {
                                        targetSizeValue = rounded.coerceAtLeast(20).toString()
                                    }
                                },
                                valueRange = 20f..2048f,
                                colors = SliderDefaults.colors(
                                    thumbColor = tool.category.color,
                                    activeTrackColor = tool.category.color
                                )
                            )
                            Text(
                                text = "Target limit: ${ToolboxEngine.formatBytesReadable(currentBytes)} (${currentBytes / 1024L} KB)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (tool.id == "pdf_bookmarks") {
                            Text(
                                text = "Leave blank to view existing bookmarks. Enter one per line as Title:Page (or 'clear' to remove all).",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = paramInput,
                                onValueChange = { paramInput = it },
                                label = { Text("Bookmarks (e.g. Intro:1)") },
                                placeholder = { Text("Intro:1\nChapter 1:2\nSummary:5") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (tool.id == "vid_burn_subs") {
                            Text(
                                text = "Pick a video + .srt/.ass/.vtt subtitle file above, OR type caption text below to burn onto the video.",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = paramInput,
                                onValueChange = { paramInput = it },
                                label = { Text("Optional caption text") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (tool.id in setOf("vid_slideshow", "photos_to_gif", "aud_add_music")) {
                            val chips = when (tool.id) {
                                "vid_slideshow" -> listOf("1s", "2s", "3s", "5s", "8s")
                                "photos_to_gif" -> listOf("200ms", "400ms", "500ms", "800ms", "1s")
                                else -> listOf("20%", "35%", "50%", "75%", "100%")
                            }
                            val label = when (tool.id) {
                                "vid_slideshow" -> "Duration per photo (seconds)"
                                "photos_to_gif" -> "Frame delay (ms or s)"
                                else -> "Background music volume (pick voice first, music second)"
                            }
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                chips.forEach { opt ->
                                    val active = paramInput.equals(opt, ignoreCase = true)
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { paramInput = opt },
                                        shape = RoundedCornerShape(50),
                                        color = if (active) tool.category.color else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = opt,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = paramInput,
                                onValueChange = { paramInput = it },
                                label = { Text("Custom value") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (tool.id in setOf("pdf_rotate", "vid_rotate", "pdf_crop", "pdf_extract_pages", "pdf_delete_pages", "vid_trim", "aud_trim")) {
                            val hint = when (tool.id) {
                                "pdf_rotate", "vid_rotate" -> "Degrees (90, 180, 270)"
                                "pdf_crop" -> "Margin crop % (e.g. 10)"
                                "pdf_extract_pages", "pdf_delete_pages" -> "Pages (e.g. 1,3-5)"
                                else -> "Start-End seconds (e.g. 0-30)"
                            }
                            OutlinedTextField(
                                value = paramInput,
                                onValueChange = { paramInput = it },
                                label = { Text(hint) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (running) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Processing on device...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        runResult?.let { res ->
                            HorizontalDivider()
                            Text(
                                text = res.message,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (res.success) Color(0xFF10B981) else Color(0xFFEF4444)
                            )
                            res.textReport?.let { report ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = report,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            res.outputFile?.let { out ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .border(1.dp, tool.category.color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .clickable { FileOpener.openWithChooser(context, out.absolutePath) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ToolboxFileThumbnail(
                                        file = out,
                                        size = 48.dp,
                                        accentColor = tool.category.color,
                                        cornerRadius = 8.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = out.name,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ToolboxEngine.formatBytesReadable(out.length())} · Tap to open",
                                            fontSize = 10.sp,
                                            color = tool.category.color,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (tool.status == ToolStatus.READY) {
                    Button(
                        enabled = !running && (!tool.needsInputFile || pickedFiles.isNotEmpty()),
                        colors = ButtonDefaults.buttonColors(containerColor = tool.category.color),
                        onClick = {
                            if (tool.id == "code_read_photo") {
                                val f = pickedFiles.firstOrNull() ?: return@Button
                                try {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/*"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        clipData = ClipData.newRawUri("photo", uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    val lensIntent = Intent(sendIntent).setPackage("com.google.ar.lens")
                                    val pm = context.packageManager
                                    when {
                                        lensIntent.resolveActivity(pm) != null -> {
                                            context.startActivity(lensIntent)
                                            runResult = ToolRunResult(true, "Opened ${f.name} in Google Lens.")
                                        }
                                        sendIntent.resolveActivity(pm) != null -> {
                                            context.startActivity(Intent.createChooser(sendIntent, "Read QR / code with"))
                                            runResult = ToolRunResult(true, "Sent ${f.name} to selected QR/code reader.")
                                        }
                                        else -> {
                                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "image/*")
                                                clipData = ClipData.newRawUri("photo", uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(viewIntent, "Open photo to scan code"))
                                            runResult = ToolRunResult(true, "Opened ${f.name} in image viewer.")
                                        }
                                    }
                                } catch (e: Exception) {
                                    runResult = ToolRunResult(false, e.message ?: "Unable to open image for scanning")
                                }
                                return@Button
                            }
                            running = true
                            runResult = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    val effectiveParam = when (tool.id) {
                                        "pho_compress" -> "${targetSizeValue.trim()}${targetSizeUnit}"
                                        "vid_enhance" -> buildString {
                                            append(enhancePreset.id)
                                            if (!enhanceSharpen) append(",nosharp")
                                            if (enhanceDenoise) append(",denoise")
                                        }
                                        else -> paramInput
                                    }
                                    ToolboxEngine.execute(
                                        context = context,
                                        tool = tool,
                                        inputFiles = pickedFiles,
                                        password = passwordInput,
                                        paramText = effectiveParam
                                    )
                                }
                                running = false
                                runResult = res
                                if (res.success && res.outputFile != null) onRefreshStorage()
                            }
                        }
                    ) {
                        Text("Run")
                    }
                } else if (tool.status == ToolStatus.INTENT) {
                    Button(
                        enabled = pickedFiles.isNotEmpty(),
                        onClick = {
                            val f = pickedFiles.firstOrNull() ?: return@Button
                            FileOpener.openWithChooser(context, f.absolutePath)
                        }
                    ) {
                        Text("Open")
                    }
                }
            },
            dismissButton = {
                OutlinedButton(enabled = !running, onClick = { activeTool = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolPillCard(
    tool: ToolboxItem,
    isPinned: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val pal = darkPaletteFor(tool.category)
    val statusColor = when (tool.status) {
        ToolStatus.READY -> Color(0xFF34D399)
        ToolStatus.INTENT -> Color(0xFF38BDF8)
        ToolStatus.ENGINE_REQUIRED -> Color(0xFFFBBF24)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(pal.bgStart, pal.bgEnd)
                )
            )
            .border(
                width = if (isPinned) 1.6.dp else 1.1.dp,
                color = if (isPinned) Color(0xFFDCFA63) else pal.border.copy(alpha = 0.52f),
                shape = RoundedCornerShape(16.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(pal.badgeBg)
                .border(1.2.dp, tool.weight.color.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tool.weight.shortBadge,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = tool.weight.color
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isPinned) "★ ${tool.name}" else tool.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF8FAFC),
                maxLines = 2,
                lineHeight = 14.sp,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${tool.weight.label} · ${tool.status.label}",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = statusColor,
                maxLines = 1
            )
        }
    }
}

private object ToolboxThumbCache {
    private val PDF_EXTS = setOf("pdf")
    private val VIDEO_EXTS = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp")
    private val extraCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun decode(file: File, maxPx: Int = 256): Bitmap? {
        if (!file.exists() || !file.isFile) return null
        val ext = file.extension.lowercase()
        if (ImageThumbnailCache.isSupportedImage(false, ext)) {
            return try {
                ImageThumbnailCache.decode(file.absolutePath, maxPx)
            } catch (_: Exception) {
                null
            }
        }
        val key = "${file.absolutePath}:$maxPx:${file.lastModified()}"
        extraCache.get(key)?.let { return it }

        val bmp = when (ext) {
            in PDF_EXTS -> decodePdfThumb(file, maxPx)
            in VIDEO_EXTS -> decodeVideoThumb(file, maxPx)
            else -> null
        }
        if (bmp != null) extraCache.put(key, bmp)
        return bmp
    }

    private fun decodePdfThumb(file: File, maxPx: Int): Bitmap? {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val scale = maxPx.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeVideoThumb(file: File, maxPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime ?: return null
            val scale = maxPx.toFloat() / maxOf(frame.width, frame.height).coerceAtLeast(1)
            if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(
                    frame,
                    (frame.width * scale).toInt().coerceAtLeast(1),
                    (frame.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                frame.recycle()
                scaled
            } else frame
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
private fun ToolboxFileThumbnail(
    file: File,
    size: Dp,
    accentColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val ext = remember(file.absolutePath) { file.extension.lowercase() }
    val isDir = file.isDirectory
    var imageBitmap by remember(file.absolutePath, file.lastModified()) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(file.absolutePath, file.lastModified(), isDir) {
        if (isDir) {
            imageBitmap = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) { ToolboxThumbCache.decode(file, 256) }
        imageBitmap = bmp?.asImageBitmap()
    }

    val shape = RoundedCornerShape(cornerRadius)
    if (imageBitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF0E1117))
                .border(1.dp, accentColor.copy(alpha = 0.22f), shape)
        ) {
            Image(
                bitmap = imageBitmap!!,
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (ext in setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp")) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", fontSize = 8.sp, color = Color.White)
                }
            } else if (ext == "pdf") {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFDC2626).copy(alpha = 0.9f))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                ) {
                    Text("PDF", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    } else {
        FileBadgeIcon(
            isDir = isDir,
            ext = ext,
            size = size,
            folderTint = accentColor,
            modifier = modifier
        )
    }
}

@Composable
private fun InAppFilePickerDialog(
    rootPath: String,
    allowedExts: Set<String>,
    multiSelect: Boolean,
    initialSelected: List<File> = emptyList(),
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onDismiss: () -> Unit,
    onSelected: (List<File>) -> Unit
) {
    var dirPath by remember { mutableStateOf(rootPath) }
    var selected by remember { mutableStateOf(initialSelected) }
    var gridMode by remember { mutableStateOf(true) }

    val entries = remember(dirPath, allowedExts) {
        val list = File(dirPath).listFiles()?.toList().orEmpty()
        list.filter { f ->
            if (f.name.startsWith(".")) false
            else if (f.isDirectory) true
            else allowedExts.isEmpty() || f.extension.lowercase() in allowedExts
        }.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dirPath != rootPath) {
                    Text(
                        "←", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            dirPath = File(dirPath).parentFile?.absolutePath ?: rootPath
                        }
                    )
                }
                Text(
                    File(dirPath).name.ifBlank { "Storage" },
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { gridMode = !gridMode }
                ) {
                    Text(
                        text = if (gridMode) "List" else "Grid",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entries.isEmpty()) {
                    Text("No matching files in this folder.", style = MaterialTheme.typography.bodySmall)
                } else if (gridMode) {
                    entries.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { entry ->
                                val isSel = selected.any { it.absolutePath == entry.absolutePath }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSel) accentColor.copy(alpha = 0.14f)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .border(
                                            width = if (isSel) 2.dp else 1.dp,
                                            color = if (isSel) accentColor else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            if (entry.isDirectory) {
                                                dirPath = entry.absolutePath
                                            } else if (multiSelect) {
                                                selected = if (isSel) selected.filterNot { it.absolutePath == entry.absolutePath }
                                                else selected + entry
                                            } else {
                                                onSelected(listOf(entry))
                                            }
                                        }
                                        .padding(5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ToolboxFileThumbnail(
                                            file = entry,
                                            size = 76.dp,
                                            accentColor = accentColor,
                                            cornerRadius = 9.dp
                                        )
                                        if (!entry.isDirectory && isSel) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(2.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(accentColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("✓", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = entry.name,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        lineHeight = 11.sp,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (!entry.isDirectory) {
                                        Text(
                                            text = ToolboxEngine.formatBytesReadable(entry.length()),
                                            fontSize = 8.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    entries.forEach { entry ->
                        val isSel = selected.any { it.absolutePath == entry.absolutePath }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSel) accentColor.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) accentColor else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    if (entry.isDirectory) {
                                        dirPath = entry.absolutePath
                                    } else if (multiSelect) {
                                        selected = if (isSel) selected.filterNot { it.absolutePath == entry.absolutePath }
                                        else selected + entry
                                    } else {
                                        onSelected(listOf(entry))
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ToolboxFileThumbnail(
                                file = entry,
                                size = 44.dp,
                                accentColor = accentColor,
                                cornerRadius = 8.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.isDirectory) {
                                    Text(
                                        "${entry.extension.uppercase()} · ${ToolboxEngine.formatBytesReadable(entry.length())}",
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!entry.isDirectory && isSel) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(accentColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (multiSelect) {
                Button(
                    enabled = selected.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    onClick = { onSelected(selected) }
                ) {
                    Text("Use (${selected.size})")
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
