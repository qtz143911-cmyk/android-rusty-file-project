package com.rustyfiles.android.toolbox

import android.app.ActivityManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.FaceDetector
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.Locale
import java.util.zip.ZipFile
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ceil
import kotlin.math.sqrt

data class ToolRunResult(
    val success: Boolean,
    val message: String,
    val outputFile: File? = null,
    val textReport: String? = null
)

/**
 * Pure Android SDK / Java stdlib execution engine for Toolbox operations.
 * Saves generated output files into Downloads/RustyFiles_Tools/.
 */
object ToolboxEngine {
    private val MAGIC = "RFLK".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val PBKDF2_ITERS = 100_000

    fun outputDir(): File {
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            ?: File("/storage/emulated/0/Download")
        return File(base, "RustyFiles_Tools").apply { mkdirs() }
    }

    private fun uniqueOut(name: String): File {
        val dir = outputDir()
        val f = File(dir, name)
        if (!f.exists()) return f
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (i < 1000) {
            val c = File(dir, "$stem ($i)$ext")
            if (!c.exists()) return c
            i++
        }
        return f
    }

    fun execute(
        context: Context,
        tool: ToolboxItem,
        inputFiles: List<File>,
        password: String = "",
        paramText: String = ""
    ): ToolRunResult {
        return try {
            val first = inputFiles.firstOrNull()
            when (tool.id) {
                // Developer
                "dev_device_info" -> ToolRunResult(true, "Device info ready", textReport = getDeviceInfo(context))
                "dev_hex_viewer" -> {
                    val f = first ?: return ToolRunResult(false, "Select a file first")
                    ToolRunResult(true, "Showing first 2 KB of ${f.name}", textReport = formatHexDump(f, 2048))
                }
                "dev_db_viewer" -> {
                    val f = first ?: return ToolRunResult(false, "Select a SQLite database file")
                    ToolRunResult(true, "Inspected ${f.name}", textReport = inspectSqliteDatabase(f))
                }

                // Privacy & PDF Lock/Unlock (AES-256-GCM)
                "priv_lock", "pdf_add_password" -> {
                    val f = first ?: return ToolRunResult(false, "Select a file to lock")
                    if (password.length < 4) return ToolRunResult(false, "Password must be at least 4 characters")
                    val out = uniqueOut("${f.name}.rflock")
                    encryptFileAesGcm(f, out, password)
                    ToolRunResult(true, "Encrypted with AES-256-GCM: ${out.name}", outputFile = out)
                }
                "priv_unlock", "pdf_remove_password" -> {
                    val f = first ?: return ToolRunResult(false, "Select a .rflock file to unlock")
                    if (password.isEmpty()) return ToolRunResult(false, "Enter the password")
                    val outName = f.name.removeSuffix(".rflock").ifBlank { "${f.name}.unlocked" }
                    val out = uniqueOut(outName)
                    decryptFileAesGcm(f, out, password)
                    ToolRunResult(true, "Decrypted successfully: ${out.name}", outputFile = out)
                }

                // Photos
                "pho_compress" -> {
                    val f = first ?: return ToolRunResult(false, "Select a photo")
                    val targetBytes = parseTargetSizeBytes(paramText)
                    val (out, report) = compressPhotoToTarget(f, targetBytes)
                    ToolRunResult(
                        true,
                        "Compressed: ${formatBytesReadable(f.length())} → ${formatBytesReadable(out.length())}",
                        outputFile = out,
                        textReport = report
                    )
                }
                "pho_enlarge" -> {
                    val f = first ?: return ToolRunResult(false, "Select a photo")
                    val out = enlargePhoto(f, 2f)
                    ToolRunResult(true, "Upscaled 2×: ${out.name}", outputFile = out)
                }
                "pho_blur_faces" -> {
                    val f = first ?: return ToolRunResult(false, "Select a photo")
                    val (out, count) = blurFaces(f)
                    ToolRunResult(true, "Blurred $count detected face(s): ${out.name}", outputFile = out)
                }
                "pho_contact_sheet" -> {
                    if (inputFiles.isEmpty()) return ToolRunResult(false, "Select 1 or more photos")
                    val out = contactSheet(inputFiles)
                    ToolRunResult(true, "Created contact sheet (${inputFiles.size} photos): ${out.name}", outputFile = out)
                }
                "pho_ico" -> {
                    val f = first ?: return ToolRunResult(false, "Select a photo")
                    val out = makeIconIco(f)
                    ToolRunResult(true, "Created multi-size .ico: ${out.name}", outputFile = out)
                }
                "pho_remove_loc", "priv_remove_loc" -> {
                    val f = first ?: return ToolRunResult(false, "Select a photo")
                    val out = stripLocationMetadata(f)
                    ToolRunResult(true, "Location & EXIF metadata removed: ${out.name}", outputFile = out)
                }

                // To PDF
                "to_pdf_text" -> {
                    val f = first ?: return ToolRunResult(false, "Select a text file")
                    val out = textToPdf(f.readText(Charsets.UTF_8), "${f.nameWithoutExtension}.pdf")
                    ToolRunResult(true, "Converted text to PDF: ${out.name}", outputFile = out)
                }
                "to_pdf_md" -> {
                    val f = first ?: return ToolRunResult(false, "Select a Markdown file")
                    val out = markdownToPdf(f.readText(Charsets.UTF_8), "${f.nameWithoutExtension}.pdf")
                    ToolRunResult(true, "Converted Markdown to PDF: ${out.name}", outputFile = out)
                }
                "to_pdf_html" -> {
                    val f = first ?: return ToolRunResult(false, "Select an HTML file")
                    val stripped = stripHtml(f.readText(Charsets.UTF_8))
                    val out = textToPdf(stripped, "${f.nameWithoutExtension}.pdf")
                    ToolRunResult(true, "Converted HTML to PDF: ${out.name}", outputFile = out)
                }
                "to_pdf_word", "to_pdf_excel", "to_pdf_ppt", "to_pdf_epub" -> {
                    val f = first ?: return ToolRunResult(false, "Select a document file")
                    val extracted = extractZipXmlText(f)
                    if (extracted.isBlank()) return ToolRunResult(false, "No readable XML text found inside ${f.name}")
                    val out = textToPdf(extracted, "${f.nameWithoutExtension}.pdf")
                    ToolRunResult(true, "Converted ${f.extension.uppercase()} to PDF: ${out.name}", outputFile = out)
                }

                // PDF operations (PdfRenderer + PdfDocument)
                "photos_to_pdf" -> {
                    if (inputFiles.isEmpty()) return ToolRunResult(false, "Select 1 or more photos")
                    val out = photosToPdf(inputFiles)
                    ToolRunResult(true, "Combined ${inputFiles.size} photo(s) into ${out.name}", outputFile = out)
                }
                "pdf_details", "pdf_organize" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    ToolRunResult(true, "Inspected ${f.name}", textReport = inspectPdf(f))
                }
                "pdf_to_pictures" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val count = exportPdfPagesAsImages(f, Bitmap.CompressFormat.PNG, "png")
                    ToolRunResult(true, "Exported $count page(s) as PNG to Downloads/RustyFiles_Tools")
                }
                "pdf_save_pics" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val count = exportPdfPagesAsImages(f, Bitmap.CompressFormat.JPEG, "jpg")
                    ToolRunResult(true, "Saved $count page(s) as JPG to Downloads/RustyFiles_Tools")
                }
                "pdf_compress" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val out = rewritePdf(f, suffix = "compressed", jpegQuality = 52)
                    val pct = if (f.length() > 0L) ((1f - out.length().toFloat() / f.length()) * 100f).toInt() else 0
                    ToolRunResult(true, "Compressed ${out.name} (${pct.coerceAtLeast(0)}% smaller)", outputFile = out)
                }
                "pdf_bw" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val out = rewritePdf(f, suffix = "bw", grayscale = true)
                    ToolRunResult(true, "Converted to B&W: ${out.name}", outputFile = out)
                }
                "pdf_cleanup" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val out = rewritePdf(f, suffix = "clean", contrastBoost = true)
                    ToolRunResult(true, "Cleaned up scan: ${out.name}", outputFile = out)
                }
                "pdf_rotate" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val deg = paramText.toFloatOrNull() ?: 90f
                    val out = rewritePdf(f, suffix = "rotated_${deg.toInt()}", rotateDeg = deg)
                    ToolRunResult(true, "Rotated pages ${deg.toInt()}°: ${out.name}", outputFile = out)
                }
                "pdf_reverse" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val out = rewritePdf(f, suffix = "reversed", reverse = true)
                    ToolRunResult(true, "Reversed page order: ${out.name}", outputFile = out)
                }
                "pdf_crop" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val pct = (paramText.toFloatOrNull() ?: 10f).coerceIn(2f, 30f) / 100f
                    val out = rewritePdf(f, suffix = "cropped", cropFraction = pct)
                    ToolRunResult(true, "Cropped margins (${(pct * 100).toInt()}%): ${out.name}", outputFile = out)
                }
                "pdf_nup" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val out = pagesPerSheetPdf(f, 2)
                    ToolRunResult(true, "Created 2-up sheet PDF: ${out.name}", outputFile = out)
                }
                "pdf_split" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val count = splitPdfIntoSinglePages(f)
                    ToolRunResult(true, "Split into $count PDF page file(s) in Downloads/RustyFiles_Tools")
                }
                "pdf_extract_pages" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val pages = parsePageSelection(paramText)
                    val out = rewritePdf(f, suffix = "extracted", includePages = pages.ifEmpty { setOf(1) })
                    ToolRunResult(true, "Extracted page(s): ${out.name}", outputFile = out)
                }
                "pdf_delete_pages" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val pages = parsePageSelection(paramText)
                    val out = rewritePdf(f, suffix = "trimmed", excludePages = pages.ifEmpty { setOf(1) })
                    ToolRunResult(true, "Removed page(s): ${out.name}", outputFile = out)
                }
                "pdf_merge" -> {
                    if (inputFiles.size < 2) return ToolRunResult(false, "Select at least 2 PDF files")
                    val out = mergePdfs(inputFiles, interleave = false)
                    ToolRunResult(true, "Merged ${inputFiles.size} PDFs: ${out.name}", outputFile = out)
                }
                "pdf_mix_scans" -> {
                    if (inputFiles.size < 2) return ToolRunResult(false, "Select front & back scan PDFs")
                    val out = mergePdfs(inputFiles.take(2), interleave = true)
                    ToolRunResult(true, "Interleaved front & back scans: ${out.name}", outputFile = out)
                }
                "pdf_to_text" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val extracted = PdfTextAndBookmarks.extractPdfText(f)
                    val out = uniqueOut("${f.nameWithoutExtension}.txt")
                    out.writeText(extracted, Charsets.UTF_8)
                    val preview = if (extracted.length > 900) extracted.take(900) + "\n..." else extracted
                    ToolRunResult(
                        true,
                        "Extracted text (${extracted.length} chars) to ${out.name}",
                        outputFile = out,
                        textReport = preview
                    )
                }
                "pdf_bookmarks" -> {
                    val f = first ?: return ToolRunResult(false, "Select a PDF")
                    val existing = runCatching { PdfTextAndBookmarks.readPdfBookmarks(f) }.getOrDefault(emptyList())
                    val trimmed = paramText.trim()
                    if (trimmed.isEmpty()) {
                        val report = if (existing.isEmpty()) {
                            "No bookmarks found in ${f.name}.\n\nEnter entries like:\nIntro:1\nChapter 1:2\nSummary:4\n(or type 'clear' to remove all bookmarks)"
                        } else {
                            "Current bookmarks (${existing.size}):\n" +
                                existing.joinToString("\n") { "• ${it.title}  →  Page ${it.pageNumber}" }
                        }
                        ToolRunResult(true, "Found ${existing.size} bookmark(s)", textReport = report)
                    } else {
                        val parsed = PdfTextAndBookmarks.parseBookmarkSpec(trimmed)
                        val out = uniqueOut("${f.nameWithoutExtension}_bookmarked.pdf")
                        val count = PdfTextAndBookmarks.writePdfBookmarks(f, out, parsed)
                        val report = if (count == 0) {
                            "Cleared all PDF outline bookmarks."
                        } else {
                            "Saved $count bookmark(s):\n" +
                                parsed.joinToString("\n") { "• ${it.title}  →  Page ${it.pageNumber}" }
                        }
                        ToolRunResult(true, if (count == 0) "Bookmarks cleared: ${out.name}" else "Updated $count bookmark(s): ${out.name}", outputFile = out, textReport = report)
                    }
                }
                "photos_to_gif" -> {
                    if (inputFiles.isEmpty()) return ToolRunResult(false, "Select 1 or more photos")
                    val rawDelay = paramText.trim().lowercase(Locale.US)
                    val delayMs = when {
                        rawDelay.endsWith("ms") -> rawDelay.removeSuffix("ms").trim().toIntOrNull()
                        rawDelay.endsWith("s") -> rawDelay.removeSuffix("s").trim().toFloatOrNull()?.times(1000f)?.toInt()
                        else -> rawDelay.toIntOrNull()
                    }?.coerceIn(50, 10_000) ?: 500
                    val out = uniqueOut("${inputFiles.first().nameWithoutExtension}_anim.gif")
                    val frameCount = AnimatedGifEncoder.encodePhotosToGif(inputFiles, out, delayMs)
                    ToolRunResult(
                        true,
                        "Created animated GIF ($frameCount frames, ${delayMs}ms/frame): ${out.name}",
                        outputFile = out,
                        textReport = "Frames: $frameCount\nDelay: ${delayMs} ms\nSize: ${formatBytesReadable(out.length())}\nSaved to: Downloads/RustyFiles_Tools/${out.name}"
                    )
                }

                // Video / Audio
                "aud_details" -> {
                    val f = first ?: return ToolRunResult(false, "Select an audio file")
                    ToolRunResult(true, "Loaded details for ${f.name}", textReport = getMediaDetails(f))
                }
                "vid_to_pics" -> {
                    val f = first ?: return ToolRunResult(false, "Select a video file")
                    val count = extractVideoFrames(f, 6)
                    ToolRunResult(true, "Saved $count frame(s) to Downloads/RustyFiles_Tools")
                }
                "vid_mute" -> {
                    val f = first ?: return ToolRunResult(false, "Select a video file")
                    val out = remuxTrack(f, keepVideo = true, keepAudio = false, suffix = "muted", outExt = "mp4")
                    ToolRunResult(true, "Removed sound: ${out.name}", outputFile = out)
                }
                "vid_to_audio" -> {
                    val f = first ?: return ToolRunResult(false, "Select a video file")
                    val out = remuxTrack(f, keepVideo = false, keepAudio = true, suffix = "audio", outExt = "m4a")
                    ToolRunResult(true, "Extracted audio: ${out.name}", outputFile = out)
                }
                "vid_trim", "aud_trim" -> {
                    val f = first ?: return ToolRunResult(false, "Select a media file")
                    val parts = paramText.split("-", ",").mapNotNull { it.trim().toLongOrNull() }
                    val startMs = (parts.getOrNull(0) ?: 0L) * 1000L
                    val endMs = (parts.getOrNull(1) ?: 30L) * 1000L
                    val isAudio = tool.id.startsWith("aud_")
                    val out = remuxTrack(
                        f, keepVideo = !isAudio, keepAudio = true,
                        suffix = "trimmed", outExt = if (isAudio) "m4a" else "mp4",
                        startUs = startMs * 1000L, endUs = endMs * 1000L
                    )
                    ToolRunResult(true, "Trimmed clip: ${out.name}", outputFile = out)
                }
                "vid_ringtone", "aud_ringtone" -> {
                    val f = first ?: return ToolRunResult(false, "Select a media file")
                    val out = remuxTrack(
                        f, keepVideo = false, keepAudio = true,
                        suffix = "ringtone", outExt = "m4a",
                        startUs = 0L, endUs = 30_000_000L
                    )
                    ToolRunResult(true, "Created 30s ringtone: ${out.name}", outputFile = out)
                }
                "vid_split", "aud_split" -> {
                    val f = first ?: return ToolRunResult(false, "Select a media file")
                    val durUs = getMediaDurationUs(f)
                    if (durUs <= 0L) return ToolRunResult(false, "Could not read duration")
                    val mid = durUs / 2L
                    val isAudio = tool.id.startsWith("aud_")
                    val ext = if (isAudio) "m4a" else "mp4"
                    val part1 = remuxTrack(f, keepVideo = !isAudio, keepAudio = true, suffix = "part1", outExt = ext, startUs = 0L, endUs = mid)
                    remuxTrack(f, keepVideo = !isAudio, keepAudio = true, suffix = "part2", outExt = ext, startUs = mid, endUs = durUs)
                    ToolRunResult(true, "Split into 2 clips in Downloads/RustyFiles_Tools", outputFile = part1)
                }
                "vid_rotate" -> {
                    val f = first ?: return ToolRunResult(false, "Select a video file")
                    val deg = (paramText.toIntOrNull() ?: 90).let { if (it in listOf(0, 90, 180, 270)) it else 90 }
                    val out = remuxTrack(f, keepVideo = true, keepAudio = true, suffix = "rot$deg", outExt = "mp4", orientationHint = deg)
                    ToolRunResult(true, "Updated rotation hint to ${deg}°: ${out.name}", outputFile = out)
                }

                "vid_enhance",
                "vid_compress", "vid_convert", "vid_volume", "vid_denoise",
                "vid_speed", "vid_resize_rotate", "vid_crop", "vid_fit_frame",
                "vid_add_music", "vid_burn_subs", "vid_logo", "vid_join",
                "vid_slideshow", "vid_to_gif",
                "aud_convert", "aud_volume", "aud_denoise", "aud_speed",
                "aud_add_music", "aud_join" -> {
                    ToolboxFfmpegEngine.executeTool(tool, inputFiles, paramText, ::uniqueOut)
                }

                else -> ToolRunResult(
                    false,
                    tool.engineNote.ifBlank { "This tool requires an external native media/PDF plugin." }
                )
            }
        } catch (e: Exception) {
            ToolRunResult(false, e.message ?: "Operation failed")
        }
    }

    // ===================== AES-256-GCM Encryption / Decryption =====================
    fun encryptFileAesGcm(input: File, output: File, password: String) {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plain = input.readBytes()
        val encrypted = cipher.doFinal(plain)

        FileOutputStream(output).use { fos ->
            fos.write(MAGIC)
            fos.write(salt)
            fos.write(iv)
            fos.write(encrypted)
        }
    }

    fun decryptFileAesGcm(input: File, output: File, password: String) {
        val all = input.readBytes()
        val headerSize = MAGIC.size + SALT_LEN + IV_LEN
        require(all.size > headerSize) { "Invalid encrypted file" }
        val magic = all.copyOfRange(0, MAGIC.size)
        require(magic.contentEquals(MAGIC)) { "Not a RustyFiles .rflock file" }

        val salt = all.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
        val iv = all.copyOfRange(MAGIC.size + SALT_LEN, headerSize)
        val ciphertext = all.copyOfRange(headerSize, all.size)

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(ciphertext)
        output.writeBytes(plain)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    // ===================== Photos =====================
    fun parseTargetSizeBytes(spec: String): Long {
        val cleaned = spec.trim().uppercase(Locale.US).replace(",", "")
        if (cleaned.isEmpty()) return 200L * 1024L
        val isMb = cleaned.endsWith("MB") || cleaned.endsWith("M")
        val isKb = cleaned.endsWith("KB") || cleaned.endsWith("K")
        val numPart = cleaned
            .removeSuffix("MB").removeSuffix("KB")
            .removeSuffix("M").removeSuffix("K")
            .trim()
        val value = numPart.toDoubleOrNull() ?: return 200L * 1024L
        val bytes = when {
            isMb -> (value * 1024.0 * 1024.0).toLong()
            isKb -> (value * 1024.0).toLong()
            else -> (value * 1024.0).toLong() // default unit is KB
        }
        return bytes.coerceIn(5L * 1024L, 25L * 1024L * 1024L)
    }

    fun formatBytesReadable(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }

    private fun compressPhotoToTarget(file: File, targetBytes: Long): Pair<File, String> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > 4096) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: error("Cannot decode image")
        val originalBytes = file.length()
        val originalW = bounds.outWidth.takeIf { it > 0 } ?: bmp.width
        val originalH = bounds.outHeight.takeIf { it > 0 } ?: bmp.height

        var bestBytes: ByteArray? = null
        var bestQuality = 80
        var finalW = bmp.width
        var finalH = bmp.height

        var currentBmp = bmp
        var pass = 0
        val maxPasses = 7

        while (pass < maxPasses) {
            var low = 8
            var high = 95
            var bestForScale: ByteArray? = null
            var bestQForScale = low

            while (low <= high) {
                val mid = (low + high) / 2
                val baos = ByteArrayOutputStream()
                currentBmp.compress(Bitmap.CompressFormat.JPEG, mid, baos)
                val data = baos.toByteArray()
                if (data.size.toLong() <= targetBytes) {
                    bestForScale = data
                    bestQForScale = mid
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }

            if (bestForScale != null) {
                bestBytes = bestForScale
                bestQuality = bestQForScale
                finalW = currentBmp.width
                finalH = currentBmp.height
                break
            }

            // Record smallest attempt for this scale in case we reach minimum size
            val fallback = ByteArrayOutputStream()
            currentBmp.compress(Bitmap.CompressFormat.JPEG, 8, fallback)
            val fallbackData = fallback.toByteArray()
            if (bestBytes == null || fallbackData.size < bestBytes.size) {
                bestBytes = fallbackData
                bestQuality = 8
                finalW = currentBmp.width
                finalH = currentBmp.height
            }

            val minSide = minOf(currentBmp.width, currentBmp.height)
            if (minSide <= 240) break

            val nextW = (currentBmp.width * 0.80f).toInt().coerceAtLeast(160)
            val nextH = (currentBmp.height * 0.80f).toInt().coerceAtLeast(160)
            val scaled = Bitmap.createScaledBitmap(currentBmp, nextW, nextH, true)
            if (currentBmp !== bmp) currentBmp.recycle()
            currentBmp = scaled
            pass++
        }

        if (currentBmp !== bmp) currentBmp.recycle()
        bmp.recycle()

        val resultData = bestBytes ?: error("Compression produced no output")
        val targetTag = if (targetBytes >= 1024L * 1024L) {
            String.format(Locale.US, "%.1fMB", targetBytes / (1024.0 * 1024.0)).replace(".", "_")
        } else {
            "${targetBytes / 1024L}KB"
        }
        val out = uniqueOut("${file.nameWithoutExtension}_compressed_${targetTag}.jpg")
        out.writeBytes(resultData)

        val savedPct = if (originalBytes > 0L) {
            ((1.0 - resultData.size.toDouble() / originalBytes.toDouble()) * 100.0).toInt().coerceAtLeast(0)
        } else 0
        val report = buildString {
            appendLine("Original:   ${formatBytesReadable(originalBytes)} (${originalW}×${originalH})")
            appendLine("Target:     ${formatBytesReadable(targetBytes)}")
            appendLine("Compressed: ${formatBytesReadable(resultData.size.toLong())} (${finalW}×${finalH})")
            appendLine("Quality:    $bestQuality% · Saved $savedPct%")
            append("Saved to:   Downloads/RustyFiles_Tools/${out.name}")
        }
        return out to report
    }

    private fun enlargePhoto(file: File, scale: Float): File {
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: error("Cannot decode image")
        val targetW = (bmp.width * scale).toInt().coerceAtMost(4096)
        val targetH = (bmp.height * scale).toInt().coerceAtMost(4096)
        val enlarged = Bitmap.createScaledBitmap(bmp, targetW, targetH, true)
        val out = uniqueOut("${file.nameWithoutExtension}_2x.png")
        FileOutputStream(out).use { enlarged.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        enlarged.recycle()
        return out
    }

    private fun stripLocationMetadata(file: File): File {
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: error("Cannot decode image")
        val out = uniqueOut("${file.nameWithoutExtension}_noloc.jpg")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 94, it) }
        bmp.recycle()
        return out
    }

    private fun blurFaces(file: File): Pair<File, Int> {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        val src = BitmapFactory.decodeFile(file.absolutePath, opts) ?: error("Cannot decode image")
        val mutable = src.copy(Bitmap.Config.RGB_565, true)
        val maxFaces = 8
        val faces = arrayOfNulls<FaceDetector.Face>(maxFaces)
        val detector = FaceDetector(mutable.width, mutable.height, maxFaces)
        val count = detector.findFaces(mutable, faces)
        val canvas = Canvas(mutable)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        for (i in 0 until count) {
            val f = faces[i] ?: continue
            val mid = PointF()
            f.getMidPoint(mid)
            val r = f.eyesDistance() * 1.45f
            val left = (mid.x - r).toInt().coerceIn(0, mutable.width - 1)
            val top = (mid.y - r).toInt().coerceIn(0, mutable.height - 1)
            val right = (mid.x + r).toInt().coerceIn(left + 1, mutable.width)
            val bottom = (mid.y + r).toInt().coerceIn(top + 1, mutable.height)
            val crop = Bitmap.createBitmap(mutable, left, top, right - left, bottom - top)
            val tiny = Bitmap.createScaledBitmap(crop, 8, 8, true)
            val pixelated = Bitmap.createScaledBitmap(tiny, crop.width, crop.height, false)
            canvas.drawBitmap(pixelated, left.toFloat(), top.toFloat(), paint)
            crop.recycle()
            tiny.recycle()
            pixelated.recycle()
        }

        val out = uniqueOut("${file.nameWithoutExtension}_faces_blurred.jpg")
        FileOutputStream(out).use { mutable.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        src.recycle()
        mutable.recycle()
        return out to count
    }

    private fun contactSheet(files: List<File>): File {
        val cols = ceil(sqrt(files.size.toDouble())).toInt().coerceIn(1, 5)
        val rows = ceil(files.size.toDouble() / cols).toInt()
        val tile = 320
        val pad = 16
        val w = cols * tile + (cols + 1) * pad
        val h = rows * tile + (rows + 1) * pad
        val sheet = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.parseColor("#11111B"))

        files.forEachIndexed { idx, file ->
            val col = idx % cols
            val row = idx / cols
            val x = pad + col * (tile + pad)
            val y = pad + row * (tile + pad)
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return@forEachIndexed
            val scaled = Bitmap.createScaledBitmap(bmp, tile, tile, true)
            canvas.drawBitmap(scaled, x.toFloat(), y.toFloat(), null)
            bmp.recycle()
            scaled.recycle()
        }

        val out = uniqueOut("contact_sheet_${System.currentTimeMillis() % 10000}.jpg")
        FileOutputStream(out).use { sheet.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        sheet.recycle()
        return out
    }

    fun makeIconIco(file: File): File {
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: error("Cannot decode image")
        val pngBytesList = listOf(16, 32, 48, 64, 256).map { dim ->
            val scaled = Bitmap.createScaledBitmap(bmp, dim, dim, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
            scaled.recycle()
            dim to baos.toByteArray()
        }
        bmp.recycle()

        val out = uniqueOut("${file.nameWithoutExtension}.ico")
        out.writeBytes(buildIcoBytes(pngBytesList))
        return out
    }

    fun buildIcoBytes(frames: List<Pair<Int, ByteArray>>): ByteArray {
        val headerLen = 6 + frames.size * 16
        val totalLen = headerLen + frames.sumOf { it.second.size }
        val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0) // reserved
        buf.putShort(1) // ICO type
        buf.putShort(frames.size.toShort())

        var offset = headerLen
        for ((dim, data) in frames) {
            val dimByte = if (dim >= 256) 0 else dim
            buf.put(dimByte.toByte())
            buf.put(dimByte.toByte())
            buf.put(0) // palette
            buf.put(0) // reserved
            buf.putShort(1) // planes
            buf.putShort(32) // bpp
            buf.putInt(data.size)
            buf.putInt(offset)
            offset += data.size
        }
        for ((_, data) in frames) buf.put(data)
        return buf.array()
    }

    // ===================== To PDF =====================
    private fun textToPdf(text: String, fileName: String): File {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 40f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val lines = wrapText(text, 82)
        val lineHeight = 15f
        val maxLinesPerPage = ((pageH - margin * 2) / lineHeight).toInt().coerceAtLeast(1)

        var idx = 0
        var pageNum = 1
        while (idx < lines.size || pageNum == 1) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            var y = margin + lineHeight
            for (l in 0 until maxLinesPerPage) {
                if (idx >= lines.size) break
                canvas.drawText(lines[idx++], margin, y, paint)
                y += lineHeight
            }
            doc.finishPage(page)
            if (idx >= lines.size) break
        }
        val out = uniqueOut(fileName)
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    private fun markdownToPdf(md: String, fileName: String): File {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 40f
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 11f }
        val h1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8"); textSize = 18f; typeface = Typeface.DEFAULT_BOLD }
        val h2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A"); textSize = 14f; typeface = Typeface.DEFAULT_BOLD }

        val rawLines = md.lines()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create())
        var y = margin + 16f
        page.canvas.drawColor(Color.WHITE)

        rawLines.forEach { line ->
            val paint = when {
                line.startsWith("# ") -> h1Paint
                line.startsWith("## ") -> h2Paint
                else -> bodyPaint
            }
            val cleaned = line.removePrefix("# ").removePrefix("## ").removePrefix("### ")
                .replace("**", "").replace("__", "")
            val wrapped = wrapText(cleaned, if (paint == bodyPaint) 85 else 52)
            wrapped.forEach { wLine ->
                if (y > pageH - margin) {
                    doc.finishPage(page)
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create())
                    page.canvas.drawColor(Color.WHITE)
                    y = margin + 16f
                }
                page.canvas.drawText(wLine, margin, y, paint)
                y += if (paint == h1Paint) 24f else if (paint == h2Paint) 19f else 15f
            }
        }
        doc.finishPage(page)
        val out = uniqueOut(fileName)
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("(?is)<script.*?>.*?</script>"), "")
            .replace(Regex("(?is)<style.*?>.*?</style>"), "")
            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }

    private fun extractZipXmlText(file: File): String {
        if (file.extension.lowercase() == "csv") return file.readText(Charsets.UTF_8)
        return ZipFile(file).use { zip ->
            val sb = StringBuilder()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                val n = e.name.lowercase()
                if ((n.endsWith(".xml") || n.endsWith(".xhtml") || n.endsWith(".html")) &&
                    (n.contains("document") || n.contains("sharedstrings") || n.contains("slide") || n.contains("text") || n.contains("chapter") || n.contains("content"))
                ) {
                    val xml = zip.getInputStream(e).bufferedReader().readText()
                    val text = xml.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                    if (text.isNotEmpty()) sb.appendLine(text).appendLine()
                }
            }
            sb.toString().trim()
        }
    }

    fun wrapText(text: String, maxChars: Int): List<String> {
        val out = mutableListOf<String>()
        text.lines().forEach { line ->
            if (line.length <= maxChars) {
                out.add(line)
            } else {
                var i = 0
                while (i < line.length) {
                    val end = (i + maxChars).coerceAtMost(line.length)
                    out.add(line.substring(i, end))
                    i = end
                }
            }
        }
        return out
    }

    // ===================== PDF Operations =====================
    private fun photosToPdf(files: List<File>): File {
        val doc = PdfDocument()
        files.forEachIndexed { idx, file ->
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return@forEachIndexed
            val page = doc.startPage(PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create())
            page.canvas.drawBitmap(bmp, 0f, 0f, null)
            doc.finishPage(page)
            bmp.recycle()
        }
        val out = uniqueOut("photos_${System.currentTimeMillis() % 10000}.pdf")
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
        return out
    }

    private fun inspectPdf(file: File): String {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r ->
                val sb = StringBuilder()
                sb.appendLine("File: ${file.name}")
                sb.appendLine("Size: ${file.length() / 1024} KB")
                sb.appendLine("Pages: ${r.pageCount}")
                if (r.pageCount > 0) {
                    r.openPage(0).use { p ->
                        sb.appendLine("Page 1 size: ${p.width} × ${p.height} pt")
                    }
                }
                return sb.toString()
            }
        }
    }

    private fun exportPdfPagesAsImages(file: File, fmt: Bitmap.CompressFormat, ext: String): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val out = uniqueOut("${file.nameWithoutExtension}_page_${i + 1}.$ext")
                        FileOutputStream(out).use { bmp.compress(fmt, 92, it) }
                        bmp.recycle()
                    }
                }
                return renderer.pageCount
            }
        }
    }

    private fun splitPdfIntoSinglePages(file: File): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    val outDoc = PdfDocument()
                    renderer.openPage(i).use { page ->
                        val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(page.width, page.height, 1).create())
                        outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                        outDoc.finishPage(outPage)
                        bmp.recycle()
                    }
                    val out = uniqueOut("${file.nameWithoutExtension}_p${i + 1}.pdf")
                    FileOutputStream(out).use { outDoc.writeTo(it) }
                    outDoc.close()
                }
                return renderer.pageCount
            }
        }
    }

    private fun pagesPerSheetPdf(file: File, nUp: Int): File {
        val outDoc = PdfDocument()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                var outIdx = 1
                var i = 0
                while (i < renderer.pageCount) {
                    val sheetW = 842
                    val sheetH = 595
                    val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(sheetW, sheetH, outIdx++).create())
                    outPage.canvas.drawColor(Color.WHITE)
                    val slotW = sheetW / nUp
                    for (slot in 0 until nUp) {
                        if (i + slot >= renderer.pageCount) break
                        renderer.openPage(i + slot).use { page ->
                            val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val dest = Rect(slot * slotW + 8, 8, (slot + 1) * slotW - 8, sheetH - 8)
                            outPage.canvas.drawBitmap(bmp, null, dest, null)
                            bmp.recycle()
                        }
                    }
                    outDoc.finishPage(outPage)
                    i += nUp
                }
            }
        }
        val out = uniqueOut("${file.nameWithoutExtension}_2up.pdf")
        FileOutputStream(out).use { outDoc.writeTo(it) }
        outDoc.close()
        return out
    }

    private fun mergePdfs(files: List<File>, interleave: Boolean): File {
        val outDoc = PdfDocument()
        val renderers = mutableListOf<Pair<ParcelFileDescriptor, PdfRenderer>>()
        try {
            files.forEach { f ->
                val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                renderers.add(pfd to PdfRenderer(pfd))
            }
            var pageNum = 1
            if (interleave && renderers.size == 2) {
                val r1 = renderers[0].second
                val r2 = renderers[1].second
                val max = maxOf(r1.pageCount, r2.pageCount)
                for (i in 0 until max) {
                    if (i < r1.pageCount) copyRenderedPage(r1, i, outDoc, pageNum++)
                    if (i < r2.pageCount) copyRenderedPage(r2, i, outDoc, pageNum++)
                }
            } else {
                renderers.forEach { (_, r) ->
                    for (i in 0 until r.pageCount) {
                        copyRenderedPage(r, i, outDoc, pageNum++)
                    }
                }
            }
        } finally {
            renderers.forEach { (pfd, r) ->
                try { r.close() } catch (_: Exception) {}
                try { pfd.close() } catch (_: Exception) {}
            }
        }
        val out = uniqueOut(if (interleave) "mixed_scan.pdf" else "merged_${files.size}.pdf")
        FileOutputStream(out).use { outDoc.writeTo(it) }
        outDoc.close()
        return out
    }

    private fun copyRenderedPage(renderer: PdfRenderer, index: Int, outDoc: PdfDocument, outPageNum: Int) {
        renderer.openPage(index).use { page ->
            val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val p = outDoc.startPage(PdfDocument.PageInfo.Builder(page.width, page.height, outPageNum).create())
            p.canvas.drawBitmap(bmp, 0f, 0f, null)
            outDoc.finishPage(p)
            bmp.recycle()
        }
    }

    private fun rewritePdf(
        file: File,
        suffix: String,
        jpegQuality: Int = 92,
        grayscale: Boolean = false,
        contrastBoost: Boolean = false,
        rotateDeg: Float = 0f,
        reverse: Boolean = false,
        cropFraction: Float = 0f,
        includePages: Set<Int>? = null,
        excludePages: Set<Int>? = null
    ): File {
        val outDoc = PdfDocument()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val order = (0 until renderer.pageCount).let { if (reverse) it.reversed() else it.toList() }
                var outNum = 1
                for (i in order) {
                    val oneBased = i + 1
                    if (includePages != null && oneBased !in includePages) continue
                    if (excludePages != null && oneBased in excludePages) continue
                    renderer.openPage(i).use { page ->
                        val raw = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        raw.eraseColor(Color.WHITE)
                        page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        var processed = raw
                        if (cropFraction > 0f) {
                            val dx = (processed.width * cropFraction).toInt()
                            val dy = (processed.height * cropFraction).toInt()
                            val nw = (processed.width - dx * 2).coerceAtLeast(10)
                            val nh = (processed.height - dy * 2).coerceAtLeast(10)
                            val cropped = Bitmap.createBitmap(processed, dx, dy, nw, nh)
                            if (processed !== raw) processed.recycle()
                            processed = cropped
                        }
                        if (rotateDeg != 0f) {
                            val m = Matrix().apply { postRotate(rotateDeg) }
                            val rot = Bitmap.createBitmap(processed, 0, 0, processed.width, processed.height, m, true)
                            if (processed !== raw) processed.recycle()
                            processed = rot
                        }
                        val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(processed.width, processed.height, outNum++).create())
                        val paint = Paint().apply {
                            if (grayscale) {
                                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                            } else if (contrastBoost) {
                                val c = 1.35f
                                val t = -30f
                                colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                                    c, 0f, 0f, 0f, t,
                                    0f, c, 0f, 0f, t,
                                    0f, 0f, c, 0f, t,
                                    0f, 0f, 0f, 1f, 0f
                                )))
                            }
                        }
                        if (jpegQuality < 90) {
                            val baos = ByteArrayOutputStream()
                            processed.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
                            val decoded = BitmapFactory.decodeByteArray(baos.toByteArray(), 0, baos.size())
                            outPage.canvas.drawBitmap(decoded, 0f, 0f, paint)
                            decoded.recycle()
                        } else {
                            outPage.canvas.drawBitmap(processed, 0f, 0f, paint)
                        }
                        outDoc.finishPage(outPage)
                        if (processed !== raw) processed.recycle()
                        raw.recycle()
                    }
                }
            }
        }
        val out = uniqueOut("${file.nameWithoutExtension}_$suffix.pdf")
        FileOutputStream(out).use { outDoc.writeTo(it) }
        outDoc.close()
        return out
    }

    private fun parsePageSelection(raw: String): Set<Int> {
        val result = linkedSetOf<Int>()
        raw.split(",").forEach { part ->
            val t = part.trim()
            if (t.contains("-")) {
                val p = t.split("-")
                val a = p.getOrNull(0)?.trim()?.toIntOrNull()
                val b = p.getOrNull(1)?.trim()?.toIntOrNull()
                if (a != null && b != null && a <= b) {
                    for (k in a..b) result.add(k)
                }
            } else {
                t.toIntOrNull()?.let { result.add(it) }
            }
        }
        return result
    }

    // ===================== Video / Audio =====================
    private fun getMediaDetails(file: File): String {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            val sb = StringBuilder()
            sb.appendLine("File: ${file.name}")
            sb.appendLine("Title: ${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: "—"}")
            sb.appendLine("Artist: ${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "—"}")
            sb.appendLine("Album: ${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "—"}")
            val durMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            sb.appendLine("Duration: ${durMs / 1000}s")
            sb.appendLine("Bitrate: ${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE) ?: "—"} bps")
            sb.appendLine("MIME: ${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "—"}")
            sb.toString()
        } finally {
            r.release()
        }
    }

    private fun getMediaDurationUs(file: File): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000L
        } finally {
            r.release()
        }
    }

    private fun extractVideoFrames(file: File, count: Int): Int {
        val r = MediaMetadataRetriever()
        var saved = 0
        try {
            r.setDataSource(file.absolutePath)
            val durMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durMs <= 0L) return 0
            for (i in 0 until count) {
                val tUs = (durMs * 1000L * i) / count.coerceAtLeast(1)
                val frame = r.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val out = uniqueOut("${file.nameWithoutExtension}_frame_${i + 1}.png")
                FileOutputStream(out).use { frame.compress(Bitmap.CompressFormat.PNG, 95, it) }
                frame.recycle()
                saved++
            }
        } finally {
            r.release()
        }
        return saved
    }

    private fun remuxTrack(
        input: File,
        keepVideo: Boolean,
        keepAudio: Boolean,
        suffix: String,
        outExt: String,
        startUs: Long = 0L,
        endUs: Long = Long.MAX_VALUE,
        orientationHint: Int? = null
    ): File {
        val extractor = MediaExtractor()
        extractor.setDataSource(input.absolutePath)
        val out = uniqueOut("${input.nameWithoutExtension}_$suffix.$outExt")
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        orientationHint?.let { muxer.setOrientationHint(it) }

        val trackMap = mutableMapOf<Int, Int>()
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
            val isVid = mime.startsWith("video/")
            val isAud = mime.startsWith("audio/")
            if ((isVid && keepVideo) || (isAud && keepAudio)) {
                extractor.selectTrack(i)
                trackMap[i] = muxer.addTrack(fmt)
            }
        }
        require(trackMap.isNotEmpty()) { "No matching track found in ${input.name}" }
        muxer.start()

        val buf = ByteBuffer.allocate(1024 * 1024)
        val info = android.media.MediaCodec.BufferInfo()
        if (startUs > 0L) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        while (true) {
            val srcTrack = extractor.sampleTrackIndex
            if (srcTrack < 0) break
            val timeUs = extractor.sampleTime
            if (timeUs > endUs) break
            val size = extractor.readSampleData(buf, 0)
            if (size < 0) break
            if (timeUs >= startUs) {
                info.offset = 0
                info.size = size
                info.presentationTimeUs = (timeUs - startUs).coerceAtLeast(0L)
                info.flags = extractor.sampleFlags
                trackMap[srcTrack]?.let { muxer.writeSampleData(it, buf, info) }
            }
            extractor.advance()
        }
        muxer.stop()
        muxer.release()
        extractor.release()
        return out
    }

    // ===================== Developer =====================
    private fun getDeviceInfo(context: Context): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
        val dm = context.resources.displayMetrics
        return buildString {
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("CPU Cores: ${Runtime.getRuntime().availableProcessors()}")
            appendLine("RAM: ${mi.availMem / (1024 * 1024)} MB free / ${mi.totalMem / (1024 * 1024)} MB total")
            appendLine("Storage: ${stat.availableBytes / (1024 * 1024 * 1024)} GB free / ${stat.totalBytes / (1024 * 1024 * 1024)} GB total")
            appendLine("Screen: ${dm.widthPixels} × ${dm.heightPixels} (${dm.densityDpi} dpi)")
        }
    }

    private fun inspectSqliteDatabase(file: File): String {
        val db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        return try {
            val sb = StringBuilder()
            sb.appendLine("Database: ${file.name}")
            val tables = mutableListOf<String>()
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name", null).use { c ->
                while (c.moveToNext()) tables.add(c.getString(0))
            }
            sb.appendLine("Tables (${tables.size}):")
            tables.take(30).forEach { table ->
                val count = try {
                    db.rawQuery("SELECT COUNT(*) FROM \"$table\"", null).use { c ->
                        if (c.moveToFirst()) c.getLong(0) else 0L
                    }
                } catch (_: Exception) { -1L }
                sb.appendLine("  • $table ($count rows)")
            }
            sb.toString()
        } finally {
            db.close()
        }
    }

    fun formatHexDump(file: File, maxBytes: Int = 2048): String {
        val bytes = FileInputStream(file).use { fis ->
            val buf = ByteArray(maxBytes)
            val n = fis.read(buf)
            if (n <= 0) ByteArray(0) else buf.copyOf(n)
        }
        val sb = StringBuilder()
        var offset = 0
        while (offset < bytes.size) {
            sb.append(String.format(Locale.US, "%04X  ", offset))
            val lineEnd = (offset + 8).coerceAtMost(bytes.size)
            for (i in offset until offset + 8) {
                if (i < lineEnd) sb.append(String.format(Locale.US, "%02X ", bytes[i].toInt() and 0xFF))
                else sb.append("   ")
            }
            sb.append(" ")
            for (i in offset until lineEnd) {
                val b = bytes[i].toInt() and 0xFF
                sb.append(if (b in 32..126) b.toChar() else '.')
            }
            sb.appendLine()
            offset += 8
        }
        return sb.toString()
    }
}
