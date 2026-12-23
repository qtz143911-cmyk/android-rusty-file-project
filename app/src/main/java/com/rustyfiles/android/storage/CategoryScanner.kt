package com.rustyfiles.android.storage

import androidx.compose.ui.graphics.Color
import java.io.File

enum class MediaCategory(val label: String, val color: Color, val targetFolder: String) {
    IMAGES("Images", Color(0xFFF9A8B8), "Pictures"),
    VIDEOS("Videos", Color(0xFFFCA58A), "Movies"),
    AUDIO("Audio", Color(0xFFC4B5FD), "Music"),
    DOCUMENTS("Documents", Color(0xFF93C5FD), "Documents"),
    PDFS("PDFs", Color(0xFFFCD0A1), "Documents"),
    APKS("APKs", Color(0xFF7CE0CE), "Download"),
    ARCHIVES("Archives", Color(0xFFFCD36D), "Download"),
    OTHERS("Others", Color(0xFF64748B), "")
}

data class CategoryStat(
    val category: MediaCategory,
    val count: Long = 0L,
    val bytes: Long = 0L
)

data class CategoryScanSummary(
    val stats: Map<MediaCategory, CategoryStat> = MediaCategory.entries.associateWith { CategoryStat(it) },
    val filesByCategory: Map<MediaCategory, List<File>> = MediaCategory.entries.associateWith { emptyList() },
    val totalFilesBytes: Long = 0L,
    val largeFilesCount: Int = 0,
    val largeFilesBytes: Long = 0L,
    val largeFiles: List<File> = emptyList()
)

/**
 * Fast background scanner computing per-category file counts, byte totals,
 * categorized file lists, and large files (>= 100 MB) for the Home & Clean screens.
 */
object CategoryScanner {
    private const val LARGE_THRESHOLD_BYTES = 100L * 1024L * 1024L
    private const val MAX_DEPTH = 7
    private const val MAX_FILES = 12_000

    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "jxl", "svg")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp")
    private val audioExts = setOf("mp3", "flac", "wav", "ogg", "opus", "m4a", "aac")
    private val docExts = setOf("txt", "md", "doc", "docx", "odt", "rtf", "csv", "xls", "xlsx", "ppt", "pptx")
    private val apkExts = setOf("apk", "apks", "xapk")
    private val archiveExts = setOf("zip", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "rar", "iso")

    fun classify(fileName: String): MediaCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pdf" -> MediaCategory.PDFS
            in imageExts -> MediaCategory.IMAGES
            in videoExts -> MediaCategory.VIDEOS
            in audioExts -> MediaCategory.AUDIO
            in docExts -> MediaCategory.DOCUMENTS
            in apkExts -> MediaCategory.APKS
            in archiveExts -> MediaCategory.ARCHIVES
            else -> MediaCategory.OTHERS
        }
    }

    fun scan(rootPath: String): CategoryScanSummary {
        val root = File(rootPath)
        if (!root.exists() || !root.isDirectory) return CategoryScanSummary()

        val counts = MediaCategory.entries.associateWith { 0L }.toMutableMap()
        val bytes = MediaCategory.entries.associateWith { 0L }.toMutableMap()
        val grouped = MediaCategory.entries.associateWith { mutableListOf<File>() }
        val largeFiles = mutableListOf<File>()
        var largeBytes = 0L
        var totalBytes = 0L
        var visitedFiles = 0
        val visitedDirs = HashSet<String>()

        fun walk(dir: File, depth: Int) {
            if (depth > MAX_DEPTH || visitedFiles >= MAX_FILES) return
            val abs = dir.absolutePath
            if (abs.contains("/Android/data") || abs.contains("/Android/obb") || abs.contains(".rustyfiles_vault")) return
            val canon = try { dir.canonicalPath } catch (_: Exception) { abs }
            if (!visitedDirs.add(canon)) return

            val children = dir.listFiles() ?: return
            for (child in children) {
                if (visitedFiles >= MAX_FILES) return
                if (child.isDirectory) {
                    walk(child, depth + 1)
                } else {
                    visitedFiles++
                    val len = child.length().coerceAtLeast(0L)
                    val cat = classify(child.name)
                    counts[cat] = (counts[cat] ?: 0L) + 1L
                    bytes[cat] = (bytes[cat] ?: 0L) + len
                    grouped[cat]?.add(child)
                    totalBytes += len
                    if (len >= LARGE_THRESHOLD_BYTES) {
                        largeFiles.add(child)
                        largeBytes += len
                    }
                }
            }
        }

        walk(root, 0)

        val stats = MediaCategory.entries.associateWith { cat ->
            CategoryStat(
                category = cat,
                count = counts[cat] ?: 0L,
                bytes = bytes[cat] ?: 0L
            )
        }
        val sortedGroups = grouped.mapValues { (_, list) ->
            list.sortedByDescending { it.lastModified() }
        }
        return CategoryScanSummary(
            stats = stats,
            filesByCategory = sortedGroups,
            totalFilesBytes = totalBytes,
            largeFilesCount = largeFiles.size,
            largeFilesBytes = largeBytes,
            largeFiles = largeFiles.sortedByDescending { it.length() }
        )
    }
}
