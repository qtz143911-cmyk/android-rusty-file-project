package com.rustyfiles.android.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

enum class TransferMode(val label: String) {
    COPY("Copy"),
    CUT("Move")
}

data class TransferClipboard(
    val sourcePath: String,
    val name: String,
    val isDir: Boolean,
    val mode: TransferMode
)

data class TransferProgress(
    val currentFile: String,
    val copiedBytes: Long,
    val totalBytes: Long,
    val filesDone: Int,
    val speedBytesPerSec: Double,
    val etaSeconds: Long
) {
    /**
     * Shows MB/s when >= 1 MB/s, otherwise switches smoothly to KB/s.
     */
    fun formattedSpeed(): String {
        val mbps = speedBytesPerSec / (1024.0 * 1024.0)
        return if (mbps >= 1.0) {
            String.format(Locale.US, "%.2f MB/s", mbps)
        } else {
            val kbps = (speedBytesPerSec / 1024.0).coerceAtLeast(0.0)
            String.format(Locale.US, "%.0f KB/s", kbps)
        }
    }

    /**
     * Remaining time formatted as MM:SS.
     */
    fun formattedEta(): String {
        if (etaSeconds < 0L) return "--:--"
        val mins = etaSeconds / 60L
        val secs = etaSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

data class TransferResult(
    val destinationPath: String,
    val filesTransferred: Int,
    val bytesTransferred: Long
)

/**
 * High-speed Copy & Cut (Move) engine supporting Internal <-> SD Card cross-storage transfers
 * with 1 MB buffer, throttled progress reporting, live MB/s / KB/s speed, and MM:SS ETA.
 */
object FileTransferManager {
    private const val BUFFER_SIZE = 1024 * 1024 // 1 MB for faster large-file throughput
    private const val PROGRESS_INTERVAL_MS = 100L

    fun executeTransfer(
        clipboard: TransferClipboard,
        destDirPath: String,
        onProgress: (TransferProgress) -> Unit = {}
    ): TransferResult {
        val src = File(clipboard.sourcePath)
        val destDir = File(destDirPath)

        if (!src.exists()) {
            throw IOException("Source does not exist: ${src.name}")
        }
        if (!destDir.exists() || !destDir.isDirectory) {
            throw IOException("Destination folder is unavailable")
        }

        val srcCanon = src.canonicalPath
        val destDirCanon = destDir.canonicalPath
        if (src.isDirectory && (destDirCanon == srcCanon || destDirCanon.startsWith("$srcCanon/"))) {
            throw IOException("Cannot paste a folder inside itself")
        }

        val rawTarget = File(destDir, src.name)
        val target = resolveUniqueTarget(destDir, src.name, isDir = src.isDirectory)

        // Fast path: Cut on same volume uses atomic rename
        if (clipboard.mode == TransferMode.CUT && rawTarget.absolutePath == target.absolutePath) {
            if (src.renameTo(target)) {
                val bytes = if (target.isFile) target.length() else 0L
                return TransferResult(target.absolutePath, filesTransferred = 1, bytesTransferred = bytes)
            }
        }

        val totalBytes = computeSize(src)
        var copiedBytes = 0L
        var filesDone = 0
        val startNs = System.nanoTime()
        var lastEmitMs = 0L
        var smoothedSpeed = 0.0

        fun emit(fileName: String, force: Boolean = false) {
            val nowMs = System.currentTimeMillis()
            if (!force && nowMs - lastEmitMs < PROGRESS_INTERVAL_MS) return
            lastEmitMs = nowMs

            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val avgSpeed = copiedBytes / elapsedSec
            smoothedSpeed = if (smoothedSpeed == 0.0) avgSpeed else (smoothedSpeed * 0.65 + avgSpeed * 0.35)
            val remaining = (totalBytes - copiedBytes).coerceAtLeast(0L)
            val eta = if (smoothedSpeed > 1.0) (remaining / smoothedSpeed).toLong() else -1L

            onProgress(
                TransferProgress(
                    currentFile = fileName,
                    copiedBytes = copiedBytes,
                    totalBytes = totalBytes,
                    filesDone = filesDone,
                    speedBytesPerSec = smoothedSpeed,
                    etaSeconds = eta
                )
            )
        }

        val buf = ByteArray(BUFFER_SIZE)

        fun copyRecursive(from: File, to: File) {
            if (from.isDirectory) {
                if (!to.exists() && !to.mkdirs()) {
                    throw IOException("Failed to create folder: ${to.name}")
                }
                val children = from.listFiles() ?: emptyArray()
                for (child in children) {
                    copyRecursive(child, File(to, child.name))
                }
            } else {
                to.parentFile?.let { parent ->
                    if (!parent.exists() && !parent.mkdirs()) {
                        throw IOException("Failed to create parent folder for ${to.name}")
                    }
                }
                emit(from.name, force = true)
                FileInputStream(from).use { input ->
                    FileOutputStream(to).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            copiedBytes += read
                            emit(from.name)
                        }
                        output.flush()
                    }
                }
                filesDone++
                emit(from.name, force = true)
            }
        }

        copyRecursive(src, target)

        if (clipboard.mode == TransferMode.CUT) {
            if (!deleteRecursive(src)) {
                throw IOException("Copied to destination, but could not remove original: ${src.name}")
            }
        }

        return TransferResult(
            destinationPath = target.absolutePath,
            filesTransferred = filesDone,
            bytesTransferred = copiedBytes
        )
    }

    private fun resolveUniqueTarget(destDir: File, originalName: String, isDir: Boolean): File {
        val candidate = File(destDir, originalName)
        if (!candidate.exists()) return candidate

        val lastDot = originalName.lastIndexOf('.')
        val hasExtension = !isDir && lastDot > 0
        val stem = if (hasExtension) originalName.substring(0, lastDot) else originalName
        val ext = if (hasExtension) originalName.substring(lastDot) else ""
        var index = 1
        while (index < 10_000) {
            val next = File(destDir, "$stem ($index)$ext")
            if (!next.exists()) return next
            index++
        }
        throw IOException("Could not find a unique file name for $originalName")
    }

    private fun computeSize(file: File): Long {
        if (!file.isDirectory) return file.length()
        val children = file.listFiles() ?: return 0L
        var sum = 0L
        for (c in children) sum += computeSize(c)
        return sum
    }

    private fun deleteRecursive(file: File): Boolean {
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                if (!deleteRecursive(child)) return false
            }
        }
        return file.delete()
    }
}
