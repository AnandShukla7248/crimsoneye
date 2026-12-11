package com.crimsoneye.wallpaper.engine

import android.opengl.GLES20
import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class EyeGeometry(private val isEs3: Boolean) {

    private val vaoIds = IntArray(1)
    private val vboIds = IntArray(1)
    private var initialized = false

    fun uploadQuad() {
        val quadVertices = floatArrayOf(
            -1.0f, -1.0f, 0.0f, 0.0f,
             1.0f, -1.0f, 1.0f, 0.0f,
            -1.0f,  1.0f, 0.0f, 1.0f,
             1.0f,  1.0f, 1.0f, 1.0f
        )

        val buffer: FloatBuffer = ByteBuffer
            .allocateDirect(quadVertices.size * BYTES_PER_FLOAT)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(quadVertices)
        buffer.position(0)

        GLES20.glGenBuffers(1, vboIds, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboIds[0])
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            quadVertices.size * BYTES_PER_FLOAT,
            buffer,
            GLES20.GL_STATIC_DRAW
        )

        if (isEs3) {
            GLES30.glGenVertexArrays(1, vaoIds, 0)
            GLES30.glBindVertexArray(vaoIds[0])
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboIds[0])
            GLES20.glEnableVertexAttribArray(0)
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0)
            GLES20.glEnableVertexAttribArray(1)
            GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 2 * BYTES_PER_FLOAT)
            GLES30.glBindVertexArray(0)
        }

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        initialized = true
    }

    fun drawQuad(posLoc: Int, uvLoc: Int) {
        if (!initialized) return
        if (isEs3) {
            GLES30.glBindVertexArray(vaoIds[0])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES30.glBindVertexArray(0)
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboIds[0])
            if (posLoc >= 0) {
                GLES20.glEnableVertexAttribArray(posLoc)
                GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 0)
            }
            if (uvLoc >= 0) {
                GLES20.glEnableVertexAttribArray(uvLoc)
                GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, 2 * BYTES_PER_FLOAT)
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            if (posLoc >= 0) GLES20.glDisableVertexAttribArray(posLoc)
            if (uvLoc >= 0) GLES20.glDisableVertexAttribArray(uvLoc)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    fun release() {
        if (!initialized) return
        if (isEs3 && vaoIds[0] != 0) {
            GLES30.glDeleteVertexArrays(1, vaoIds, 0)
            vaoIds[0] = 0
        }
        if (vboIds[0] != 0) {
            GLES20.glDeleteBuffers(1, vboIds, 0)
            vboIds[0] = 0
        }
        initialized = false
    }

    companion object {
        private const val BYTES_PER_FLOAT = 4
        private const val STRIDE_BYTES = 4 * BYTES_PER_FLOAT

        fun generateSphereVertices(stacks: Int = 32, slices: Int = 48, radius: Float = 0.74f): FloatArray {
            val floatsPerVertex = 8
            val out = FloatArray((stacks + 1) * (slices + 1) * floatsPerVertex)
            var idx = 0
            for (i in 0..stacks) {
                val v = i.toFloat() / stacks
                val phi = v * PI
                val sinPhi = sin(phi).toFloat()
                val cosPhi = cos(phi).toFloat()
                for (j in 0..slices) {
                    val u = j.toFloat() / slices
                    val theta = u * 2.0 * PI
                    val nx = sinPhi * cos(theta).toFloat()
                    val ny = cosPhi
                    val nz = sinPhi * sin(theta).toFloat()
                    out[idx++] = nx * radius
                    out[idx++] = ny * radius
                    out[idx++] = nz * radius
                    out[idx++] = nx
                    out[idx++] = ny
                    out[idx++] = nz
                    out[idx++] = u
                    out[idx++] = v
                }
            }
            return out
        }
    }
}
