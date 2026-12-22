package com.rustyfiles.android.storage

import android.content.Context
import org.json.JSONArray

/**
 * Persists user-pinned favorite folders.
 */
object TagsAndPinsStore {
    private const val PREFS = "rustyfiles_tags_pins"
    private const val KEY_PINS = "pinned_folders_json"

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
