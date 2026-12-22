package com.rustyfiles.android.network

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.rustyfiles.android.utils.HashCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    VERIFYING("Verifying"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

data class DownloadTask(
    val id: String,
    val url: String,
    val fileName: String,
    val destPath: String,
    val expectedSha256: String = "",
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val connections: Int = 4,
    val supportsRange: Boolean = false,
    val speedBytesPerSec: Double = 0.0,
    val etaSeconds: Long = -1L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val error: String? = null
) {
    fun progress(): Float = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    fun formattedSpeed(): String {
        val mb = speedBytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.2f MB/s", mb)
        else String.format(Locale.US, "%.0f KB/s", (speedBytesPerSec / 1024.0).coerceAtLeast(0.0))
    }
    fun formattedEta(): String {
        if (etaSeconds < 0L) return "--:--"
        return String.format(Locale.US, "%02d:%02d", etaSeconds / 60L, etaSeconds % 60L)
    }
}

/**
 * Multi-connection HTTP/HTTPS download manager inspired by RustyFiles HyperDownload:
 * - Add-on toggle in Settings -> Add-ons -> HyperDownload
 * - Up to 4 parallel byte-range connections (auto-fallback to single stream)
 * - Pause & Resume, live speed/ETA, optional SHA-256 verification
 */
object HyperDownloadManager {
    private const val PREFS = "rustyfiles_hyperdownload"
    private const val KEY_INSTALLED = "addon_installed"
    private const val KEY_TASKS = "tasks_json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val pauseFlags = ConcurrentHashMap<String, AtomicBoolean>()

    private var appContext: Context? = null

    private val _installed = MutableStateFlow(false)
    val installed: StateFlow<Boolean> = _installed.asStateFlow()

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _installed.value = prefs.getBoolean(KEY_INSTALLED, false)
        _tasks.value = loadTasks(ctx)
    }

    fun setInstalled(context: Context, install: Boolean) {
        init(context)
        _installed.value = install
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_INSTALLED, install).apply()
    }

    fun enqueue(context: Context, url: String, customFileName: String? = null, sha256: String = "", connections: Int = 4) {
        init(context)
        if (!_installed.value) setInstalled(context, true)
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) return
        val inferredName = customFileName?.takeIf { it.isNotBlank() }
            ?: Uri.parse(trimmedUrl).lastPathSegment?.substringBefore('?')?.takeIf { it.isNotBlank() }
            ?: "download_${System.currentTimeMillis()}"
        val safeName = File(inferredName).name
        val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
        val task = DownloadTask(
            id = UUID.randomUUID().toString(),
            url = trimmedUrl,
            fileName = safeName,
            destPath = File(dlDir, safeName).absolutePath,
            expectedSha256 = sha256.trim().lowercase(),
            connections = connections.coerceIn(1, 4),
            status = DownloadStatus.QUEUED
        )
        _tasks.value = listOf(task) + _tasks.value
        persistTasks()
        start(task.id)
    }

    fun start(taskId: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        if (jobs[taskId]?.isActive == true) return
        val paused = AtomicBoolean(false)
        pauseFlags[taskId] = paused
        updateTask(taskId) { it.copy(status = DownloadStatus.DOWNLOADING, error = null) }
        jobs[taskId] = scope.launch {
            runDownload(current, paused)
        }
    }

    fun pause(taskId: String) {
        pauseFlags[taskId]?.set(true)
        jobs[taskId]?.cancel()
        updateTask(taskId) { it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0.0, etaSeconds = -1L) }
    }

    fun remove(taskId: String) {
        pause(taskId)
        _tasks.value = _tasks.value.filterNot { it.id == taskId }
        persistTasks()
    }

    private suspend fun runDownload(initial: DownloadTask, paused: AtomicBoolean) {
        val destFile = File(initial.destPath)
        val partFile = File("${initial.destPath}.hdpart")
        try {
            val probe = probeUrl(initial.url)
            val total = probe.contentLength
            val useMulti = probe.supportsRange && total > 256 * 1024L && initial.connections > 1
            updateTask(initial.id) {
                it.copy(
                    totalBytes = total,
                    supportsRange = probe.supportsRange,
                    status = DownloadStatus.DOWNLOADING
                )
            }

            if (useMulti) {
                downloadMultiPart(initial.id, initial.url, partFile, total, initial.connections, paused)
            } else {
                downloadSingleStream(initial.id, initial.url, partFile, total, paused)
            }

            if (paused.get()) {
                updateTask(initial.id) { it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0.0, etaSeconds = -1L) }
                return
            }

            if (initial.expectedSha256.isNotBlank()) {
                updateTask(initial.id) { it.copy(status = DownloadStatus.VERIFYING, speedBytesPerSec = 0.0) }
                val actual = HashCalculator.computeSha256(partFile)
                if (!actual.equals(initial.expectedSha256, ignoreCase = true)) {
                    partFile.delete()
                    updateTask(initial.id) {
                        it.copy(status = DownloadStatus.FAILED, error = "SHA-256 mismatch (expected ${initial.expectedSha256.take(12)}…)")
                    }
                    return
                }
            }

            if (destFile.exists()) destFile.delete()
            if (!partFile.renameTo(destFile)) {
                partFile.copyTo(destFile, overwrite = true)
                partFile.delete()
            }
            updateTask(initial.id) {
                it.copy(
                    downloadedBytes = destFile.length(),
                    totalBytes = if (total > 0L) total else destFile.length(),
                    status = DownloadStatus.COMPLETED,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L
                )
            }
        } catch (e: Exception) {
            if (paused.get()) {
                updateTask(initial.id) { it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0.0, etaSeconds = -1L) }
            } else {
                updateTask(initial.id) {
                    it.copy(status = DownloadStatus.FAILED, error = e.message ?: "Download failed", speedBytesPerSec = 0.0)
                }
            }
        }
    }

    private suspend fun downloadMultiPart(
        taskId: String,
        urlStr: String,
        partFile: File,
        totalBytes: Long,
        connections: Int,
        paused: AtomicBoolean
    ) = coroutineScope {
        RandomAccessFile(partFile, "rw").use { it.setLength(totalBytes) }
        val chunkSize = totalBytes / connections
        val done = AtomicLong(0L)
        val startNs = System.nanoTime()
        val lastEmit = AtomicLong(0L)

        (0 until connections).map { idx ->
            async(Dispatchers.IO) {
                val startByte = idx * chunkSize
                val endByte = if (idx == connections - 1) totalBytes - 1 else (startByte + chunkSize - 1)
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Range", "bytes=$startByte-$endByte")
                }
                conn.connect()
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${conn.responseCode}")
                }
                RandomAccessFile(partFile, "rw").use { raf ->
                    raf.seek(startByte)
                    conn.inputStream.use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (!paused.get()) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            raf.write(buf, 0, read)
                            val cur = done.addAndGet(read.toLong())
                            emitProgress(taskId, cur, totalBytes, startNs, lastEmit)
                        }
                    }
                }
                conn.disconnect()
            }
        }.awaitAll()
    }

    private fun downloadSingleStream(
        taskId: String,
        urlStr: String,
        partFile: File,
        totalBytes: Long,
        paused: AtomicBoolean
    ) {
        val existing = if (partFile.exists()) partFile.length() else 0L
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
        }
        conn.connect()
        val isResume = conn.responseCode == 206 && existing > 0L
        var done = if (isResume) existing else 0L
        val expectedTotal = if (totalBytes > 0L) totalBytes else conn.contentLengthLong.coerceAtLeast(0L)
        val startNs = System.nanoTime()
        val lastEmit = AtomicLong(0L)

        FileOutputStream(partFile, isResume).use { out ->
            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                while (!paused.get()) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    done += read
                    emitProgress(taskId, done, expectedTotal, startNs, lastEmit)
                }
            }
        }
        conn.disconnect()
    }

    private fun emitProgress(
        taskId: String,
        downloaded: Long,
        total: Long,
        startNs: Long,
        lastEmit: AtomicLong
    ) {
        val now = System.currentTimeMillis()
        val prev = lastEmit.get()
        if (now - prev < 150L && downloaded < total) return
        if (!lastEmit.compareAndSet(prev, now)) return

        val elapsed = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
        val speed = downloaded / elapsed
        val eta = if (total > 0L && speed > 1.0) ((total - downloaded).coerceAtLeast(0L) / speed).toLong() else -1L
        updateTask(taskId) {
            it.copy(
                downloadedBytes = downloaded,
                totalBytes = total,
                speedBytesPerSec = speed,
                etaSeconds = eta
            )
        }
    }

    private data class ProbeInfo(val contentLength: Long, val supportsRange: Boolean)

    private fun probeUrl(urlStr: String): ProbeInfo {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            conn.connect()
            val len = conn.contentLengthLong.coerceAtLeast(0L)
            val accept = conn.getHeaderField("Accept-Ranges") ?: ""
            val supportsRange = accept.equals("bytes", ignoreCase = true)
            conn.disconnect()
            ProbeInfo(len, supportsRange)
        } catch (_: Exception) {
            ProbeInfo(0L, false)
        }
    }

    private fun updateTask(taskId: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.value = _tasks.value.map { if (it.id == taskId) transform(it) else it }
        persistTasks()
    }

    private fun persistTasks() {
        val ctx = appContext ?: return
        val arr = JSONArray()
        _tasks.value.take(30).forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("url", t.url)
                    put("fileName", t.fileName)
                    put("destPath", t.destPath)
                    put("expectedSha256", t.expectedSha256)
                    put("totalBytes", t.totalBytes)
                    put("downloadedBytes", t.downloadedBytes)
                    put("connections", t.connections)
                    put("supportsRange", t.supportsRange)
                    put("status", if (t.status == DownloadStatus.DOWNLOADING) DownloadStatus.PAUSED.name else t.status.name)
                    put("error", t.error ?: "")
                }
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TASKS, arr.toString()).apply()
    }

    private fun loadTasks(context: Context): List<DownloadTask> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TASKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val status = try {
                    DownloadStatus.valueOf(o.optString("status", DownloadStatus.PAUSED.name))
                } catch (_: Exception) {
                    DownloadStatus.PAUSED
                }
                DownloadTask(
                    id = o.optString("id"),
                    url = o.optString("url"),
                    fileName = o.optString("fileName"),
                    destPath = o.optString("destPath"),
                    expectedSha256 = o.optString("expectedSha256"),
                    totalBytes = o.optLong("totalBytes"),
                    downloadedBytes = o.optLong("downloadedBytes"),
                    connections = o.optInt("connections", 4),
                    supportsRange = o.optBoolean("supportsRange"),
                    status = status,
                    error = o.optString("error").takeIf { it.isNotBlank() }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
