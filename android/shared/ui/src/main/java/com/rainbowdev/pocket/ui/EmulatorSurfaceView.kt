package com.rainbowdev.pocket.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import androidx.compose.foundation.AndroidExternalSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.FrameLines
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.FrameSource
import com.rainbowdev.pocket.core.PictureShape
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

/** The shader the renderer draws with, and its settings' uniform values. */
internal class ActiveShader(val id: String, val values: FloatArray) {
    companion object {
        val OFF = ActiveShader(ShaderCatalog.OFF.id, FloatArray(0))
    }
}

/**
 * [frames]: the running machine's pictures, fetched on the render thread.
 * [startFrame]: the first frame bitmap's size, until a frame says otherwise.
 */
class EmulatorSurfaceState(internal val frames: FrameSource, internal val startFrame: FrameSize) {
    internal val running = AtomicBoolean(false)
    internal val nativeReady = AtomicBoolean(false)
    internal val loopActive = AtomicBoolean(false)
    /** Forces the next vsync to redraw even without a new frame (surface resized, splash changed). */
    internal val surfaceDirty = AtomicBoolean(true)
    /**
     * Surface size from the last surfaceChanged(), width and height packed
     * into one value so they're always read together. 0 until reported.
     */
    internal val reportedSize = AtomicLong(0L)
    internal val splashBitmap = AtomicReference<Bitmap?>(null)
    @Volatile internal var renderThread: HandlerThread? = null
    /** Frees the current renderer's OpenGL resources; runs on the render thread. */
    @Volatile internal var releaseRenderer: (() -> Unit)? = null

    fun setRunning(value: Boolean) { running.set(value) }
    fun setNativeReady(value: Boolean) { nativeReady.set(value) }
    /** Shader for the game picture; the splash is always drawn flat. */
    internal val shader = AtomicReference(ActiveShader.OFF)
    /** [values]: the uniform values for [id]'s settings, in catalogue order. */
    fun setShader(id: String, values: FloatArray) {
        val previous = shader.get()
        if (previous.id == id && previous.values.contentEquals(values)) return
        shader.set(ActiveShader(id, values.copyOf()))
        surfaceDirty.set(true)
    }
    /** VIEW → MAGNIFIER's lens over the game picture; null: none. */
    internal val lens = AtomicReference<LensLook?>(null)
    internal fun setLens(look: LensLook?) {
        if (lens.getAndSet(look) != look) surfaceDirty.set(true)
    }
    /** The old splash is left to the garbage collector: the render thread may be drawing it. */
    fun setSplash(bitmap: Bitmap?) {
        splashBitmap.set(bitmap)
        surfaceDirty.set(true)
    }
    /** The picture area's shape, and its pixels' ([picturePlacement]): each frame fits in the area by its own shape. */
    @Volatile internal var pictureShape = PictureShape(startFrame, 1f)
        private set
    fun setPictureShape(shape: PictureShape) {
        if (shape == pictureShape) return
        pictureShape = shape
        surfaceDirty.set(true)
    }

    private val drawnFrameSize = MutableStateFlow(startFrame)
    /**
     * The size of the frames being drawn, each fitted by its own shape
     * ([picturePlacement]): the start frame's until one comes. A core that
     * crops each screen to the game's (the Amiga, BORDER off) changes it.
     */
    val drawnFrame: StateFlow<FrameSize> = drawnFrameSize.asStateFlow()
    /** The render thread draws frames of [size] from now on. */
    internal fun drawsFramesOf(size: FrameSize) { drawnFrameSize.value = size }
}

@Composable
fun rememberEmulatorSurfaceState(frames: FrameSource, startFrame: FrameSize): EmulatorSurfaceState {
    return remember(frames) { EmulatorSurfaceState(frames, startFrame) }
}

