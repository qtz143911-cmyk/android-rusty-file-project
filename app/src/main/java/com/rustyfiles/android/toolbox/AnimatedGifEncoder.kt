package com.rustyfiles.android.toolbox

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.min

data class GifFrame(
    val width: Int,
    val height: Int,
    val argbPixels: IntArray,
    val delayMs: Int = 500
)

/**
 * Pure-Kotlin animated GIF89a encoder with 256-color palette (6x6x6 RGB cube + 40-step gray ramp)
 * and standard LSB-first LZW compression. Zero external dependencies.
 */
object AnimatedGifEncoder {

    private val PALETTE: ByteArray by lazy { buildGlobalPalette() }

    fun encodePhotosToGif(
        files: List<File>,
        outputGif: File,
        delayMs: Int = 500,
        maxDim: Int = 640
    ): Int {
        require(files.isNotEmpty()) { "Select at least 1 photo" }
        val safeDelay = delayMs.coerceIn(50, 10_000)

        // Probe first photo aspect ratio to pick uniform frame canvas size
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(files.first().absolutePath, bounds)
        val srcW = bounds.outWidth.coerceAtLeast(1)
        val srcH = bounds.outHeight.coerceAtLeast(1)
        val scale0 = min(1f, maxDim.toFloat() / maxOf(srcW, srcH))
        val targetW = (srcW * scale0).toInt().coerceIn(32, maxDim)
        val targetH = (srcH * scale0).toInt().coerceIn(32, maxDim)

        val frames = mutableListOf<GifFrame>()
        for (file in files) {
            val decoded = decodeSampledBitmap(file, maxDim) ?: continue
            val canvasBmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(canvasBmp)
            canvas.drawColor(Color.BLACK)
            val fitScale = min(targetW.toFloat() / decoded.width, targetH.toFloat() / decoded.height)
            val drawW = (decoded.width * fitScale).toInt().coerceAtLeast(1)
            val drawH = (decoded.height * fitScale).toInt().coerceAtLeast(1)
            val left = (targetW - drawW) / 2
            val top = (targetH - drawH) / 2
            canvas.drawBitmap(decoded, null, Rect(left, top, left + drawW, top + drawH), null)
            decoded.recycle()

            val pixels = IntArray(targetW * targetH)
            canvasBmp.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
            canvasBmp.recycle()
            frames.add(GifFrame(targetW, targetH, pixels, safeDelay))
        }
        require(frames.isNotEmpty()) { "Could not decode any selected image files." }

        FileOutputStream(outputGif).use { fos ->
            encodeFrames(frames, fos, loop = true)
        }
        return frames.size
    }

