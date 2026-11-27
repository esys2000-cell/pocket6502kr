package com.rainbowdev.pocket.ui

import android.content.Context
import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Draws the emulator picture with OpenGL ES 2.0, through a fragment shader.
 *
 * One EGL context per surface, used only on the render thread. One texture
 * the size of the frame, updated in place each new frame; one rectangle.
 * [create] returns null if OpenGL can't start, and the caller then draws
 * with a Canvas instead.
 */
internal class GlFrameRenderer private constructor(
    private val display: EGLDisplay,
    private val context: EGLContext,
    private val surface: EGLSurface,
    private val passThrough: ShaderProgram,
    /** Compiled effects by shader id; one that failed to compile is absent. */
    private val effects: Map<String, ShaderProgram>,
    /** VIEW → MAGNIFIER's lens; null if it failed to compile (no lens is drawn). */
    private val lensProgram: LensProgram?
) {
    private var texture = 0
    private var textureWidth = 0
    private var textureHeight = 0
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(QUAD.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(QUAD).position(0) }

    /** Size of the surface in pixels, as EGL reports it. */
    fun surfaceSize(): Pair<Int, Int> {
        val size = IntArray(1)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0)
        val width = size[0]
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 0)
        return width to size[0]
    }

    /**
     * Clears to black, draws [bitmap] into [left, top, width, height]
     * (pixels from the top left of a [surfaceWidth] × [surfaceHeight]
     * buffer, as [surfaceSize] reported) with [shaderId]'s shader, and
     * [lens] over it if there's one (VIEW → MAGNIFIER), and shows it.
     * Unknown or failed shaders draw like OFF. [uploadNew] is false when
     * the texture already holds this bitmap's pixels. Returns false if the
     * surface can no longer be used.
     */
    fun draw(
        bitmap: Bitmap?, uploadNew: Boolean, shaderId: String, values: FloatArray,
        surfaceWidth: Int, surfaceHeight: Int,
        left: Int, top: Int, width: Int, height: Int,
        lens: LensLook?
    ): Boolean {
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (bitmap != null && !bitmap.isRecycled && width > 0 && height > 0) {
            upload(bitmap, uploadNew)
            // GL's origin is the bottom left; the view's is the top left.
            GLES20.glViewport(left, surfaceHeight - top - height, width, height)
            val effect = effects[shaderId]
            if (effect != null) effect.draw(texture, quad, values, textureWidth, textureHeight, width, height)
            else passThrough.draw(texture, quad, NO_VALUES, textureWidth, textureHeight, width, height)
            if (lens != null) {
                val picture = Placement(left.toFloat(), top.toFloat(), width.toFloat(), height.toFloat())
                lensProgram?.draw(texture, LensGeometry(picture, lens.zoom, lens.place), lens, textureWidth, textureHeight, surfaceHeight)
            }
        }
        return EGL14.eglSwapBuffers(display, surface)
    }

    private fun upload(bitmap: Bitmap, uploadNew: Boolean) {
        val sizeChanged = texture == 0 || bitmap.width != textureWidth || bitmap.height != textureHeight
        if (sizeChanged) {
            if (texture == 0) texture = newTexture()
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            textureWidth = bitmap.width
            textureHeight = bitmap.height
        } else if (uploadNew) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
        }
    }

    /** Frees the GL objects and the context. Call on the render thread. */
    fun release() {
        if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        texture = 0
        passThrough.release()
        lensProgram?.release()
        effects.values.forEach { it.release() }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, surface)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }

    private fun newTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        // Linear filtering, like the Canvas path's FILTER_BITMAP_FLAG.
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    companion object {
        private const val TAG = "PocketGL"
        private val NO_VALUES = FloatArray(0)

        /** x, y (clip space), u, v (texture, top left = 0,0). */
        private val QUAD = floatArrayOf(
            -1f, -1f, 0f, 1f,
            1f, -1f, 1f, 1f,
            -1f, 1f, 0f, 0f,
            1f, 1f, 1f, 0f
        )

        /** Sets up OpenGL ES 2.0 on [window], or returns null if it can't. */
        fun create(context: Context, window: Surface): GlFrameRenderer? {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return fail("no EGL display")
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return fail("eglInitialize")
            val config = chooseConfig(display) ?: return fail("no EGL config")
            val eglContext = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            if (eglContext == null || eglContext == EGL14.EGL_NO_CONTEXT) return fail("eglCreateContext")
            val eglSurface = try {
                EGL14.eglCreateWindowSurface(display, config, window, intArrayOf(EGL14.EGL_NONE), 0)
            } catch (e: Exception) {
                null
            }
            if (eglSurface == null || eglSurface == EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroyContext(display, eglContext)
                return fail("eglCreateWindowSurface")
            }
            if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)) {
                EGL14.eglDestroySurface(display, eglSurface)
                EGL14.eglDestroyContext(display, eglContext)
                return fail("eglMakeCurrent")
            }
            // Draw at most once per display refresh; the vsync loop paces frames.
            EGL14.eglSwapInterval(display, 1)
            val program = ShaderProgram.create(context, ShaderCatalog.OFF)
            if (program == null) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(display, eglSurface)
                EGL14.eglDestroyContext(display, eglContext)
                return fail("pass-through shader")
            }
            // A failed effect is logged and left out, so it draws like OFF.
            val effects = ShaderCatalog.all
                .filter { it != ShaderCatalog.OFF }
                .mapNotNull { spec ->
                    ShaderProgram.create(context, spec)?.let { spec.id to it }
                        ?: run { Log.w(TAG, "shader '${spec.id}' unavailable; drawing it as OFF"); null }
                }
                .toMap()
            val lens = LensProgram.create(context) ?: run { Log.w(TAG, "the magnifier's lens is unavailable"); null }
            return GlFrameRenderer(display, eglContext, eglSurface, program, effects, lens)
        }

        private fun chooseConfig(display: EGLDisplay): EGLConfig? {
            val attributes = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 0,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            if (!EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0)) return null
            return if (count[0] > 0) configs[0] else null
        }

        private fun fail(step: String): GlFrameRenderer? {
            Log.w(TAG, "OpenGL unavailable ($step, EGL error 0x${Integer.toHexString(EGL14.eglGetError())}); using Canvas")
            return null
        }
    }
}
