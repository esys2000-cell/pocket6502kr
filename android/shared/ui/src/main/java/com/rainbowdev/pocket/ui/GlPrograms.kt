package com.rainbowdev.pocket.ui

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import androidx.annotation.RawRes

/** Builds the renderer's shader programs; on the render thread only. */
internal object GlPrograms {
    private const val TAG = "PocketGL"

    /**
     * The shared vertex shader linked with [fragment] (shader_common.glsl
     * in front of it), or null, logged as [id], if either fails.
     */
    fun link(context: Context, id: String, @RawRes fragment: Int): Int? {
        val vertex = compile(GLES20.GL_VERTEX_SHADER, id, read(context, R.raw.shader_vertex)) ?: return null
        // GLSL ES 1.0 has no #include: the shared declarations go in front.
        val fragmentShader = compile(GLES20.GL_FRAGMENT_SHADER, id, read(context, R.raw.shader_common) + "\n" + read(context, fragment))
        if (fragmentShader == null) {
            GLES20.glDeleteShader(vertex)
            return null
        }
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertex)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)
        // The program keeps what it needs; the shaders can go.
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragmentShader)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            Log.w(TAG, "shader '$id' didn't link: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return null
        }
        return program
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
