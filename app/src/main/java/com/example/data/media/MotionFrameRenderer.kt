package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.domain.model.MotionProjectSpec
import com.example.domain.model.MotionVisualStyle
import com.example.domain.model.SceneMotionPattern
import com.example.domain.model.SceneTransition
import com.example.domain.model.StoryboardScene
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared frame renderer used identically by the live Studio Preview and the
 * GIF89a / MP4 Video exporters so previews match exported files pixel-for-pixel.
 */
object MotionFrameRenderer {

    fun loadSceneBitmaps(
        context: Context,
        scenes: List<StoryboardScene>,
        targetWidth: Int,
        targetHeight: Int,
    ): Map<String, Bitmap> {
        val result = mutableMapOf<String, Bitmap>()
        for (scene in scenes) {
            val uriStr = scene.photoUriString ?: continue
            if (result.containsKey(uriStr)) continue
            decodeSampledBitmap(context, Uri.parse(uriStr), targetWidth, targetHeight)?.let { bmp ->
                result[uriStr] = bmp
            }
        }
        return result
    }

    private fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
        reqWidth: Int,
        reqHeight: Int,
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var inSampleSize = 1
            while (
                (bounds.outHeight / inSampleSize) > reqHeight * 2 &&
                (bounds.outWidth / inSampleSize) > reqWidth * 2
            ) {
                inSampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun renderFrameAtTime(
        canvas: Canvas,
        width: Int,
        height: Int,
        spec: MotionProjectSpec,
        elapsedMs: Long,
        photoCache: Map<String, Bitmap>,
    ) {
        val scenes = spec.scenes.ifEmpty {
            listOf(StoryboardScene(headline = spec.title.ifBlank { "Red's AI Motion" }))
        }
        val totalMs = spec.totalDurationMs.coerceAtLeast(400L)
        val clampedMs = (elapsedMs % totalMs).coerceAtLeast(0L)

        var cursor = 0L
        var sceneIndex = 0
        var localElapsed = 0L
        for (i in scenes.indices) {
            val dur = scenes[i].durationMs.coerceAtLeast(400L)
            if (clampedMs < cursor + dur || i == scenes.lastIndex) {
                sceneIndex = i
                localElapsed = (clampedMs - cursor).coerceIn(0L, dur)
                break
            }
            cursor += dur
        }

        val currentScene = scenes[sceneIndex]
        val sceneDur = currentScene.durationMs.coerceAtLeast(400L)
        val sceneProgress = (localElapsed.toFloat() / sceneDur.toFloat()).coerceIn(0f, 1f)
        val globalProgress = (clampedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

        val transitionStart = 0.80f
        val hasNextScene = scenes.size > 1 && sceneProgress >= transitionStart && spec.transition != SceneTransition.HARD_CUT
        val nextScene = if (hasNextScene) scenes[(sceneIndex + 1) % scenes.size] else null
        val transitionT = if (hasNextScene) {
            ((sceneProgress - transitionStart) / (1f - transitionStart)).coerceIn(0f, 1f)
        } else {
            0f
        }

        renderSceneInternal(
            canvas = canvas,
            width = width,
            height = height,
            scene = currentScene,
            sceneIndex = sceneIndex,
            totalScenes = scenes.size,
            sceneProgress = sceneProgress,
            globalProgress = globalProgress,
            style = spec.visualStyle,
            transition = spec.transition,
            photoBitmap = currentScene.photoUriString?.let { photoCache[it] },
            alphaScale = if (hasNextScene && spec.transition == SceneTransition.CROSSFADE) 1f - transitionT else 1f,
            slideOffsetX = if (hasNextScene && spec.transition == SceneTransition.SLIDE_LEFT) -width * transitionT else 0f,
        )

        if (nextScene != null) {
            when (spec.transition) {
                SceneTransition.CROSSFADE, SceneTransition.ZOOM_BURNS -> {
                    renderSceneInternal(
                        canvas = canvas,
                        width = width,
                        height = height,
                        scene = nextScene,
                        sceneIndex = (sceneIndex + 1) % scenes.size,
                        totalScenes = scenes.size,
                        sceneProgress = transitionT * 0.25f,
                        globalProgress = globalProgress,
                        style = spec.visualStyle,
                        transition = spec.transition,
                        photoBitmap = nextScene.photoUriString?.let { photoCache[it] },
                        alphaScale = transitionT,
                        slideOffsetX = 0f,
                    )
                }
                SceneTransition.SLIDE_LEFT -> {
                    renderSceneInternal(
                        canvas = canvas,
                        width = width,
                        height = height,
                        scene = nextScene,
                        sceneIndex = (sceneIndex + 1) % scenes.size,
                        totalScenes = scenes.size,
                        sceneProgress = transitionT * 0.25f,
                        globalProgress = globalProgress,
                        style = spec.visualStyle,
                        transition = spec.transition,
                        photoBitmap = nextScene.photoUriString?.let { photoCache[it] },
                        alphaScale = 1f,
                        slideOffsetX = width * (1f - transitionT),
                    )
                }
                SceneTransition.HARD_CUT -> Unit
            }
        }

        // Subtle scene progress rail at very bottom
        val railPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 255, 255, 255)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.visualStyle.accentHex.toInt()
        }
        val barHeight = (min(width, height) * 0.008f).coerceAtLeast(3f)
        canvas.drawRect(0f, height - barHeight, width.toFloat(), height.toFloat(), railPaint)
        canvas.drawRect(0f, height - barHeight, width * globalProgress, height.toFloat(), fillPaint)
    }

