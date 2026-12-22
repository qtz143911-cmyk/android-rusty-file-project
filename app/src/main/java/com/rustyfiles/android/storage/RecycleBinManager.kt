package com.rustyfiles.android.storage

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

data class TrashEntry(
    val id: String,
    val name: String,
    val originalPath: String,
    val trashPath: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val deletedAtMs: Long
)

/**
 * Safe Recycle Bin backed by a hidden `.rustyfiles_trash` directory on primary storage
 * with metadata persisted so items can be restored to their original location.
 */
object RecycleBinManager {
    private const val PREFS = "rustyfiles_recycle_bin"
    private const val KEY_ENTRIES = "entries_json"
    private const val TRASH_DIR_NAME = ".rustyfiles_trash"

    private fun trashRoot(): File {
        val base = Environment.getExternalStorageDirectory() ?: File("/storage/emulated/0")
        val dir = File(base, TRASH_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) {
            try { nomedia.createNewFile() } catch (_: Exception) {}
        }
        return dir
    }

    fun listEntries(context: Context): List<TrashEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<TrashEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val trashFile = File(o.optString("trashPath"))
                if (!trashFile.exists()) continue
                list.add(
                    TrashEntry(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        originalPath = o.optString("originalPath"),
                        trashPath = trashFile.absolutePath,
                        isDir = o.optBoolean("isDir"),
                        sizeBytes = o.optLong("sizeBytes"),
                        deletedAtMs = o.optLong("deletedAtMs")
                    )
                )
            }
            list.sortedByDescending { it.deletedAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveEntries(context: Context, entries: List<TrashEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("name", e.name)
                    put("originalPath", e.originalPath)
                    put("trashPath", e.trashPath)
                    put("isDir", e.isDir)
                    put("sizeBytes", e.sizeBytes)
                    put("deletedAtMs", e.deletedAtMs)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    fun moveToTrash(context: Context, target: File): TrashEntry {
        if (!target.exists()) throw IOException("File does not exist: ${target.name}")
        val id = UUID.randomUUID().toString()
        val destDir = File(trashRoot(), id)
        if (!destDir.mkdirs() && !destDir.exists()) {
            throw IOException("Could not create Recycle Bin folder")
        }
        val destFile = File(destDir, target.name)
        val size = computeSize(target)
        val moved = if (target.renameTo(destFile)) {
            true
        } else {
            try {
                if (target.isDirectory) {
                    target.copyRecursively(destFile, overwrite = true) && deleteSafe(target)
                } else {
                    target.copyTo(destFile, overwrite = true)
                    target.delete()
                }
            } catch (_: Exception) {
                false
            }
        }
        if (!moved) throw IOException("Failed to move ${target.name} to Recycle Bin")

        val entry = TrashEntry(
            id = id,
            name = target.name,
            originalPath = target.absolutePath,
            trashPath = destFile.absolutePath,
            isDir = destFile.isDirectory,
            sizeBytes = size,
            deletedAtMs = System.currentTimeMillis()
        )
        val updated = listEntries(context).toMutableList().apply { add(0, entry) }
        saveEntries(context, updated)
        return entry
    }

    fun restore(context: Context, entry: TrashEntry): File {
        val src = File(entry.trashPath)
        if (!src.exists()) throw IOException("Item missing from Recycle Bin")
        val orig = File(entry.originalPath)
        orig.parentFile?.mkdirs()
        val dest = if (!orig.exists()) orig else {
            File(orig.parentFile, "restored_${System.currentTimeMillis()}_${orig.name}")
        }
        val ok = if (src.renameTo(dest)) {
            true
        } else {
            if (src.isDirectory) {
                src.copyRecursively(dest, overwrite = true) && deleteSafe(src)
            } else {
                src.copyTo(dest, overwrite = true)
                src.delete()
            }
        }
        if (!ok) throw IOException("Failed to restore ${entry.name}")
        src.parentFile?.delete()
        saveEntries(context, listEntries(context).filterNot { it.id == entry.id })
        return dest
    }

    fun deletePermanently(context: Context, entry: TrashEntry) {
        val src = File(entry.trashPath)
        if (src.exists()) deleteSafe(src)
        src.parentFile?.let { if (it.exists()) deleteSafe(it) }
        saveEntries(context, listEntries(context).filterNot { it.id == entry.id })
    }

    fun emptyBin(context: Context): Int {
        val items = listEntries(context)
        items.forEach { entry ->
            val src = File(entry.trashPath)
            if (src.exists()) deleteSafe(src)
            src.parentFile?.let { if (it.exists()) deleteSafe(it) }
        }
        saveEntries(context, emptyList())
        return items.size
    }

    private fun computeSize(file: File, visited: MutableSet<String> = HashSet()): Long {
        val canon = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
        if (!visited.add(canon)) return 0L
        if (!file.isDirectory) return file.length().coerceAtLeast(0L)
        return file.listFiles()?.sumOf { computeSize(it, visited) } ?: 0L
    }

    private fun deleteSafe(file: File, visited: MutableSet<String> = HashSet()): Boolean {
        val canon = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
        if (!visited.add(canon)) return false
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteSafe(it, visited) }
        }
        return !file.exists() || file.delete()
    }
}
