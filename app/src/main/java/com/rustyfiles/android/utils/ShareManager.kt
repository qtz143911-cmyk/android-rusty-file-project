package com.rustyfiles.android.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class SharePlatform(
    val id: String,
    val label: String,
    val shortBadge: String,
    val packageName: String?,
    val brandColor: Color
) {
    WHATSAPP("whatsapp", "WhatsApp", "WA", "com.whatsapp", Color(0xFF25D366)),
    WA_BUSINESS("wa_biz", "WA Biz", "WB", "com.whatsapp.w4b", Color(0xFF128C7E)),
    INSTAGRAM("instagram", "Instagram", "IG", "com.instagram.android", Color(0xFFE1306C)),
    TELEGRAM("telegram", "Telegram", "TG", "org.telegram.messenger", Color(0xFF229ED9)),
    GMAIL("gmail", "Gmail", "GM", "com.google.android.gm", Color(0xFFEA4335)),
    DRIVE("drive", "Drive", "GD", "com.google.android.apps.docs", Color(0xFF2563EB)),
    BLUETOOTH("bluetooth", "Bluetooth", "BT", "com.android.bluetooth", Color(0xFF0284C7)),
    SYSTEM("system", "More apps", "•••", null, Color(0xFF6366F1))
}

data class ShareScanResult(
    val files: List<File>,
    val folderCount: Int,
    val totalBytes: Long
)

/**
 * Shares single or multiple files and nested folders across WhatsApp, Instagram,
 * Telegram, Gmail, Drive, Bluetooth, or the Android system Share Sheet.
 * Folders can be shared either directly (all files inside) or packed into a ZIP
 * archive that preserves the nested subfolder structure.
 */
object ShareManager {

    fun isAppInstalled(context: Context, packageName: String?): Boolean {
        if (packageName == null) return true
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Pure recursive collector with symlink cycle guard.
     * Returns deduplicated regular files inside the selected files/folders.
     */
    fun collectFilesRecursively(targets: List<File>): ShareScanResult {
        val visitedDirs = mutableSetOf<String>()
        val collected = linkedMapOf<String, File>()
        var folderCount = 0

        fun visit(f: File) {
            if (!f.exists()) return
            val canonical = try {
                f.canonicalPath
            } catch (_: Exception) {
                f.absolutePath
            }
            if (f.isDirectory) {
                if (!visitedDirs.add(canonical)) return
                folderCount++
                f.listFiles()
                    ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                    ?.forEach { child -> visit(child) }
            } else if (f.isFile) {
                collected.putIfAbsent(canonical, f)
            }
        }

        targets.forEach { visit(it) }
        val files = collected.values.toList()
        val total = files.sumOf { it.length() }
        return ShareScanResult(files = files, folderCount = folderCount, totalBytes = total)
    }

    /**
     * Computes a common MIME type across files so apps like Instagram/WhatsApp accept them.
     */
    fun resolveCommonMimeType(files: List<File>): String {
        if (files.isEmpty()) return "*/*"
        val mimes = files.map { FileOpener.mimeTypeFor(it) }.toSet()
        if (mimes.size == 1) return mimes.first()
        val topLevels = mimes.map { it.substringBefore('/') }.toSet()
        return if (topLevels.size == 1 && topLevels.first() in setOf("image", "video", "audio", "text")) {
            "${topLevels.first()}/*"
        } else {
            "*/*"
        }
    }

    /**
     * Creates a ZIP archive inside cacheDir/shared_zips/ preserving nested folder hierarchy.
     */
    fun createShareZip(
        cacheDir: File,
        targets: List<File>,
        zipNameHint: String = "RustyFiles_Share"
    ): File {
        val outDir = File(cacheDir, "shared_zips").apply { mkdirs() }
        // Clean up older temporary share archives (> 2 hours)
        val cutoff = System.currentTimeMillis() - 2L * 60L * 60L * 1000L
        outDir.listFiles()?.forEach { old ->
            if (old.isFile && old.lastModified() < cutoff) {
                try { old.delete() } catch (_: Exception) {}
            }
        }

        val safeStem = zipNameHint.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_').ifBlank { "RustyFiles_Share" }
        val zipFile = File(outDir, "${safeStem}.zip")
        val visitedDirs = mutableSetOf<String>()

        fun addToZip(zos: ZipOutputStream, file: File, entryPath: String) {
            if (!file.exists()) return
            val canonical = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
            if (file.isDirectory) {
                if (!visitedDirs.add(canonical)) return
                val dirEntry = if (entryPath.endsWith("/")) entryPath else "$entryPath/"
                zos.putNextEntry(ZipEntry(dirEntry))
                zos.closeEntry()
                file.listFiles()
                    ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                    ?.forEach { child ->
                        addToZip(zos, child, "$dirEntry${child.name}")
                    }
            } else if (file.isFile) {
                zos.putNextEntry(ZipEntry(entryPath))
                BufferedInputStream(FileInputStream(file), 32 * 1024).use { bis ->
                    bis.copyTo(zos, 32 * 1024)
                }
                zos.closeEntry()
            }
        }

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile), 32 * 1024)).use { zos ->
            targets.forEach { target ->
                addToZip(zos, target, target.name)
            }
        }
        return zipFile
    }

    fun buildZipName(targets: List<File>): String {
        return when {
            targets.isEmpty() -> "RustyFiles_Share"
            targets.size == 1 -> targets.first().nameWithoutExtension.ifBlank { targets.first().name }
            else -> "${targets.first().nameWithoutExtension.ifBlank { "Folder" }}_and_${targets.size - 1}_more"
        }
    }

    fun launchShare(
        context: Context,
        files: List<File>,
        platform: SharePlatform,
        title: String = "Share via"
    ): Boolean {
        if (files.isEmpty()) {
            Toast.makeText(context, "No files to share", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<Uri>(files.size)
            files.forEach { f ->
                uris.add(FileProvider.getUriForFile(context, authority, f))
            }
            val mime = resolveCommonMimeType(files)
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = mime
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

            if (platform.packageName != null) {
                intent.setPackage(platform.packageName)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(intent)
                    return true
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(
                        context,
                        "${platform.label} couldn't handle this type directly — opening Share Sheet",
                        Toast.LENGTH_SHORT
                    ).show()
                    intent.setPackage(null)
                }
            }

            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Toast.makeText(context, e.message ?: "Unable to share selected items", Toast.LENGTH_LONG).show()
            false
        }
    }
}
