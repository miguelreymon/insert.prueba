package com.example.streaming

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceView
import org.webrtc.CapturerObserver
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hardware-friendly WebRTC VideoCapturer that pulls frames directly from the background
 * LibretroDroid GLRetroView SurfaceView via PixelCopy (never capturing the foreground
 * Compose DualShock controller UI) and pushes them into a WebRTC SurfaceTextureHelper
 * for GPU-backed OES encoding at up to 60fps.
 */
class PixelCopyVideoCapturer(
    private val viewProvider: () -> SurfaceView?
) : VideoCapturer {

    companion object {
        private const val TAG = "PixelCopyVideoCapturer"
    }

    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var capturerObserver: CapturerObserver? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var eglInputSurface: Surface? = null
    private var reusableBitmap: Bitmap? = null

    private val isCapturing = AtomicBoolean(false)
    private val copyInFlight = AtomicBoolean(false)

    @Volatile
    private var targetWidth = 768
    @Volatile
    private var targetHeight = 576
    @Volatile
    private var targetFps = 60

    override fun initialize(
        helper: SurfaceTextureHelper?,
        context: Context?,
        observer: CapturerObserver?
    ) {
        this.surfaceTextureHelper = helper
        this.capturerObserver = observer
    }

    override fun startCapture(width: Int, height: Int, framerate: Int) {
        targetWidth = (if (width > 0) width else 768).coerceAtLeast(320)
        targetHeight = (if (height > 0) height else 576).coerceAtLeast(240)
        targetFps = framerate.coerceIn(15, 60)

        if (!isCapturing.compareAndSet(false, true)) {
            surfaceTextureHelper?.setTextureSize(targetWidth, targetHeight)
            return
        }

        val helper = surfaceTextureHelper ?: run {
            capturerObserver?.onCapturerStarted(false)
            isCapturing.set(false)
            return
        }

        helper.setTextureSize(targetWidth, targetHeight)
        helper.startListening { frame ->
            capturerObserver?.onFrameCaptured(frame)
        }

        eglInputSurface = Surface(helper.surfaceTexture)
        captureThread = HandlerThread("IcPixelCopyThread").apply { start() }
        captureHandler = Handler(captureThread!!.looper)

        capturerObserver?.onCapturerStarted(true)
        scheduleNextFrame(16L)
    }

    private fun scheduleNextFrame(delayMs: Long) {
        if (!isCapturing.get()) return
        captureHandler?.postDelayed(captureRunnable, delayMs)
    }

    private val captureRunnable = Runnable {
        if (!isCapturing.get()) return@Runnable
        val frameIntervalMs = (1000L / targetFps).coerceAtLeast(16L)
        val sv = viewProvider()

        val surfaceValid = sv != null &&
            sv.isAttachedToWindow &&
            sv.width > 16 &&
            sv.height > 16 &&
            runCatching { sv.holder?.surface?.isValid == true }.getOrDefault(false)

        if (!surfaceValid || !copyInFlight.compareAndSet(false, true)) {
            scheduleNextFrame(if (surfaceValid) frameIntervalMs else 100L)
            return@Runnable
        }

        val w = targetWidth
        val h = targetHeight
        val bmp = ensureBitmap(w, h)
        val handler = captureHandler ?: run {
            copyInFlight.set(false)
            return@Runnable
        }

        val startedMs = SystemClock.elapsedRealtime()
        try {
            PixelCopy.request(
                sv!!,
                bmp,
                { copyResult ->
                    try {
                        if (copyResult == PixelCopy.SUCCESS && isCapturing.get()) {
                            drawBitmapToEncoderSurface(bmp, w, h)
                        }
                    } finally {
                        copyInFlight.set(false)
                        if (isCapturing.get()) {
                            val elapsed = SystemClock.elapsedRealtime() - startedMs
                            val wait = (frameIntervalMs - elapsed).coerceAtLeast(2L)
                            scheduleNextFrame(wait)
                        }
                    }
                },
                handler
            )
        } catch (t: Throwable) {
            Log.w(TAG, "PixelCopy frame skipped: ${t.message}")
            copyInFlight.set(false)
            scheduleNextFrame(100L)
        }
    }

    private fun ensureBitmap(w: Int, h: Int): Bitmap {
        val existing = reusableBitmap
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h) {
            return existing
        }
        existing?.recycle()
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { reusableBitmap = it }
    }

    private fun drawBitmapToEncoderSurface(bmp: Bitmap, w: Int, h: Int) {
        val surface = eglInputSurface ?: return
        if (!surface.isValid) return
        val canvas: Canvas = try {
            surface.lockHardwareCanvas()
        } catch (_: Throwable) {
            surface.lockCanvas(null)
        }
        try {
            canvas.drawBitmap(bmp, null, Rect(0, 0, w, h), null)
        } finally {
            runCatching { surface.unlockCanvasAndPost(canvas) }
        }
    }

    override fun stopCapture() {
        if (!isCapturing.compareAndSet(true, false)) return
        captureHandler?.removeCallbacksAndMessages(null)
        runCatching { surfaceTextureHelper?.stopListening() }
        runCatching { capturerObserver?.onCapturerStopped() }
        runCatching { eglInputSurface?.release() }
        eglInputSurface = null
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
        copyInFlight.set(false)
    }

    override fun changeCaptureFormat(width: Int, height: Int, framerate: Int) {
        if (width > 0) targetWidth = width.coerceAtLeast(320)
        if (height > 0) targetHeight = height.coerceAtLeast(240)
        if (framerate > 0) targetFps = framerate.coerceIn(15, 60)
        surfaceTextureHelper?.setTextureSize(targetWidth, targetHeight)
    }

    override fun dispose() {
        stopCapture()
        reusableBitmap?.let { if (!it.isRecycled) it.recycle() }
        reusableBitmap = null
        surfaceTextureHelper = null
        capturerObserver = null
    }

    override fun isScreencast(): Boolean = true
}
