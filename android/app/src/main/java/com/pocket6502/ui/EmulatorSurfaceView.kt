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
                    val pixels = try {
                        EmulatorBridge.nativeGetFrameBuffer()
                    } catch (_: Exception) { null }
                    if (pixels != null && pixels.isNotEmpty()) {
                        val w = EmulatorBridge.nativeGetWidth()
                        val h = EmulatorBridge.nativeGetHeight()
                        if (w > 0 && h > 0 && pixels.size == w * h) {
                            frameBitmap = reuseOrCreate(frameBitmap, w, h)
                            frameBitmap!!.setPixels(pixels, 0, w, 0, 0, w, h)
                        }
                    }
                    frameBitmap?.let { bmp ->
                        val dst = fitCenter(bmp.width, bmp.height, canvas.width, canvas.height)
                        canvas.drawBitmap(bmp, null, dst, paint)
                    }
                } else {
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
