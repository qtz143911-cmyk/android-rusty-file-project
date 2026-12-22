package com.rustyfiles.android.storage

import java.io.File

data class CleanerScanResult(
    val tempFiles: List<File> = emptyList(),
    val zeroByteFiles: List<File> = emptyList(),
    val emptyFolders: List<File> = emptyList(),
    val tempBytes: Long = 0L
) {
    val totalCount: Int get() = tempFiles.size + zeroByteFiles.size + emptyFolders.size
}

data class CleanerDeleteSummary(
    val deletedFiles: Int,
    val deletedFolders: Int,
    val freedBytes: Long
)

/**
 * Scans a storage volume for temporary/unnecessary files, 0-byte files, and empty folders.
 */
object CleanerModule {
    private val tempExtensions = setOf(
        "tmp", "temp", "bak", "old", "cache", "log", "part", "crdownload", "swp", "dmp"
    )
    private val junkNames = setOf("thumbs.db", ".ds_store", "desktop.ini")
    private const val MAX_DEPTH = 6
    private const val MAX_ITEMS = 5_000

    fun scan(rootPath: String): CleanerScanResult {
        val root = File(rootPath)
        if (!root.exists() || !root.isDirectory) return CleanerScanResult()

        val tempFiles = mutableListOf<File>()
        val zeroByteFiles = mutableListOf<File>()
        val emptyFolders = mutableListOf<File>()
        val visitedDirs = HashSet<String>()
        var tempBytes = 0L
        var visited = 0

        fun walk(dir: File, depth: Int) {
            if (depth > MAX_DEPTH || visited > MAX_ITEMS) return
            // Skip protected Android system folders to stay safe
            val abs = dir.absolutePath
            if (abs.contains("/Android/data") || abs.contains("/Android/obb")) return
            val canon = try { dir.canonicalPath } catch (_: Exception) { abs }
            if (!visitedDirs.add(canon)) return

            val children = dir.listFiles() ?: return
            if (children.isEmpty() && depth > 0) {
                emptyFolders.add(dir)
                return
            }

            for (child in children) {
                if (visited++ > MAX_ITEMS) return
                if (child.isDirectory) {
                    walk(child, depth + 1)
                } else {
                    val lowerName = child.name.lowercase()
                    val ext = child.extension.lowercase()
                    val len = child.length()
                    when {
                        len == 0L && lowerName != ".nomedia" -> zeroByteFiles.add(child)
                        ext in tempExtensions || lowerName in junkNames -> {
                            tempFiles.add(child)
                            tempBytes += len
                        }
                    }
                }
            }
        }

        walk(root, 0)
        return CleanerScanResult(
            tempFiles = tempFiles,
            zeroByteFiles = zeroByteFiles,
            emptyFolders = emptyFolders,
            tempBytes = tempBytes
        )
    }

    fun clean(
        result: CleanerScanResult,
        deleteTemp: Boolean,
        deleteZeroByte: Boolean,
        deleteEmptyFolders: Boolean
    ): CleanerDeleteSummary {
        var deletedFiles = 0
        var deletedFolders = 0
        var freedBytes = 0L

        if (deleteTemp) {
            for (f in result.tempFiles) {
                val len = f.length()
                if (f.exists() && f.delete()) {
                    deletedFiles++
                    freedBytes += len
                }
            }
        }
        if (deleteZeroByte) {
            for (f in result.zeroByteFiles) {
                if (f.exists() && f.delete()) {
                    deletedFiles++
                }
            }
        }
        if (deleteEmptyFolders) {
            // Delete deepest folders first
            for (d in result.emptyFolders.sortedByDescending { it.absolutePath.length }) {
                if (d.exists() && d.isDirectory && (d.listFiles()?.isEmpty() == true) && d.delete()) {
                    deletedFolders++
                }
            }
        }

        return CleanerDeleteSummary(deletedFiles, deletedFolders, freedBytes)
    }
}
