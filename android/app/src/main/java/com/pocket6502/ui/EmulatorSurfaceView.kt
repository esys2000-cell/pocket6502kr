package com.pocket6502.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import com.pocket6502.core.EmulatorBridge
import com.pocket6502.core.Pocket6502Constants

class EmulatorSurfaceState {
    internal val running = AtomicBoolean(false)
    internal val nativeReady = AtomicBoolean(false)
    internal val loopActive = AtomicBoolean(false)
    /** Forces the next vsync to redraw even without a new frame (surface resized, splash changed). */
    internal val surfaceDirty = AtomicBoolean(true)
    internal val splashBitmap = AtomicReference<Bitmap?>(null)
    @Volatile internal var renderThread: HandlerThread? = null

    fun setRunning(value: Boolean) { running.set(value) }
    fun setNativeReady(value: Boolean) { nativeReady.set(value) }
    fun setSplash(bitmap: Bitmap?) {
        splashBitmap.getAndSet(bitmap)?.recycle()
        surfaceDirty.set(true)
    }
}

@Composable
fun rememberEmulatorSurfaceState(): EmulatorSurfaceState {
    return remember { EmulatorSurfaceState() }
}

@Composable
fun EmulatorSurfaceView(
    surfaceState: EmulatorSurfaceState,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose { stopRenderLoop(surfaceState) }
    }

    AndroidView(
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        surfaceState.loopActive.set(true)
                        surfaceState.surfaceDirty.set(true)
                        startRenderLoop(holder, surfaceState)
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                        surfaceState.surfaceDirty.set(true)
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        stopRenderLoop(surfaceState)
                    }
                })
            }
        },
        modifier = modifier
    )
}

private fun startRenderLoop(holder: SurfaceHolder, state: EmulatorSurfaceState) {
    stopRenderLoop(state)
    state.loopActive.set(true)
    val thread = HandlerThread("EmulatorRender").apply { start() }
    state.renderThread = thread
    // Choreographer is per-thread: it must be obtained on the render looper.
    Handler(thread.looper).post { VsyncRenderer(holder, state).start() }
}

/**
 * Stops rendering and waits for the render thread to exit, so nothing touches
 * the surface after surfaceDestroyed() returns.
 */
private fun stopRenderLoop(state: EmulatorSurfaceState) {
    state.loopActive.set(false)
    val thread = state.renderThread ?: return
    state.renderThread = null
    thread.quitSafely()
    try { thread.join() } catch (_: InterruptedException) {}
}

/**
 * Draws on each display vsync, but only when there is something new: a new
 * emulated frame, a surface change, or a switch between game and splash.
 * On 90/120 Hz panels the extra vsyncs find no new frame and are skipped.
 */
private class VsyncRenderer(
    private val holder: SurfaceHolder,
    private val state: EmulatorSurfaceState
) : Choreographer.FrameCallback {

    private val choreographer = Choreographer.getInstance()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    // One Bitmap reused for every frame; native code copies pixels straight into it.
    private var frameBitmap: Bitmap? = null
    // False until frameBitmap holds a picture for the current game session.
    private var hasPicture = false
    private var lastDrewGame: Boolean? = null
    private var useHardwareCanvas = true

    fun start() {
        if (state.loopActive.get()) choreographer.postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!state.loopActive.get()) return
        val keepGoing = try {
            renderIfNeeded()
        } catch (e: Exception) {
            // Never let a drawing error take down the app; log and stop.
            Log.e(TAG, "render failed, stopping render loop", e)
            false
        }
        if (keepGoing) {
            choreographer.postFrameCallback(this)
        }
    }

    /** Returns false if the surface is no longer usable and rendering should stop. */
    private fun renderIfNeeded(): Boolean {
        val gameMode = state.running.get() && state.nativeReady.get()
        var newFrame = false
        if (gameMode) {
            newFrame = fetchFrame()
        } else {
            // Forget the last game frame so the next session starts by
            // force-fetching instead of flashing a stale picture.
            hasPicture = false
        }
        val modeChanged = lastDrewGame != gameMode
        val dirty = state.surfaceDirty.getAndSet(false)
        if (!newFrame && !modeChanged && !dirty) return true

        val canvas = lockCanvas() ?: return false
        try {
            canvas.drawColor(Color.BLACK)
            val bmp = if (gameMode) frameBitmap?.takeIf { hasPicture } else state.splashBitmap.get()
            if (bmp != null && !bmp.isRecycled) {
                val dst = fitCenter(bmp.width, bmp.height, canvas.width, canvas.height)
                canvas.drawBitmap(bmp, null, dst, paint)
            }
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
        lastDrewGame = gameMode
        return true
    }

    /** Copies the latest emulated frame into [frameBitmap]. Returns true if it changed. */
    private fun fetchFrame(): Boolean {
        // With no picture yet (new surface, or after the splash), force-fetch
        // the current frame: the emulator doesn't re-present while paused, so
        // waiting for a new one would leave the screen black until unpause.
        val force = !hasPicture
        var bmp = frameBitmap ?: newFrameBitmap(
            Pocket6502Constants.VIEWPORT_WIDTH, Pocket6502Constants.VIEWPORT_HEIGHT
        )
        var packed = try {
            EmulatorBridge.nativeCopyFrameToBitmap(bmp, force)
        } catch (_: Exception) { 0 }
        if (packed < 0) {
            // Frame size differs from the bitmap: recreate at the reported size, retry once.
            val dims = -packed
            val w = dims ushr 16
            val h = dims and 0xFFFF
            if (w <= 0 || h <= 0) return false
            bmp = newFrameBitmap(w, h)
            packed = try {
                EmulatorBridge.nativeCopyFrameToBitmap(bmp, true)
            } catch (_: Exception) { 0 }
        }
        if (packed <= 0) return false
        hasPicture = true
        return true
    }

    private fun newFrameBitmap(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        frameBitmap = bmp
        hasPicture = false
        return bmp
    }

    /**
     * GPU canvas so scaling to full screen isn't done on the CPU. Falls back
     * to the CPU canvas for the rest of this surface if the GPU one fails.
     */
    private fun lockCanvas(): Canvas? {
        if (useHardwareCanvas) {
            try {
                // Must go through the holder (not holder.surface): the holder's
                // unlockCanvasAndPost() also releases the SurfaceView lock that
                // only the holder's lock*Canvas() acquires.
                return holder.lockHardwareCanvas()
            } catch (e: Exception) {
                Log.w(TAG, "lockHardwareCanvas failed, using CPU canvas", e)
                useHardwareCanvas = false
            }
        }
        return try { holder.lockCanvas() } catch (_: Exception) { null }
    }

    private companion object {
        const val TAG = "Pocket6502Render"
    }
}

private fun fitCenter(srcW: Int, srcH: Int, dstW: Int, dstH: Int): RectF {
    val scale = minOf(dstW.toFloat() / srcW, dstH.toFloat() / srcH)
    val scaledW = srcW * scale
    val scaledH = srcH * scale
    val left = (dstW - scaledW) / 2f
    val top = (dstH - scaledH) / 2f
    return RectF(left, top, left + scaledW, top + scaledH)
}
