package com.prismstudio.personalization.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.cos
import kotlin.math.sin

/**
 * Genuine Android WallpaperService rendering animated fluid caustics, a live working clock
 * texture, gyroscope tilt parallax, touch responsiveness, and charles-liquid-glass prism refraction.
 */
class VyoraLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = VyoraGlassEngine()

    inner class VyoraGlassEngine : Engine(), SensorEventListener {
        private var renderThread: RenderThread? = null
        private var sensorManager: SensorManager? = null
        private var rotationSensor: Sensor? = null

        @Volatile private var tiltX = 0f
        @Volatile private var tiltY = 0f
        @Volatile private var touchX = 0.5f
        @Volatile private var touchY = 0.44f
        @Volatile private var surfaceWidth = 1080
        @Volatile private var surfaceHeight = 2340

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            renderThread = RenderThread(holder).also { it.start() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            renderThread?.updateSize(surfaceWidth, surfaceHeight)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            renderThread?.setVisible(visible)
            if (visible) {
                rotationSensor?.let {
                    sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                }
            } else {
                sensorManager?.unregisterListener(this)
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN ||
                event.actionMasked == MotionEvent.ACTION_MOVE
            ) {
                touchX = (event.x / surfaceWidth.toFloat()).coerceIn(0.15f, 0.85f)
                touchY = (event.y / surfaceHeight.toFloat()).coerceIn(0.15f, 0.85f)
            }
            super.onTouchEvent(event)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            sensorManager?.unregisterListener(this)
            renderThread?.shutdown()
            renderThread = null
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR && event.values.size >= 3) {
                tiltX = (event.values[1] * 0.25f).coerceIn(-0.18f, 0.18f)
                tiltY = (event.values[0] * 0.25f).coerceIn(-0.18f, 0.18f)
            } else if (event.values.size >= 2) {
                tiltX = (event.values[0] * 0.02f).coerceIn(-0.18f, 0.18f)
                tiltY = (event.values[1] * 0.02f).coerceIn(-0.18f, 0.18f)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        private inner class RenderThread(private val holder: SurfaceHolder) : Thread("VyoraGLThread") {
            private val running = AtomicBoolean(true)
            private val visible = AtomicBoolean(true)
            @Volatile private var pendingWidth = surfaceWidth
            @Volatile private var pendingHeight = surfaceHeight

            private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
            private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
            private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

            private var program = 0
            private var clockTexId = 0
            private var lastClockMinute = ""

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
                initGl()
                val startTime = System.nanoTime()

                while (running.get()) {
                    if (!visible.get()) {
                        try {
                            sleep(80)
                        } catch (_: InterruptedException) {
                        }
                        continue
                    }

                    val w = pendingWidth
                    val h = pendingHeight
                    GLES20.glViewport(0, 0, w, h)
                    updateClockTextureIfNeeded()

                    val timeSec = (System.nanoTime() - startTime) / 1_000_000_000f
                    drawFrame(w.toFloat(), h.toFloat(), timeSec)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    try {
                        sleep(16)
                    } catch (_: InterruptedException) {
                    }
                }

                releaseGl()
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

            private fun initGl() {
                val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
                val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
                program = GLES20.glCreateProgram().also {
                    GLES20.glAttachShader(it, vs)
                    GLES20.glAttachShader(it, fs)
                    GLES20.glLinkProgram(it)
                }

                val textures = IntArray(1)
                GLES20.glGenTextures(1, textures, 0)
                clockTexId = textures[0]
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, clockTexId)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            }

            private fun updateClockTextureIfNeeded() {
                val now = Date()
                val minuteKey = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
                if (minuteKey == lastClockMinute) return
                lastClockMinute = minuteKey

                val dateText = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
                val bmp = Bitmap.createBitmap(768, 384, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.TRANSPARENT)

                val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 188f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    letterSpacing = -0.04f
                }
                canvas.drawText(minuteKey, 384f, 224f, timePaint)

                val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(103, 232, 249)
                    textSize = 38f
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.16f
                }
                canvas.drawText(dateText, 384f, 294f, datePaint)

                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, clockTexId)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                bmp.recycle()
            }

            private fun drawFrame(w: Float, h: Float, timeSec: Float) {
                GLES20.glUseProgram(program)

                val posLoc = GLES20.glGetAttribLocation(program, "aPos")
                GLES20.glEnableVertexAttribArray(posLoc)
                GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadBuffer)

                GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uRes"), w, h)
                GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), timeSec)
                GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uTilt"), tiltX, tiltY)
                GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uLens"), touchX, touchY)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, clockTexId)
                GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uClockTex"), 0)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            }

            private fun compileShader(type: Int, src: String): Int {
                val id = GLES20.glCreateShader(type)
                GLES20.glShaderSource(id, src)
                GLES20.glCompileShader(id)
                return id
            }

            private fun releaseGl() {
                if (clockTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(clockTexId), 0)
                if (program != 0) GLES20.glDeleteProgram(program)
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

    companion object {
        private val quadCoords = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(quadCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quadCoords)
                position(0)
            }

        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision highp float;
            varying vec2 vUv;
            uniform vec2 uRes;
            uniform float uTime;
            uniform vec2 uTilt;
            uniform vec2 uLens;
            uniform sampler2D uClockTex;

            float sdRoundedBox(vec2 p, vec2 b, float r) {
                vec2 q = abs(p) - b + r;
                return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
            }

            vec3 sampleScene(vec2 uv) {
                vec2 p = (uv - 0.5) * vec2(uRes.x / uRes.y, 1.0);
                vec2 shift = uTilt * 0.65;
                float t = uTime * 0.35;

                // Animated fluid cyan-violet-obsidian caustics
                float w1 = sin(p.x * 3.2 + t + shift.x * 4.0) * cos(p.y * 2.8 - t * 0.8);
                float w2 = sin((p.x + p.y) * 4.1 - t * 1.1 + shift.y * 4.0);
                float orb1 = exp(-dot(p - vec2(-0.18 + shift.x, 0.16 - shift.y), p - vec2(-0.18 + shift.x, 0.16 - shift.y)) * 3.5);
                float orb2 = exp(-dot(p - vec2(0.22 - shift.x, -0.22 + shift.y), p - vec2(0.22 - shift.x, -0.22 + shift.y)) * 3.2);

                vec3 col = vec3(0.015, 0.02, 0.04);
                col += vec3(0.08, 0.45, 0.58) * (orb1 * 0.9 + max(w1, 0.0) * 0.22);
                col += vec3(0.42, 0.15, 0.65) * (orb2 * 0.9 + max(w2, 0.0) * 0.20);

                // Composite live working clock texture centered in upper-middle
                vec2 clockUv = vec2((uv.x - 0.14) / 0.72, (0.64 - uv.y) / 0.24);
                if (clockUv.x >= 0.0 && clockUv.x <= 1.0 && clockUv.y >= 0.0 && clockUv.y <= 1.0) {
                    vec4 clk = texture2D(uClockTex, clockUv);
                    col = mix(col, clk.rgb, clk.a);
                }
                return col;
            }

            void main() {
                float aspect = uRes.x / uRes.y;
                vec2 lensCenter = vec2(uLens.x, 1.0 - uLens.y) + uTilt * 0.15;
                vec2 rel = (vUv - lensCenter) * vec2(aspect, 1.0);
                vec2 halfSize = vec2(0.23, 0.23);
                float sd = sdRoundedBox(rel, halfSize, 0.10);

                vec3 baseCol = sampleScene(vUv);
                if (sd > 0.004) {
                    gl_FragColor = vec4(baseCol, 1.0);
                    return;
                }

                // charles-liquid-glass prism refraction & chromatic dispersion
                float edgeDist = max(-sd, 0.0);
                float bevel = 0.14;
                float t = clamp(1.0 - edgeDist / bevel, 0.0, 1.0);
                float k = 0.085 * pow(t, 3.593);
                vec2 aim = length(rel) > 0.001 ? normalize(rel) : vec2(0.0);

                float r = sampleScene(vUv - aim * k * 1.094).r;
                float g = sampleScene(vUv - aim * k * 1.000).g;
                float b = sampleScene(vUv - aim * k * 0.9055).b;
                vec3 glassCol = vec3(r, g, b);

                vec2 lightDir = normalize(vec2(cos(uTime * 0.7), sin(uTime * 0.7)));
                float spec = max(dot(aim, lightDir), 0.0) * 0.24 * pow(t, 2.0);
                float rim = smoothstep(0.014, 0.0, edgeDist) * 0.55;
                glassCol += vec3(spec + rim * 0.6, spec + rim * 0.85, spec + rim);

                float cover = clamp(0.5 - sd / 0.004, 0.0, 1.0);
                gl_FragColor = vec4(mix(baseCol, clamp(glassCol, 0.0, 1.0), cover), 1.0);
            }
        """
    }
}
