package com.rustyfiles.android

import com.rustyfiles.android.utils.SmartSearchSuggester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SmartSearchSuggesterTest {

    @Test
    fun scoreMatchRanksExactPrefixSubstringAndFuzzyProperly() {
        val exact = SmartSearchSuggester.scoreMatch("budget.pdf", "budget")
        val prefix = SmartSearchSuggester.scoreMatch("budget_2026.pdf", "budget")
        val wordStart = SmartSearchSuggester.scoreMatch("my_budget_sheet.xlsx", "budget")
        val subseq = SmartSearchSuggester.scoreMatch("resume.pdf", "rsm")
        val typo = SmartSearchSuggester.scoreMatch("Download", "downlod")
        val none = SmartSearchSuggester.scoreMatch("music.mp3", "zzzzzz")

        assertEquals("Exact", exact.second)
        assertTrue(exact.first > prefix.first)
        assertTrue(prefix.first > wordStart.first)
        assertTrue(subseq.first > 0)
        assertEquals("Similar", subseq.second)
        assertTrue(typo.first > 0)
        assertEquals(0, none.first)
    }

    @Test
    fun findSuggestionsFindsFilesAndFoldersIncludingSubfolders() {
        val root = Files.createTempDirectory("rf_smart_search").toFile()
        try {
            val docs = File(root, "Documents").apply { mkdirs() }
            File(docs, "project_report_final.pdf").writeText("hello")
            File(root, "report.txt").writeText("hi")
            val photos = File(root, "PhotoAlbums").apply { mkdirs() }
            File(photos, "family_pic.jpg").writeText("img")

            val rootRows = listOf(
                FileRow("Documents", "", true, 0L, 0L, false),
                FileRow("PhotoAlbums", "", true, 0L, 0L, false),
                FileRow("report.txt", "txt", false, 2L, 0L, false)
            )

            val hits = SmartSearchSuggester.findSuggestions(
                rootPath = root.absolutePath,
                currentPath = root.absolutePath,
                currentRows = rootRows,
                query = "reprot", // intentional typo
                deepSearch = true,
                maxResults = 8
            )
            assertTrue("Expected typo-tolerant matches for 'reprot', got $hits", hits.any { it.name.contains("report") })

            val folderHits = SmartSearchSuggester.findSuggestions(
                rootPath = root.absolutePath,
                currentPath = root.absolutePath,
                currentRows = rootRows,
                query = "phto", // subsequence
                deepSearch = false,
                maxResults = 8
            )
            assertTrue("Expected subsequence match for PhotoAlbums, got $folderHits", folderHits.any { it.name == "PhotoAlbums" && it.isDir })
        } finally {
            root.deleteRecursively()
        }
    }
}
