package com.cipherbeam

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

data class QrP2pPayload(
    val deviceName: String,
    val macAddress: String,
    val hostIp: String,
    val port: Int
) {
    val hasUsableMac: Boolean
        get() = macAddress.isNotBlank() &&
            !macAddress.equals("02:00:00:00:00:00", ignoreCase = true) &&
            macAddress.contains(":")
}

object QrPairingCodec {
    private const val SCHEME = "cipherbeam"
    private const val HOST_P2P = "p2p"
    private const val HOST_PAIR_LEGACY = "pair"

    fun encodeP2p(
        deviceName: String,
        macAddress: String,
        hostIp: String = "",
        port: Int = TransferProtocol.DEFAULT_PORT
    ): String = Uri.Builder()
        .scheme(SCHEME)
        .authority(HOST_P2P)
        .appendQueryParameter("name", deviceName)
        .appendQueryParameter("mac", macAddress)
        .appendQueryParameter("host", hostIp)
        .appendQueryParameter("port", port.toString())
        .build()
        .toString()

    fun decodeP2p(raw: String): QrP2pPayload? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val uri = Uri.parse(trimmed)
            if (uri.scheme == SCHEME && (uri.authority == HOST_P2P || uri.authority == HOST_PAIR_LEGACY)) {
                val name = uri.getQueryParameter("name")?.trim().orEmpty()
                val mac = uri.getQueryParameter("mac")?.trim().orEmpty()
                val host = uri.getQueryParameter("host")?.trim().orEmpty()
                val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 }
                    ?: TransferProtocol.DEFAULT_PORT
                if (name.isEmpty() && mac.isEmpty() && host.isEmpty()) return null
                QrP2pPayload(
                    deviceName = name.ifBlank { mac.ifBlank { host } },
                    macAddress = mac,
                    hostIp = host,
                    port = port
                )
            } else {
                null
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

    /**
     * Decodes a QR code string from a camera preview Bitmap or Gallery image Bitmap
     * using ZXing's pure-Java reader (zero external scanner app or network needed).
     */
    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            if (width <= 0 || height <= 0) return null
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val hints = mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
            val result = MultiFormatReader().decode(binaryBitmap, hints)
            result.text?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
