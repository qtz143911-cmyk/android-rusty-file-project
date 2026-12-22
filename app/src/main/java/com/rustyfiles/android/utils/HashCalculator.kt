package com.rustyfiles.android.utils

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class FileHashes(
    val md5: String,
    val sha1: String,
    val sha256: String
)

/**
 * Computes MD5, SHA-1, and SHA-256 digests in a single streaming pass off the UI thread.
 */
object HashCalculator {
    private const val BUFFER_SIZE = 256 * 1024

    fun compute(file: File): FileHashes {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(BUFFER_SIZE)

        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md5.update(buf, 0, read)
                sha1.update(buf, 0, read)
                sha256.update(buf, 0, read)
            }
        }
        return FileHashes(
            md5 = md5.digest().toHex(),
            sha1 = sha1.digest().toHex(),
            sha256 = sha256.digest().toHex()
        )
    }

    fun computeSha256(file: File): String {
        val sha256 = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                sha256.update(buf, 0, read)
            }
        }
        return sha256.digest().toHex()
    }

    private fun ByteArray.toHex(): String {
        val chars = CharArray(size * 2)
        val hex = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }
}
