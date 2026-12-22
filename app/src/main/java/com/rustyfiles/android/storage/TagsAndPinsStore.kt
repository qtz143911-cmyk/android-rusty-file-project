package com.rustyfiles.android.storage

import android.content.Context
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class FileColorTag(val id: String, val label: String, val color: Color) {
    RED("red", "Red", Color(0xFFEF4444)),
    ORANGE("orange", "Orange", Color(0xFFF97316)),
    YELLOW("yellow", "Yellow", Color(0xFFEAB308)),
    GREEN("green", "Green", Color(0xFF22C55E)),
    BLUE("blue", "Blue", Color(0xFF3B82F6)),
    PURPLE("purple", "Purple", Color(0xFFA855F7)),
    GRAY("gray", "Gray", Color(0xFF94A3B8));

    companion object {
        fun fromId(id: String?): FileColorTag? = entries.find { it.id == id }
    }
}

/**
 * Persists color tags assigned to files/folders and user-pinned favorite folders.
 */
object TagsAndPinsStore {
    private const val PREFS = "rustyfiles_tags_pins"
    private const val KEY_TAGS = "file_tags_json"
    private const val KEY_PINS = "pinned_folders_json"

    fun loadTags(context: Context): Map<String, FileColorTag> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TAGS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, FileColorTag>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val path = keys.next()
                FileColorTag.fromId(obj.optString(path))?.let { result[path] = it }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveTag(context: Context, path: String, tag: FileColorTag?): Map<String, FileColorTag> {
        val current = loadTags(context).toMutableMap()
        if (tag == null) current.remove(path) else current[path] = tag
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v.id) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TAGS, obj.toString()).apply()
        return current
    }

    fun loadPins(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PINS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun togglePin(context: Context, path: String): List<String> {
        val current = loadPins(context).toMutableList()
        if (current.contains(path)) current.remove(path) else current.add(path)
        val arr = JSONArray()
        current.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PINS, arr.toString()).apply()
        return current
    }
}
