package com.rustyfiles.android.utils

import com.rustyfiles.android.FileRow
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

data class SearchSuggestion(
    val name: String,
    val path: String,
    val parentPath: String,
    val parentLabel: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val score: Int,
    val matchKind: String
)

/**
 * Fast, pure-Kotlin smart search & fuzzy suggestion engine for the Browse dropdown.
 * Supports exact, prefix, word-boundary, multi-token, substring, subsequence, and typo-tolerant matches.
 */
object SmartSearchSuggester {

    private const val MAX_VISITED = 2500
    private const val MAX_DEPTH = 4
    private const val TIME_BUDGET_MS = 160L

    fun scoreMatch(name: String, query: String): Pair<Int, String> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return 0 to ""
        val n = name.lowercase(Locale.US)
        val stem = n.substringBeforeLast('.', n)

        if (n == q || stem == q) return 1000 to "Exact"
        if (n.startsWith(q)) return (880 - min(n.length - q.length, 60)) to "Prefix"

        val words = n.split(' ', '_', '-', '.', '(', ')', '[', ']').filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) {
            return (740 - min(n.length, 60)) to "Match"
        }

        val tokens = q.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.size > 1 && tokens.all { n.contains(it) }) {
            return (640 - min(n.length, 60)) to "Match"
        }

        val subIdx = n.indexOf(q)
        if (subIdx >= 0) {
            return (540 - min(subIdx * 2, 80) - min(n.length, 40)) to "Match"
        }

        // Subsequence match (e.g. "rsm" -> "resume.pdf", "phto" -> "photo.jpg")
        if (q.length >= 2) {
            val subScore = subsequenceScore(n, q)
            if (subScore > 0) return subScore to "Similar"
        }

        // Typo tolerance via bounded Levenshtein distance against words or file stem
        if (q.length >= 3) {
            val maxDist = if (q.length >= 6) 2 else 1
            var bestDist = maxDist + 1
            for (candidate in (words + stem)) {
                if (abs(candidate.length - q.length) <= maxDist) {
                    val d = levenshteinBounded(q, candidate, maxDist)
                    if (d < bestDist) bestDist = d
                } else if (candidate.length > q.length + maxDist) {
                    val prefix = candidate.take(q.length)
                    val d = levenshteinBounded(q, prefix, maxDist)
                    if (d < bestDist) bestDist = d
                }
            }
            if (bestDist <= maxDist) {
                return (310 - bestDist * 55) to "Similar"
            }
        }

        return 0 to ""
    }

    private fun subsequenceScore(name: String, query: String): Int {
        var qi = 0
        var firstIdx = -1
        var lastIdx = -1
        for (i in name.indices) {
            if (name[i] == query[qi]) {
                if (firstIdx < 0) firstIdx = i
                lastIdx = i
                qi++
                if (qi == query.length) break
            }
        }
        if (qi < query.length) return 0
        val span = (lastIdx - firstIdx + 1).coerceAtLeast(query.length)
        val density = query.length.toFloat() / span.toFloat()
        if (density < 0.34f && query.length <= 3) return 0
        return (260 + (density * 140).toInt()).coerceAtMost(420)
    }

    private fun levenshteinBounded(a: String, b: String, maxDist: Int): Int {
        if (abs(a.length - b.length) > maxDist) return maxDist + 1
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var rowMin = curr[0]
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
                if (curr[j] < rowMin) rowMin = curr[j]
            }
            if (rowMin > maxDist) return maxDist + 1
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    fun findSuggestions(
        rootPath: String,
        currentPath: String,
        currentRows: List<FileRow>,
        query: String,
        includeHidden: Boolean = false,
        deepSearch: Boolean = false,
        maxResults: Int = 8
    ): List<SearchSuggestion> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        val seenPaths = HashSet<String>()
        val hits = mutableListOf<SearchSuggestion>()

        fun consider(fileName: String, fullPath: String, parentPath: String, isDir: Boolean, size: Long, modMs: Long, isLocal: Boolean) {
            if (!includeHidden && fileName.startsWith(".")) return
            if (!seenPaths.add(fullPath)) return
            val (baseScore, kind) = scoreMatch(fileName, q)
            if (baseScore <= 0) return
            val localBoost = if (isLocal) 25 else 0
            val folderBoost = if (isDir) 15 else 0
            val parentLabel = when {
                parentPath == rootPath -> "Internal"
                parentPath == currentPath -> "Here"
                else -> File(parentPath).name.ifBlank { "Storage" }
            }
            hits.add(
                SearchSuggestion(
                    name = fileName,
                    path = fullPath,
                    parentPath = parentPath,
                    parentLabel = parentLabel,
                    isDir = isDir,
                    sizeBytes = size,
                    modifiedMs = modMs,
                    score = baseScore + localBoost + folderBoost,
                    matchKind = kind
                )
            )
        }

        // 1. Instant pass over currently displayed directory entries
        for (row in currentRows) {
            val path = File(currentPath, row.name).absolutePath
            consider(row.name, path, currentPath, row.isDir, row.size, row.modifiedMs, isLocal = true)
        }

        // 2. Fast bounded BFS across subfolders (rootPath when deepSearch or sparse local hits)
        val deadline = System.currentTimeMillis() + TIME_BUDGET_MS
        var visited = 0
        val queue = ArrayDeque<Pair<File, Int>>()
        val startDir = File(if (deepSearch) rootPath else currentPath)
        if (startDir.exists() && startDir.isDirectory) {
            queue.addLast(startDir to 0)
        }
        // Also seed rootPath if browsing inside a subfolder with few results
        if (!deepSearch && currentPath != rootPath) {
            val rootDir = File(rootPath)
            if (rootDir.exists() && rootDir.isDirectory) queue.addLast(rootDir to 1)
        }

        val maxDepth = if (deepSearch) MAX_DEPTH else 3
        while (queue.isNotEmpty() && visited < MAX_VISITED && System.currentTimeMillis() < deadline) {
            val (dir, depth) = queue.removeFirst()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (visited >= MAX_VISITED || System.currentTimeMillis() >= deadline) break
                val name = child.name
                if (!includeHidden && name.startsWith(".")) continue
                visited++
                val isDir = child.isDirectory
                consider(
                    fileName = name,
                    fullPath = child.absolutePath,
                    parentPath = dir.absolutePath,
                    isDir = isDir,
                    size = if (isDir) 0L else child.length(),
                    modMs = child.lastModified(),
                    isLocal = dir.absolutePath == currentPath
                )
                if (isDir && depth < maxDepth) {
                    // Skip noisy Android/data & cache trees during live suggestions
                    if (name != "Android" && name != ".thumbnails") {
                        queue.addLast(child to (depth + 1))
                    }
                }
            }
        }

        return hits
            .sortedWith(
                compareByDescending<SearchSuggestion> { it.score }
                    .thenByDescending { it.isDir }
                    .thenBy { it.name.length }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
            .take(maxResults)
    }
}