@Composable
fun EmulatorSurfaceView(
    surfaceState: EmulatorSurfaceState,
    modifier: Modifier = Modifier
) {
    val appContext = LocalContext.current.applicationContext
    // Belt and braces: the surface's onDestroyed normally stops the loop first.
    DisposableEffect(Unit) {
        onDispose { stopRenderLoop(surfaceState) }
    }

    // Compose's own SurfaceView wrapper: same surface behind the UI as before,
    // with its create / resize / destroy delivered here.
    AndroidExternalSurface(modifier = modifier, isOpaque = true) {
        onSurface { surface, width, height ->
            surfaceState.reportedSize.set(packSize(width, height))
            surfaceState.surfaceDirty.set(true)
            startRenderLoop(appContext, surface, surfaceState)
            surface.onChanged { newWidth, newHeight ->
                surfaceState.reportedSize.set(packSize(newWidth, newHeight))
                surfaceState.surfaceDirty.set(true)
            }
            // Called before the surface goes away (and before this coroutine is
            // cancelled): stopRenderLoop waits for the render thread, so nothing
            // draws on a dead surface.
            surface.onDestroyed { stopRenderLoop(surfaceState) }
        }
    }
}

private fun startRenderLoop(context: Context, surface: Surface, state: EmulatorSurfaceState) {
    stopRenderLoop(state)
    state.loopActive.set(true)
    val thread = HandlerThread("EmulatorRender").apply { start() }
    state.renderThread = thread
    // Choreographer is per-thread: it must be obtained on the render looper.
    Handler(thread.looper).post { VsyncRenderer(context, surface, state).start() }
}

/**
 * Stops rendering and waits for the render thread to exit, so nothing touches
 * the surface after it's destroyed. The renderer frees its OpenGL
 * resources on its own thread as the looper quits.
 */
private fun stopRenderLoop(state: EmulatorSurfaceState) {
    state.loopActive.set(false)
    val thread = state.renderThread ?: return
    state.renderThread = null
    Handler(thread.looper).post { state.releaseRenderer?.invoke() }
    thread.quitSafely()
    try { thread.join() } catch (_: InterruptedException) {}
}

/**
 * Draws on each display vsync, but only when there is something new: a new
 * emulated frame, a surface change, or a switch between game and splash.
 * On 90/120 Hz panels the extra vsyncs find no new frame and are skipped.
 */
