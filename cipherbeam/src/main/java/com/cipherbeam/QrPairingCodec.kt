package com.cipherbeam

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

data class QrP2pPayload(
    val deviceName: String,
    val macAddress: String,
    val ssid: String,
    val passphrase: String,
    val hostIp: String,
    val port: Int
) {
    val hasGroupCredentials: Boolean
        get() = ssid.startsWith("DIRECT-") && passphrase.length >= 8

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
        ssid: String = "",
        passphrase: String = "",
        hostIp: String = "",
        port: Int = TransferProtocol.DEFAULT_PORT
    ): String = Uri.Builder()
        .scheme(SCHEME)
        .authority(HOST_P2P)
        .appendQueryParameter("name", deviceName)
        .appendQueryParameter("mac", macAddress)
        .appendQueryParameter("ssid", ssid)
        .appendQueryParameter("pass", passphrase)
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
                val ssid = uri.getQueryParameter("ssid")?.trim().orEmpty()
                val pass = uri.getQueryParameter("pass")?.trim().orEmpty()
                val host = uri.getQueryParameter("host")?.trim().orEmpty()
                val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 }
                    ?: TransferProtocol.DEFAULT_PORT
                if (name.isEmpty() && mac.isEmpty() && ssid.isEmpty() && host.isEmpty()) return null
                QrP2pPayload(
                    deviceName = name.ifBlank { ssid.ifBlank { mac.ifBlank { host } } },
                    macAddress = mac,
                    ssid = ssid,
                    passphrase = pass,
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
     * Decodes a QR code string from a camera preview Y-plane luminance buffer (YUV_420_888)
     * with HybridBinarizer + GlobalHistogramBinarizer fallback for glossy screens.
     */
    fun decodeQrFromYuv(yData: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || yData.size < width * height) return null
        val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
        return decodeLuminanceSource(source)
    }

    /**
     * Decodes a QR code string from a Gallery image Bitmap with safe downscaling.
     */
    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return try {
            val maxDim = 1280
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val width = scaled.width
            val height = scaled.height
            if (width <= 0 || height <= 0) return null
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            decodeLuminanceSource(RGBLuminanceSource(width, height, pixels))
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeLuminanceSource(source: LuminanceSource): String? {
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.TRY_HARDER to true
        )
        val reader = MultiFormatReader()
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            try {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), hints).text?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }
    }
}
