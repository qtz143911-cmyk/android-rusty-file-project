package com.rustyfiles.android.toolbox

import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

data class PdfBookmark(
    val title: String,
    val pageNumber: Int
)

/**
 * Pure-Kotlin PDF text extractor and incremental outline/bookmark reader & writer.
 * Zero Android dependencies so it can be unit-tested directly on host JVM.
 */
object PdfTextAndBookmarks {

    private val OBJ_REGEX = Regex("""(\d+)\s+(\d+)\s+obj\b([\s\S]*?)endobj""")
    private val STREAM_REGEX = Regex("""stream\r?\n([\s\S]*?)\r?\n?endstream""")
    private val PAGE_REF_REGEX = Regex("""/Type\s*/Page(?![a-zA-Z])""")
    private val PAGES_REF_REGEX = Regex("""/Type\s*/Pages\b""")
    private val KIDS_REGEX = Regex("""/Kids\s*\[([^\]]*)]""")
    private val INDIRECT_REF_REGEX = Regex("""(\d+)\s+(\d+)\s+R""")
    private val STARTXREF_REGEX = Regex("""startxref\s+(\d+)\s*%%EOF""")
    private val ROOT_REGEX = Regex("""/Root\s+(\d+)\s+(\d+)\s+R""")
    private val SIZE_REGEX = Regex("""/Size\s+(\d+)""")
    private val OUTLINES_REF_REGEX = Regex("""/Outlines\s+(\d+)\s+(\d+)\s+R""")
    private val FIRST_REF_REGEX = Regex("""/First\s+(\d+)\s+(\d+)\s+R""")
    private val NEXT_REF_REGEX = Regex("""/Next\s+(\d+)\s+(\d+)\s+R""")
    private val DEST_PAGE_REGEX = Regex("""/Dest\s*\[\s*(\d+)\s+(\d+)\s+R""")
    private val ACTION_DEST_PAGE_REGEX = Regex("""/D\s*\[\s*(\d+)\s+(\d+)\s+R""")

    fun extractPdfText(file: File): String {
        val rawBytes = file.readBytes()
        return extractPdfText(rawBytes)
    }

    fun extractPdfText(rawBytes: ByteArray): String {
        val content = String(rawBytes, Charsets.ISO_8859_1)
        if (!content.trimStart().startsWith("%PDF-")) {
            throw IllegalArgumentException("Not a valid PDF file.")
        }
        if (Regex("""/Encrypt\s+(\d+\s+\d+\s+R|<<)""").containsMatchIn(content.takeLast(minOf(content.length, 4096))) ||
            Regex("""/Encrypt\s+\d+\s+\d+\s+R""").containsMatchIn(content)
        ) {
            throw IllegalStateException("This PDF is encrypted. Unlock it before extracting text.")
        }

        val chunks = mutableListOf<String>()
        var streamIdx = 0
        while (streamIdx < rawBytes.size) {
            val streamPos = findAscii(rawBytes, "stream", streamIdx)
            if (streamPos < 0) break
            // Verify preceding dictionary ends cleanly and isn't part of "endstream"
            if (streamPos >= 3 && String(rawBytes, streamPos - 3, 3, Charsets.ISO_8859_1) == "end") {
                streamIdx = streamPos + 6
                continue
            }
            var dataStart = streamPos + 6
            if (dataStart < rawBytes.size && rawBytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < rawBytes.size && rawBytes[dataStart] == '\n'.code.toByte()) {
                dataStart++
            } else {
                streamIdx = streamPos + 6
                continue
            }

            val endPos = findAscii(rawBytes, "endstream", dataStart)
            if (endPos < 0) break
            var dataEnd = endPos
            if (dataEnd > dataStart && rawBytes[dataEnd - 1] == '\n'.code.toByte()) dataEnd--
            if (dataEnd > dataStart && rawBytes[dataEnd - 1] == '\r'.code.toByte()) dataEnd--

            val headerStart = (streamPos - 1024).coerceAtLeast(0)
            val dictHeader = String(rawBytes, headerStart, streamPos - headerStart, Charsets.ISO_8859_1)
            val lastDictOpen = dictHeader.lastIndexOf("<<")
            val dict = if (lastDictOpen >= 0) dictHeader.substring(lastDictOpen) else dictHeader

            val isImage = Regex("""/Subtype\s*/Image\b""").containsMatchIn(dict)
            val isFontFile = Regex("""/Length1\b""").containsMatchIn(dict)
            val isMetadata = Regex("""/Type\s*/Metadata\b""").containsMatchIn(dict)
            if (!isImage && !isFontFile && !isMetadata && dataEnd > dataStart) {
                val streamBytes = rawBytes.copyOfRange(dataStart, dataEnd)
                val isFlate = dict.contains("/FlateDecode") || Regex("""/Fl\b""").containsMatchIn(dict)
                val decodedBytes = if (isFlate) tryInflate(streamBytes) else streamBytes
                if (decodedBytes != null) {
                    val streamText = String(decodedBytes, Charsets.ISO_8859_1)
                    if (streamText.contains("BT") && streamText.contains("ET")) {
                        val parsed = parseContentStreamText(streamText)
                        if (parsed.isNotBlank()) chunks.add(parsed)
                    }
                }
            }
            streamIdx = endPos + 9
        }

        val combined = chunks.joinToString("\n\n").trim()
        return combined.ifBlank {
            "No embedded text layer found. This PDF may be scanned images only or use an unsupported font encoding."
        }
    }

