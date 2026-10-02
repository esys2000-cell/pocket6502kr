package com.pocket6502.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import com.pocket6502.core.EmulatorBridge
import com.pocket6502.core.Pocket6502Constants

class EmulatorSurfaceState {
    internal val running = AtomicBoolean(false)
    internal val nativeReady = AtomicBoolean(false)
    internal val loopActive = AtomicBoolean(false)
    internal val splashBitmap = AtomicReference<Bitmap?>(null)
    @Volatile internal var renderThread: Thread? = null

    fun setRunning(value: Boolean) { running.set(value) }
    fun setNativeReady(value: Boolean) { nativeReady.set(value) }
    fun setSplash(bitmap: Bitmap?) { splashBitmap.getAndSet(bitmap)?.recycle() }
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
        onDispose {
            surfaceState.loopActive.set(false)
            val thread = surfaceState.renderThread
            thread?.interrupt()
            try { thread?.join() } catch (_: InterruptedException) {}
            surfaceState.renderThread = null
        }
    }

    AndroidView(
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        surfaceState.loopActive.set(true)
                        startRenderLoop(holder, surfaceState)
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        val thread = surfaceState.renderThread
                        surfaceState.loopActive.set(false)
                        thread?.interrupt()
                        try { thread?.join() } catch (_: InterruptedException) {}
                        surfaceState.renderThread = null
                    }
                })
            }
        },
        modifier = modifier
    )
}

private fun startRenderLoop(holder: SurfaceHolder, state: EmulatorSurfaceState) {
    val thread = thread(name = "EmulatorRender", isDaemon = true, start = false) {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        var frameBitmap: Bitmap? = null
        // One pixel buffer reused for every frame (no per-frame allocation).
        var pixels = IntArray(
            Pocket6502Constants.VIEWPORT_WIDTH * Pocket6502Constants.VIEWPORT_HEIGHT
        )

        while (state.loopActive.get() && !Thread.currentThread().isInterrupted) {
            val canvas: Canvas? = try {
                holder.lockCanvas()
            } catch (e: Exception) {
                break
            }
            if (canvas == null) break

            try {
                canvas.drawColor(Color.BLACK)

                if (state.running.get() && state.nativeReady.get()) {
                    // With no picture yet (new surface, or after the splash),
                    // force-fetch the current frame: the emulator doesn't
                    // re-present while paused, so waiting for a new one would
                    // leave the screen black until unpause.
                    val force = frameBitmap == null
                    var packed = try {
                        EmulatorBridge.nativeCopyFrame(pixels, force)
                    } catch (_: Exception) { 0 }
                    if (packed < 0) {
                        pixels = IntArray(-packed)
                        packed = try {
                            EmulatorBridge.nativeCopyFrame(pixels, true)
                        } catch (_: Exception) { 0 }
                    }
                    if (packed > 0) {
                        val w = packed ushr 16
                        val h = packed and 0xFFFF
                        if (w > 0 && h > 0) {
                            frameBitmap = reuseOrCreate(frameBitmap, w, h)
                            frameBitmap!!.setPixels(pixels, 0, w, 0, 0, w, h)
                        }
                    }
                    frameBitmap?.let { bmp ->
                        val dst = fitCenter(bmp.width, bmp.height, canvas.width, canvas.height)
                        canvas.drawBitmap(bmp, null, dst, paint)
                    }
                } else {
                    // Drop the last game frame so the next session starts by
                    // force-fetching instead of flashing a stale picture.
                    frameBitmap?.recycle()
                    frameBitmap = null
                    state.splashBitmap.get()?.let { bmp ->
                        val dst = fitCenter(bmp.width, bmp.height, canvas.width, canvas.height)
                        canvas.drawBitmap(bmp, null, dst, paint)
                    }
                }
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }

            try {
                Thread.sleep(Pocket6502Constants.FRAME_INTERVAL_MS)
            } catch (e: InterruptedException) {
                break
            }
        }

        frameBitmap?.recycle()
    }
    state.renderThread = thread
    thread.start()
}

private fun reuseOrCreate(existing: Bitmap?, w: Int, h: Int): Bitmap {
    if (existing != null && existing.width == w && existing.height == h && !existing.isRecycled) {
        return existing
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
}

private fun fitCenter(srcW: Int, srcH: Int, dstW: Int, dstH: Int): RectF {
    val scale = minOf(dstW.toFloat() / srcW, dstH.toFloat() / srcH)
    val scaledW = srcW * scale
    val scaledH = srcH * scale
    val left = (dstW - scaledW) / 2f
    val top = (dstH - scaledH) / 2f
    return RectF(left, top, left + scaledW, top + scaledH)
}