    private fun renderSceneInternal(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: StoryboardScene,
        sceneIndex: Int,
        totalScenes: Int,
        sceneProgress: Float,
        globalProgress: Float,
        style: MotionVisualStyle,
        transition: SceneTransition,
        photoBitmap: Bitmap?,
        alphaScale: Float,
        slideOffsetX: Float,
    ) {
        if (alphaScale <= 0.01f) return
        val saveCount = canvas.save()
        if (slideOffsetX != 0f) {
            canvas.translate(slideOffsetX, 0f)
        }

        val w = width.toFloat()
        val h = height.toFloat()
        val minDim = min(w, h)

        val alphaInt = (alphaScale.coerceIn(0f, 1f) * 255).toInt()
        val accent = applyAlpha(style.accentHex.toInt(), alphaInt)
        val secondary = applyAlpha(style.secondaryAccentHex.toInt(), alphaInt)
        val textColor = applyAlpha(style.textHex.toInt(), alphaInt)

        if (photoBitmap != null && !photoBitmap.isRecycled) {
            drawPhotoWithMotion(
                canvas = canvas,
                bitmap = photoBitmap,
                width = w,
                height = h,
                sceneProgress = sceneProgress,
                zoomEnabled = transition == SceneTransition.ZOOM_BURNS,
                alphaInt = alphaInt,
            )
            // Dark gradient scrim for crisp caption legibility
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h * 0.35f, 0f, h,
                    intArrayOf(Color.TRANSPARENT, Color.argb((alphaInt * 0.85f).toInt(), 8, 9, 12)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w, h, scrim)
        } else {
            // Gradient backdrop
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, w * 0.35f, h,
                    applyAlpha(style.bgTopHex.toInt(), alphaInt),
                    applyAlpha(style.bgBottomHex.toInt(), alphaInt),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            // Ambient radial glow
            val glowX = w * (0.5f + 0.16f * cos((globalProgress * 2 * PI + sceneIndex).toDouble()).toFloat())
            val glowY = h * (0.38f + 0.10f * sin((globalProgress * 2 * PI).toDouble()).toFloat())
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    glowX, glowY, minDim * 0.65f,
                    applyAlpha(style.accentHex.toInt(), (alphaInt * 0.34f).toInt()),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(glowX, glowY, minDim * 0.65f, glowPaint)

            // Procedural vector motion artwork
            drawMotionPattern(
                canvas = canvas,
                pattern = scene.motionPattern,
                width = w,
                height = h,
                minDim = minDim,
                t = sceneProgress,
                globalT = globalProgress,
                sceneIndex = sceneIndex,
                accent = accent,
                secondary = secondary,
                alphaInt = alphaInt,
            )
        }

        // Scene badge pill at top-left
        val enterEase = easeOutCubic((sceneProgress / 0.22f).coerceIn(0f, 1f))
        val textAlpha = (alphaInt * enterEase).toInt()
        val yShift = (1f - enterEase) * minDim * 0.045f

        val padX = w * 0.085f
        val topPad = h * 0.085f
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(style.accentHex.toInt(), (textAlpha * 0.24f).toInt())
        }
        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.003f).coerceAtLeast(1.5f)
            color = applyAlpha(style.accentHex.toInt(), (textAlpha * 0.78f).toInt())
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(style.textHex.toInt(), textAlpha)
            textSize = (minDim * 0.028f).coerceAtLeast(13f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val badgeLabel = "SCENE ${sceneIndex + 1}/$totalScenes"
        val labelWidth = badgeTextPaint.measureText(badgeLabel)
        val pillRect = RectF(
            padX,
            topPad,
            padX + labelWidth + minDim * 0.06f,
            topPad + badgeTextPaint.textSize * 1.9f,
        )
        canvas.drawRoundRect(pillRect, pillRect.height() / 2f, pillRect.height() / 2f, pillPaint)
        canvas.drawRoundRect(pillRect, pillRect.height() / 2f, pillRect.height() / 2f, pillBorder)
        canvas.drawText(
            badgeLabel,
            pillRect.left + minDim * 0.03f,
            pillRect.centerY() + badgeTextPaint.textSize * 0.34f,
            badgeTextPaint,
        )

        // Headline & subcaption
        val maxTextWidth = (w - padX * 2f).toInt().coerceAtLeast(80)
        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(textColor, textAlpha)
            textSize = (minDim * if (photoBitmap != null) 0.068f else 0.082f).coerceIn(22f, 96f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(minDim * 0.02f, 0f, minDim * 0.006f, Color.argb((textAlpha * 0.7f).toInt(), 0, 0, 0))
        }
        val headlineText = scene.headline.ifBlank { "Red's AI Motion" }
        val headlineLayout = StaticLayout.Builder
            .obtain(headlineText, 0, headlineText.length, headlinePaint, maxTextWidth)
            .setAlignment(if (photoBitmap != null) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.08f)
            .setMaxLines(4)
            .build()

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(textColor, (textAlpha * 0.84f).toInt())
            textSize = (minDim * 0.040f).coerceIn(14f, 44f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            setShadowLayer(minDim * 0.015f, 0f, minDim * 0.004f, Color.argb((textAlpha * 0.65f).toInt(), 0, 0, 0))
        }
        val subLayout = if (scene.subcaption.isNotBlank()) {
            StaticLayout.Builder
                .obtain(scene.subcaption, 0, scene.subcaption.length, subPaint, maxTextWidth)
                .setAlignment(if (photoBitmap != null) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.15f)
                .setMaxLines(3)
                .build()
        } else {
            null
        }

        val totalBlockHeight = headlineLayout.height + (subLayout?.height?.plus(minDim * 0.03f) ?: 0f)
        val blockStartY = if (photoBitmap != null) {
            (h - totalBlockHeight - h * 0.09f) + yShift
        } else {
            ((h - totalBlockHeight) * 0.54f) + yShift
        }

        canvas.save()
        canvas.translate(padX, blockStartY)
        headlineLayout.draw(canvas)
        if (subLayout != null) {
            canvas.translate(0f, headlineLayout.height + minDim * 0.028f)
            subLayout.draw(canvas)
        }
        canvas.restore()

        canvas.restoreToCount(saveCount)
    }

    private fun drawPhotoWithMotion(
        canvas: Canvas,
        bitmap: Bitmap,
        width: Float,
        height: Float,
        sceneProgress: Float,
        zoomEnabled: Boolean,
        alphaInt: Int,
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = maxOf(width / bw, height / bh)
        val zoom = if (zoomEnabled) 1f + 0.12f * sceneProgress else 1.03f
        val scale = baseScale * zoom
        val drawW = bw * scale
        val drawH = bh * scale
        val dx = (width - drawW) / 2f
        val dy = (height - drawH) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }
        canvas.drawBitmap(bitmap, null, RectF(dx, dy, dx + drawW, dy + drawH), paint)
    }

    private fun drawMotionPattern(
        canvas: Canvas,
        pattern: SceneMotionPattern,
        width: Float,
        height: Float,
        minDim: Float,
        t: Float,
        globalT: Float,
        sceneIndex: Int,
        accent: Int,
        secondary: Int,
        alphaInt: Int,
    ) {
        val angleBase = (t * 2.0 * PI + sceneIndex * 1.1)
        when (pattern) {
            SceneMotionPattern.ORBIT_PULSE -> {
                val cx = width * 0.5f
                val cy = height * 0.44f
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minDim * 0.0045f).coerceAtLeast(1.5f)
                }
                for (ring in 1..4) {
                    val r = minDim * (0.14f + ring * 0.085f) * (1f + 0.03f * sin(angleBase + ring).toFloat())
                    ringPaint.color = applyAlpha(if (ring % 2 == 0) secondary else accent, (alphaInt * (0.36f - ring * 0.06f)).toInt())
                    canvas.drawCircle(cx, cy, r, ringPaint)

                    val nodeAngle = angleBase * (if (ring % 2 == 0) 1.0 else -1.2) + ring
                    val nx = cx + r * cos(nodeAngle).toFloat()
                    val ny = cy + r * sin(nodeAngle).toFloat()
                    val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = applyAlpha(secondary, (alphaInt * 0.72f).toInt())
                    }
                    canvas.drawCircle(nx, ny, minDim * 0.011f, nodePaint)
                }
            }
            SceneMotionPattern.WAVE_HORIZON -> {
                val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minDim * 0.006f).coerceAtLeast(2f)
                }
                val steps = 42
                for (layer in 0 until 4) {
                    val path = Path()
                    val baseY = height * (0.64f + layer * 0.055f)
                    val amp = minDim * (0.045f - layer * 0.007f)
                    wavePaint.color = applyAlpha(if (layer % 2 == 0) accent else secondary, (alphaInt * (0.48f - layer * 0.08f)).toInt())
                    for (i in 0..steps) {
                        val x = width * (i.toFloat() / steps)
                        val phase = (i.toFloat() / steps) * 3.0 * PI + t * 2.0 * PI + layer * 0.9
                        val y = baseY + amp * sin(phase).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, wavePaint)
                }
            }
            SceneMotionPattern.PARTICLE_DRIFT -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (p in 0 until 28) {
                    val seedX = ((p * 73 + sceneIndex * 31) % 100) / 100f
                    val seedY = ((p * 47 + sceneIndex * 19) % 100) / 100f
                    val speed = 0.25f + (p % 5) * 0.09f
                    val x = ((seedX + t * speed * 0.4f) % 1f) * width
                    val y = ((seedY - t * speed + 2f) % 1f) * height
                    val radius = minDim * (0.005f + (p % 4) * 0.003f)
                    dotPaint.color = applyAlpha(
                        if (p % 3 == 0) secondary else accent,
                        (alphaInt * (0.22f + (p % 5) * 0.11f)).toInt(),
                    )
                    canvas.drawCircle(x, y, radius, dotPaint)
                }
            }
            SceneMotionPattern.GRID_SCAN -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = (minDim * 0.0025f).coerceAtLeast(1f)
                    color = applyAlpha(accent, (alphaInt * 0.18f).toInt())
                }
                val cols = 8
                val rows = 8
                for (c in 1 until cols) {
                    val x = width * (c.toFloat() / cols)
                    canvas.drawLine(x, 0f, x, height, linePaint)
                }
                for (r in 1 until rows) {
                    val y = height * (r.toFloat() / rows)
                    canvas.drawLine(0f, y, width, y, linePaint)
                }
                val scanY = ((globalT * 2f + t) % 1f) * height
                val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = (minDim * 0.007f).coerceAtLeast(2.5f)
                    color = applyAlpha(secondary, (alphaInt * 0.55f).toInt())
                }
                canvas.drawLine(0f, scanY, width, scanY, scanPaint)
            }
        }
    }

    private fun easeOutCubic(x: Float): Float {
        val inv = 1f - x.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    private fun applyAlpha(argb: Int, alpha: Int): Int {
        val clamped = alpha.coerceIn(0, 255)
        return (argb and 0x00FFFFFF) or (clamped shl 24)
    }
}
