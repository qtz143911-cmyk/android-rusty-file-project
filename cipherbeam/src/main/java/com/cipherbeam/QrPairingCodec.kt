package com.cipherbeam

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

object QrPairingCodec {
    private const val SCHEME = "cipherbeam"
    private const val HOST_ACTION = "pair"

    fun encode(deviceName: String, host: String, port: Int = TransferProtocol.DEFAULT_PORT): String =
        Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST_ACTION)
            .appendQueryParameter("host", host)
            .appendQueryParameter("port", port.toString())
            .appendQueryParameter("name", deviceName)
            .build()
            .toString()

    fun decode(raw: String): CipherBeamPeer? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val uri = Uri.parse(trimmed)
            if (uri.scheme == SCHEME && uri.authority == HOST_ACTION) {
                val host = uri.getQueryParameter("host")?.takeIf { it.isNotBlank() } ?: return null
                val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: TransferProtocol.DEFAULT_PORT
                val name = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: host
                CipherBeamPeer(id = "$host:$port", name = name, host = host, port = port, isManual = true)
            } else {
                val parts = trimmed.split(":")
                val host = parts[0].trim().takeIf { it.isNotBlank() } ?: return null
                val port = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..65535 } ?: TransferProtocol.DEFAULT_PORT
                CipherBeamPeer(id = "$host:$port", name = host, host = host, port = port, isManual = true)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = try {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}
