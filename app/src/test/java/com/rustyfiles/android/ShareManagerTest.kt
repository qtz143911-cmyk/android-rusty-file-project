package com.rustyfiles.android

import com.rustyfiles.android.utils.ShareManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

class ShareManagerTest {

    @Test
    fun collectFilesRecursivelyHandlesNestedFoldersAndDeduplicates() {
        val root = Files.createTempDirectory("rf_share_test").toFile()
        try {
            val subA = File(root, "FolderA").apply { mkdirs() }
            val subB = File(subA, "SubFolderB").apply { mkdirs() }
            val f1 = File(subA, "photo1.jpg").apply { writeText("img1") }
            val f2 = File(subB, "photo2.jpg").apply { writeText("img2") }
            val f3 = File(root, "doc.pdf").apply { writeText("pdf") }

            // Pass both parent folder and a nested child to verify deduplication
            val result = ShareManager.collectFilesRecursively(listOf(subA, f2, f3))
            assertEquals(2, result.folderCount) // FolderA + SubFolderB
            assertEquals(3, result.files.size)
            assertTrue(result.files.any { it.canonicalPath == f1.canonicalPath })
            assertTrue(result.files.any { it.canonicalPath == f2.canonicalPath })
            assertTrue(result.files.any { it.canonicalPath == f3.canonicalPath })
            assertEquals(f1.length() + f2.length() + f3.length(), result.totalBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun resolveCommonMimeTypeGroupsProperly() {
        assertEquals("image/jpeg", ShareManager.resolveCommonMimeType(listOf(File("a.jpg"))))
        assertEquals("image/*", ShareManager.resolveCommonMimeType(listOf(File("a.jpg"), File("b.png"))))
        assertEquals("video/*", ShareManager.resolveCommonMimeType(listOf(File("a.mp4"), File("b.mkv"))))
        assertEquals("*/*", ShareManager.resolveCommonMimeType(listOf(File("a.jpg"), File("b.pdf"))))
    }

    @Test
    fun createShareZipPreservesNestedFolderHierarchy() {
        val root = Files.createTempDirectory("rf_zip_src").toFile()
        val cache = Files.createTempDirectory("rf_zip_cache").toFile()
        try {
            val album = File(root, "Trip").apply { mkdirs() }
            val day1 = File(album, "Day1").apply { mkdirs() }
            File(day1, "beach.jpg").writeText("beach-bytes")
            File(album, "notes.txt").writeText("trip-notes")

            val zip = ShareManager.createShareZip(cache, listOf(album), ShareManager.buildZipName(listOf(album)))
            assertTrue(zip.exists() && zip.length() > 0L)

            ZipFile(zip).use { zf ->
                val names = zf.entries().toList().map { it.name }
                assertTrue("Expected nested file entry, got: $names", "Trip/Day1/beach.jpg" in names)
                assertTrue("Expected top file entry, got: $names", "Trip/notes.txt" in names)
            }
        } finally {
            root.deleteRecursively()
            cache.deleteRecursively()
        }
    }
}