    /**
     * Host-JVM unit-testable GIF89a writer.
     */
    fun encodeFrames(frames: List<GifFrame>, out: OutputStream, loop: Boolean = true) {
        require(frames.isNotEmpty()) { "No frames provided" }
        val w = frames.first().width.coerceIn(1, 65535)
        val h = frames.first().height.coerceIn(1, 65535)

        // Header: GIF89a
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))

        // Logical Screen Descriptor
        writeShortLE(out, w)
        writeShortLE(out, h)
        out.write(0xF7) // GCT flag=1, color res=7 (8-bit), sort=0, GCT size=7 (256 colors)
        out.write(0)    // Background color index
        out.write(0)    // Pixel aspect ratio

        // Global Color Table (256 * 3 bytes)
        out.write(PALETTE)

        // Netscape 2.0 looping extension
        if (loop) {
            out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00)) // infinite loop
        }

        for (frame in frames) {
            val delayCs = (frame.delayMs / 10).coerceIn(2, 65535)
            // Graphic Control Extension
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShortLE(out, delayCs)
            out.write(0x00) // transparent color index
            out.write(0x00) // block terminator

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(out, 0)
            writeShortLE(out, 0)
            writeShortLE(out, w)
            writeShortLE(out, h)
            out.write(0x00) // no local color table, not interlaced

            // Quantize ARGB pixels to 0..255 palette indices
            val total = w * h
            val indexed = ByteArray(total)
            val src = frame.argbPixels
            for (i in 0 until min(total, src.size)) {
                indexed[i] = mapColorToIndex(src[i]).toByte()
            }

            // LZW compress indexed pixel stream (minCodeSize = 8)
            writeLzwData(out, indexed, minCodeSize = 8)
        }

        // GIF Trailer
        out.write(0x3B)
        out.flush()
    }

    private fun buildGlobalPalette(): ByteArray {
        val pal = ByteArray(256 * 3)
        var ptr = 0
        // Indices 0..215: 6x6x6 RGB cube
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    pal[ptr++] = (r * 51).toByte()
                    pal[ptr++] = (g * 51).toByte()
                    pal[ptr++] = (b * 51).toByte()
                }
            }
        }
        // Indices 216..255: 40-step smooth grayscale ramp
        for (k in 0..39) {
            val v = (k * 255 / 39).toByte()
            pal[ptr++] = v
            pal[ptr++] = v
            pal[ptr++] = v
        }
        return pal
    }

    private fun mapColorToIndex(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        if (maxC - minC <= 12) {
            val gray = (r * 299 + g * 587 + b * 114) / 1000
            return 216 + (gray * 39 / 255).coerceIn(0, 39)
        }
        val rq = (r * 5 + 127) / 255
        val gq = (g * 5 + 127) / 255
        val bq = (b * 5 + 127) / 255
        return rq * 36 + gq * 6 + bq
    }

    private fun writeLzwData(out: OutputStream, pixels: ByteArray, minCodeSize: Int) {
        out.write(minCodeSize)
        val clearCode = 1 shl minCodeSize
        val eofCode = clearCode + 1
        var nextCode = eofCode + 1
        var codeSize = minCodeSize + 1
        val maxCodeLimit = 4096

        // Hash table using open addressing for fast (prefix, suffix) lookup
        val tableSize = 5003
        val keys = IntArray(tableSize) { -1 }
        val vals = IntArray(tableSize)

        fun resetTable() {
            keys.fill(-1)
            nextCode = eofCode + 1
            codeSize = minCodeSize + 1
        }

        val packer = BitSubBlockWriter(out)
        packer.writeBits(clearCode, codeSize)

        if (pixels.isEmpty()) {
            packer.writeBits(eofCode, codeSize)
            packer.finish()
            return
        }

        var prefix = pixels[0].toInt() and 0xFF
        for (idx in 1 until pixels.size) {
            val suffix = pixels[idx].toInt() and 0xFF
            val key = (prefix shl 8) or suffix
            var slot = ((prefix shl 4) xor suffix) % tableSize
            if (slot < 0) slot += tableSize
            var found = -1
            while (keys[slot] != -1) {
                if (keys[slot] == key) {
                    found = vals[slot]
                    break
                }
                slot++
                if (slot >= tableSize) slot = 0
            }

            if (found != -1) {
                prefix = found
            } else {
                packer.writeBits(prefix, codeSize)
                if (nextCode < maxCodeLimit) {
                    keys[slot] = key
                    vals[slot] = nextCode
                    nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                } else {
                    packer.writeBits(clearCode, codeSize)
                    resetTable()
                }
                prefix = suffix
            }
        }

        packer.writeBits(prefix, codeSize)
        packer.writeBits(eofCode, codeSize)
        packer.finish()
    }

    private class BitSubBlockWriter(private val out: OutputStream) {
        private var bitBuf = 0
        private var bitCount = 0
        private val block = ByteArrayOutputStream(256)

        fun writeBits(code: Int, size: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += size
            while (bitCount >= 8) {
                block.write(bitBuf and 0xFF)
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (block.size() >= 255) flushBlock()
            }
        }

        private fun flushBlock() {
            val bytes = block.toByteArray()
            if (bytes.isNotEmpty()) {
                out.write(bytes.size)
                out.write(bytes)
                block.reset()
            }
        }

        fun finish() {
            if (bitCount > 0) {
                block.write(bitBuf and 0xFF)
                bitBuf = 0
                bitCount = 0
            }
            flushBlock()
            out.write(0) // zero-length block terminator
        }
    }

    private fun writeShortLE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun decodeSampledBitmap(file: File, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }
}
