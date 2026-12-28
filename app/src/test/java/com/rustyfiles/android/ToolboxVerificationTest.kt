package com.rustyfiles.android

import com.rustyfiles.android.toolbox.AnimatedGifEncoder
import com.rustyfiles.android.toolbox.EnhancePreset
import com.rustyfiles.android.toolbox.GifFrame
import com.rustyfiles.android.toolbox.PdfBookmark
import com.rustyfiles.android.toolbox.PdfTextAndBookmarks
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.DeflaterOutputStream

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

    @Test
    fun allSevenRequestedPluginsAreReadyAndNoEngineRequiredRemain() {
        val requiredIds = listOf(
            "pdf_bookmarks",
            "pdf_to_text",
            "photos_to_gif",
            "code_read_photo",
            "vid_burn_subs",
            "vid_slideshow",
            "aud_add_music"
        )
        requiredIds.forEach { id ->
            val tool = ToolboxCatalog.allTools.firstOrNull { it.id == id }
            assertTrue("Missing tool $id", tool != null)
            assertEquals("Tool $id should be READY", ToolStatus.READY, tool!!.status)
        }
        val unimplemented = ToolboxCatalog.allTools.filter { it.status == ToolStatus.ENGINE_REQUIRED }
        assertTrue("Unexpected ENGINE_REQUIRED tools: ${unimplemented.map { it.id }}", unimplemented.isEmpty())
    }

    @Test
    fun pdfTextExtractorHandlesUncompressedAndFlateStreams() {
        val contentUncompressed = "BT /F1 12 Tf 72 720 Td (Hello \\(PDF\\) World) Tj 0 -18 Td [(Line) -200 (Two)] TJ ET"
        val contentFlate = "BT /F1 12 Tf 72 680 Td (Compressed Stream Text) Tj ET"
        val deflated = ByteArrayOutputStream().also { baos ->
            DeflaterOutputStream(baos).use { it.write(contentFlate.toByteArray(Charsets.ISO_8859_1)) }
        }.toByteArray()

        val pdfBytes = buildSyntheticPdf(listOf(contentUncompressed.toByteArray(Charsets.ISO_8859_1) to false, deflated to true))
        val text = PdfTextAndBookmarks.extractPdfText(pdfBytes)
        assertTrue("Expected literal text, got: $text", text.contains("Hello (PDF) World"))
        assertTrue("Expected TJ kerning space, got: $text", text.contains("Line Two"))
        assertTrue("Expected FlateDecode text, got: $text", text.contains("Compressed Stream Text"))
    }

    @Test
    fun pdfBookmarksRoundTripAndClear() {
        val raw = buildSyntheticPdf(listOf("BT (Page1) Tj ET".toByteArray(Charsets.ISO_8859_1) to false))
        val parsed = PdfTextAndBookmarks.parseBookmarkSpec("Intro:1\nChapter 1:1\nNote:2")
        assertEquals(3, parsed.size)
        assertEquals(PdfBookmark("Intro", 1), parsed[0])
        assertEquals(PdfBookmark("Chapter 1", 1), parsed[1])

        val withBookmarks = PdfTextAndBookmarks.writePdfBookmarksBytes(raw, parsed)
        val readBack = PdfTextAndBookmarks.readPdfBookmarks(withBookmarks)
        assertEquals(3, readBack.size)
        assertEquals("Intro", readBack[0].title)
        assertEquals("Chapter 1", readBack[1].title)

        val cleared = PdfTextAndBookmarks.writePdfBookmarksBytes(withBookmarks, emptyList())
        assertTrue(PdfTextAndBookmarks.readPdfBookmarks(cleared).isEmpty())
    }

    @Test
    fun animatedGifEncoderWritesValidGif89aMultiFrame() {
        val red = IntArray(16 * 16) { 0xFFFF0000.toInt() }
        val blue = IntArray(16 * 16) { 0xFF0044FF.toInt() }
        val out = ByteArrayOutputStream()
        AnimatedGifEncoder.encodeFrames(
            listOf(GifFrame(16, 16, red, 300), GifFrame(16, 16, blue, 500)),
            out,
            loop = true
        )
        val bytes = out.toByteArray()
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertTrue(String(bytes, Charsets.ISO_8859_1).contains("NETSCAPE2.0"))
        assertEquals(0x3B.toByte(), bytes.last())
        assertTrue(bytes.size > 800)
    }

    @Test
    fun ffmpegBuildersForSubtitlesSlideshowAndAudioMix() {
        val subArgs = ToolboxFfmpegEngine.buildBurnSubtitlesArgs(
            "/in/my clip.mp4",
            "/out/my clip_sub.mp4",
            subtitlePath = "/in/sub's:1.srt"
        )
        val subVf = subArgs[subArgs.indexOf("-vf") + 1]
        assertTrue(subVf.startsWith("subtitles='"))
        assertTrue(subVf.contains("\\:"))

        val capArgs = ToolboxFfmpegEngine.buildBurnSubtitlesArgs(
            "/in/clip.mp4",
            "/out/clip_cap.mp4",
            captionText = "AS Explorer: 100%"
        )
        assertTrue(capArgs[capArgs.indexOf("-vf") + 1].startsWith("drawtext="))

        val slideArgs = ToolboxFfmpegEngine.buildSlideshowArgs("/tmp/list.txt", "/out/slide.mp4")
        assertTrue(slideArgs.contains("concat"))
        assertTrue(slideArgs.contains("libx264"))
        assertTrue(slideArgs.contains("yuv420p"))

        val mixArgs = ToolboxFfmpegEngine.buildMixAudioArgs("/in/voice.m4a", "/in/bgm.mp3", "/out/mix.m4a", 0.35f)
        val fc = mixArgs[mixArgs.indexOf("-filter_complex") + 1]
        assertTrue(fc.contains("volume=0.35"))
        assertTrue(fc.contains("amix=inputs=2:duration=first"))
        assertTrue(mixArgs.contains("-stream_loop"))
    }

    private fun buildSyntheticPdf(streams: List<Pair<ByteArray, Boolean>>): ByteArray {
        val out = ByteArrayOutputStream()
        val offsets = mutableListOf<Int>()
        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.ISO_8859_1))

        writeAscii("%PDF-1.4\n")
        // 1: Catalog, 2: Pages, 3: Page, 4..: Content streams
        val streamIds = streams.indices.map { 4 + it }
        offsets.add(out.size())
        writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        offsets.add(out.size())
        writeAscii("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")
        offsets.add(out.size())
        val contentRef = if (streamIds.size == 1) "${streamIds[0]} 0 R" else "[${streamIds.joinToString(" ") { "$it 0 R" }}]"
        writeAscii("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents $contentRef >>\nendobj\n")

        streams.forEachIndexed { idx, (data, isFlate) ->
            offsets.add(out.size())
            val filter = if (isFlate) "/Filter /FlateDecode " else ""
            writeAscii("${4 + idx} 0 obj\n<< ${filter}/Length ${data.size} >>\nstream\n")
            out.write(data)
            writeAscii("\nendstream\nendobj\n")
        }

        val xrefStart = out.size()
        val size = offsets.size + 1
        writeAscii("xref\n0 $size\n0000000000 65535 f \n")
        offsets.forEach { off ->
            writeAscii(String.format(java.util.Locale.US, "%010d 00000 n \n", off))
        }
        writeAscii("trailer\n<< /Size $size /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        return out.toByteArray()
    }
}
