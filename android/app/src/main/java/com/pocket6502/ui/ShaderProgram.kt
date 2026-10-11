package com.pocket6502.ui

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import androidx.annotation.RawRes
import com.pocket6502.R
import com.pocket6502.core.ShaderSpec
import java.nio.FloatBuffer

/** A compiled shader program, used on the render thread only. */
internal class ShaderProgram private constructor(
    private val program: Int,
    private val position: Int,
    private val texCoord: Int,
    private val frame: Int,
    private val textureSize: Int,
    private val outputSize: Int,
    /** Uniform locations, in the spec's settings order. */
    private val settingLocations: IntArray
) {
    /**
     * Draws the 4-vertex strip in [quad] (x, y, u, v) with [texture], whose
     * size is [textureWidth] × [textureHeight], into a drawing area of
     * [outputWidth] × [outputHeight] pixels. [values] are the settings'
     * uniform values, in the spec's order.
     */
    fun draw(
        texture: Int, quad: FloatBuffer, values: FloatArray,
        textureWidth: Int, textureHeight: Int, outputWidth: Int, outputHeight: Int
    ) {
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(frame, 0)
        // A shader that doesn't use a uniform has location -1, which GL ignores.
        GLES20.glUniform2f(textureSize, textureWidth.toFloat(), textureHeight.toFloat())
        GLES20.glUniform2f(outputSize, outputWidth.toFloat(), outputHeight.toFloat())
        for (i in settingLocations.indices) {
            if (i < values.size) GLES20.glUniform1f(settingLocations[i], values[i])
        }
        quad.position(0)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, STRIDE, quad)
        GLES20.glEnableVertexAttribArray(position)
        quad.position(2)
        GLES20.glVertexAttribPointer(texCoord, 2, GLES20.GL_FLOAT, false, STRIDE, quad)
        GLES20.glEnableVertexAttribArray(texCoord)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun release() = GLES20.glDeleteProgram(program)

    companion object {
        private const val TAG = "Pocket6502GL"
        private const val STRIDE = 4 * 4

        /** Compiles [spec] with the shared vertex shader, or returns null. */
        fun create(context: Context, spec: ShaderSpec): ShaderProgram? {
            val vertex = compile(GLES20.GL_VERTEX_SHADER, spec.id, read(context, R.raw.shader_vertex))
                ?: return null
            // GLSL ES 1.0 has no #include: the shared declarations go in front.
            val fragmentSource = read(context, R.raw.shader_common) + "\n" + read(context, spec.fragmentShader)
            val fragment = compile(GLES20.GL_FRAGMENT_SHADER, spec.id, fragmentSource)
            if (fragment == null) {
                GLES20.glDeleteShader(vertex)
                return null
            }
            val program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vertex)
            GLES20.glAttachShader(program, fragment)
            GLES20.glLinkProgram(program)
            // The program keeps what it needs; the shaders can go.
            GLES20.glDeleteShader(vertex)
            GLES20.glDeleteShader(fragment)
            val linked = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
            if (linked[0] == 0) {
                Log.w(TAG, "shader '${spec.id}' didn't link: ${GLES20.glGetProgramInfoLog(program)}")
                GLES20.glDeleteProgram(program)
                return null
            }
            return ShaderProgram(
                program,
                GLES20.glGetAttribLocation(program, "aPosition"),
                GLES20.glGetAttribLocation(program, "aTexCoord"),
                GLES20.glGetUniformLocation(program, "uFrame"),
                GLES20.glGetUniformLocation(program, "uTextureSize"),
                GLES20.glGetUniformLocation(program, "uOutputSize"),
                spec.settings.map { GLES20.glGetUniformLocation(program, it.uniform) }.toIntArray()
            )
        }

        private fun read(context: Context, @RawRes source: Int): String =
            context.resources.openRawResource(source).bufferedReader().use { it.readText() }

        private fun compile(type: Int, id: String, text: String): Int? {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, text)
            GLES20.glCompileShader(shader)
            val compiled = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
            if (compiled[0] == 0) {
                Log.w(TAG, "shader '$id' didn't compile: ${GLES20.glGetShaderInfoLog(shader)}")
                GLES20.glDeleteShader(shader)
                return null
            }
            return shader
        }
    }
}