private class VsyncRenderer(
    private val appContext: Context,
    private val surface: Surface,
    private val state: EmulatorSurfaceState
) : Choreographer.FrameCallback {

    private val choreographer = Choreographer.getInstance()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    /** The lens's picture: sharp pixels, no smoothing (MAGNIFIER_DESIGN.md MG-f). */
    private val lensPaint = Paint()
    private val lensBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lensClip = Path()
    private val lensRow = Rect()
    private val lensBand = RectF()
    // One Bitmap reused for every frame; native code copies pixels straight into it.
    private var frameBitmap: Bitmap? = null
    // False until frameBitmap holds a picture for the current game session.
    private var hasPicture = false
    private var lastDrewGame: Boolean? = null
    private var useHardwareCanvas = true
    // OpenGL draws the picture; null means not tried yet (glTried false) or
    // unavailable, in which case the Canvas path draws instead.
    private var gl: GlFrameRenderer? = null
    private var glTried = false
    // The bitmap the GL texture last received, so unchanged frames aren't re-uploaded.
    private var uploadedBitmap: Bitmap? = null

    fun start() {
        state.releaseRenderer = ::releaseGl
        if (state.loopActive.get()) choreographer.postFrameCallback(this)
    }

    private fun releaseGl() {
        gl?.release()
        gl = null
        uploadedBitmap = null
        state.releaseRenderer = null
    }

    // Size reported by surfaceChanged() that the GL buffer hasn't caught up
    // with yet, and how many vsync redraws are left to wait for it.
    private var pendingSize = 0L
    private var resizeRedrawsLeft = 0

    private fun followResize(drawnWidth: Int, drawnHeight: Int) {
        val reported = state.reportedSize.get()
        if (reported == 0L) return
        if (reported != pendingSize) {
            pendingSize = reported
            resizeRedrawsLeft = MAX_RESIZE_REDRAWS
        }
        if (reported == packSize(drawnWidth, drawnHeight)) {
            resizeRedrawsLeft = 0
        } else if (resizeRedrawsLeft > 0) {
            Log.d(TAG, "resize: drew ${drawnWidth}x$drawnHeight, surface is " +
                "${reported ushr 32}x${reported and 0xffffffffL}; redrawing ($resizeRedrawsLeft left)")
            resizeRedrawsLeft--
            state.surfaceDirty.set(true)
        }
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

        val bmp = if (gameMode) frameBitmap?.takeIf { hasPicture } else state.splashBitmap.get()
        // OpenGL is tried before anything has drawn on the surface: a surface
        // that a Canvas has used may refuse an OpenGL connection.
        if (!glTried) {
            glTried = true
            gl = GlFrameRenderer.create(appContext, surface)
        }
        gl?.let { renderer ->
            val (surfaceWidth, surfaceHeight) = renderer.surfaceSize()
            val picture = bmp?.takeIf { !it.isRecycled }
            val dst = picture?.let { placement(it, gameMode, surfaceWidth, surfaceHeight) }
            val upload = newFrame || picture !== uploadedBitmap
            val active = if (gameMode) state.shader.get() else ActiveShader.OFF
            val lens = if (gameMode) state.lens.get() else null
            val shown = renderer.draw(
                picture, upload,
                shaderId = active.id,
                values = active.values,
                surfaceWidth = surfaceWidth,
                surfaceHeight = surfaceHeight,
                left = dst?.left?.toInt() ?: 0,
                top = dst?.top?.toInt() ?: 0,
                width = dst?.width()?.toInt() ?: 0,
                height = dst?.height()?.toInt() ?: 0,
                lens = lens
            )
            uploadedBitmap = picture
            lastDrewGame = gameMode
            // After a resize, Android swaps in a buffer of the new size only
            // once a frame has been shown, so this draw may have gone into the
            // old, smaller buffer and appear cut off. Redraw on the next vsync
            // until the buffer matches, within a limit in case it never does.
            if (shown) followResize(surfaceWidth, surfaceHeight)
            return shown
        }

        val canvas = lockCanvas() ?: return false
        try {
            canvas.drawColor(Color.BLACK)
            if (bmp != null && !bmp.isRecycled) {
                val dst = placement(bmp, gameMode, canvas.width, canvas.height)
                canvas.drawBitmap(bmp, null, dst, paint)
                if (gameMode) state.lens.get()?.let { drawLens(canvas, bmp, dst, it) }
            }
        } finally {
            surface.unlockCanvasAndPost(canvas)
        }
        lastDrewGame = gameMode
        return true
    }

    /**
     * Where [bitmap] goes on a [width] × [height] surface: the game picture
     * fitted by its own shape in the picture area ([picturePlacement]), the
     * splash in its own shape covering the surface, trimmed at the edges.
     */
    private fun placement(bitmap: Bitmap, gameMode: Boolean, width: Int, height: Int): RectF =
        if (gameMode) picturePlacement(state.pictureShape, bitmap.width, bitmap.height, width.toFloat(), height.toFloat()).let { RectF(it.left, it.top, it.left + it.width, it.top + it.height) }
        else coverCenter(bitmap.width.toFloat() / bitmap.height, width, height)

    /** Without OpenGL: [look]'s lens over [bitmap], drawn at [picture], as the OpenGL lens is (shader_lens.glsl). */
    private fun drawLens(canvas: Canvas, bitmap: Bitmap, picture: RectF, look: LensLook) {
        val geometry = look.on(Placement(picture.left, picture.top, picture.width(), picture.height()))
        val box = geometry.lens.let { RectF(it.left, it.top, it.left + it.width, it.top + it.height) }
        val strip = geometry.strip
        val source = Rect(
            (strip.left * bitmap.width).roundToInt(),
            (strip.top * bitmap.height).roundToInt(),
            ((strip.left + strip.width) * bitmap.width).roundToInt(),
            ((strip.top + strip.height) * bitmap.height).roundToInt()
        )
        lensClip.rewind()
        lensClip.addRoundRect(box, look.cornerPx, look.cornerPx, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(lensClip)
        when (look.lines) {
            FrameLines.PLAIN -> canvas.drawBitmap(bitmap, source, box, lensPaint)
            // Each line from its picture row, over the line's two rows: no dark rows through the letters.
            FrameLines.PICTURE_THEN_GAP -> {
                val rowHeight = box.height() / source.height()
                var row = source.top - source.top % 2
                while (row < source.bottom) {
                    val top = box.top + (row - source.top) * rowHeight
                    lensRow.set(source.left, row, source.right, row + 1)
                    lensBand.set(box.left, top, box.right, top + 2 * rowHeight)
                    canvas.drawBitmap(bitmap, lensRow, lensBand, lensPaint)
                    row += 2
                }
            }
        }
        canvas.restore()
        lensBorderPaint.color = look.borderArgb
        lensBorderPaint.strokeWidth = look.borderPx
        val inset = look.borderPx / 2
        canvas.drawRoundRect(box.left + inset, box.top + inset, box.right - inset, box.bottom - inset, look.cornerPx, look.cornerPx, lensBorderPaint)
    }

    /** Copies the latest emulated frame into [frameBitmap]. Returns true if it changed. */
    private fun fetchFrame(): Boolean {
        // With no picture yet (new surface, or after the splash), force-fetch
        // the current frame: the emulator doesn't re-present while paused, so
        // waiting for a new one would leave the screen black until unpause.
        val force = !hasPicture
        var bmp = frameBitmap ?: newFrameBitmap(state.startFrame.width, state.startFrame.height)
        var copy = try {
            state.frames.copyFrame(bmp, force)
        } catch (_: Exception) { FrameCopy.NONE }
        if (copy.wrongSize) {
            // Frame size differs from the bitmap: recreate at the reported size, retry once.
            val size = copy.size ?: return false
            if (size.width <= 0 || size.height <= 0) return false
            bmp = newFrameBitmap(size.width, size.height)
            copy = try {
                state.frames.copyFrame(bmp, true)
            } catch (_: Exception) { FrameCopy.NONE }
        }
        if (!copy.copied) return false
        hasPicture = true
        return true
    }

    private fun newFrameBitmap(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        frameBitmap = bmp
        state.drawsFramesOf(FrameSize(w, h))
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
                // Locked and posted on the same Surface (see renderIfNeeded).
                // The surface can't vanish mid-draw: onDestroyed waits for
                // this thread to stop before letting it go.
                return surface.lockHardwareCanvas()
            } catch (e: Exception) {
                Log.w(TAG, "lockHardwareCanvas failed, using CPU canvas", e)
                useHardwareCanvas = false
            }
        }
        return try { surface.lockCanvas(null) } catch (_: Exception) { null }
    }

    private companion object {
        const val TAG = "PocketRender"
        /** About half a second at 60 Hz. */
        const val MAX_RESIZE_REDRAWS = 30
    }
}

internal fun packSize(width: Int, height: Int): Long = (width.toLong() shl 32) or (height.toLong() and 0xffffffffL)

/** The smallest rectangle of [aspect] centred over [dstW] × [dstH], covering it: the surface clips what's past its edges. */
private fun coverCenter(aspect: Float, dstW: Int, dstH: Int): RectF =
    centred(aspect, maxOf(dstW.toFloat(), dstH * aspect), dstW, dstH)

private fun centred(aspect: Float, scaledW: Float, dstW: Int, dstH: Int): RectF {
    val scaledH = scaledW / aspect
    val left = (dstW - scaledW) / 2f
    val top = (dstH - scaledH) / 2f
    return RectF(left, top, left + scaledW, top + scaledH)
}
