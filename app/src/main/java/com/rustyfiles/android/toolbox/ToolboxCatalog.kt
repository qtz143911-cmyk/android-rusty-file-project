package com.rustyfiles.android.toolbox

import android.content.Context
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import java.io.File

enum class ToolWeight(val label: String, val shortBadge: String, val color: Color, val sortOrder: Int) {
    LIGHT("Light", "L", Color(0xFF10B981), 1),
    MEDIUM("Medium", "M", Color(0xFFF59E0B), 2),
    HEAVY("Heavy", "H", Color(0xFFEF4444), 3)
}

enum class ToolStatus(val label: String, val color: Color) {
    READY("Ready", Color(0xFF10B981)),
    INTENT("System", Color(0xFF3B82F6)),
    ENGINE_REQUIRED("Plugin", Color(0xFF94A3B8))
}

enum class ToolCategory(
    val id: String,
    val label: String,
    val color: Color,
    val glyph: String
) {
    PDF("pdf", "PDF", Color(0xFFDC2626), "PDF"),
    VIDEO("video", "Video", Color(0xFF0891B2), "▶"),
    AUDIO("audio", "Audio", Color(0xFFD97706), "♪"),
    PHOTOS("photos", "Photos", Color(0xFF7C3AED), "🖼"),
    TO_PDF("to_pdf", "To PDF", Color(0xFF2563EB), "📄"),
    PRIVACY("privacy", "Privacy", Color(0xFF6D28D9), "🛡"),
    CODES("codes", "Codes", Color(0xFF0D9488), "▦"),
    DEVELOPER("developer", "Developer", Color(0xFF475569), "<>")
}

data class ToolboxItem(
    val id: String,
    val name: String,
    val description: String,
    val category: ToolCategory,
    val section: String = "",
    val weight: ToolWeight,
    val status: ToolStatus,
    val extensions: Set<String> = emptySet(),
    val multiFile: Boolean = false,
    val needsPassword: Boolean = false,
    val needsInputFile: Boolean = true,
    val engineNote: String = ""
)

object ToolboxCatalog {
    private val pdfExts = setOf("pdf")
    private val imgExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
    private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp")
    private val audioExts = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")
    private val textExts = setOf("txt", "log", "csv", "json", "xml", "kt", "java", "rs", "py", "js", "ts", "ini", "toml")
    private val mdExts = setOf("md", "markdown")
    private val htmlExts = setOf("html", "htm")

