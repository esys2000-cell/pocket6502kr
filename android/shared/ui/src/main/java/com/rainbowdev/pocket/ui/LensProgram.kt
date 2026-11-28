package com.rainbowdev.pocket.ui

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import com.rainbowdev.pocket.core.FrameLines
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.roundToInt

/**
 * How VIEW → MAGNIFIER's lens is drawn: [zoom] at [place], [size] big, with
 * the room its [controls] need ([LensGeometry]), reading the frame's lines
 * as [lines] says they're drawn,
 * with a border [borderPx] wide in [borderArgb] and corners [cornerPx] round.
 */
internal data class LensLook(
    val zoom: LensZoom,
    val place: LensPlace,
    val size: LensSize,
    val controls: LensControlsRoom,
    val lines: FrameLines,
    val borderArgb: Int,
    val borderPx: Float,
    val cornerPx: Float
) {
    /** This lens on a picture drawn at [picture]. */
    fun on(picture: Placement) = LensGeometry(picture, zoom, place, size, controls)
}

/** The lens's shader program (shader_lens.glsl), used on the render thread only. */
internal class LensProgram private constructor(private val program: Int) {
    private val position = GLES20.glGetAttribLocation(program, "aPosition")
    private val texCoord = GLES20.glGetAttribLocation(program, "aTexCoord")
    private val frame = GLES20.glGetUniformLocation(program, "uFrame")
    private val textureSize = GLES20.glGetUniformLocation(program, "uTextureSize")
    private val outputSize = GLES20.glGetUniformLocation(program, "uOutputSize")
    private val lensRect = GLES20.glGetUniformLocation(program, "uLensRect")
    private val cornerRadius = GLES20.glGetUniformLocation(program, "uCornerRadius")
    private val borderWidth = GLES20.glGetUniformLocation(program, "uBorderWidth")
    private val borderColor = GLES20.glGetUniformLocation(program, "uBorderColor")
    private val lineGap = GLES20.glGetUniformLocation(program, "uLineGap")
    /** x, y (clip space), u, v (the strip, in the frame's texture): refilled for each draw. */
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(4 * 4 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    /**
     * Draws [lens] as [look] says, from [texture] (the frame, [textureWidth]
     * × [textureHeight]), on a surface [surfaceHeight] pixels high, over
     * what's drawn there.
     */
    fun draw(texture: Int, lens: LensGeometry, look: LensLook, textureWidth: Int, textureHeight: Int, surfaceHeight: Int) {
        val box = lens.lens
        val strip = lens.strip
        val left = box.left.roundToInt()
        val width = box.width.roundToInt()
        val height = box.height.roundToInt()
        // GL's origin is the bottom left; the surface's is the top left.
        val bottom = surfaceHeight - box.top.roundToInt() - height
        if (width <= 0 || height <= 0) return
        GLES20.glViewport(left, bottom, width, height)
        val u0 = strip.left
        val u1 = strip.left + strip.width
        val vTop = strip.top
        val vBottom = strip.top + strip.height
        quad.clear()
        quad.put(floatArrayOf(-1f, -1f, u0, vBottom, 1f, -1f, u1, vBottom, -1f, 1f, u0, vTop, 1f, 1f, u1, vTop)).position(0)

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(frame, 0)
        GLES20.glUniform2f(textureSize, textureWidth.toFloat(), textureHeight.toFloat())
        // The size the whole frame would have at this magnification, for sharpUv.
        GLES20.glUniform2f(outputSize, width / strip.width, height / strip.height)
        GLES20.glUniform4f(lensRect, left.toFloat(), bottom.toFloat(), width.toFloat(), height.toFloat())
        GLES20.glUniform1f(cornerRadius, look.cornerPx)
        GLES20.glUniform1f(borderWidth, look.borderPx)
        val argb = look.borderArgb
        GLES20.glUniform4f(borderColor, Color.red(argb) / 255f, Color.green(argb) / 255f, Color.blue(argb) / 255f, 1f)
        GLES20.glUniform1f(lineGap, if (look.lines == FrameLines.PICTURE_THEN_GAP) 1f else 0f)
        quad.position(0)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, STRIDE, quad)
        GLES20.glEnableVertexAttribArray(position)
        quad.position(2)
        GLES20.glVertexAttribPointer(texCoord, 2, GLES20.GL_FLOAT, false, STRIDE, quad)
        GLES20.glEnableVertexAttribArray(texCoord)
        // The rounded corners' edges blend into the picture under them.
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    fun release() = GLES20.glDeleteProgram(program)

    companion object {
        private const val STRIDE = 4 * 4

        /** Compiles the lens's program, or returns null (the lens then isn't drawn). */
        fun create(context: Context): LensProgram? = GlPrograms.link(context, "lens", R.raw.shader_lens)?.let(::LensProgram)
    }
}
