package com.rustyfiles.android.storage

import java.io.File

data class FolderUsage(
    val name: String,
    val path: String,
    val fileCount: Long,
    val folderCount: Long,
    val totalBytes: Long,
    val percentOfVolume: Float
)

data class VolumeAnalysis(
    val volume: StorageVolumeInfo,
    val folders: List<FolderUsage>,
    val rootFilesCount: Long,
    val rootFilesBytes: Long,
    val scannedFiles: Long,
    val scannedBytes: Long
)

data class DirectoryAnalysis(
    val path: String,
    val folders: List<FolderUsage>,
    val looseFilesCount: Long,
    val looseFilesBytes: Long,
    val totalFiles: Long,
    val totalBytes: Long
)

/**
 * Computes recursive file counts and byte/GB usage per folder and sub-folder
 * across Internal Storage and External SD Card / USB volumes.
 */
object StorageAnalyzer {
    private const val MAX_DEPTH = 10
    private const val MAX_FILES_PER_FOLDER = 25_000L

    fun analyzeVolume(volume: StorageVolumeInfo): VolumeAnalysis {
        val dir = analyzeDirectory(volume.rootPath)
        return VolumeAnalysis(
            volume = volume,
            folders = dir.folders,
            rootFilesCount = dir.looseFilesCount,
            rootFilesBytes = dir.looseFilesBytes,
            scannedFiles = dir.totalFiles,
            scannedBytes = dir.totalBytes
        )
    }

    /**
     * Analyzes any folder path and returns its immediate sub-folders ranked largest-first,
     * along with recursive file counts, subfolder counts, and GB/MB sizes.
     */
    fun analyzeDirectory(dirPath: String): DirectoryAnalysis {
        val root = File(dirPath)
        if (!root.exists() || !root.isDirectory) {
            return DirectoryAnalysis(
                path = dirPath,
                folders = emptyList(),
                looseFilesCount = 0L,
                looseFilesBytes = 0L,
                totalFiles = 0L,
                totalBytes = 0L
            )
        }

        val children = root.listFiles() ?: emptyArray()
        var looseFilesCount = 0L
        var looseFilesBytes = 0L
        var totalFiles = 0L
        var totalBytes = 0L
        val rawFolders = mutableListOf<FolderUsage>()

        for (child in children) {
            if (child.isDirectory) {
                val stats = measureFolder(child)
                totalFiles += stats.files
                totalBytes += stats.bytes
                rawFolders.add(
                    FolderUsage(
                        name = child.name,
                        path = child.absolutePath,
                        fileCount = stats.files,
                        folderCount = stats.folders,
                        totalBytes = stats.bytes,
                        percentOfVolume = 0f
                    )
                )
            } else {
                looseFilesCount++
                val len = child.length().coerceAtLeast(0L)
                looseFilesBytes += len
                totalFiles++
                totalBytes += len
            }
        }

        val denom = totalBytes.coerceAtLeast(1L).toFloat()
        val sortedFolders = rawFolders
            .map { f ->
                f.copy(percentOfVolume = (f.totalBytes.toFloat() / denom).coerceIn(0f, 1f))
            }
            .sortedByDescending { it.totalBytes }

        return DirectoryAnalysis(
            path = dirPath,
            folders = sortedFolders,
            looseFilesCount = looseFilesCount,
            looseFilesBytes = looseFilesBytes,
            totalFiles = totalFiles,
            totalBytes = totalBytes
        )
    }

    private data class DirStats(val files: Long, val folders: Long, val bytes: Long)

    private fun measureFolder(dir: File): DirStats {
        var files = 0L
        var folders = 0L
        var bytes = 0L
        val visited = HashSet<String>()

        fun walk(current: File, depth: Int) {
            if (depth > MAX_DEPTH || files >= MAX_FILES_PER_FOLDER) return
            val abs = current.absolutePath
            if (abs.contains("/Android/data") || abs.contains("/Android/obb")) return
            val canon = try {
                current.canonicalPath
            } catch (_: Exception) {
                abs
            }
            if (!visited.add(canon)) return

            val entries = current.listFiles() ?: return
            for (entry in entries) {
                if (files >= MAX_FILES_PER_FOLDER) return
                if (entry.isDirectory) {
                    folders++
                    walk(entry, depth + 1)
                } else {
                    files++
                    bytes += entry.length().coerceAtLeast(0L)
                }
            }
        }

        walk(dir, 0)
        return DirStats(files = files, folders = folders, bytes = bytes)
    }
}
