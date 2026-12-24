package com.rustyfiles.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyfiles.android.storage.MediaCategory
import com.rustyfiles.android.storage.TransferMode
import com.rustyfiles.android.utils.FileOpener
import java.io.File

private enum class CategorySort(val label: String) {
    DATE("Date"),
    SIZE("Size"),
    NAME("Name");

    fun next(): CategorySort = entries[(ordinal + 1) % entries.size]
}

/**
 * Dedicated screen showing ONLY files belonging to the selected MediaCategory,
 * with multi-select support and Copy / Cut / Paste / Delete actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryFilesScreen(
    category: MediaCategory,
    files: List<File>,
    clipboardLabel: String?,
    onBack: () -> Unit,
    onCopyFiles: (List<File>) -> Unit,
    onCutFiles: (List<File>) -> Unit,
    onPasteHere: () -> Unit,
    onDeleteFiles: (List<File>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filterQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(CategorySort.DATE) }
    var gridView by remember(category) {
        mutableStateOf(category == MediaCategory.IMAGES || category == MediaCategory.VIDEOS)
    }
    var selectMode by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }

    val filtered = remember(files, filterQuery, sortMode) {
        val q = filterQuery.trim().lowercase()
        val matched = if (q.isEmpty()) files else files.filter { it.name.lowercase().contains(q) }
        when (sortMode) {
            CategorySort.DATE -> matched.sortedByDescending { it.lastModified() }
            CategorySort.SIZE -> matched.sortedByDescending { it.length() }
            CategorySort.NAME -> matched.sortedBy { it.name.lowercase() }
        }
    }
    val totalBytes = remember(filtered) { filtered.sumOf { it.length().coerceAtLeast(0L) } }
    val selectedFiles = remember(filtered, selectedPaths) {
        filtered.filter { it.absolutePath in selectedPaths }
    }

    fun toggleSelect(path: String) {
        val next = selectedPaths.toMutableSet()
        if (!next.add(path)) next.remove(path)
        selectedPaths = next
        if (next.isEmpty()) selectMode = false
    }

    fun clearSelection() {
        selectedPaths = emptySet()
        selectMode = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header switches cleanly between normal mode and multi-select mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(category.color.copy(alpha = 0.16f))
                    .clickable {
                        if (selectMode || selectedPaths.isNotEmpty()) clearSelection()
                        else onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (selectMode || selectedPaths.isNotEmpty()) "✕" else "←",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = category.color
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedPaths.isNotEmpty()) "${selectedPaths.size} selected" else category.label,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (selectedPaths.isNotEmpty()) {
                        formatCompactGb(selectedFiles.sumOf { it.length().coerceAtLeast(0L) })
                    } else {
                        "${filtered.size} files · ${formatCompactGb(totalBytes)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (selectMode || selectedPaths.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selectedPaths = if (selectedPaths.size == filtered.size) {
                                emptySet()
                            } else {
                                filtered.map { it.absolutePath }.toSet()
                            }
                        },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (selectedPaths.size == filtered.size && filtered.isNotEmpty()) "None" else "All",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectMode = true },
                    color = category.color.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Select",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = category.color,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { sortMode = sortMode.next() },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = sortMode.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { gridView = !gridView },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (gridView) "List" else "Grid",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Filter search pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(19.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchGlyph(tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 15.dp)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (filterQuery.isEmpty()) {
                    Text(
                        text = "Filter ${category.label.lowercase()}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(category.color),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (filterQuery.isNotEmpty()) {
                Text(
                    text = "×",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { filterQuery = "" }
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Main file list/grid
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No ${category.label.lowercase()} found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (gridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.absolutePath }) { file ->
                        val isSelected = file.absolutePath in selectedPaths
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (selectMode || selectedPaths.isNotEmpty()) {
                                            toggleSelect(file.absolutePath)
                                        } else {
                                            FileOpener.openWithChooser(context, file.absolutePath)
                                        }
                                    },
                                    onLongClick = {
                                        selectMode = true
                                        toggleSelect(file.absolutePath)
                                    }
                                )
                                .padding(4.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FileThumbnailOrBadge(
                                    path = file.absolutePath,
                                    isDir = false,
                                    ext = file.extension.lowercase(),
                                    size = 62.dp,
                                    folderTint = category.color,
                                    cornerRadius = 10.dp,
                                    decodePx = 220
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = file.name,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (selectMode || selectedPaths.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else Color.Black.copy(alpha = 0.45f)
                                        )
                                        .border(1.5.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.absolutePath }) { file ->
                        val isSelected = file.absolutePath in selectedPaths
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (selectMode || selectedPaths.isNotEmpty()) {
                                            toggleSelect(file.absolutePath)
                                        } else {
                                            FileOpener.openWithChooser(context, file.absolutePath)
                                        }
                                    },
                                    onLongClick = {
                                        selectMode = true
                                        toggleSelect(file.absolutePath)
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (selectMode || selectedPaths.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else Color.Transparent
                                        )
                                        .border(
                                            1.5.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            FileThumbnailOrBadge(
                                path = file.absolutePath,
                                isDir = false,
                                ext = file.extension.lowercase(),
                                size = 42.dp,
                                folderTint = category.color,
                                cornerRadius = 10.dp,
                                decodePx = 160
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatCompactGb(file.length())} · ${file.parentFile?.name ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Action Bar: Copy / Cut / Paste / Delete
        AnimatedVisibility(visible = selectedPaths.isNotEmpty() || clipboardLabel != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedPaths.isNotEmpty()) {
                        CategoryActionButton(
                            label = "Share",
                            color = Color(0xFF16A34A),
                            modifier = Modifier.weight(1f),
                            onClick = { showShareDialog = true }
                        )
                        CategoryActionButton(
                            label = "Copy",
                            color = Color(0xFF2563EB),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onCopyFiles(selectedFiles)
                                clearSelection()
                            }
                        )
                        CategoryActionButton(
                            label = "Cut",
                            color = Color(0xFF7C3AED),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onCutFiles(selectedFiles)
                                clearSelection()
                            }
                        )
                        CategoryActionButton(
                            label = "Delete",
                            color = Color(0xFFDC2626),
                            modifier = Modifier.weight(1f),
                            onClick = { confirmDelete = true }
                        )
                    }
                    if (clipboardLabel != null) {
                        CategoryActionButton(
                            label = "Paste",
                            color = Color(0xFF059669),
                            modifier = Modifier.weight(1f),
                            onClick = onPasteHere
                        )
                    }
                }
            }
        }
    }

    if (showShareDialog && selectedFiles.isNotEmpty()) {
        ShareItemsDialog(
            targets = selectedFiles,
            onDismiss = { showShareDialog = false }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${selectedFiles.size} file(s)?") },
            text = {
                Text("Selected files will be permanently deleted from your device.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        confirmDelete = false
                        onDeleteFiles(selectedFiles)
                        clearSelection()
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CategoryActionButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = color
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
