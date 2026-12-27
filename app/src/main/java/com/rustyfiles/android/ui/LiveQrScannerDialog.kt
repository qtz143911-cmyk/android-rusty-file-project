package com.rustyfiles.android.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cipherbeam.QrPairingCodec
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Zero-dependency live Camera2 viewfinder QR scanner powered by ZXing YUV decoding.
 * Uses continuous autofocus and processes the Y luminance plane directly at ~120ms intervals
 * (far sharper and faster than TakePicturePreview thumbnails).
 */
@Composable
fun LiveQrScannerDialog(
    onQrDecoded: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var torchOn by remember { mutableStateOf(false) }
    var scannerError by remember { mutableStateOf<String?>(null) }
    val controllerRef = remember { mutableStateOf<Camera2QrController?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            controllerRef.value?.release()
            controllerRef.value = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0A1420),
            border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Scan Wi-Fi Direct QR",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Point at the other device's Receive QR code",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            TextureView(ctx).also { tv ->
                                val ctrl = Camera2QrController(
                                    context = context.applicationContext,
                                    textureView = tv,
                                    onDecoded = { text ->
                                        onQrDecoded(text)
                                    },
                                    onError = { err ->
                                        scannerError = err
                                    }
                                )
                                controllerRef.value = ctrl
                                ctrl.attach()
                            }
                        }
                    )
                    // Clean targeting frame reticle
                    Box(
                        modifier = Modifier
                            .size(190.dp)
                            .border(
                                width = 2.5.dp,
                                color = Color(0xFF22D3EE),
                                shape = RoundedCornerShape(18.dp)
                            )
                    )
                    if (scannerError != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = scannerError!!,
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            torchOn = !torchOn
                            controllerRef.value?.setTorch(torchOn)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (torchOn) "Flash Off" else "Flash On", maxLines = 1, color = Color.White)
                    }
                    Button(
                        onClick = onPickFromGallery,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Gallery", maxLines = 1)
                    }
                }

                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

private class Camera2QrController(
    private val context: Context,
    private val textureView: TextureView,
    private val onDecoded: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewBuilder: CaptureRequest.Builder? = null
    private val decodedOnce = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    @Volatile private var lastScanMs = 0L

    fun attach() {
        bgThread = HandlerThread("CipherBeamQrCam").apply { start() }
        bgHandler = Handler(bgThread!!.looper)
        if (textureView.isAvailable) {
            openCamera(textureView.surfaceTexture ?: return)
        } else {
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, w: Int, h: Int) {
                    openCamera(surface)
                }
                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, w: Int, h: Int) = Unit
                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(surfaceTexture: SurfaceTexture) {
        if (released.get()) return
        try {
            val cameraId = pickBackCameraId() ?: run {
                onError("No rear camera available.")
                return
            }
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val yuvSizes = map?.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
            val targetSize = yuvSizes
                .filter { it.width in 640..1280 && it.height in 480..960 }
                .minByOrNull { kotlin.math.abs(it.width * it.height - 960 * 720) }
                ?: yuvSizes.minByOrNull { kotlin.math.abs(it.width - 800) }
                ?: return

            surfaceTexture.setDefaultBufferSize(targetSize.width, targetSize.height)
            imageReader = ImageReader.newInstance(
                targetSize.width,
                targetSize.height,
                ImageFormat.YUV_420_888,
                2
            ).apply {
                setOnImageAvailableListener({ reader ->
                    val img = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        val now = System.currentTimeMillis()
                        if (decodedOnce.get() || released.get() || now - lastScanMs < 110L) return@setOnImageAvailableListener
                        lastScanMs = now
                        val yPlane = img.planes[0]
                        val w = img.width
                        val h = img.height
                        val rowStride = yPlane.rowStride
                        val pixelStride = yPlane.pixelStride
                        val buf = yPlane.buffer
                        val yBytes = ByteArray(w * h)
                        if (pixelStride == 1 && rowStride == w) {
                            buf.get(yBytes, 0, w * h)
                        } else {
                            val rowBuf = ByteArray(rowStride)
                            for (row in 0 until h) {
                                buf.position(row * rowStride)
                                val toCopy = minOf(rowStride, buf.remaining())
                                buf.get(rowBuf, 0, toCopy)
                                if (pixelStride == 1) {
                                    System.arraycopy(rowBuf, 0, yBytes, row * w, w)
                                } else {
                                    for (col in 0 until w) {
                                        yBytes[row * w + col] = rowBuf[col * pixelStride]
                                    }
                                }
                            }
                        }
                        val decoded = QrPairingCodec.decodeQrFromYuv(yBytes, w, h)
                        if (!decoded.isNullOrBlank() && decodedOnce.compareAndSet(false, true)) {
                            Handler(android.os.Looper.getMainLooper()).post {
                                onDecoded(decoded)
                            }
                        }
                    } catch (_: Exception) {
                    } finally {
                        img.close()
                    }
                }, bgHandler)
            }

            cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (released.get()) {
                        camera.close()
                        return
                    }
                    cameraDevice = camera
                    startPreview(camera, surfaceTexture)
                }
                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }
                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    onError("Camera error ($error). Try Gallery option.")
                }
            }, bgHandler)
        } catch (e: Exception) {
            onError(e.message ?: "Unable to start camera.")
        }
    }

    private fun startPreview(camera: CameraDevice, surfaceTexture: SurfaceTexture) {
        try {
            val previewSurface = Surface(surfaceTexture)
            val readerSurface = imageReader?.surface ?: return
            val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                addTarget(readerSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }
            previewBuilder = builder
            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(previewSurface, readerSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (released.get()) return
                        captureSession = session
                        try {
                            session.setRepeatingRequest(builder.build(), null, bgHandler)
                        } catch (_: Exception) {
                        }
                    }
                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        onError("Could not start camera preview.")
                    }
                },
                bgHandler
            )
        } catch (e: Exception) {
            onError(e.message ?: "Preview setup failed.")
        }
    }

    fun setTorch(on: Boolean) {
        val builder = previewBuilder ?: return
        val session = captureSession ?: return
        try {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (on) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, bgHandler)
        } catch (_: Exception) {
        }
    }

    private fun pickBackCameraId(): String? {
        for (id in cameraManager.cameraIdList) {
            val facing = cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) return id
        }
        return cameraManager.cameraIdList.firstOrNull()
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        try { captureSession?.close() } catch (_: Exception) {}
        captureSession = null
        try { cameraDevice?.close() } catch (_: Exception) {}
        cameraDevice = null
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { bgThread?.quitSafely() } catch (_: Exception) {}
        bgThread = null
        bgHandler = null
    }
}
