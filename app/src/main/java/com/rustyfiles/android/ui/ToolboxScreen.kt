package com.rustyfiles.android.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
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

private enum class ToolboxFilter(val label: String) {
    ALL("All (73)"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy"),
    READY("Ready")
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
        paramInput = when (tool.id) {
            "pdf_rotate", "vid_rotate" -> "90"
            "pdf_crop" -> "10"
            "pdf_extract_pages", "pdf_delete_pages" -> "1"
            "vid_trim", "aud_trim" -> "0-30"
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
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
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable {
                        when {
                            activeCategory != null -> activeCategory = null
                            startWithFile != null -> startWithFile = null
                            else -> onBack()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        activeCategory != null -> activeCategory!!.label
                        startWithFile != null -> startWithFile!!.name
                        else -> "Toolbox"
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (activeCategory != null) {
                Text(
                    text = "${ToolboxCatalog.countByCategory(activeCategory!!)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = activeCategory!!.color
                )
            }
        }

        // Search tools pill
        if (activeCategory == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SearchGlyph(tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 17.dp)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Search tools", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Text(
                        "×", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { query = "" }
                    )
                }
            }
        }

        // Weight / readiness filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolboxFilter.entries.forEach { f ->
                val selected = selectedFilter == f
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { selectedFilter = f },
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = f.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val grouped = list.groupBy { it.section }
                grouped.forEach { (sectionName, items) ->
                    if (sectionName.isNotBlank()) {
                        Text(
                            text = sectionName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            // "+ Start with a file" lime/accent banner matching Photo 1
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFE0F1A6))
                    .clickable {
                        pickForStartWithFile = true
                        showFilePicker = true
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("+", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1A2008))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Start with a file", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A2008))
                    Text("Pick it and see only the tools that fit", fontSize = 12.sp, color = Color(0xFF333F14))
                }
                Text("›", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A2008))
            }

            // Used most pinned row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Used most", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Hold a tool to pin it", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val pinnedTools = remember(pinnedIds) {
                pinnedIds.mapNotNull { id -> ToolboxCatalog.allTools.find { it.id == id } }.take(4)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                pinnedTools.forEach { tool ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { openTool(tool) }
                            .padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(tool.category.color.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tool.category.glyph.take(3),
                                fontSize = if (tool.category.glyph.length > 2) 11.sp else 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = tool.category.color
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = tool.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            lineHeight = 13.sp
                        )
                    }
                }
            }

            // All tools 2-column category grid matching Photo 1 exact counts
            Text("All tools", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            ToolCategory.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { cat ->
                        val count = ToolboxCatalog.countByCategory(cat)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .clickable { activeCategory = cat }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(cat.color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.glyph,
                                    fontSize = if (cat.glyph.length > 2) 9.5.sp else 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = cat.color
                                )
                            }
                            Text(
                                text = cat.label,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$count",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                text = "Pick a tool, then choose files. You can also tap \"Start with a file\" or hold any tool to pin it.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    // In-app file picker dialog
    if (showFilePicker) {
        val toolExts = if (pickForStartWithFile) emptySet() else activeTool?.extensions ?: emptySet()
        InAppFilePickerDialog(
            rootPath = rootPath,
            allowedExts = toolExts,
            multiSelect = !pickForStartWithFile && (activeTool?.multiFile == true),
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
                            OutlinedButton(
                                onClick = {
                                    pickForStartWithFile = false
                                    showFilePicker = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (pickedFiles.isEmpty()) "Choose file(s)..."
                                    else "${pickedFiles.size} file(s): ${pickedFiles.first().name}",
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
                                OutlinedButton(
                                    onClick = { FileOpener.openWithChooser(context, out.absolutePath) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open ${out.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "image/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Read code with"))
                                } catch (e: Exception) {
                                    runResult = ToolRunResult(false, e.message ?: "Unable to open image")
                                }
                                return@Button
                            }
                            running = true
                            runResult = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    val effectiveParam = if (tool.id == "pho_compress") {
                                        "${targetSizeValue.trim()}${targetSizeUnit}"
                                    } else {
                                        paramInput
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(tool.category.color.copy(alpha = 0.18f)),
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
                maxLines = 2,
                lineHeight = 14.sp,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${tool.weight.label} · ${tool.status.label}",
                fontSize = 9.5.sp,
                color = if (tool.status == ToolStatus.READY) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InAppFilePickerDialog(
    rootPath: String,
    allowedExts: Set<String>,
    multiSelect: Boolean,
    onDismiss: () -> Unit,
    onSelected: (List<File>) -> Unit
) {
    var dirPath by remember { mutableStateOf(rootPath) }
    var selected by remember { mutableStateOf<List<File>>(emptyList()) }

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
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (entries.isEmpty()) {
                    Text("No matching files in this folder.", style = MaterialTheme.typography.bodySmall)
                }
                entries.forEach { entry ->
                    val isSel = selected.any { it.absolutePath == entry.absolutePath }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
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
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (entry.isDirectory) "📁" else if (isSel) "☑" else "📄", fontSize = 15.sp)
                        Text(
                            entry.name,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (multiSelect) {
                Button(
                    enabled = selected.isNotEmpty(),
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
