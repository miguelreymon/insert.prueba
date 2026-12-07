package com.example.streaming

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.PixelCopy
import android.view.SurfaceView
import org.webrtc.CapturerObserver
import org.webrtc.JavaI420Buffer
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoFrame
import org.webrtc.YuvHelper
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency WebRTC VideoCapturer that pulls rendered frames directly from the background
 * LibretroDroid GLRetroView SurfaceView via PixelCopy (isolated from foreground UI)
 * and converts ARGB_8888 -> I420 via libyuv (YuvHelper.ABGRToI420) for guaranteed
 * compatibility across all hardware and software WebRTC video encoders.
 */
class PixelCopyVideoCapturer(
    private val viewProvider: () -> SurfaceView?
) : VideoCapturer {

    companion object {
        private const val TAG = "PixelCopyVideoCapturer"
    }

    private var capturerObserver: CapturerObserver? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var reusableBitmap: Bitmap? = null
    private var reusableArgbBuffer: ByteBuffer? = null

    private val isCapturing = AtomicBoolean(false)
    private val copyInFlight = AtomicBoolean(false)
    private var loggedFirstFrame = false
    private var lastCopyErrLogMs = 0L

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
        this.capturerObserver = observer
    }

    override fun startCapture(width: Int, height: Int, framerate: Int) {
        targetWidth = (if (width > 0) width else 768).coerceAtLeast(320)
        targetHeight = (if (height > 0) height else 576).coerceAtLeast(240)
        targetFps = framerate.coerceIn(15, 60)

        if (!isCapturing.compareAndSet(false, true)) {
            return
        }

        loggedFirstFrame = false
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

        val w = (targetWidth and 1.inv()).coerceAtLeast(320)
        val h = (targetHeight and 1.inv()).coerceAtLeast(240)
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
                            emitBitmapAsI420Frame(bmp, w, h)
                        } else if (copyResult != PixelCopy.SUCCESS) {
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastCopyErrLogMs > 2500L) {
                                lastCopyErrLogMs = now
                                Log.w(TAG, "PixelCopy non-success result: $copyResult")
                            }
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

    private fun ensureArgbBuffer(byteCount: Int): ByteBuffer {
        val existing = reusableArgbBuffer
        if (existing != null && existing.capacity() == byteCount) {
            existing.clear()
            return existing
        }
        return ByteBuffer.allocateDirect(byteCount).also { reusableArgbBuffer = it }
    }

    private fun emitBitmapAsI420Frame(bmp: Bitmap, w: Int, h: Int) {
        val observer = capturerObserver ?: return
        val byteCount = w * h * 4
        val rgbaBuf = ensureArgbBuffer(byteCount)
        bmp.copyPixelsToBuffer(rgbaBuf)
        rgbaBuf.rewind()

        val i420 = JavaI420Buffer.allocate(w, h)
        try {
            YuvHelper.ABGRToI420(
                rgbaBuf, w * 4,
                i420.dataY, i420.strideY,
                i420.dataU, i420.strideU,
                i420.dataV, i420.strideV,
                w, h
            )
            val frame = VideoFrame(i420, 0, SystemClock.elapsedRealtimeNanos())
            try {
                if (!loggedFirstFrame) {
                    loggedFirstFrame = true
                    Log.d(TAG, "Captured first PS1 PixelCopy I420 frame (${w}x${h})")
                }
                observer.onFrameCaptured(frame)
            } finally {
                frame.release()
            }
        } catch (t: Throwable) {
            i420.release()
            Log.w(TAG, "Failed encoding PixelCopy frame to I420: ${t.message}")
        }
    }

    override fun stopCapture() {
        if (!isCapturing.compareAndSet(true, false)) return
        captureHandler?.removeCallbacksAndMessages(null)
        runCatching { capturerObserver?.onCapturerStopped() }
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
        copyInFlight.set(false)
    }

    override fun changeCaptureFormat(width: Int, height: Int, framerate: Int) {
        if (width > 0) targetWidth = (width and 1.inv()).coerceAtLeast(320)
        if (height > 0) targetHeight = (height and 1.inv()).coerceAtLeast(240)
        if (framerate > 0) targetFps = framerate.coerceIn(15, 60)
    }

    override fun dispose() {
        stopCapture()
        reusableBitmap?.let { if (!it.isRecycled) it.recycle() }
        reusableBitmap = null
        reusableArgbBuffer = null
        capturerObserver = null
    }

    override fun isScreencast(): Boolean = false
}