    /**
     * All 74 tools matching the user's screenshots plus editable photo compressor:
     * PDF (21), Video (22), Audio (10), Photos (6), To PDF (7), Privacy (3), Codes (2), Developer (3).
     */
    val allTools: List<ToolboxItem> = listOf(
        // ==================== PDF (21) ====================
        ToolboxItem("pdf_compress", "Compress PDF", "Re-encode PDF pages at lower size using PdfRenderer", ToolCategory.PDF, "Make it smaller, join, split", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_merge", "Merge PDFs", "Combine 2 or more PDF files into one document", ToolCategory.PDF, "Make it smaller, join, split", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts, multiFile = true),
        ToolboxItem("pdf_split", "Split PDF", "Split a PDF into individual page files or ranges", ToolCategory.PDF, "Make it smaller, join, split", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_cleanup", "Clean up scan", "Boost contrast and remove gray background from scans", ToolCategory.PDF, "Make it smaller, join, split", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_bw", "Black & white PDF", "Convert every PDF page to crisp grayscale", ToolCategory.PDF, "Make it smaller, join, split", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),

        ToolboxItem("pdf_organize", "Organize pages", "Inspect page count and reorder pages by range", ToolCategory.PDF, "Pages", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_rotate", "Rotate pages", "Rotate all PDF pages by 90°, 180°, or 270°", ToolCategory.PDF, "Pages", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_delete_pages", "Delete pages", "Remove specific page numbers from a PDF", ToolCategory.PDF, "Pages", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_extract_pages", "Extract pages", "Save selected page numbers into a new PDF", ToolCategory.PDF, "Pages", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_reverse", "Reverse page order", "Flip a PDF from last page to first page", ToolCategory.PDF, "Pages", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_crop", "Crop & page size", "Trim margins from every page of a PDF", ToolCategory.PDF, "Pages", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_nup", "Pages per sheet", "Arrange 2 or 4 PDF pages onto each sheet", ToolCategory.PDF, "Pages", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_mix_scans", "Mix front and back scans", "Interleave two PDFs (front & back scans)", ToolCategory.PDF, "Pages", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts, multiFile = true),

        ToolboxItem("photos_to_pdf", "Photos to PDF", "Combine selected images into one multi-page PDF", ToolCategory.PDF, "Turn into something else", ToolWeight.LIGHT, ToolStatus.READY, imgExts, multiFile = true),
        ToolboxItem("pdf_to_pictures", "PDF to pictures", "Export every PDF page as a high-res PNG image", ToolCategory.PDF, "Turn into something else", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),
        ToolboxItem("pdf_to_text", "PDF to text", "Extract searchable text layer from PDF", ToolCategory.PDF, "Turn into something else", ToolWeight.MEDIUM, ToolStatus.ENGINE_REQUIRED, pdfExts, engineNote = "Android's built-in PdfRenderer renders pages as bitmaps and cannot parse text streams. Requires PDFBox/MuPDF plugin."),
        ToolboxItem("pdf_save_pics", "Save pictures from PDF", "Render and save PDF pages as JPEG images", ToolCategory.PDF, "Turn into something else", ToolWeight.MEDIUM, ToolStatus.READY, pdfExts),

        ToolboxItem("pdf_add_password", "Add password", "Encrypt PDF with AES-256 vault wrapper (.rflock)", ToolCategory.PDF, "Lock and details", ToolWeight.LIGHT, ToolStatus.READY, pdfExts, needsPassword = true),
        ToolboxItem("pdf_remove_password", "Remove password", "Unlock AES-256 protected file (.rflock)", ToolCategory.PDF, "Lock and details", ToolWeight.LIGHT, ToolStatus.READY, setOf("rflock"), needsPassword = true),
        ToolboxItem("pdf_bookmarks", "Edit bookmarks", "Modify PDF outline/bookmark tree", ToolCategory.PDF, "Lock and details", ToolWeight.LIGHT, ToolStatus.ENGINE_REQUIRED, pdfExts, engineNote = "Modifying PDF outline objects requires a PDF parser/writer library such as PDFBox."),
        ToolboxItem("pdf_details", "Title, author & details", "Inspect PDF file details, page count & dimensions", ToolCategory.PDF, "Lock and details", ToolWeight.LIGHT, ToolStatus.READY, pdfExts),

        // ==================== VIDEO (22) ====================
        ToolboxItem("vid_compress", "Compress video", "Re-encode video to smaller bitrate", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Hardware/FFmpeg video re-encoding requires Media3 Transformer or FFmpeg."),
        ToolboxItem("vid_convert", "Convert video", "Convert video container/codec format", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Full container/codec conversion requires FFmpeg."),
        ToolboxItem("vid_trim", "Trim", "Cut video between start and end seconds", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.READY, videoExts),
        ToolboxItem("vid_split", "Split", "Split video into two clips at midpoint", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.READY, videoExts),
        ToolboxItem("vid_to_audio", "Video to audio", "Extract original audio track from MP4 video", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.READY, videoExts),
        ToolboxItem("vid_ringtone", "Ringtone maker", "Extract first 30s audio clip for ringtone", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.READY, videoExts),
        ToolboxItem("vid_volume", "Volume", "Adjust audio gain/loudness level", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Audio gain adjustment requires PCM decoding/encoding (FFmpeg)."),
        ToolboxItem("vid_denoise", "Remove background...", "Suppress background noise from audio track", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "AI/spectral noise reduction requires native DSP or FFmpeg plugin."),
        ToolboxItem("vid_mute", "Remove sound", "Strip audio track cleanly using MediaMuxer", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.READY, videoExts),
        ToolboxItem("vid_speed", "Speed", "Change playback speed (0.5x – 2x)", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Retiming video/audio frames requires Media3 Transformer or FFmpeg."),
        ToolboxItem("vid_resize_rotate", "Resize & rotate video", "Scale dimensions and set orientation hint", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Pixel-level video resizing requires Media3 Transformer or FFmpeg."),
        ToolboxItem("vid_rotate", "Rotate video", "Update video rotation metadata without re-encoding", ToolCategory.VIDEO, "", ToolWeight.LIGHT, ToolStatus.READY, videoExts),
        ToolboxItem("vid_crop", "Crop video", "Crop video frame region", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Cropping video frames requires OpenGL/Media3 or FFmpeg."),
        ToolboxItem("vid_fit_frame", "Fit to frame", "Letterbox/pad video to target aspect ratio", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Padding frames requires Media3 Transformer or FFmpeg."),
        ToolboxItem("vid_add_music", "Add music", "Mux an external audio track into video", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, multiFile = true, engineNote = "Multi-track mixing requires FFmpeg or Media3."),
        ToolboxItem("vid_burn_subs", "Burn subtitles", "Render SRT/ASS subtitles onto video frames", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Subtitle burning requires libass/FFmpeg."),
        ToolboxItem("vid_logo", "Logo on video", "Overlay watermark image onto video", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Image overlay requires OpenGL shader or FFmpeg."),
        ToolboxItem("vid_join", "Join clips", "Concatenate multiple clips into one video", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, multiFile = true, engineNote = "Joining heterogeneous video streams requires FFmpeg."),
        ToolboxItem("vid_slideshow", "Slideshow", "Generate slideshow video from photos", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, imgExts, multiFile = true, engineNote = "Encoding photo slideshows requires MediaCodec/FFmpeg pipeline."),
        ToolboxItem("vid_to_gif", "Video to GIF", "Convert short video clip to animated GIF", ToolCategory.VIDEO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, videoExts, engineNote = "Palette-optimized GIF encoding requires FFmpeg/giflib."),
        ToolboxItem("photos_to_gif", "Photos to GIF", "Combine photos into an animated sequence", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.ENGINE_REQUIRED, imgExts, multiFile = true, engineNote = "Animated GIF encoding requires a GIF encoder plugin."),
        ToolboxItem("vid_to_pics", "Video to pictures", "Extract evenly spaced PNG frames from video", ToolCategory.VIDEO, "", ToolWeight.MEDIUM, ToolStatus.READY, videoExts),

        // ==================== AUDIO (10) ====================
        ToolboxItem("aud_trim", "Trim", "Cut audio clip to selected start/end seconds", ToolCategory.AUDIO, "", ToolWeight.LIGHT, ToolStatus.READY, audioExts),
        ToolboxItem("aud_split", "Split", "Split audio track into two equal parts", ToolCategory.AUDIO, "", ToolWeight.LIGHT, ToolStatus.READY, audioExts),
        ToolboxItem("aud_convert", "Convert audio", "Convert between MP3, M4A, WAV, FLAC, OGG", ToolCategory.AUDIO, "", ToolWeight.MEDIUM, ToolStatus.ENGINE_REQUIRED, audioExts, engineNote = "Cross-codec audio transcoding requires FFmpeg."),
        ToolboxItem("aud_details", "Song details", "View artist, album, duration, bitrate & MIME info", ToolCategory.AUDIO, "", ToolWeight.LIGHT, ToolStatus.READY, audioExts),
        ToolboxItem("aud_ringtone", "Ringtone maker", "Clip first 30 seconds for a ringtone", ToolCategory.AUDIO, "", ToolWeight.LIGHT, ToolStatus.READY, audioExts),
        ToolboxItem("aud_volume", "Volume", "Boost or lower audio track loudness", ToolCategory.AUDIO, "", ToolWeight.MEDIUM, ToolStatus.ENGINE_REQUIRED, audioExts, engineNote = "PCM gain processing requires FFmpeg."),
        ToolboxItem("aud_denoise", "Remove background...", "Reduce hiss/ambient noise in recordings", ToolCategory.AUDIO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, audioExts, engineNote = "Spectral noise removal requires native DSP or FFmpeg."),
        ToolboxItem("aud_speed", "Speed", "Adjust audio tempo without distortion", ToolCategory.AUDIO, "", ToolWeight.MEDIUM, ToolStatus.ENGINE_REQUIRED, audioExts, engineNote = "Time-stretching requires Sonic/FFmpeg."),
        ToolboxItem("aud_add_music", "Add music", "Mix background music under a voice clip", ToolCategory.AUDIO, "", ToolWeight.HEAVY, ToolStatus.ENGINE_REQUIRED, audioExts, multiFile = true, engineNote = "Multi-track audio mixing requires FFmpeg."),
        ToolboxItem("aud_join", "Join clips", "Merge multiple audio tracks sequentially", ToolCategory.AUDIO, "", ToolWeight.MEDIUM, ToolStatus.ENGINE_REQUIRED, audioExts, multiFile = true, engineNote = "Joining audio files requires FFmpeg."),

        // ==================== PHOTOS (6) ====================
        ToolboxItem("pho_compress", "Compress photo", "Compress photo from MB down to editable target KB or MB", ToolCategory.PHOTOS, "", ToolWeight.LIGHT, ToolStatus.READY, imgExts),
        ToolboxItem("pho_enlarge", "Enlarge photo", "Upscale photo 2× with bilinear filtering", ToolCategory.PHOTOS, "", ToolWeight.MEDIUM, ToolStatus.READY, imgExts),
        ToolboxItem("pho_blur_faces", "Blur faces", "Detect faces on-device and pixelate for privacy", ToolCategory.PHOTOS, "", ToolWeight.MEDIUM, ToolStatus.READY, imgExts),
        ToolboxItem("pho_contact_sheet", "Contact sheet", "Combine multiple photos into a clean grid sheet", ToolCategory.PHOTOS, "", ToolWeight.LIGHT, ToolStatus.READY, imgExts, multiFile = true),
        ToolboxItem("pho_ico", "Make icon (.ico)", "Create multi-size Windows .ico (16/32/48/64/256)", ToolCategory.PHOTOS, "", ToolWeight.LIGHT, ToolStatus.READY, imgExts),
        ToolboxItem("pho_remove_loc", "Remove location", "Strip EXIF GPS & camera metadata cleanly", ToolCategory.PHOTOS, "", ToolWeight.LIGHT, ToolStatus.READY, imgExts),

        // ==================== TO PDF (7) ====================
        ToolboxItem("to_pdf_word", "Word to PDF", "Extract DOCX text and generate formatted PDF", ToolCategory.TO_PDF, "", ToolWeight.MEDIUM, ToolStatus.READY, setOf("docx", "doc")),
        ToolboxItem("to_pdf_excel", "Excel to PDF", "Extract XLSX/CSV cells into a readable PDF", ToolCategory.TO_PDF, "", ToolWeight.MEDIUM, ToolStatus.READY, setOf("xlsx", "xls", "csv")),
        ToolboxItem("to_pdf_ppt", "PowerPoint to PDF", "Extract PPTX slide text into PDF pages", ToolCategory.TO_PDF, "", ToolWeight.MEDIUM, ToolStatus.READY, setOf("pptx", "ppt")),
        ToolboxItem("to_pdf_text", "Text to PDF", "Convert TXT, log, JSON, or source code to PDF", ToolCategory.TO_PDF, "", ToolWeight.LIGHT, ToolStatus.READY, textExts),
        ToolboxItem("to_pdf_md", "Markdown to PDF", "Format headings & bullets from .md into PDF", ToolCategory.TO_PDF, "", ToolWeight.LIGHT, ToolStatus.READY, mdExts),
        ToolboxItem("to_pdf_html", "Web page to PDF", "Strip HTML tags and export clean PDF document", ToolCategory.TO_PDF, "", ToolWeight.LIGHT, ToolStatus.READY, htmlExts),
        ToolboxItem("to_pdf_epub", "eBook (EPUB) to PDF", "Extract EPUB chapters into a multi-page PDF", ToolCategory.TO_PDF, "", ToolWeight.MEDIUM, ToolStatus.READY, setOf("epub")),

        // ==================== PRIVACY (3) ====================
        ToolboxItem("priv_lock", "Lock with password", "AES-256-GCM encrypt any file (.rflock)", ToolCategory.PRIVACY, "", ToolWeight.LIGHT, ToolStatus.READY, emptySet(), needsPassword = true),
        ToolboxItem("priv_unlock", "Unlock with password", "Decrypt an AES-256-GCM .rflock file", ToolCategory.PRIVACY, "", ToolWeight.LIGHT, ToolStatus.READY, setOf("rflock"), needsPassword = true),
        ToolboxItem("priv_remove_loc", "Remove location", "Strip EXIF GPS location tags from photos", ToolCategory.PRIVACY, "", ToolWeight.LIGHT, ToolStatus.READY, imgExts),

        // ==================== CODES (2) ====================
        ToolboxItem("code_scan", "Scan a QR code or bar...", "Open system QR/barcode scanner intent", ToolCategory.CODES, "", ToolWeight.LIGHT, ToolStatus.INTENT, needsInputFile = false),
        ToolboxItem("code_read_photo", "Read codes in a photo", "Open photo with system scanner / Google Lens", ToolCategory.CODES, "", ToolWeight.MEDIUM, ToolStatus.INTENT, imgExts),

        // ==================== DEVELOPER (3) ====================
        ToolboxItem("dev_device_info", "Device info", "Show model, Android SDK, CPU, RAM, storage & ABI", ToolCategory.DEVELOPER, "", ToolWeight.LIGHT, ToolStatus.READY, needsInputFile = false),
        ToolboxItem("dev_db_viewer", "Database viewer", "Open SQLite .db file read-only & browse tables", ToolCategory.DEVELOPER, "", ToolWeight.LIGHT, ToolStatus.READY, setOf("db", "sqlite", "sqlite3")),
        ToolboxItem("dev_hex_viewer", "Hex viewer", "Inspect raw bytes of any file in Hex + ASCII", ToolCategory.DEVELOPER, "", ToolWeight.LIGHT, ToolStatus.READY, emptySet())
    )

    fun toolsByCategory(category: ToolCategory): List<ToolboxItem> =
        allTools.filter { it.category == category }

    fun countByCategory(category: ToolCategory): Int =
        allTools.count { it.category == category }

    fun toolsForFile(file: File): List<ToolboxItem> {
        val ext = file.extension.lowercase()
        return allTools.filter { tool ->
            tool.needsInputFile && (tool.extensions.isEmpty() || ext in tool.extensions)
        }.sortedBy { it.weight.sortOrder }
    }

    val defaultPinnedIds = listOf("vid_volume", "pdf_compress", "photos_to_pdf", "code_scan")
}

object PinnedToolsStore {
    private const val PREFS = "rustyfiles_toolbox"
    private const val KEY_PINS = "pinned_tool_ids"

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PINS, null) ?: return ToolboxCatalog.defaultPinnedIds
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                .ifEmpty { ToolboxCatalog.defaultPinnedIds }
        } catch (_: Exception) {
            ToolboxCatalog.defaultPinnedIds
        }
    }

    fun toggle(context: Context, toolId: String): List<String> {
        val current = load(context).toMutableList()
        if (current.contains(toolId)) current.remove(toolId) else current.add(0, toolId)
        val trimmed = current.take(8)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PINS, arr.toString()).apply()
        return trimmed
    }
}
