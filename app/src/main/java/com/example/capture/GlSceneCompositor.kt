package com.example.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Surface
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.TransitionType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Real-time OpenGL ES 2.0 OBS Scene Compositor.
 *
 * Composites the active Program Scene layers (Display Capture via VirtualDisplay SurfaceTexture,
 * Color Backdrops, Text Overlays, Live Clock, Reactive Audio Visualizer Bar, Picked Images,
 * and Camera PIP Frame) straight onto the MediaCodec video encoder Surface, including live
 * Cut / Fade / Slide / Zoom scene transitions triggered by OBS Studio Mode or scene switches.
 */
class GlSceneCompositor(
    private val context: Context,
    private val encoderInputSurface: Surface,
    private val width: Int,
    private val height: Int,
    fps: Int
) {
    private val targetFps = fps.coerceIn(15, 60)
    private val frameIntervalMs = (1000L / targetFps).coerceAtLeast(16L)

    private var glThread: HandlerThread? = null
    private var glHandler: Handler? = null

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var oesTextureId: Int = 0
    private var displaySurfaceTexture: SurfaceTexture? = null
    private var virtualDisplaySurface: Surface? = null

    // FBO + texture used for live outgoing snapshot during transitions
    private var fboId: Int = 0
    private var snapshotTexId: Int = 0

    private var oesProgram: Int = 0
    private var tex2dProgram: Int = 0
    private var solidProgram: Int = 0

    private val quadVertices: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            // x, y, u, v (triangle strip: BL, BR, TL, TR)
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                    1f, -1f, 1f, 0f,
                    -1f, 1f, 0f, 1f,
                    1f, 1f, 1f, 1f
                )
            )
            position(0)
        }

    private val oesTexMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val flippedBitmapMatrix = FloatArray(16).apply {
        Matrix.setIdentityM(this, 0)
        Matrix.translateM(this, 0, 0f, 1f, 0f)
        Matrix.scaleM(this, 0, 1f, -1f, 1f)
    }
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val mvpMatrix = FloatArray(16)

    private data class CachedLayerTexture(
        val texId: Int,
        val signature: String
    )

    private val layerTextures = HashMap<Long, CachedLayerTexture>()
    private var lastClockSecond: Long = -1L
    private var lastAudioBarBucket: Int = -1

    @Volatile
    private var released = false

    @Volatile
    private var paused = false

    @Volatile
    private var hasNewOesFrame = false

    // Live transition state
    private var lastSeenTransitionToken: Long = CaptureStateHolder.state.value.programTransitionToken
    private var transitionActive = false
    private var transitionStartMs = 0L
    private var transitionDurationMs = 350L
    private var activeTransitionType = TransitionType.FADE
    private var hasValidSnapshot = false

    // FPS telemetry
    private var fpsFrameCount = 0
    private var fpsWindowStartMs = 0L

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (released) return
            val tickStart = SystemClock.elapsedRealtime()
            renderFrame()
            val spent = SystemClock.elapsedRealtime() - tickStart
            val nextDelay = (frameIntervalMs - spent).coerceAtLeast(4L)
            glHandler?.postDelayed(this, nextDelay)
        }
    }

    fun startAndGetInputSurface(): Surface {
        val thread = HandlerThread("DualScreen-GLCompositor").apply { start() }
        glThread = thread
        val handler = Handler(thread.looper)
        glHandler = handler

        val latch = CountDownLatch(1)
        var initError: Throwable? = null
        var createdSurface: Surface? = null

        handler.post {
            try {
                initEglAndGl()
                createdSurface = virtualDisplaySurface
            } catch (t: Throwable) {
                initError = t
            } finally {
                latch.countDown()
            }
        }

        if (!latch.await(3, TimeUnit.SECONDS)) {
            release()
            throw IllegalStateException("Timed out initializing GL compositor")
        }
        initError?.let {
            release()
            throw it
        }
        val surface = createdSurface ?: run {
            release()
            throw IllegalStateException("GL compositor failed to produce VirtualDisplay surface")
        }

        fpsWindowStartMs = SystemClock.elapsedRealtime()
        handler.post(frameRunnable)
        return surface
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
    }

    fun release() {
        if (released) return
        released = true
        val handler = glHandler
        val latch = CountDownLatch(1)
        if (handler != null && glThread?.isAlive == true) {
            handler.removeCallbacksAndMessages(null)
            handler.post {
                releaseGlOnThread()
                latch.countDown()
            }
            runCatching { latch.await(1500L, TimeUnit.MILLISECONDS) }
        }
        runCatching { glThread?.quitSafely() }
        glThread = null
        glHandler = null
    }

    private fun initEglAndGl() {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) error("EGL_NO_DISPLAY")
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) error("eglInitialize failed")
        eglDisplay = display

        val configAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            0x3142, 1, // EGL_RECORDABLE_ANDROID
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
            error("eglChooseConfig failed")
        }
        val config = configs[0]!!

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val ctx = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (ctx == null || ctx == EGL14.EGL_NO_CONTEXT) error("eglCreateContext failed")
        eglContext = ctx

        val surfAttribs = intArrayOf(EGL14.EGL_NONE)
        val eglSurf = EGL14.eglCreateWindowSurface(display, config, encoderInputSurface, surfAttribs, 0)
        if (eglSurf == null || eglSurf == EGL14.EGL_NO_SURFACE) error("eglCreateWindowSurface failed")
        eglSurface = eglSurf

        if (!EGL14.eglMakeCurrent(display, eglSurf, eglSurf, ctx)) error("eglMakeCurrent failed")

        oesProgram = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER_OES)
        tex2dProgram = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER_2D)
        solidProgram = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER_SOLID)

        val texIds = IntArray(2)
        GLES20.glGenTextures(2, texIds, 0)
        oesTextureId = texIds[0]
        snapshotTexId = texIds[1]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        // Snapshot 2D texture + FBO for scene transitions
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, snapshotTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )

        val fbos = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        fboId = fbos[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, snapshotTexId, 0
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)

        val st = SurfaceTexture(oesTextureId).apply {
            setDefaultBufferSize(width, height)
            setOnFrameAvailableListener({ hasNewOesFrame = true }, glHandler)
        }
        displaySurfaceTexture = st
        virtualDisplaySurface = Surface(st)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun renderFrame() {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return

        val st = displaySurfaceTexture
        if (st != null && hasNewOesFrame) {
            hasNewOesFrame = false
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(oesTexMatrix)
            }
        }

        if (paused) return

        val runtime = CaptureStateHolder.state.value
        val nowMs = SystemClock.elapsedRealtime()

        // Detect live Program scene transition trigger
        if (runtime.programTransitionToken != lastSeenTransitionToken) {
            lastSeenTransitionToken = runtime.programTransitionToken
            if (runtime.programTransitionType != TransitionType.CUT && hasValidSnapshot) {
                transitionActive = true
                transitionStartMs = nowMs
                transitionDurationMs = runtime.programTransitionDurationMs.coerceIn(80, 1500).toLong()
                activeTransitionType = runtime.programTransitionType
            } else {
                transitionActive = false
            }
        }

        val layers = resolveEffectiveLayers(runtime.programSources)

        if (!transitionActive) {
            // Render current scene to FBO so future transitions have a crisp outgoing snapshot, then blit to encoder
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
            GLES20.glViewport(0, 0, width, height)
            drawSceneLayers(layers, runtime, offsetX = 0f, scaleOverride = 1f, alphaOverride = 1f)
            hasValidSnapshot = true

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glClearColor(0.02f, 0.03f, 0.04f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            drawFullScreenTexture2d(snapshotTexId, identityMatrix, 0f, 1f, 1f)
        } else {
            val rawProgress = ((nowMs - transitionStartMs).toFloat() / transitionDurationMs.toFloat()).coerceIn(0f, 1f)
            // Smoothstep easing
            val t = rawProgress * rawProgress * (3f - 2f * rawProgress)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glClearColor(0.02f, 0.03f, 0.04f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            when (activeTransitionType) {
                TransitionType.FADE -> {
                    drawFullScreenTexture2d(snapshotTexId, identityMatrix, 0f, 1f, 1f - t)
                    drawSceneLayers(layers, runtime, offsetX = 0f, scaleOverride = 1f, alphaOverride = t)
                }
                TransitionType.SLIDE -> {
                    drawFullScreenTexture2d(snapshotTexId, identityMatrix, -t, 1f, 1f)
                    drawSceneLayers(layers, runtime, offsetX = (1f - t), scaleOverride = 1f, alphaOverride = 1f)
                }
                TransitionType.ZOOM -> {
                    drawFullScreenTexture2d(snapshotTexId, identityMatrix, 0f, 1f + 0.14f * t, 1f - t)
                    drawSceneLayers(layers, runtime, offsetX = 0f, scaleOverride = 0.85f + 0.15f * t, alphaOverride = t)
                }
                TransitionType.CUT -> {
                    drawSceneLayers(layers, runtime, offsetX = 0f, scaleOverride = 1f, alphaOverride = 1f)
                }
            }

            if (rawProgress >= 1f) {
                transitionActive = false
            }
        }

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, System.nanoTime())
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)

        fpsFrameCount++
        if (nowMs - fpsWindowStartMs >= 1000L) {
            val computedFps = ((fpsFrameCount * 1000L) / (nowMs - fpsWindowStartMs).coerceAtLeast(1L)).toInt()
            fpsFrameCount = 0
            fpsWindowStartMs = nowMs
            CaptureStateHolder.update { it.copy(renderedFps = computedFps) }
        }
    }

    private fun resolveEffectiveLayers(programSources: List<SourceEntity>): List<SourceEntity> {
        if (programSources.isEmpty()) {
            return listOf(DEFAULT_FULLSCREEN_DISPLAY_SOURCE)
        }
        return programSources.filter { it.isVisible }.sortedBy { it.zOrder }
    }

    private fun drawSceneLayers(
        layers: List<SourceEntity>,
        runtime: CaptureRuntimeState,
        offsetX: Float,
        scaleOverride: Float,
        alphaOverride: Float
    ) {
        GLES20.glClearColor(0.03f, 0.04f, 0.06f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        for (source in layers) {
            val type = runCatching { SourceType.valueOf(source.type) }.getOrDefault(SourceType.COLOR)
            val wFrac = (source.widthFraction * source.scale).coerceIn(0.08f, 1.0f) * scaleOverride
            val hFrac = (source.heightFraction * source.scale).coerceIn(0.05f, 1.0f) * scaleOverride
            val cxNdc = ((source.xFraction + wFrac * 0.5f) * 2f - 1f) + offsetX * 2f
            val cyNdc = 1f - (source.yFraction + hFrac * 0.5f) * 2f

            Matrix.setIdentityM(mvpMatrix, 0)
            Matrix.translateM(mvpMatrix, 0, cxNdc, cyNdc, 0f)
            Matrix.scaleM(mvpMatrix, 0, wFrac, hFrac, 1f)

            val layerW = (wFrac * width).coerceAtLeast(2f)
            val layerH = (hFrac * height).coerceAtLeast(2f)
            val densityScale = (width / 360f).coerceIn(1f, 4f)
            val radiusPx = source.cornerRadiusDp * densityScale
            val borderPx = source.borderWidthDp * densityScale
            val borderColor = parseColorFloat4(source.borderHex, 0.13f, 0.83f, 0.93f)
            val alpha = (source.opacity * alphaOverride).coerceIn(0f, 1f)

            when (type) {
                SourceType.DISPLAY -> {
                    val lut = runtime.videoLutPreset
                    drawQuadWithProgram(
                        program = oesProgram,
                        textureTarget = GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                        textureId = oesTextureId,
                        texMatrix = oesTexMatrix,
                        alpha = alpha,
                        brightness = source.brightness + lut.brightness,
                        contrast = source.contrast * lut.contrast,
                        chromaKey = source.chromaKeyEnabled,
                        sizePxW = layerW,
                        sizePxH = layerH,
                        cornerRadiusPx = radiusPx,
                        borderWidthPx = borderPx,
                        borderColor = borderColor,
                        saturation = lut.saturation,
                        warmth = lut.warmth,
                        vignette = runtime.vignetteStrength
                    )
                }

                SourceType.COLOR -> {
                    val c = parseColorFloat4(source.tintHex, 0.08f, 0.10f, 0.14f)
                    drawSolidQuad(
                        r = c[0], g = c[1], b = c[2], a = alpha,
                        sizePxW = layerW, sizePxH = layerH,
                        cornerRadiusPx = radiusPx, borderWidthPx = borderPx,
                        borderColor = borderColor
                    )
                }

                SourceType.TEXT, SourceType.CLOCK, SourceType.AUDIO_BAR, SourceType.CAMERA, SourceType.IMAGE -> {
                    val texId = getOrCreateLayerTexture(source, type, runtime)
                    if (texId > 0) {
                        drawQuadWithProgram(
                            program = tex2dProgram,
                            textureTarget = GLES20.GL_TEXTURE_2D,
                            textureId = texId,
                            texMatrix = flippedBitmapMatrix,
                            alpha = alpha,
                            brightness = source.brightness,
                            contrast = source.contrast,
                            chromaKey = source.chromaKeyEnabled,
                            sizePxW = layerW,
                            sizePxH = layerH,
                            cornerRadiusPx = radiusPx,
                            borderWidthPx = borderPx,
                            borderColor = borderColor
                        )
                    }
                }
            }
        }
    }

    private fun getOrCreateLayerTexture(
        source: SourceEntity,
        type: SourceType,
        runtime: CaptureRuntimeState
    ): Int {
        val secondBucket = System.currentTimeMillis() / 1000L
        val audioBucket = (runtime.micDbNormalized * 20f).toInt()
        val sig = when (type) {
            SourceType.CLOCK -> "clock_$secondBucket:${source.tintHex}"
            SourceType.AUDIO_BAR -> "audiobar_$audioBucket:${source.borderHex}"
            SourceType.TEXT -> "text_${source.textContent}:${source.tintHex}:${source.name}"
            SourceType.IMAGE -> "img_${source.imageUri}:${source.tintHex}"
            SourceType.CAMERA -> "cam_${source.name}:${source.borderHex}"
            else -> "${source.type}_${source.tintHex}"
        }
        val existing = layerTextures[source.id]
        if (existing != null && existing.signature == sig) {
            return existing.texId
        }

        val bmp = buildLayerBitmap(source, type, runtime) ?: return existing?.texId ?: 0
        val texId = existing?.texId ?: generate2dTexture()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        layerTextures[source.id] = CachedLayerTexture(texId, sig)
        return texId
    }

    private fun buildLayerBitmap(
        source: SourceEntity,
        type: SourceType,
        runtime: CaptureRuntimeState
    ): Bitmap? {
        return when (type) {
            SourceType.IMAGE -> {
                if (source.imageUri.isNotBlank()) {
                    loadScaledBitmapFromUri(source.imageUri) ?: drawPlaceholderCard(source.name, source.tintHex)
                } else {
                    drawPlaceholderCard("IMAGE", source.tintHex)
                }
            }

            SourceType.TEXT -> {
                val bmp = Bitmap.createBitmap(640, 180, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(safeParseColor(source.tintHex, 0xCC0C0E14.toInt()))
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 48f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val label = source.textContent.ifBlank { source.name }
                val yPos = (c.height / 2f) - ((p.descent() + p.ascent()) / 2f)
                c.drawText(label, c.width / 2f, yPos, p)
                bmp
            }

            SourceType.CLOCK -> {
                val bmp = Bitmap.createBitmap(360, 120, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(safeParseColor(source.tintHex, 0xCC0C0E14.toInt()))
                val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(34, 211, 238)
                    textSize = 52f
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                val yPos = (c.height / 2f) - ((p.descent() + p.ascent()) / 2f)
                c.drawText(timeStr, c.width / 2f, yPos, p)
                bmp
            }

            SourceType.AUDIO_BAR -> {
                val bmp = Bitmap.createBitmap(320, 72, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.drawColor(Color.argb(190, 12, 14, 20))
                val barCount = 14
                val pad = 8f
                val gap = 6f
                val barW = (c.width - pad * 2 - gap * (barCount - 1)) / barCount
                val activeBars = (runtime.micDbNormalized * barCount).toInt()
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until barCount) {
                    val ratio = i.toFloat() / barCount
                    p.color = when {
                        i >= activeBars -> Color.rgb(30, 36, 51)
                        ratio > 0.80f -> Color.rgb(255, 59, 92)
                        ratio > 0.58f -> Color.rgb(245, 158, 11)
                        else -> Color.rgb(16, 185, 129)
                    }
                    val hFrac = if (i < activeBars) 0.45f + 0.55f * (((i % 3) + 1) / 3f) else 0.25f
                    val h = (c.height - pad * 2) * hFrac
                    val left = pad + i * (barW + gap)
                    c.drawRoundRect(
                        RectF(left, c.height - pad - h, left + barW, c.height - pad),
                        4f, 4f, p
                    )
                }
                bmp
            }

            SourceType.CAMERA -> drawPlaceholderCard("CAM PIP", "#121A2B")
            else -> drawPlaceholderCard(source.name, source.tintHex)
        }
    }

    private fun drawPlaceholderCard(text: String, bgHex: String): Bitmap {
        val bmp = Bitmap.createBitmap(360, 240, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(safeParseColor(bgHex, 0xFF151822.toInt()))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 34f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val yPos = (c.height / 2f) - ((p.descent() + p.ascent()) / 2f)
        c.drawText(text, c.width / 2f, yPos, p)
        return bmp
    }

    private fun loadScaledBitmapFromUri(uriStr: String): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriStr)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            val sample = (maxDim / 1024).coerceAtLeast(1)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    private fun drawFullScreenTexture2d(
        texId: Int,
        texMatrix: FloatArray,
        offsetX: Float,
        scale: Float,
        alpha: Float
    ) {
        Matrix.setIdentityM(mvpMatrix, 0)
        Matrix.translateM(mvpMatrix, 0, offsetX * 2f, 0f, 0f)
        Matrix.scaleM(mvpMatrix, 0, scale, scale, 1f)
        drawQuadWithProgram(
            program = tex2dProgram,
            textureTarget = GLES20.GL_TEXTURE_2D,
            textureId = texId,
            texMatrix = texMatrix,
            alpha = alpha,
            brightness = 0f,
            contrast = 1f,
            chromaKey = false,
            sizePxW = width.toFloat(),
            sizePxH = height.toFloat(),
            cornerRadiusPx = 0f,
            borderWidthPx = 0f,
            borderColor = ZERO_COLOR
        )
    }

    private fun drawQuadWithProgram(
        program: Int,
        textureTarget: Int,
        textureId: Int,
        texMatrix: FloatArray,
        alpha: Float,
        brightness: Float,
        contrast: Float,
        chromaKey: Boolean,
        sizePxW: Float,
        sizePxH: Float,
        cornerRadiusPx: Float,
        borderWidthPx: Float,
        borderColor: FloatArray,
        saturation: Float = 1f,
        warmth: Float = 0f,
        vignette: Float = 0f
    ) {
        GLES20.glUseProgram(program)

        val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
        val texLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
        quadVertices.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)

        quadVertices.position(2)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, texMatrix, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uAlpha"), alpha)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBrightness"), brightness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uContrast"), contrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSaturation"), saturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uWarmth"), warmth)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVignette"), vignette)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uChromaKey"), if (chromaKey) 1f else 0f)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uSizePx"), sizePxW, sizePxH)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uCornerRadius"), cornerRadiusPx)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBorderWidth"), borderWidthPx)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(program, "uBorderColor"), 1, borderColor, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(textureTarget, textureId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
    }

    private fun drawSolidQuad(
        r: Float, g: Float, b: Float, a: Float,
        sizePxW: Float, sizePxH: Float,
        cornerRadiusPx: Float, borderWidthPx: Float,
        borderColor: FloatArray
    ) {
        GLES20.glUseProgram(solidProgram)
        val posLoc = GLES20.glGetAttribLocation(solidProgram, "aPosition")
        val texLoc = GLES20.glGetAttribLocation(solidProgram, "aTexCoord")
        quadVertices.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        quadVertices.position(2)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(solidProgram, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(solidProgram, "uTexMatrix"), 1, false, identityMatrix, 0)
        GLES20.glUniform4f(GLES20.glGetUniformLocation(solidProgram, "uSolidColor"), r, g, b, a)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(solidProgram, "uSizePx"), sizePxW, sizePxH)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(solidProgram, "uCornerRadius"), cornerRadiusPx)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(solidProgram, "uBorderWidth"), borderWidthPx)
        GLES20.glUniform4fv(GLES20.glGetUniformLocation(solidProgram, "uBorderColor"), 1, borderColor, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
    }

    private fun generate2dTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun releaseGlOnThread() {
        runCatching { virtualDisplaySurface?.release() }
        virtualDisplaySurface = null
        runCatching { displaySurfaceTexture?.release() }
        displaySurfaceTexture = null

        val cachedIds = layerTextures.values.map { it.texId }.toIntArray()
        if (cachedIds.isNotEmpty()) {
            GLES20.glDeleteTextures(cachedIds.size, cachedIds, 0)
        }
        layerTextures.clear()

        if (oesTextureId != 0) GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
        if (snapshotTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(snapshotTexId), 0)
        if (fboId != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
        if (oesProgram != 0) GLES20.glDeleteProgram(oesProgram)
        if (tex2dProgram != 0) GLES20.glDeleteProgram(tex2dProgram)
        if (solidProgram != 0) GLES20.glDeleteProgram(solidProgram)

        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglSurface = EGL14.EGL_NO_SURFACE
        eglContext = EGL14.EGL_NO_CONTEXT
        eglDisplay = EGL14.EGL_NO_DISPLAY
    }

    private fun safeParseColor(hex: String, fallback: Int): Int {
        return runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
    }

    private fun parseColorFloat4(hex: String, rDef: Float, gDef: Float, bDef: Float): FloatArray {
        val c = runCatching { Color.parseColor(hex) }.getOrNull()
        return if (c != null) {
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f, 1f)
        } else {
            floatArrayOf(rDef, gDef, bDef, 1f)
        }
    }

    companion object {
        private val ZERO_COLOR = floatArrayOf(0f, 0f, 0f, 0f)

        private val DEFAULT_FULLSCREEN_DISPLAY_SOURCE = SourceEntity(
            id = -1L,
            sceneId = 0L,
            name = "Display Capture",
            type = SourceType.DISPLAY.name,
            zOrder = 0,
            xFraction = 0f,
            yFraction = 0f,
            widthFraction = 1f,
            heightFraction = 1f,
            scale = 1f,
            opacity = 1f
        )

        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            uniform mat4 uMvpMatrix;
            uniform mat4 uTexMatrix;
            varying vec2 vTexCoord;
            varying vec2 vLocalCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = (uTexMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
                vLocalCoord = aTexCoord;
            }
        """

        private const val SDF_ROUNDED_BORDER_FN = """
            float roundedBoxSdf(vec2 centerPos, vec2 halfSize, float radius) {
                vec2 q = abs(centerPos) - halfSize + vec2(radius);
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
            }
        """

        private const val FRAGMENT_SHADER_OES = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            varying vec2 vLocalCoord;
            uniform samplerExternalOES uTexture;
            uniform float uAlpha;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uWarmth;
            uniform float uVignette;
            uniform float uChromaKey;
            uniform vec2 uSizePx;
            uniform float uCornerRadius;
            uniform float uBorderWidth;
            uniform vec4 uBorderColor;
            $SDF_ROUNDED_BORDER_FN
            void main() {
                vec4 col = texture2D(uTexture, vTexCoord);
                vec3 rgb = (col.rgb - 0.5) * uContrast + 0.5 + vec3(uBrightness);
                float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
                rgb = mix(vec3(luma), rgb, uSaturation);
                rgb.r += uWarmth;
                rgb.b -= uWarmth * 0.85;
                if (uVignette > 0.01) {
                    float dist = length(vLocalCoord - 0.5);
                    float vig = 1.0 - smoothstep(0.28, 0.85, dist) * uVignette;
                    rgb *= vig;
                }
                float alpha = col.a * uAlpha;
                if (uChromaKey > 0.5) {
                    float greenDominance = rgb.g - max(rgb.r, rgb.b);
                    if (greenDominance > 0.14 && rgb.g > 0.25) {
                        alpha *= clamp(1.0 - (greenDominance - 0.14) * 5.0, 0.0, 1.0);
                    }
                }
                vec4 finalCol = vec4(clamp(rgb, 0.0, 1.0), alpha);
                if (uCornerRadius > 0.5 || uBorderWidth > 0.2) {
                    vec2 px = (vLocalCoord - 0.5) * uSizePx;
                    float r = min(uCornerRadius, min(uSizePx.x, uSizePx.y) * 0.49);
                    float d = roundedBoxSdf(px, uSizePx * 0.5, r);
                    float edgeAlpha = 1.0 - smoothstep(-0.75, 0.75, d);
                    finalCol.a *= edgeAlpha;
                    if (uBorderWidth > 0.2 && d > -uBorderWidth && d <= 0.75) {
                        finalCol = mix(finalCol, vec4(uBorderColor.rgb, uAlpha), 0.92 * edgeAlpha);
                    }
                }
                gl_FragColor = finalCol;
            }
        """

        private const val FRAGMENT_SHADER_2D = """
            precision mediump float;
            varying vec2 vTexCoord;
            varying vec2 vLocalCoord;
            uniform sampler2D uTexture;
            uniform float uAlpha;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uWarmth;
            uniform float uVignette;
            uniform float uChromaKey;
            uniform vec2 uSizePx;
            uniform float uCornerRadius;
            uniform float uBorderWidth;
            uniform vec4 uBorderColor;
            $SDF_ROUNDED_BORDER_FN
            void main() {
                vec4 col = texture2D(uTexture, vTexCoord);
                vec3 rgb = (col.rgb - 0.5) * uContrast + 0.5 + vec3(uBrightness);
                float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
                rgb = mix(vec3(luma), rgb, uSaturation);
                rgb.r += uWarmth;
                rgb.b -= uWarmth * 0.85;
                if (uVignette > 0.01) {
                    float dist = length(vLocalCoord - 0.5);
                    float vig = 1.0 - smoothstep(0.28, 0.85, dist) * uVignette;
                    rgb *= vig;
                }
                float alpha = col.a * uAlpha;
                if (uChromaKey > 0.5) {
                    float greenDominance = rgb.g - max(rgb.r, rgb.b);
                    if (greenDominance > 0.14 && rgb.g > 0.25) {
                        alpha *= clamp(1.0 - (greenDominance - 0.14) * 5.0, 0.0, 1.0);
                    }
                }
                vec4 finalCol = vec4(clamp(rgb, 0.0, 1.0), alpha);
                if (uCornerRadius > 0.5 || uBorderWidth > 0.2) {
                    vec2 px = (vLocalCoord - 0.5) * uSizePx;
                    float r = min(uCornerRadius, min(uSizePx.x, uSizePx.y) * 0.49);
                    float d = roundedBoxSdf(px, uSizePx * 0.5, r);
                    float edgeAlpha = 1.0 - smoothstep(-0.75, 0.75, d);
                    finalCol.a *= edgeAlpha;
                    if (uBorderWidth > 0.2 && d > -uBorderWidth && d <= 0.75) {
                        finalCol = mix(finalCol, vec4(uBorderColor.rgb, uAlpha), 0.92 * edgeAlpha);
                    }
                }
                gl_FragColor = finalCol;
            }
        """

        private const val FRAGMENT_SHADER_SOLID = """
            precision mediump float;
            varying vec2 vLocalCoord;
            uniform vec4 uSolidColor;
            uniform vec2 uSizePx;
            uniform float uCornerRadius;
            uniform float uBorderWidth;
            uniform vec4 uBorderColor;
            $SDF_ROUNDED_BORDER_FN
            void main() {
                vec4 finalCol = uSolidColor;
                if (uCornerRadius > 0.5 || uBorderWidth > 0.2) {
                    vec2 px = (vLocalCoord - 0.5) * uSizePx;
                    float r = min(uCornerRadius, min(uSizePx.x, uSizePx.y) * 0.49);
                    float d = roundedBoxSdf(px, uSizePx * 0.5, r);
                    float edgeAlpha = 1.0 - smoothstep(-0.75, 0.75, d);
                    finalCol.a *= edgeAlpha;
                    if (uBorderWidth > 0.2 && d > -uBorderWidth && d <= 0.75) {
                        finalCol = mix(finalCol, vec4(uBorderColor.rgb, uSolidColor.a), 0.92 * edgeAlpha);
                    }
                }
                gl_FragColor = finalCol;
            }
        """
    }
}
