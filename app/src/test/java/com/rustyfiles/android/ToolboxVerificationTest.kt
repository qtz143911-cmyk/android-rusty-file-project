package com.rustyfiles.android

import com.rustyfiles.android.toolbox.EnhancePreset
import com.rustyfiles.android.toolbox.ToolCategory
import com.rustyfiles.android.toolbox.ToolStatus
import com.rustyfiles.android.toolbox.ToolWeight
import com.rustyfiles.android.toolbox.ToolboxCatalog
import com.rustyfiles.android.toolbox.ToolboxEngine
import com.rustyfiles.android.toolbox.ToolboxFfmpegEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ToolboxVerificationTest {

    @Test
    fun catalogMatchesExactCountsFromScreenshots() {
        assertEquals(75, ToolboxCatalog.allTools.size)
        assertEquals(21, ToolboxCatalog.countByCategory(ToolCategory.PDF))
        assertEquals(23, ToolboxCatalog.countByCategory(ToolCategory.VIDEO))
        assertEquals(10, ToolboxCatalog.countByCategory(ToolCategory.AUDIO))
        assertEquals(6, ToolboxCatalog.countByCategory(ToolCategory.PHOTOS))
        assertEquals(7, ToolboxCatalog.countByCategory(ToolCategory.TO_PDF))
        assertEquals(3, ToolboxCatalog.countByCategory(ToolCategory.PRIVACY))
        assertEquals(2, ToolboxCatalog.countByCategory(ToolCategory.CODES))
        assertEquals(3, ToolboxCatalog.countByCategory(ToolCategory.DEVELOPER))
    }

    @Test
    fun allToolIdsAreUniqueAndWeighted() {
        val ids = ToolboxCatalog.allTools.map { it.id }
        assertEquals("Duplicate tool IDs found", ids.size, ids.toSet().size)
        assertTrue(ToolboxCatalog.allTools.any { it.weight == ToolWeight.LIGHT })
        assertTrue(ToolboxCatalog.allTools.any { it.weight == ToolWeight.MEDIUM })
        assertTrue(ToolboxCatalog.allTools.any { it.weight == ToolWeight.HEAVY })
        assertTrue(ToolboxCatalog.allTools.count { it.status == ToolStatus.READY } >= 40)
    }

    @Test
    fun startWithFileMatchesExpectedExtensions() {
        val pdfTools = ToolboxCatalog.toolsForFile(File("sample.pdf")).map { it.id }
        assertTrue("pdf_compress" in pdfTools)
        assertTrue("pdf_merge" in pdfTools)
        assertTrue("priv_lock" in pdfTools)

        val imgTools = ToolboxCatalog.toolsForFile(File("photo.jpg")).map { it.id }
        assertTrue("pho_enlarge" in imgTools)
        assertTrue("pho_ico" in imgTools)
        assertTrue("photos_to_pdf" in imgTools)

        val lockTools = ToolboxCatalog.toolsForFile(File("secret.rflock")).map { it.id }
        assertTrue("priv_unlock" in lockTools)
        assertTrue("pdf_remove_password" in lockTools)
    }

    @Test
    fun aes256EncryptDecryptRoundTripWorksAndRejectsWrongPassword() {
        val dir = java.nio.file.Files.createTempDirectory("rf_toolbox_aes").toFile()
        try {
            val plain = File(dir, "secret.txt").apply { writeText("RustyFiles AES-256 verification payload!") }
            val locked = File(dir, "secret.txt.rflock")
            val unlocked = File(dir, "secret_out.txt")

            ToolboxEngine.encryptFileAesGcm(plain, locked, "StrongPass123")
            assertTrue(locked.exists() && locked.length() > plain.length())

            ToolboxEngine.decryptFileAesGcm(locked, unlocked, "StrongPass123")
            assertEquals(plain.readText(), unlocked.readText())

            try {
                ToolboxEngine.decryptFileAesGcm(locked, File(dir, "bad.txt"), "WrongPass")
                fail("Expected decryption failure with wrong password")
            } catch (_: Exception) {
                // Expected AEADBadTagException
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun buildIcoBytesCreatesValidIcoHeader() {
        val fakePng1 = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
        val fakePng2 = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)
        val ico = ToolboxEngine.buildIcoBytes(listOf(16 to fakePng1, 256 to fakePng2))

        val buf = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, buf.short.toInt()) // reserved
        assertEquals(1, buf.short.toInt()) // type = ICO
        assertEquals(2, buf.short.toInt()) // 2 images
        assertEquals(16, buf.get().toInt() and 0xFF)
        assertEquals(16, buf.get().toInt() and 0xFF)
        assertEquals(6 + 32 + fakePng1.size + fakePng2.size, ico.size)
        assertArrayEquals(fakePng1, ico.copyOfRange(6 + 32, 6 + 32 + fakePng1.size))
    }

    @Test
    fun hexDumpFormatsOffsetsAndAscii() {
        val tmp = File.createTempFile("rf_hex", ".bin")
        try {
            tmp.writeBytes("Hello!".toByteArray(Charsets.US_ASCII))
            val dump = ToolboxEngine.formatHexDump(tmp, 64)
            assertTrue(dump.startsWith("0000  48 65 6C 6C 6F 21"))
            assertTrue(dump.contains("Hello!"))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun wrapTextPreservesAllContent() {
        val lines = ToolboxEngine.wrapText("abcdefghijklmnopqrstuvwxyz", 10)
        assertEquals(listOf("abcdefghij", "klmnopqrst", "uvwxyz"), lines)
    }

    @Test
    fun compressPhotoTargetSizeParsingAndFormatting() {
        val imgTools = ToolboxCatalog.toolsForFile(File("vacation.jpg")).map { it.id }
        assertTrue("pho_compress" in imgTools)

        assertEquals(200L * 1024L, ToolboxEngine.parseTargetSizeBytes("200KB"))
        assertEquals(200L * 1024L, ToolboxEngine.parseTargetSizeBytes("200"))
        assertEquals(512L * 1024L, ToolboxEngine.parseTargetSizeBytes("0.5 MB"))
        assertEquals(2L * 1024L * 1024L, ToolboxEngine.parseTargetSizeBytes("2MB"))
        assertEquals(5L * 1024L, ToolboxEngine.parseTargetSizeBytes("1KB")) // clamped min

        assertEquals("200.0 KB", ToolboxEngine.formatBytesReadable(200L * 1024L))
        assertEquals("1.50 MB", ToolboxEngine.formatBytesReadable((1.5 * 1024 * 1024).toLong()))
        assertEquals("512 B", ToolboxEngine.formatBytesReadable(512L))
    }

    @Test
    fun ffmpegEnhanceAndConvertCommandBuilders() {
        val vidTools = ToolboxCatalog.toolsForFile(File("clip.mp4")).map { it.id }
        assertTrue("vid_enhance" in vidTools)
        assertTrue("vid_convert" in vidTools)

        val enhanceTool = ToolboxCatalog.allTools.first { it.id == "vid_enhance" }
        assertEquals(ToolStatus.READY, enhanceTool.status)

        assertEquals(EnhancePreset.FHD_1080P, EnhancePreset.fromParam("1080p"))
        assertEquals(EnhancePreset.QHD_2K, EnhancePreset.fromParam("2k,denoise"))
        assertEquals(EnhancePreset.UHD_4K, EnhancePreset.fromParam("4K"))

        val args4k = ToolboxFfmpegEngine.buildEnhanceVideoArgs(
            "/in/my video.mp4",
            "/out/my video_4K.mp4",
            EnhancePreset.UHD_4K,
            sharpen = true,
            denoise = true
        )
        assertTrue(args4k.contains("libx264"))
        assertTrue(args4k.contains("17"))
        val vf = args4k[args4k.indexOf("-vf") + 1]
        assertTrue(vf.contains("hqdn3d"))
        assertTrue(vf.contains("2160"))
        assertTrue(vf.contains("lanczos"))
        assertTrue(vf.contains("unsharp"))

        val argsWebm = ToolboxFfmpegEngine.buildConvertVideoArgs("/in/a.mp4", "/out/a.webm", "webm")
        assertTrue(argsWebm.contains("libvpx-vp9"))
        assertTrue(argsWebm.contains("libopus"))

        val argsMp3 = ToolboxFfmpegEngine.buildAudioConvertArgs("/in/a.m4a", "/out/a.mp3", "mp3")
        assertTrue(argsMp3.contains("libmp3lame"))
    }
}
