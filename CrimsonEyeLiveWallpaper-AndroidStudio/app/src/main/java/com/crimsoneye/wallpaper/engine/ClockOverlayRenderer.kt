package com.crimsoneye.wallpaper.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.text.format.DateFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders a crisp, centered middle-upper Time & Date display using a cached Android Canvas
 * Bitmap uploaded to an OpenGL ES texture only when the minute, date, theme, or width changes.
 */
class ClockOverlayRenderer(private val context: Context) {

    private var programId = 0
    private var textureId = 0
    private var aPosLoc = -1
    private var aUvLoc = -1
    private var uTexLoc = -1

    private var vertexBuffer: FloatBuffer? = null
    private var lastMinuteKey: String = ""
    private var lastLightMode: Boolean? = null
    private var lastSurfaceW: Int = -1
    private var lastSurfaceH: Int = -1

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }

    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun initGl() {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SRC)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SRC)
        if (vs == 0 || fs == 0) return

        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
        aUvLoc = GLES20.glGetAttribLocation(programId, "aUv")
        uTexLoc = GLES20.glGetUniformLocation(programId, "uTex")

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        textureId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

        vertexBuffer = ByteBuffer.allocateDirect(16 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
    }

    fun draw(surfaceWidth: Int, surfaceHeight: Int, isLightMode: Boolean) {
        if (programId == 0 || textureId == 0 || surfaceWidth <= 0 || surfaceHeight <= 0) return

        val now = Date()
        val timePattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        val timeText = SimpleDateFormat(timePattern, Locale.getDefault()).format(now)
        val dateText = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now)
        val minuteKey = "$timeText|$dateText"

        val layoutChanged = surfaceWidth != lastSurfaceW || surfaceHeight != lastSurfaceH
        if (minuteKey != lastMinuteKey || isLightMode != lastLightMode || layoutChanged) {
            updateClockTexture(timeText, dateText, surfaceWidth, surfaceHeight, isLightMode)
            lastMinuteKey = minuteKey
            lastLightMode = isLightMode
            lastSurfaceW = surfaceWidth
            lastSurfaceH = surfaceHeight
        }

        val vb = vertexBuffer ?: return

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(uTexLoc, 0)

        vb.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 16, vb)

        vb.position(2)
        GLES20.glEnableVertexAttribArray(aUvLoc)
        GLES20.glVertexAttribPointer(aUvLoc, 2, GLES20.GL_FLOAT, false, 16, vb)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aUvLoc)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun updateClockTexture(
        timeText: String,
        dateText: String,
        surfaceWidth: Int,
        surfaceHeight: Int,
        isLightMode: Boolean
    ) {
        val minDim = minOf(surfaceWidth, surfaceHeight).toFloat()
        val texW = (minDim * 0.84f).toInt().coerceIn(256, 1024)
        val texH = (texW * 0.34f).toInt().coerceIn(96, 384)

        val bitmap = Bitmap.createBitmap(texW, texH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val timeSize = texH * 0.56f
        val dateSize = texH * 0.17f

        if (isLightMode) {
            timePaint.color = Color.parseColor("#0F172A")
            timePaint.setShadowLayer(10f, 0f, 2f, Color.parseColor("#B3FFFFFF"))
            datePaint.color = Color.parseColor("#334155")
            datePaint.setShadowLayer(8f, 0f, 1f, Color.parseColor("#99FFFFFF"))
        } else {
            timePaint.color = Color.parseColor("#F4F4F5")
            timePaint.setShadowLayer(14f, 0f, 3f, Color.parseColor("#CC000000"))
            datePaint.color = Color.parseColor("#E4E4E7")
            datePaint.setShadowLayer(10f, 0f, 2f, Color.parseColor("#BF000000"))
        }

        timePaint.textSize = timeSize
        datePaint.textSize = dateSize

        val cx = texW * 0.5f
        val timeBaseline = texH * 0.58f
        val dateBaseline = texH * 0.84f

        canvas.drawText(timeText, cx, timeBaseline, timePaint)
        canvas.drawText(dateText, cx, dateBaseline, datePaint)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        bitmap.recycle()

        // Position centered horizontally in the middle-upper region (~9.5% below top edge)
        val quadW = (texW.toFloat() / surfaceWidth.toFloat()) * 2.0f
        val quadH = (texH.toFloat() / surfaceHeight.toFloat()) * 2.0f
        val left = -quadW * 0.5f
        val right = quadW * 0.5f
        val top = 1.0f - 0.19f
        val bottom = top - quadH

        val verts = floatArrayOf(
            left, bottom, 0f, 1f,
            right, bottom, 1f, 1f,
            left, top, 0f, 0f,
            right, top, 1f, 0f
        )
        vertexBuffer?.apply {
            clear()
            put(verts)
            position(0)
        }
    }

    fun release() {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
        lastMinuteKey = ""
        lastLightMode = null
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val VERTEX_SRC = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            varying vec2 vUv;
            uniform sampler2D uTex;
            void main() {
                gl_FragColor = texture2D(uTex, vUv);
            }
        """
    }
}
