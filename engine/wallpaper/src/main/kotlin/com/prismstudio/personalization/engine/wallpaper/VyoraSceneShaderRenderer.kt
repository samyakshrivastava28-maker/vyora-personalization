package com.prismstudio.personalization.engine.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.prismstudio.personalization.core.model.ClockOverlayConfig
import com.prismstudio.personalization.core.model.GlassObjectConfig
import com.prismstudio.personalization.core.model.GlassShapeType
import com.prismstudio.personalization.core.model.LiveCompositionConfig
import com.prismstudio.personalization.core.model.QualityProfile
import com.prismstudio.personalization.core.model.SceneType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared OpenGL ES 2.0 renderer used by both VyoraLiveWallpaperService and the in-app
 * 3D Motion Studio preview so live wallpaper output matches preview behavior.
 */
class VyoraSceneShaderRenderer {

    private var program = 0
    private var clockTexId = 0
    private var lastClockKey = ""

    fun initGl() {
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

    fun releaseGl() {
        if (clockTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(clockTexId), 0)
        if (program != 0) GLES20.glDeleteProgram(program)
        clockTexId = 0
        program = 0
    }

    fun frameIntervalMs(profile: QualityProfile, batterySaver: Boolean): Long = when {
        batterySaver -> 50L
        profile == QualityProfile.LOW -> 33L
        profile == QualityProfile.BALANCED -> 16L
        else -> 8L
    }

    fun renderFrame(
        width: Int,
        height: Int,
        timeSec: Float,
        composition: LiveCompositionConfig,
        axisX: Float,
        axisY: Float,
        axisZ: Float,
        touchX: Float,
        touchY: Float,
    ) {
        if (program == 0) return
        GLES20.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        updateClockTextureIfNeeded(composition.scene.clockOverlay)

        GLES20.glUseProgram(program)
        val posLoc = GLES20.glGetAttribLocation(program, "aPos")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadBuffer)

        val scene = composition.scene
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uRes"), width.toFloat(), height.toFloat())
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), timeSec * scene.animationSpeed)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uSceneType"), scene.sceneType.ordinal)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uTouch"), touchX, touchY)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "uTilt"), axisX, axisY, axisZ)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uGlassIntensity"), scene.glassIntensity)

        setColorUniform("uPrimaryCol", scene.primaryColorHex)
        setColorUniform("uSecondaryCol", scene.secondaryColorHex)
        setColorUniform("uBgCol", scene.backgroundColorHex)

        val clock = scene.clockOverlay
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uClockEnabled"), if (clock.enabled) 1 else 0)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uClockPos"), clock.positionX, clock.positionY)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uClockScale"), clock.clockScale)

        val visibleObjects = composition.objects.filter { it.visible }.take(4)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uObjCount"), visibleObjects.size)

        val objPosRot = FloatArray(16)
        val objSizeType = FloatArray(16)
        val objMat = FloatArray(16)
        val objTint = FloatArray(16)

        visibleObjects.forEachIndexed { idx, obj ->
            val xform = RotationVectorMotionController.evaluateObject(obj, axisX, axisY, axisZ)
            objPosRot[idx * 4 + 0] = xform.posX
            objPosRot[idx * 4 + 1] = 1f - xform.posY
            objPosRot[idx * 4 + 2] = xform.depthZ
            objPosRot[idx * 4 + 3] = Math.toRadians(xform.rotationDeg.toDouble()).toFloat()

            objSizeType[idx * 4 + 0] = 0.14f * obj.widthScale * xform.scale * (0.75f + 0.35f * xform.depthZ)
            objSizeType[idx * 4 + 1] = 0.14f * obj.heightScale * xform.scale * (0.75f + 0.35f * xform.depthZ)
            objSizeType[idx * 4 + 2] = obj.shape.ordinal.toFloat()
            objSizeType[idx * 4 + 3] = obj.distortion

            objMat[idx * 4 + 0] = obj.refractionIntensity
            objMat[idx * 4 + 1] = obj.chromaticDispersion
            objMat[idx * 4 + 2] = obj.specularHighlight
            objMat[idx * 4 + 3] = obj.transparency

            val c = obj.tintColorHex.toInt()
            objTint[idx * 4 + 0] = Color.red(c) / 255f
            objTint[idx * 4 + 1] = Color.green(c) / 255f
            objTint[idx * 4 + 2] = Color.blue(c) / 255f
            objTint[idx * 4 + 3] = obj.glowIntensity
        }

        GLES20.glUniform4fv(GLES20.glGetUniformLocation(program, "uObjPosRot"), 4, objPosRot, 0)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(program, "uObjSizeType"), 4, objSizeType, 0)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(program, "uObjMat"), 4, objMat, 0)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(program, "uObjTint"), 4, objTint, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, clockTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uClockTex"), 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun setColorUniform(name: String, hex: Long) {
        val c = hex.toInt()
        GLES20.glUniform3f(
            GLES20.glGetUniformLocation(program, name),
            Color.red(c) / 255f,
            Color.green(c) / 255f,
            Color.blue(c) / 255f,
        )
    }

    private fun updateClockTextureIfNeeded(clock: ClockOverlayConfig) {
        val now = Date()
        val pattern = when {
            clock.is24Hour && clock.showSeconds -> "HH:mm:ss"
            clock.is24Hour -> "HH:mm"
            clock.showSeconds -> "hh:mm:ss"
            else -> "hh:mm"
        }
        val timeText = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
        val key = "$timeText|${clock.clockStyle}|${clock.showDate}|${clock.dateFormat}|${clock.fontFamily}|${clock.clockColorHex}"
        if (key == lastClockKey) return
        lastClockKey = key

        val bmp = Bitmap.createBitmap(768, 384, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = clock.clockColorHex.toInt()
            textSize = 164f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(
                when (clock.fontFamily.uppercase(Locale.US)) {
                    "SERIF" -> Typeface.SERIF
                    "MONO" -> Typeface.MONOSPACE
                    else -> Typeface.SANS_SERIF
                },
                Typeface.BOLD,
            )
            letterSpacing = -0.04f
        }
        canvas.drawText(timeText, 384f, 210f, timePaint)

        if (clock.showDate) {
            val dateText = SimpleDateFormat(clock.dateFormat, Locale.getDefault()).format(now).uppercase(Locale.getDefault())
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(103, 232, 249)
                textSize = 36f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
            }
            canvas.drawText(dateText, 384f, 286f, datePaint)
        }

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, clockTexId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, src)
        GLES20.glCompileShader(id)
        return id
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
            uniform int uSceneType;
            uniform vec2 uTouch;
            uniform vec3 uTilt;
            uniform float uGlassIntensity;
            uniform vec3 uPrimaryCol;
            uniform vec3 uSecondaryCol;
            uniform vec3 uBgCol;
            uniform int uClockEnabled;
            uniform vec2 uClockPos;
            uniform float uClockScale;
            uniform int uObjCount;
            uniform vec4 uObjPosRot[4];
            uniform vec4 uObjSizeType[4];
            uniform vec4 uObjMat[4];
            uniform vec4 uObjTint[4];
            uniform sampler2D uClockTex;

            vec2 rot2(vec2 p, float a) {
                float c = cos(a), s = sin(a);
                return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
            }

            float shapeSdf(vec2 p, vec2 b, int shapeType, float distort, float t) {
                if (shapeType == 0 || shapeType == 1) { // SPHERE / BUBBLE
                    return length(p) - b.x;
                } else if (shapeType == 2) { // RING_TORUS
                    return abs(length(p) - b.x * 0.72) - b.x * 0.24;
                } else if (shapeType == 3) { // CAPSULE
                    vec2 q = abs(p) - vec2(b.x * 0.45, 0.0);
                    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - b.y * 0.55;
                } else if (shapeType == 5) { // PRISM (triangle)
                    vec2 q = vec2(abs(p.x), p.y + b.y * 0.25);
                    float d1 = max(q.x * 0.866025 + q.y * 0.5, -q.y) - b.x * 0.55;
                    return d1;
                } else if (shapeType == 6) { // CRYSTAL (diamond)
                    vec2 q = abs(p);
                    return (q.x / max(b.x, 0.01) + q.y / max(b.y, 0.01) - 1.0) * min(b.x, b.y) * 0.7;
                } else if (shapeType == 7) { // LIQUID_BLOB
                    float wobble = sin(p.x * 16.0 + t * 2.2) * cos(p.y * 16.0 - t * 1.8) * 0.025 * distort;
                    return length(p) - b.x + wobble;
                } else { // CUBE / CURVED_PANEL
                    vec2 q = abs(p) - b * 0.82 + 0.04;
                    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - 0.04;
                }
            }

            vec3 sampleBackground(vec2 uv) {
                float aspect = uRes.x / max(uRes.y, 1.0);
                vec2 tiltShift = uTilt.xy * 0.08;
                vec2 pFar = (uv - 0.5 - tiltShift * 0.35) * vec2(aspect, 1.0);
                vec2 pMid = (uv - 0.5 - tiltShift * 0.75) * vec2(aspect, 1.0);
                float t = uTime * 0.4;
                vec3 col = uBgCol + vec3(0.02, 0.03, 0.05) * (1.0 - uv.y);

                if (uSceneType == 1) { // FLUID_RIBBONS
                    float r1 = exp(-abs(pMid.y - 0.18 * sin(pMid.x * 4.0 + t)) * 12.0);
                    float r2 = exp(-abs(pFar.y + 0.22 * cos(pFar.x * 3.2 - t * 0.8)) * 10.0);
                    col += uPrimaryCol * r1 * 0.72 + uSecondaryCol * r2 * 0.65;
                } else if (uSceneType == 2) { // WAVE_FIELD
                    float w = 0.5 + 0.5 * sin(length(pMid - (uTouch - 0.5)) * 18.0 - t * 3.0);
                    col += mix(uPrimaryCol, uSecondaryCol, w) * 0.38;
                } else if (uSceneType == 3) { // PARTICLE_NEBULA
                    vec2 g1 = fract(pFar * 5.0 + vec2(t * 0.10, -t * 0.08)) - 0.5;
                    vec2 g2 = fract(pMid * 9.0 + vec2(-t * 0.16, t * 0.12)) - 0.5;
                    float star1 = exp(-dot(g1, g1) * 28.0);
                    float star2 = exp(-dot(g2, g2) * 42.0);
                    col += uPrimaryCol * star1 * 0.55 + uSecondaryCol * star2 * 0.45;
                } else if (uSceneType == 5) { // DEPTH_PARALLAX (3D stratified depth planes + volumetric horizon)
                    float horizon = exp(-abs(pFar.y + 0.06) * 5.5);
                    float ridgeFar = smoothstep(0.02, -0.02, pFar.y + 0.08 + 0.09 * sin(pFar.x * 3.8 + 0.6));
                    float ridgeMid = smoothstep(0.018, -0.018, pMid.y + 0.22 + 0.07 * cos(pMid.x * 5.2 - 0.4));
                    float causticBeam = exp(-abs(pMid.x * 0.8 + pMid.y * 0.6 - 0.08 * sin(t)) * 6.5);
                    col += mix(uPrimaryCol, uSecondaryCol, 0.4) * horizon * 0.65;
                    col = mix(col, uBgCol * 0.75 + uPrimaryCol * 0.18, ridgeFar * 0.75);
                    col = mix(col, uBgCol * 0.45 + uSecondaryCol * 0.14, ridgeMid * 0.88);
                    col += uPrimaryCol * causticBeam * 0.28;
                } else { // LIQUID_GLASS_ORBS / FLUID_GRADIENT
                    float o1 = exp(-dot(pFar - vec2(-0.18, 0.16), pFar - vec2(-0.18, 0.16)) * 2.8);
                    float o2 = exp(-dot(pMid - vec2(0.22, -0.22), pMid - vec2(0.22, -0.22)) * 2.6);
                    float o3 = exp(-dot(pMid - (uTouch - 0.5) * 0.6, pMid - (uTouch - 0.5) * 0.6) * 4.5);
                    col += uPrimaryCol * (o1 * 0.58 + o3 * 0.24) + uSecondaryCol * (o2 * 0.54);
                }

                if (uClockEnabled == 1) {
                    float halfW = 0.40 * uClockScale;
                    vec2 halfClk = vec2(halfW, halfW * 0.5 * aspect);
                    vec2 clkCenter = vec2(uClockPos.x - uTilt.x * 0.018, 1.0 - (uClockPos.y - uTilt.y * 0.018));
                    vec2 cUv = (uv - (clkCenter - halfClk)) / (halfClk * 2.0);
                    if (cUv.x >= 0.0 && cUv.x <= 1.0 && cUv.y >= 0.0 && cUv.y <= 1.0) {
                        vec4 clk = texture2D(uClockTex, vec2(cUv.x, 1.0 - cUv.y));
                        col = mix(col, clk.rgb, clk.a);
                    }
                }
                return col;
            }

            void main() {
                float aspect = uRes.x / max(uRes.y, 1.0);
                vec3 col = sampleBackground(vUv);
                vec2 lightDir2 = normalize(vec2(-0.48 + uTilt.x * 0.45, 0.82 - uTilt.y * 0.45));
                vec3 lightDir3 = normalize(vec3(lightDir2, 0.65));

                for (int i = 0; i < 4; i++) {
                    if (i >= uObjCount) break;
                    vec4 pr = uObjPosRot[i];
                    vec4 st = uObjSizeType[i];
                    vec4 mt = uObjMat[i];
                    vec4 tn = uObjTint[i];

                    // Soft 3D contact shadow cast behind the glass volume
                    vec2 shadowRel = rot2((vUv - pr.xy + vec2(0.018, -0.026)) * vec2(aspect, 1.0), pr.w);
                    float shadowSd = shapeSdf(shadowRel, st.xy * 1.04, int(st.z + 0.5), st.w, uTime);
                    float shadow = smoothstep(0.06, -0.02, shadowSd) * 0.28 * mt.w;
                    col *= (1.0 - shadow);

                    vec2 rel = rot2((vUv - pr.xy) * vec2(aspect, 1.0), pr.w);
                    float sd = shapeSdf(rel, st.xy, int(st.z + 0.5), st.w, uTime);
                    if (sd < 0.008) {
                        float edge = max(-sd, 0.0);
                        float bevel = max(min(st.x, st.y) * 0.72, 0.02);
                        float t = clamp(1.0 - edge / bevel, 0.0, 1.0);
                        float domeZ = sqrt(max(1.0 - t * t, 0.02));
                        vec2 aim = length(rel) > 0.001 ? normalize(rel) : vec2(0.0);
                        vec3 normal3 = normalize(vec3(aim * t * 0.92, domeZ));

                        // Fresnel Schlick + real iOS Liquid Glass refraction & 5-tap light scattering
                        float fresnel = pow(1.0 - max(normal3.z, 0.0), 3.2);
                        float k = 0.085 * mt.x * uGlassIntensity * pow(t, 2.4);
                        float disp = mt.y * 0.14 * uGlassIntensity;
                        vec2 scatterStep = vec2(0.0055, 0.0055) * uGlassIntensity;

                        vec3 refracted = vec3(
                            sampleBackground(vUv - aim * k * (1.0 + disp)).r,
                            sampleBackground(vUv - aim * k).g,
                            sampleBackground(vUv - aim * k * (1.0 - disp)).b
                        );
                        vec3 scattered = (
                            sampleBackground(vUv - aim * k + scatterStep) +
                            sampleBackground(vUv - aim * k - scatterStep) +
                            sampleBackground(vUv - aim * k + vec2(-scatterStep.x, scatterStep.y)) +
                            sampleBackground(vUv - aim * k + vec2(scatterStep.x, -scatterStep.y))
                        ) * 0.25;

                        vec3 glass = mix(refracted, scattered, 0.42);
                        glass = mix(glass, tn.rgb, 0.10 + 0.08 * fresnel);

                        // Internal caustic focus opposite the light source
                        vec2 causticOffset = -lightDir2 * bevel * 0.45;
                        float caustic = exp(-dot(rel - causticOffset, rel - causticOffset) / max(bevel * bevel * 0.22, 0.001));
                        glass += mix(tn.rgb, vec3(1.0), 0.55) * caustic * 0.42 * uGlassIntensity;

                        // Dual specular + thin-film iridescent Fresnel rim
                        vec3 halfVec = normalize(lightDir3 + vec3(0.0, 0.0, 1.0));
                        float specKey = pow(max(dot(normal3, halfVec), 0.0), 28.0) * 0.72 * mt.z;
                        float specBounce = max(dot(aim, -lightDir2), 0.0) * 0.22 * mt.z * pow(t, 1.6);
                        float rim = smoothstep(0.016, 0.0, edge) * (0.55 + fresnel * 0.45 + tn.w * 0.30);
                        vec3 irid = mix(uPrimaryCol, uSecondaryCol, 0.5 + 0.5 * sin(t * 6.0 + uTilt.z * 2.0));
                        glass += vec3(specKey + specBounce) + mix(tn.rgb, irid, 0.45) * rim;

                        float cover = clamp(0.5 - sd / 0.008, 0.0, 1.0) * mt.w;
                        col = mix(col, clamp(glass, 0.0, 1.0), cover);
                    }
                }

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
