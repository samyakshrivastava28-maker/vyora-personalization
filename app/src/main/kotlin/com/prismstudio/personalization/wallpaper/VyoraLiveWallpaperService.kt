package com.prismstudio.personalization.wallpaper

import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.WindowManager
import com.prismstudio.personalization.PrismStudioApplication
import com.prismstudio.personalization.core.model.ConfigJson
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import com.prismstudio.personalization.core.model.QualityProfile
import com.prismstudio.personalization.engine.wallpaper.RotationVectorMotionController
import com.prismstudio.personalization.engine.wallpaper.VyoraSceneShaderRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Genuine Android WallpaperService powered by VyoraSceneShaderRenderer and
 * RotationVectorMotionController. Loads persisted LiveCompositionConfig from Room,
 * pauses immediately on invisible, unregisters sensors when hidden, and throttles under Battery Saver.
 */
class VyoraLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = VyoraGlassEngine()

    inner class VyoraGlassEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var renderThread: RenderThread? = null
        private var motionController: RotationVectorMotionController? = null
        private var powerManager: PowerManager? = null

        @Volatile private var activeComposition: LiveCompositionConfig = LiveCompositionConfig()
        @Volatile private var activeQuality: QualityProfile = QualityProfile.BALANCED
        @Volatile private var touchX = 0.5f
        @Volatile private var touchY = 0.44f
        @Volatile private var surfaceWidth = 1080
        @Volatile private var surfaceHeight = 2340

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            motionController = RotationVectorMotionController(applicationContext)

            val app = applicationContext as? PrismStudioApplication ?: return
            scope.launch {
                app.container.preferencesRepository.preferences.collectLatest { prefs ->
                    activeQuality = prefs.qualityProfile
                }
            }
            scope.launch {
                app.container.studioProjectRepository.observeByType("LIVE_SCENE").collectLatest { list ->
                    val latest = list.firstOrNull() ?: return@collectLatest
                    runCatching {
                        val decoded = ConfigJson.decode<LiveCompositionConfig>(latest.configJson)
                        activeComposition = decoded
                        if (isVisible && decoded.scene.gyroEnabled && powerManager?.isPowerSaveMode != true) {
                            motionController?.start()
                        } else {
                            motionController?.stop()
                        }
                    }
                }
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            renderThread = RenderThread(holder).also { it.start() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            @Suppress("DEPRECATION")
            val rotation = (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: 0
            motionController?.setDisplayRotation(rotation)
            renderThread?.updateSize(surfaceWidth, surfaceHeight)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            renderThread?.setVisible(visible)
            if (visible && activeComposition.scene.gyroEnabled && powerManager?.isPowerSaveMode != true) {
                motionController?.start()
            } else {
                motionController?.stop()
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (activeComposition.scene.touchEnabled &&
                (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE)
            ) {
                touchX = (event.x / surfaceWidth.toFloat()).coerceIn(0.1f, 0.9f)
                touchY = 1f - (event.y / surfaceHeight.toFloat()).coerceIn(0.1f, 0.9f)
            }
            super.onTouchEvent(event)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            motionController?.stop()
            renderThread?.shutdown()
            renderThread = null
        }

        override fun onDestroy() {
            super.onDestroy()
            motionController?.stop()
            scope.cancel()
        }

        private inner class RenderThread(private val holder: SurfaceHolder) : Thread("VyoraGLThread") {
            private val running = AtomicBoolean(true)
            private val visible = AtomicBoolean(true)
            @Volatile private var pendingWidth = surfaceWidth
            @Volatile private var pendingHeight = surfaceHeight

            private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
            private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
            private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
            private val renderer = VyoraSceneShaderRenderer(applicationContext)

            fun setVisible(isVisible: Boolean) {
                visible.set(isVisible)
            }

            fun updateSize(w: Int, h: Int) {
                pendingWidth = w
                pendingHeight = h
            }

            fun shutdown() {
                running.set(false)
                interrupt()
                runCatching { join(1000) }
            }

            override fun run() {
                if (!initEgl()) return
                renderer.initGl()
                val startTime = System.nanoTime()

                while (running.get()) {
                    if (!visible.get()) {
                        try {
                            sleep(100)
                        } catch (_: InterruptedException) {
                        }
                        continue
                    }

                    val timeSec = (System.nanoTime() - startTime) / 1_000_000_000f
                    val ctrl = motionController
                    renderer.renderFrame(
                        width = pendingWidth,
                        height = pendingHeight,
                        timeSec = timeSec,
                        composition = activeComposition,
                        axisX = ctrl?.smoothX ?: 0f,
                        axisY = ctrl?.smoothY ?: 0f,
                        axisZ = ctrl?.smoothZ ?: 0f,
                        touchX = touchX,
                        touchY = touchY,
                    )
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    val batterySaver = powerManager?.isPowerSaveMode == true
                    val delayMs = renderer.frameIntervalMs(activeQuality, batterySaver)
                    try {
                        sleep(delayMs)
                    } catch (_: InterruptedException) {
                    }
                }

                renderer.releaseGl()
                releaseEgl()
            }

            private fun initEgl(): Boolean {
                eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
                val version = IntArray(2)
                if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

                val attribList = intArrayOf(
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_NONE,
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfigs = IntArray(1)
                if (!EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)) {
                    return false
                }
                val config = configs[0] ?: return false
                eglContext = EGL14.eglCreateContext(
                    eglDisplay,
                    config,
                    EGL14.EGL_NO_CONTEXT,
                    intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                    0,
                )
                eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, holder, intArrayOf(EGL14.EGL_NONE), 0)
                return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
            }

            private fun releaseEgl() {
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
            }
        }
    }
}
