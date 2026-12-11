package com.crimsoneye.wallpaper.service

import android.content.SharedPreferences
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.crimsoneye.wallpaper.engine.DeviceSensorController
import com.crimsoneye.wallpaper.engine.EyeRenderer
import com.crimsoneye.wallpaper.engine.TouchController
import com.crimsoneye.wallpaper.settings.SettingsRepository
import com.crimsoneye.wallpaper.settings.WallpaperSettings

/**
 * Dedicated EGL14 rendering engine for WallpaperService.
 * - Requests OpenGL ES 3.0 first, falling back cleanly to OpenGL ES 2.0 if needed.
 * - Responds live to Android system Dark/Light theme configuration changes.
 * - Registers Gyroscope & Proximity sensors strictly while visible for low battery draw.
 * - Renders an optional toggleable centered middle-upper Time & Date overlay.
 */
class CrimsonEyeWallpaperEngine(
    private val service: CrimsonEyeWallpaperService
) : WallpaperService.Engine() {

    private val settingsRepo = SettingsRepository(service)
    private val touchController = TouchController()
    private val sensorController = DeviceSensorController(service)
    private var renderThread: GLRenderThread? = null
    private var isEngineVisible: Boolean = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val updated = settingsRepo.load()
        renderThread?.updateSettings(updated)
        if (isEngineVisible) {
            sensorController.start(
                enableGyro = updated.gyroParallaxEnabled,
                enableProximity = updated.proximityReactionEnabled,
                batterySaving = updated.batterySavingMode
            )
        }
    }

    override fun onCreate(surfaceHolder: SurfaceHolder) {
        super.onCreate(surfaceHolder)
        setTouchEventsEnabled(true)
        service.registerEngine(this)
        settingsRepo.registerListener(prefsListener)
    }

    override fun onSurfaceCreated(holder: SurfaceHolder) {
        super.onSurfaceCreated(holder)
        val initial = settingsRepo.load()
        val thread = GLRenderThread(
            service = service,
            surfaceHolder = holder,
            touchController = touchController,
            sensorController = sensorController,
            settingsRepo = settingsRepo,
            initialSettings = initial,
            initialNightMode = service.isSystemNightMode()
        )
        renderThread = thread
        thread.start()
    }

    override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        super.onSurfaceChanged(holder, format, width, height)
        renderThread?.onSurfaceResized(width, height)
    }

    override fun onVisibilityChanged(visible: Boolean) {
        super.onVisibilityChanged(visible)
        isEngineVisible = visible
        if (visible) {
            val s = settingsRepo.load()
            renderThread?.updateSettings(s)
            renderThread?.updateSystemNightMode(service.isSystemNightMode())
            sensorController.start(
                enableGyro = s.gyroParallaxEnabled,
                enableProximity = s.proximityReactionEnabled,
                batterySaving = s.batterySavingMode
            )
        } else {
            sensorController.stop()
        }
        renderThread?.setVisible(visible)
    }

    internal fun onSystemNightModeChanged(isNightMode: Boolean) {
        renderThread?.updateSystemNightMode(isNightMode)
    }

    override fun onTouchEvent(event: MotionEvent) {
        super.onTouchEvent(event)
        touchController.onTouchEvent(event)
    }

    override fun onSurfaceDestroyed(holder: SurfaceHolder) {
        super.onSurfaceDestroyed(holder)
        sensorController.stop()
        renderThread?.requestStopAndJoin()
        renderThread = null
    }

    override fun onDestroy() {
        isEngineVisible = false
        sensorController.stop()
        service.unregisterEngine(this)
        settingsRepo.unregisterListener(prefsListener)
        renderThread?.requestStopAndJoin()
        renderThread = null
        super.onDestroy()
    }

    private class GLRenderThread(
        private val service: CrimsonEyeWallpaperService,
        private val surfaceHolder: SurfaceHolder,
        private val touchController: TouchController,
        private val sensorController: DeviceSensorController,
        private val settingsRepo: SettingsRepository,
        initialSettings: WallpaperSettings,
        initialNightMode: Boolean
    ) : Thread("CrimsonEye-GLThread") {

        private val stateLock = Object()
        @Volatile private var running = true
        @Volatile private var visible = true
        @Volatile private var currentSettings = initialSettings
        @Volatile private var systemNightMode = initialNightMode
        @Volatile private var pendingWidth = 0
        @Volatile private var pendingHeight = 0
        @Volatile private var sizeDirty = false

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var isEs3 = false

        fun updateSettings(next: WallpaperSettings) {
            currentSettings = next
        }

        fun updateSystemNightMode(isNightMode: Boolean) {
            systemNightMode = isNightMode
        }

        fun onSurfaceResized(width: Int, height: Int) {
            synchronized(stateLock) {
                pendingWidth = width
                pendingHeight = height
                sizeDirty = true
                stateLock.notifyAll()
            }
        }

        fun setVisible(isVisible: Boolean) {
            synchronized(stateLock) {
                visible = isVisible
                stateLock.notifyAll()
            }
        }

        fun requestStopAndJoin() {
            synchronized(stateLock) {
                running = false
                stateLock.notifyAll()
            }
            try {
                join(1500L)
            } catch (_: InterruptedException) {
                interrupt()
            }
        }

        override fun run() {
            if (!initEgl()) {
                Log.e(TAG, "Unable to initialize EGL context for Crimson Eye wallpaper.")
                return
            }

            val renderer = EyeRenderer(
                context = service,
                isEs3 = isEs3,
                touchController = touchController,
                sensorController = sensorController,
                onAutoIrisAdvance = { nextIdx, nextMs ->
                    currentSettings = currentSettings.copy(
                        autoIrisCurrentIndex = nextIdx,
                        autoIrisLastChangeMs = nextMs
                    )
                    settingsRepo.persistAutoIrisProgress(nextIdx, nextMs)
                }
            )
            renderer.settings = currentSettings
            renderer.isSystemNightMode = systemNightMode
            renderer.onSurfaceCreated()

            try {
                while (running) {
                    var shouldWait = false
                    var w = 0
                    var h = 0
                    var resizeNow = false

                    synchronized(stateLock) {
                        while (running && !visible) {
                            shouldWait = true
                            try {
                                stateLock.wait()
                            } catch (_: InterruptedException) {
                                running = false
                            }
                        }
                        if (sizeDirty) {
                            w = pendingWidth
                            h = pendingHeight
                            sizeDirty = false
                            resizeNow = true
                        }
                    }

                    if (!running) break
                    if (shouldWait) {
                        renderer.resetFrameClock()
                    }
                    if (resizeNow && w > 0 && h > 0) {
                        renderer.onSurfaceChanged(w, h)
                    }

                    val frameStartMs = SystemClock.uptimeMillis()
                    renderer.settings = currentSettings
                    renderer.isSystemNightMode = systemNightMode
                    renderer.onDrawFrame()
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    val targetFps = currentSettings.effectiveFps.coerceIn(15, 60)
                    val targetFrameMs = 1000L / targetFps
                    val elapsedMs = SystemClock.uptimeMillis() - frameStartMs
                    val sleepMs = targetFrameMs - elapsedMs
                    if (sleepMs > 1L) {
                        try {
                            sleep(sleepMs)
                        } catch (_: InterruptedException) {
                            break
                        }
                    }
                }
            } finally {
                renderer.release()
                releaseEgl()
            }
        }

        private fun initEgl(): Boolean {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay === EGL14.EGL_NO_DISPLAY) return false

            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

            val configEs3 = chooseEglConfig(EGL_OPENGL_ES3_BIT_KHR)
            val chosenConfig: EGLConfig = if (configEs3 != null) {
                val ctx3 = createContext(configEs3, 3)
                if (ctx3 !== EGL14.EGL_NO_CONTEXT) {
                    eglContext = ctx3
                    isEs3 = true
                    configEs3
                } else {
                    isEs3 = false
                    chooseEglConfig(EGL14.EGL_OPENGL_ES2_BIT) ?: return false
                }
            } else {
                isEs3 = false
                chooseEglConfig(EGL14.EGL_OPENGL_ES2_BIT) ?: return false
            }

            if (eglContext === EGL14.EGL_NO_CONTEXT) {
                eglContext = createContext(chosenConfig, 2)
                if (eglContext === EGL14.EGL_NO_CONTEXT) return false
            }

            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                chosenConfig,
                surfaceHolder,
                surfaceAttribs,
                0
            )
            if (eglSurface === EGL14.EGL_NO_SURFACE) return false

            return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }

        private fun chooseEglConfig(renderableType: Int): EGLConfig? {
            val attribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, renderableType,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            val ok = EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0)
            return if (ok && numConfigs[0] > 0) configs[0] else null
        }

        private fun createContext(config: EGLConfig, clientVersion: Int): EGLContext {
            val attribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, clientVersion,
                EGL14.EGL_NONE
            )
            return EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, attribs, 0)
        }

        private fun releaseEgl() {
            if (eglDisplay !== EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (eglSurface !== EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                }
                if (eglContext !== EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
            eglSurface = EGL14.EGL_NO_SURFACE
            eglContext = EGL14.EGL_NO_CONTEXT
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }

        companion object {
            private const val TAG = "CrimsonEyeEngine"
            private const val EGL_OPENGL_ES3_BIT_KHR = 0x00000040
        }
    }
}
