package com.crimsoneye.wallpaper.engine

import android.content.Context
import android.opengl.GLES20
import android.util.Log
import androidx.annotation.RawRes

class ShaderProgram(
    context: Context,
    @RawRes vertexResId: Int,
    @RawRes fragmentResId: Int
) {
    val programId: Int

    init {
        val vertexSrc = readRawText(context, vertexResId)
        val fragmentSrc = readRawText(context, fragmentResId)
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)

        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)

        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        val status = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(programId)
            GLES20.glDeleteProgram(programId)
            throw IllegalStateException("OpenGL shader link failed: $log")
        }
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    fun getUniformLocation(name: String): Int = GLES20.glGetUniformLocation(programId, name)

    fun getAttribLocation(name: String): Int = GLES20.glGetAttribLocation(programId, name)

    fun release() {
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
        }
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile error: $log")
            GLES20.glDeleteShader(shader)
            throw IllegalStateException("OpenGL shader compile failed: $log")
        }
        return shader
    }

    private fun readRawText(context: Context, @RawRes resId: Int): String {
        return context.resources.openRawResource(resId).bufferedReader().use { it.readText() }
    }

    companion object {
        private const val TAG = "CrimsonEyeShader"
    }
}