    internal fun parseContentStreamText(stream: String): String {
        val out = StringBuilder()
        var i = 0
        val len = stream.length
        while (i < len) {
            val bt = indexOfToken(stream, "BT", i)
            if (bt < 0) break
            val et = indexOfToken(stream, "ET", bt + 2)
            if (et < 0) break
            val block = stream.substring(bt + 2, et)
            parseTextBlock(block, out)
            if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
            i = et + 2
        }
        return out.toString()
            .replace(Regex("""[ \t]+\n"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    private fun parseTextBlock(block: String, out: StringBuilder) {
        var i = 0
        val n = block.length
        val pendingStrings = ArrayDeque<String>()
        var lastLineY: Double? = null
        val numberBuf = ArrayDeque<Double>()

        while (i < n) {
            val ch = block[i]
            when {
                ch.isWhitespace() -> i++
                ch == '%' -> {
                    while (i < n && block[i] != '\n' && block[i] != '\r') i++
                }
                ch == '(' -> {
                    val (s, next) = readLiteralString(block, i)
                    pendingStrings.addLast(s)
                    i = next
                }
                ch == '<' && i + 1 < n && block[i + 1] != '<' -> {
                    val (s, next) = readHexString(block, i)
                    pendingStrings.addLast(s)
                    i = next
                }
                ch == '[' -> {
                    val (arrText, next) = readTextArray(block, i)
                    if (arrText.isNotEmpty()) pendingStrings.addLast(arrText)
                    i = next
                }
                ch == '\'' -> {
                    if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                    if (pendingStrings.isNotEmpty()) {
                        out.append(pendingStrings.removeLast())
                    }
                    pendingStrings.clear()
                    numberBuf.clear()
                    i++
                }
                ch == '"' -> {
                    if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                    if (pendingStrings.isNotEmpty()) {
                        out.append(pendingStrings.removeLast())
                    }
                    pendingStrings.clear()
                    numberBuf.clear()
                    i++
                }
                ch == '/' -> {
                    i++
                    while (i < n && !block[i].isWhitespace() && block[i] !in "()<>[]{}/%") i++
                }
                ch.isDigit() || ch == '-' || ch == '+' || ch == '.' -> {
                    val start = i
                    i++
                    while (i < n && (block[i].isDigit() || block[i] == '.')) i++
                    block.substring(start, i).toDoubleOrNull()?.let {
                        numberBuf.addLast(it)
                        while (numberBuf.size > 6) numberBuf.removeFirst()
                    }
                }
                else -> {
                    val start = i
                    while (i < n && !block[i].isWhitespace() && block[i] !in "()<>[]{}/%") i++
                    val op = block.substring(start, i)
                    when (op) {
                        "Tj", "TJ" -> {
                            while (pendingStrings.isNotEmpty()) {
                                out.append(pendingStrings.removeFirst())
                            }
                            numberBuf.clear()
                        }
                        "T*" -> {
                            if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                            numberBuf.clear()
                        }
                        "Td", "TD" -> {
                            val dy = if (numberBuf.size >= 2) numberBuf.last() else 0.0
                            val dx = if (numberBuf.size >= 2) numberBuf[numberBuf.size - 2] else 0.0
                            if (kotlin.math.abs(dy) > 1.0) {
                                if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                            } else if (dx > 2.0 && out.isNotEmpty() && !out.last().isWhitespace()) {
                                out.append(' ')
                            }
                            numberBuf.clear()
                        }
                        "Tm" -> {
                            if (numberBuf.size >= 6) {
                                val ty = numberBuf.last()
                                if (lastLineY != null && kotlin.math.abs(ty - lastLineY) > 1.5) {
                                    if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                                }
                                lastLineY = ty
                            }
                            numberBuf.clear()
                        }
                        else -> {
                            numberBuf.clear()
                        }
                    }
                }
            }
        }
    }

    private fun readTextArray(s: String, start: Int): Pair<String, Int> {
        var i = start + 1
        val n = s.length
        val buf = StringBuilder()
        while (i < n) {
            val ch = s[i]
            when {
                ch == ']' -> return buf.toString() to (i + 1)
                ch == '(' -> {
                    val (lit, next) = readLiteralString(s, i)
                    buf.append(lit)
                    i = next
                }
                ch == '<' -> {
                    val (hex, next) = readHexString(s, i)
                    buf.append(hex)
                    i = next
                }
                ch == '-' || ch.isDigit() || ch == '.' -> {
                    val numStart = i
                    i++
                    while (i < n && (s[i].isDigit() || s[i] == '.')) i++
                    val kern = s.substring(numStart, i).toDoubleOrNull() ?: 0.0
                    if (kern < -150.0 && buf.isNotEmpty() && buf.last() != ' ') {
                        buf.append(' ')
                    }
                }
                else -> i++
            }
        }
        return buf.toString() to n
    }

    internal fun readLiteralString(s: String, start: Int): Pair<String, Int> {
        var i = start + 1
        val n = s.length
        var depth = 1
        val sb = StringBuilder()
        while (i < n && depth > 0) {
            val c = s[i]
            if (c == '\\' && i + 1 < n) {
                i++
                when (val esc = s[i]) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    '(', ')', '\\' -> sb.append(esc)
                    '\r' -> {
                        if (i + 1 < n && s[i + 1] == '\n') i++
                    }
                    '\n' -> Unit
                    in '0'..'7' -> {
                        var oct = esc.toString()
                        var k = 0
                        while (k < 2 && i + 1 < n && s[i + 1] in '0'..'7') {
                            i++
                            oct += s[i]
                            k++
                        }
                        sb.append(oct.toInt(8).toChar())
                    }
                    else -> sb.append(esc)
                }
                i++
            } else {
                when (c) {
                    '(' -> {
                        depth++
                        sb.append(c)
                    }
                    ')' -> {
                        depth--
                        if (depth > 0) sb.append(c)
                    }
                    else -> sb.append(c)
                }
                i++
            }
        }
        return sb.toString() to i
    }

    internal fun readHexString(s: String, start: Int): Pair<String, Int> {
        val end = s.indexOf('>', start + 1)
        if (end < 0) return "" to s.length
        val clean = s.substring(start + 1, end).filter { !it.isWhitespace() }
        val padded = if (clean.length % 2 == 1) "${clean}0" else clean
        val bytes = ByteArray(padded.length / 2)
        for (idx in bytes.indices) {
            val hi = padded[idx * 2].digitToIntOrNull(16) ?: 0
            val lo = padded[idx * 2 + 1].digitToIntOrNull(16) ?: 0
            bytes[idx] = ((hi shl 4) or lo).toByte()
        }
        val decoded = if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
        return decoded to (end + 1)
    }

    private fun tryInflate(bytes: ByteArray): ByteArray? {
        return runCatching {
            InflaterInputStream(ByteArrayInputStream(bytes), Inflater(false)).use { it.readBytes() }
        }.getOrElse {
            runCatching {
                InflaterInputStream(ByteArrayInputStream(bytes), Inflater(true)).use { it.readBytes() }
            }.getOrNull()
        }
    }

    private fun findAscii(haystack: ByteArray, needle: String, start: Int): Int {
        val n = needle.toByteArray(Charsets.US_ASCII)
        outer@ for (i in start..(haystack.size - n.size)) {
            for (j in n.indices) {
                if (haystack[i + j] != n[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun indexOfToken(s: String, token: String, start: Int): Int {
        var idx = start
        while (idx < s.length) {
            val found = s.indexOf(token, idx)
            if (found < 0) return -1
            val beforeOk = found == 0 || s[found - 1].isWhitespace() || s[found - 1] in "[]()<>"
            val afterIdx = found + token.length
            val afterOk = afterIdx >= s.length || s[afterIdx].isWhitespace() || s[afterIdx] in "[]()<>"
            if (beforeOk && afterOk) return found
            idx = found + 1
        }
        return -1
    }

    // ===================== Bookmarks / Outlines =====================

    fun parseBookmarkSpec(raw: String): List<PdfBookmark> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("clear", ignoreCase = true)) return emptyList()
        return trimmed.split('\n', ';', ',')
            .mapNotNull { entry ->
                val clean = entry.trim()
                if (clean.isEmpty()) return@mapNotNull null
                val sepIdx = clean.lastIndexOf(':').takeIf { it > 0 }
                    ?: clean.lastIndexOf('-').takeIf { it > 0 }
                if (sepIdx == null) {
                    PdfBookmark(title = clean, pageNumber = 1)
                } else {
                    val title = clean.substring(0, sepIdx).trim()
                    val page = clean.substring(sepIdx + 1).trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
                    if (title.isEmpty()) null else PdfBookmark(title = title, pageNumber = page)
                }
            }
            .take(100)
    }

    fun readPdfBookmarks(file: File): List<PdfBookmark> = readPdfBookmarks(file.readBytes())

    fun readPdfBookmarks(rawBytes: ByteArray): List<PdfBookmark> {
        val text = String(rawBytes, Charsets.ISO_8859_1)
        val objects = parseObjects(text)
        val pageObjs = collectOrderedPageObjNums(objects)
        val rootObjNum = findRootObjNum(text) ?: return emptyList()
        val rootBody = objects[rootObjNum] ?: return emptyList()
        val outlinesRef = OUTLINES_REF_REGEX.find(rootBody)?.groupValues?.get(1)?.toIntOrNull() ?: return emptyList()
        val outlinesBody = objects[outlinesRef] ?: return emptyList()
        val firstRef = FIRST_REF_REGEX.find(outlinesBody)?.groupValues?.get(1)?.toIntOrNull() ?: return emptyList()

        val result = mutableListOf<PdfBookmark>()
        val visited = mutableSetOf<Int>()

        fun walk(objNum: Int?) {
            var cur = objNum
            while (cur != null && visited.add(cur) && result.size < 200) {
                val body = objects[cur] ?: break
                val title = extractDictTitle(body) ?: "Bookmark $cur"
                val destPageObj = DEST_PAGE_REGEX.find(body)?.groupValues?.get(1)?.toIntOrNull()
                    ?: ACTION_DEST_PAGE_REGEX.find(body)?.groupValues?.get(1)?.toIntOrNull()
                val pageNum = if (destPageObj != null) {
                    val idx = pageObjs.indexOf(destPageObj)
                    if (idx >= 0) idx + 1 else 1
                } else 1
                result.add(PdfBookmark(title = title, pageNumber = pageNum))
                // Visit children first for DFS outline order
                val child = FIRST_REF_REGEX.find(body)?.groupValues?.get(1)?.toIntOrNull()
                if (child != null) walk(child)
                cur = NEXT_REF_REGEX.find(body)?.groupValues?.get(1)?.toIntOrNull()
            }
        }
        walk(firstRef)
        return result
    }

    /**
     * Appends a spec-compliant incremental PDF update replacing the /Outlines bookmark tree.
     * Existing pages, fonts, and images remain untouched.
     */
    fun writePdfBookmarks(
        inputPdf: File,
        outputPdf: File,
        bookmarks: List<PdfBookmark>
    ): Int {
        val original = inputPdf.readBytes()
        val updated = writePdfBookmarksBytes(original, bookmarks)
        outputPdf.writeBytes(updated)
        return bookmarks.size
    }

    fun writePdfBookmarksBytes(original: ByteArray, bookmarks: List<PdfBookmark>): ByteArray {
        val text = String(original, Charsets.ISO_8859_1)
        if (!text.trimStart().startsWith("%PDF-")) {
            throw IllegalArgumentException("Not a valid PDF file.")
        }
        val tail = text.takeLast(minOf(text.length, 4096))
        if (Regex("""/Encrypt\s+(\d+\s+\d+\s+R|<<)""").containsMatchIn(tail)) {
            throw IllegalStateException("This PDF is encrypted. Unlock it before editing bookmarks.")
        }
        val lastTrailerIdx = text.lastIndexOf("trailer")
        val startXrefMatch = STARTXREF_REGEX.findAll(text).lastOrNull()
            ?: throw IllegalStateException("Cannot edit bookmarks: missing startxref table in this PDF.")
        if (lastTrailerIdx < 0) {
            throw IllegalStateException("This PDF uses compressed xref streams only. Classic PDF xref tables are required for safe incremental bookmark updates.")
        }

        val prevXrefOffset = startXrefMatch.groupValues[1].toLong()
        val trailerDict = text.substring(lastTrailerIdx)
        val rootMatch = ROOT_REGEX.find(trailerDict)
            ?: throw IllegalStateException("Missing /Root catalog reference in PDF trailer.")
        val rootObj = rootMatch.groupValues[1].toInt()
        val rootGen = rootMatch.groupValues[2].toInt()
        val trailerSize = SIZE_REGEX.find(trailerDict)?.groupValues?.get(1)?.toInt() ?: 0

        val objects = parseObjects(text)
        val rootBody = objects[rootObj]
            ?: throw IllegalStateException("Could not locate PDF Catalog object ($rootObj $rootGen obj).")
        val pageObjs = collectOrderedPageObjNums(objects)
        if (pageObjs.isEmpty()) {
            throw IllegalStateException("No page objects found in PDF.")
        }

        val maxObj = objects.keys.maxOrNull() ?: 0
        val nextId = maxOf(trailerSize, maxObj + 1)

        val sb = StringBuilder()
        // Ensure clean newline before incremental update
        if (original.isNotEmpty() && original.last() != '\n'.code.toByte()) {
            sb.append('\n')
        }
        val baseOffset = original.size

        val writtenOffsets = linkedMapOf<Int, Int>()
        fun appendObj(objNum: Int, gen: Int, body: String) {
            writtenOffsets[objNum] = baseOffset + sb.length
            sb.append("$objNum $gen obj\n")
            sb.append(body.trim())
            sb.append("\nendobj\n")
        }

        val cleanedRoot = rootBody
            .replace(OUTLINES_REF_REGEX, "")
            .replace(Regex("""/Outlines\s*<<[\s\S]*?>>"""), "")
            .trim()

        val newSize: Int
        if (bookmarks.isEmpty()) {
            appendObj(rootObj, rootGen, cleanedRoot)
            newSize = nextId
        } else {
            val outlinesObjId = nextId
            val itemIds = bookmarks.indices.map { nextId + 1 + it }
            newSize = nextId + 1 + bookmarks.size

            val rootWithOutlines = if (cleanedRoot.endsWith(">>")) {
                cleanedRoot.dropLast(2).trimEnd() + "\n/Outlines $outlinesObjId 0 R\n>>"
            } else {
                "$cleanedRoot\n/Outlines $outlinesObjId 0 R"
            }
            appendObj(rootObj, rootGen, rootWithOutlines)

            appendObj(
                outlinesObjId,
                0,
                "<< /Type /Outlines /First ${itemIds.first()} 0 R /Last ${itemIds.last()} 0 R /Count ${bookmarks.size} >>"
            )

            bookmarks.forEachIndexed { idx, bm ->
                val pageIdx = (bm.pageNumber - 1).coerceIn(0, pageObjs.lastIndex)
                val targetPageObj = pageObjs[pageIdx]
                val prevEntry = if (idx > 0) " /Prev ${itemIds[idx - 1]} 0 R" else ""
                val nextEntry = if (idx < itemIds.lastIndex) " /Next ${itemIds[idx + 1]} 0 R" else ""
                val encodedTitle = encodePdfTitle(bm.title)
                appendObj(
                    itemIds[idx],
                    0,
                    "<< /Title $encodedTitle /Parent $outlinesObjId 0 R$prevEntry$nextEntry /Dest [$targetPageObj 0 R /Fit] >>"
                )
            }
        }

        val xrefOffset = baseOffset + sb.length
        sb.append("xref\n")
        // Write individual subsections sorted by object number
        val sortedNums = writtenOffsets.keys.sorted()
        var i = 0
        while (i < sortedNums.size) {
            val startNum = sortedNums[i]
            var count = 1
            while (i + count < sortedNums.size && sortedNums[i + count] == startNum + count) {
                count++
            }
            sb.append("$startNum $count\n")
            for (k in 0 until count) {
                val objNum = startNum + k
                val off = writtenOffsets.getValue(objNum)
                val gen = if (objNum == rootObj) rootGen else 0
                sb.append(String.format(Locale.US, "%010d %05d n \n", off, gen))
            }
            i += count
        }

        sb.append("trailer\n")
        sb.append("<< /Size $newSize /Root $rootObj $rootGen R /Prev $prevXrefOffset >>\n")
        sb.append("startxref\n")
        sb.append("$xrefOffset\n")
        sb.append("%%EOF\n")

        val appendix = sb.toString().toByteArray(Charsets.ISO_8859_1)
        return ByteArray(original.size + appendix.size).also { out ->
            System.arraycopy(original, 0, out, 0, original.size)
            System.arraycopy(appendix, 0, out, original.size, appendix.size)
        }
    }

    private fun parseObjects(text: String): Map<Int, String> {
        val map = linkedMapOf<Int, String>()
        OBJ_REGEX.findAll(text).forEach { m ->
            val objNum = m.groupValues[1].toIntOrNull() ?: return@forEach
            val body = m.groupValues[3].trim()
            // Keep latest revision of each object number (incremental updates override earlier ones)
            map[objNum] = body
        }
        return map
    }

    private fun findRootObjNum(text: String): Int? {
        val lastTrailer = text.lastIndexOf("trailer")
        if (lastTrailer >= 0) {
            ROOT_REGEX.find(text.substring(lastTrailer))?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        }
        return ROOT_REGEX.findAll(text).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun collectOrderedPageObjNums(objects: Map<Int, String>): List<Int> {
        // Prefer walking /Pages tree from the catalog so order matches page numbers
        val rootPagesObj = objects.entries.firstOrNull { (_, body) ->
            PAGES_REF_REGEX.containsMatchIn(body) && !Regex("""/Parent\s+\d+""").containsMatchIn(body)
        }?.key

        val ordered = mutableListOf<Int>()
        val visited = mutableSetOf<Int>()

        fun walkPages(objNum: Int) {
            if (!visited.add(objNum)) return
            val body = objects[objNum] ?: return
            if (PAGE_REF_REGEX.containsMatchIn(body)) {
                ordered.add(objNum)
                return
            }
            val kidsMatch = KIDS_REGEX.find(body) ?: return
            INDIRECT_REF_REGEX.findAll(kidsMatch.groupValues[1]).forEach { ref ->
                ref.groupValues[1].toIntOrNull()?.let { walkPages(it) }
            }
        }

        if (rootPagesObj != null) walkPages(rootPagesObj)
        if (ordered.isNotEmpty()) return ordered

        return objects.entries
            .filter { (_, body) -> PAGE_REF_REGEX.containsMatchIn(body) }
            .map { it.key }
    }

    private fun extractDictTitle(body: String): String? {
        val idx = body.indexOf("/Title")
        if (idx < 0) return null
        var p = idx + 6
        while (p < body.length && body[p].isWhitespace()) p++
        if (p >= body.length) return null
        return when (body[p]) {
            '(' -> readLiteralString(body, p).first
            '<' -> readHexString(body, p).first
            else -> null
        }
    }

    private fun encodePdfTitle(title: String): String {
        val isAscii = title.all { it.code in 0x20..0x7E }
        return if (isAscii) {
            val escaped = title
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
            "($escaped)"
        } else {
            val bytes = title.toByteArray(Charsets.UTF_16BE)
            buildString {
                append("<FEFF")
                for (b in bytes) {
                    append(String.format(Locale.US, "%02X", b.toInt() and 0xFF))
                }
                append(">")
            }
        }
    }
}
