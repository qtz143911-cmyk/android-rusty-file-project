package com.rustyfiles.android.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

/**
 * Lightweight LRU thumbnail cache and asynchronous decoder so image grids stay smooth.
 */
object ImageThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun isSupportedImage(isDir: Boolean, ext: String): Boolean {
        return !isDir && ext.lowercase() in IMAGE_EXTS
    }

    fun decode(path: String, maxPx: Int): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val key = "$path:$maxPx:${file.lastModified()}"
        cache.get(key)?.let { return it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx && bounds.outHeight / (sample * 2) >= maxPx) {
            sample *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bmp = BitmapFactory.decodeFile(path, opts) ?: return null
        cache.put(key, bmp)
        return bmp
    }

    fun readImageDimensions(path: String): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        return if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            "${bounds.outWidth} × ${bounds.outHeight}"
        } else null
    }
}

@Composable
fun FileThumbnailOrBadge(
    path: String,
    isDir: Boolean,
    ext: String,
    size: Dp,
    folderTint: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    decodePx: Int = 256
) {
    val canThumb = remember(isDir, ext) { ImageThumbnailCache.isSupportedImage(isDir, ext) }
    var imageBitmap by remember(path, canThumb) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(path, canThumb) {
        if (!canThumb) {
            imageBitmap = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            try {
                ImageThumbnailCache.decode(path, decodePx)
            } catch (_: Exception) {
                null
            }
        }
        imageBitmap = bmp?.asImageBitmap()
    }

    val shape = RoundedCornerShape(cornerRadius)
    if (imageBitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(0xFF0E1117))
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
        ) {
            Image(
                bitmap = imageBitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        FileBadgeIcon(
            isDir = isDir,
            ext = ext,
            size = size,
            folderTint = folderTint,
            modifier = modifier
        )
    }
}
