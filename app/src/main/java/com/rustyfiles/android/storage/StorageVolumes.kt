package com.rustyfiles.android.storage

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import androidx.core.content.ContextCompat
import java.io.File

enum class VolumeKind {
    INTERNAL,
    SD_CARD,
    USB_OR_OTHER
}

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val rootPath: String,
    val kind: VolumeKind,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val writable: Boolean
)

/**
 * Discovers both Internal (System) storage and removable External SD Card / USB volumes.
 */
object StorageVolumes {

    fun listVolumes(context: Context): List<StorageVolumeInfo> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<StorageVolumeInfo>()

        // 1. Primary Internal Storage
        val internal = Environment.getExternalStorageDirectory()
        if (internal != null && internal.exists()) {
            val canonical = safeCanonical(internal)
            if (seen.add(canonical)) {
                result.add(
                    buildVolumeInfo(
                        id = "internal",
                        label = "Internal Storage",
                        root = File(canonical),
                        kind = VolumeKind.INTERNAL
                    )
                )
            }
        }

        // 2. Android 11+ StorageManager API (discovers SD cards and USB OTG)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEachIndexed { idx, vol ->
                val dir = vol.directory ?: return@forEachIndexed
                val canonical = safeCanonical(dir)
                if (!seen.add(canonical)) return@forEachIndexed
                val kind = when {
                    vol.isPrimary -> VolumeKind.INTERNAL
                    vol.isRemovable -> VolumeKind.SD_CARD
                    else -> VolumeKind.USB_OR_OTHER
                }
                val desc = vol.getDescription(context)?.takeIf { it.isNotBlank() }
                    ?: if (kind == VolumeKind.SD_CARD) "SD Card" else "Storage ${idx + 1}"
                result.add(
                    buildVolumeInfo(
                        id = vol.uuid ?: "vol_$idx",
                        label = desc,
                        root = File(canonical),
                        kind = kind
                    )
                )
            }
        }

        // 3. Fallback via getExternalFilesDirs() (works on Android 7–15+)
        ContextCompat.getExternalFilesDirs(context, null).forEachIndexed { idx, appDir ->
            if (appDir == null) return@forEachIndexed
            val marker = "/Android/data/"
            val raw = appDir.absolutePath
            val rootPath = if (raw.contains(marker)) raw.substringBefore(marker) else return@forEachIndexed
            val root = File(rootPath)
            if (!root.exists()) return@forEachIndexed
            val canonical = safeCanonical(root)
            if (!seen.add(canonical)) return@forEachIndexed
            result.add(
                buildVolumeInfo(
                    id = "ext_$idx",
                    label = if (idx == 0) "Internal Storage" else "SD Card",
                    root = File(canonical),
                    kind = if (idx == 0) VolumeKind.INTERNAL else VolumeKind.SD_CARD
                )
            )
        }

        return result
    }

    private fun safeCanonical(file: File): String {
        return try {
            file.canonicalPath
        } catch (_: Exception) {
            file.absolutePath
        }
    }

    private fun buildVolumeInfo(
        id: String,
        label: String,
        root: File,
        kind: VolumeKind
    ): StorageVolumeInfo {
        val (total, free) = try {
            val stat = StatFs(root.absolutePath)
            stat.totalBytes to stat.availableBytes
        } catch (_: Exception) {
            0L to 0L
        }
        val used = (total - free).coerceAtLeast(0L)
        return StorageVolumeInfo(
            id = id,
            label = label,
            rootPath = root.absolutePath,
            kind = kind,
            totalBytes = total,
            usedBytes = used,
            freeBytes = free,
            writable = root.canWrite()
        )
    }
}
