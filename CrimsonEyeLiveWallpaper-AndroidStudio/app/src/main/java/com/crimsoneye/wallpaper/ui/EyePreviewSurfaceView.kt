package com.crimsoneye.wallpaper.ui

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent
import com.crimsoneye.wallpaper.engine.DeviceSensorController
import com.crimsoneye.wallpaper.engine.EyeRenderer
import com.crimsoneye.wallpaper.settings.SettingsRepository
import com.crimsoneye.wallpaper.settings.WallpaperSettings
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class EyePreviewSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private val eyeRenderer: EyeRenderer
    private val sensorController = DeviceSensorController(context.applicationContext)
    private val settingsRepo = SettingsRepository(context.applicationContext)
    private var latestSettings = WallpaperSettings()

    init {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val isEs3 = am.deviceConfigurationInfo.reqGlEsVersion >= 0x30000
        setEGLContextClientVersion(if (isEs3) 3 else 2)
        preserveEGLContextOnPause = true

        eyeRenderer = EyeRenderer(
            context = context.applicationContext,
            isEs3 = isEs3,
            sensorController = sensorController,
            onAutoIrisAdvance = { nextIdx, nextMs ->
                settingsRepo.persistAutoIrisProgress(nextIdx, nextMs)
            }
        )
        eyeRenderer.isSystemNightMode =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                eyeRenderer.onSurfaceCreated()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                eyeRenderer.onSurfaceChanged(width, height)
            }

            override fun onDrawFrame(gl: GL10?) {
                eyeRenderer.onDrawFrame()
            }
        })

        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun applySettings(settings: WallpaperSettings) {
        latestSettings = settings
        eyeRenderer.settings = settings
        sensorController.start(
            enableGyro = settings.gyroParallaxEnabled,
            enableProximity = settings.proximityReactionEnabled,
            batterySaving = settings.batterySavingMode
        )
    }

    fun setSystemNightMode(isNightMode: Boolean) {
        eyeRenderer.isSystemNightMode = isNightMode
    }

    override fun onResume() {
        super.onResume()
        sensorController.start(
            enableGyro = latestSettings.gyroParallaxEnabled,
            enableProximity = latestSettings.proximityReactionEnabled,
            batterySaving = latestSettings.batterySavingMode
        )
    }

    override fun onPause() {
        sensorController.stop()
        super.onPause()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        eyeRenderer.touchController.onTouchEvent(event)
        return true
    }

    override fun onDetachedFromWindow() {
        sensorController.stop()
        queueEvent { eyeRenderer.release() }
        super.onDetachedFromWindow()
    }
}
