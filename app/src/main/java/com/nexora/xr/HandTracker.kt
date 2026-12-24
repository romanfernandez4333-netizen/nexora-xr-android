package com.nexora.xr

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandTracker(private val context: Context, private val onError: (String) -> Unit) {
    @Volatile var hands: List<FloatArray> = emptyList()

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var camera: CameraDevice? = null
    private var reader: ImageReader? = null
    private var detector: HandLandmarker? = null
    private var lastTime = 0L

    fun start() {
        if (thread != null) return
        val t = HandlerThread("manos").apply { start() }
        thread = t
        handler = Handler(t.looper).apply {
            post {
                try { createDetector(); openCamera(this) }
                catch (e: Exception) { onError("Manos: ${e.message}") }
            }
        }
    }

    fun stop() {
        handler?.post {
            camera?.close(); camera = null
            reader?.close(); reader = null
            detector?.close(); detector = null
            hands = emptyList()
        }
        thread?.quitSafely()
        thread?.join(1000)
        thread = null
        handler = null
    }

    private fun createDetector() {
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setNumHands(2)
            .setResultListener { result: HandLandmarkerResult, _: MPImage ->
                hands = result.landmarks().map { points ->
                    FloatArray(42) { i ->
                        if (i % 2 == 0) points[i / 2].x() else points[i / 2].y()
                    }
                }
            }
            .setErrorListener { e -> onError("Manos: ${e.message}") }
            .build()
        detector = HandLandmarker.createFromOptions(context, options)
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(h: Handler) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.first {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        }
        val fps = manager.getCameraCharacteristics(id)
            .get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.filter { it.upper <= 60 }
            ?.maxWithOrNull(compareBy({ it.upper }, { it.lower }))
        val r = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 3)
        reader = r
        r.setOnImageAvailableListener({ source ->
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            val bitmap = image.use { toBitmap(it) }
            val now = maxOf(SystemClock.uptimeMillis(), lastTime + 1)
            lastTime = now
            detector?.detectAsync(BitmapImageBuilder(bitmap).build(), now)
        }, h)

        manager.openCamera(id, object : CameraDevice.StateCallback() {
            override fun onOpened(device: CameraDevice) {
                camera = device
                val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                request.addTarget(r.surface)
                if (fps != null) request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fps)
                device.createCaptureSession(listOf(r.surface), object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        session.setRepeatingRequest(request.build(), null, h)
                    }
                    override fun onConfigureFailed(session: CameraCaptureSession) =
                        onError("No se pudo usar la camara")
                }, h)
            }
            override fun onDisconnected(device: CameraDevice) = device.close()
            override fun onError(device: CameraDevice, error: Int) {
                device.close()
                onError("Error de camara $error")
            }
        }, h)
    }

    private fun toBitmap(image: Image): Bitmap {
        val w = image.width / 2
        val h = image.height / 2
        val (yp, up, vp) = image.planes
        val pixels = IntArray(w * h)
        for (row in 0 until h) {
            for (col in 0 until w) {
                val y = yp.buffer.get(row * 2 * yp.rowStride + col * 2 * yp.pixelStride).toInt() and 255
                val i = row * up.rowStride + col * up.pixelStride
                val u = (up.buffer.get(i).toInt() and 255) - 128
                val v = (vp.buffer.get(row * vp.rowStride + col * vp.pixelStride).toInt() and 255) - 128
                val red = (y + 1.402f * v).toInt().coerceIn(0, 255)
                val green = (y - 0.344f * u - 0.714f * v).toInt().coerceIn(0, 255)
                val blue = (y + 1.772f * u).toInt().coerceIn(0, 255)
                pixels[row * w + col] = (255 shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
