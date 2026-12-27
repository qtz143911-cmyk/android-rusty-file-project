package com.cipherbeam

import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.util.BitSet

class ResumeCheckpoint(
    val metaFile: File,
    val partFile: File,
    val fileName: String,
    val fileSize: Long,
    val chunkSize: Int,
    private val completedChunks: BitSet = BitSet()
) {
    private val totalChunks: Int = if (fileSize <= 0L || chunkSize <= 0) {
        0
    } else {
        ((fileSize + chunkSize - 1L) / chunkSize).toInt()
    }

    @Synchronized
    fun markChunkCompleted(fileOffset: Long, dataLen: Int) {
        if (chunkSize <= 0 || dataLen <= 0) return
        val chunkIndex = (fileOffset / chunkSize).toInt()
        if (chunkIndex in 0 until totalChunks) completedChunks.set(chunkIndex)
    }

    @Synchronized
    fun contiguousResumeOffset(): Long {
        if (totalChunks == 0 || !partFile.exists()) return 0L
        val firstMissing = completedChunks.nextClearBit(0)
        return minOf(firstMissing.toLong() * chunkSize.toLong(), fileSize).coerceAtMost(partFile.length())
    }

    @Synchronized
    fun save() {
        try {
            val encodedBits = Base64.encodeToString(completedChunks.toByteArray(), Base64.NO_WRAP)
            metaFile.writeText(
                JSONObject()
                    .put("name", fileName)
                    .put("size", fileSize)
                    .put("chunkSize", chunkSize)
                    .put("bits", encodedBits)
                    .toString(),
                Charsets.UTF_8
            )
        } catch (_: Exception) {
        }
    }

    fun delete() {
        try {
            if (metaFile.exists()) metaFile.delete()
        } catch (_: Exception) {
        }
    }

    companion object {
        fun sanitizeName(rawName: String): String =
            File(rawName).name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().ifBlank { "cipherbeam_file" }.take(120)

        fun keyFor(fileName: String, fileSize: Long): String = "${sanitizeName(fileName)}::$fileSize"

        fun loadIfMatching(receiveDir: File, fileName: String, fileSize: Long, expectedChunkSize: Int): ResumeCheckpoint? {
            val safe = sanitizeName(fileName)
            val part = File(receiveDir, ".$safe.part")
            val meta = File(receiveDir, ".$safe.cbmmeta")
            if (!part.exists() || !meta.exists() || fileSize <= 0L) return null
            return try {
                val json = JSONObject(meta.readText(Charsets.UTF_8))
                if (json.optString("name") != fileName) return null
                if (json.optLong("size", -1L) != fileSize) return null
                val storedChunkSize = json.optInt("chunkSize", expectedChunkSize)
                if (storedChunkSize != expectedChunkSize) return null
                ResumeCheckpoint(
                    metaFile = meta,
                    partFile = part,
                    fileName = fileName,
                    fileSize = fileSize,
                    chunkSize = storedChunkSize,
                    completedChunks = BitSet.valueOf(Base64.decode(json.optString("bits", ""), Base64.NO_WRAP))
                )
            } catch (_: Exception) {
                null
            }
        }

        fun createFresh(receiveDir: File, fileName: String, fileSize: Long, chunkSize: Int): ResumeCheckpoint {
            val safe = sanitizeName(fileName)
            return ResumeCheckpoint(
                metaFile = File(receiveDir, ".$safe.cbmmeta"),
                partFile = File(receiveDir, ".$safe.part"),
                fileName = fileName,
                fileSize = fileSize,
                chunkSize = chunkSize
            )
        }
    }
}
