package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.StudioSignalLed
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.GraphiteOutlineStrong
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianChip
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-HD Studio Launch Deck built around the full 1254x1254 Red's AI emblem:
 * - Animated layered logo backdrop + precision frequency rack grid
 * - 36-band radial harmonic spectrum analyzer & counter-rotating laser telemetry rings
 * - 3D-tilting, bass-reactive hero emblem with sweep glow & specular glint
 */
@Composable
fun RedsLoadingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    autoCompleteDurationMs: Long = 2400L,
) {
    val logoBitmap = ImageBitmap.imageResource(id = R.drawable.reds_ai_logo)

    var progress by remember { mutableFloatStateOf(0.08f) }
    var stageLabel by remember { mutableStateOf("Initializing local memory vault...") }

    LaunchedEffect(Unit) {
        com.example.core.audio.RedsSoundEngine.playBootChime()
        val steps = listOf(
            0.28f to "Calibrating Red's AI reasoning core...",
            0.58f to "Arming live vocal deck & studio FX...",
            0.86f to "Mounting edge compute & memory rack...",
            1.0f to "System Ready",
        )
        val stepDelay = (autoCompleteDurationMs / steps.size).coerceAtLeast(180L)
        for ((target, label) in steps) {
            stageLabel = label
            progress = target
            delay(stepDelay)
        }
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "reds_studio_loading")

    val bgScale by infiniteTransition.animateFloat(
        initialValue = 1.24f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bg_logo_scale",
    )
    val bgRotation by infiniteTransition.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bg_logo_rotation",
    )
    val bgAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bg_logo_alpha",
    )

    val heroPulse by infiniteTransition.animateFloat(
        initialValue = 0.965f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1380, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_pulse",
    )
    val heroFloatY by infiniteTransition.animateFloat(
        initialValue = -9f,
        targetValue = 9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_float_y",
    )
    val heroTiltY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_tilt_y",
    )
    val heroTiltX by infiniteTransition.animateFloat(
        initialValue = 3.5f,
        targetValue = -3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_tilt_x",
    )

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    val sheenOffset by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "specular_sheen",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("reds_loading_screen"),
    ) {
        val heroLogoSize = min(maxWidth, maxHeight) * 0.44f
        val constrainedLogoSize = heroLogoSize.coerceIn(170.dp, 280.dp)

        val backdropPreview = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_studio_backdrop)
        } else {
            null
        }
        val corePreview = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_live_core)
        } else {
            null
        }

        // 1. Luxury Obsidian & Crimson Studio Backdrop Artwork
        AsyncImage(
            model = R.drawable.img_studio_backdrop,
            contentDescription = null,
            placeholder = backdropPreview,
            error = backdropPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.04f + (bgScale - 1.24f) * 0.25f
                    scaleY = 1.04f + (bgScale - 1.24f) * 0.25f
                    alpha = (0.72f + bgAlpha * 0.6f).coerceIn(0.62f, 0.90f)
                },
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = R.drawable.img_live_core,
                contentDescription = null,
                placeholder = corePreview,
                error = corePreview,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(constrainedLogoSize * 1.95f)
                    .graphicsLayer {
                        scaleX = bgScale * 0.86f
                        scaleY = bgScale * 0.86f
                        rotationZ = bgRotation * 2.2f
                        translationY = -48f
                    }
                    .alpha(bgAlpha * 0.82f),
            )
        }

        // 2. Studio rack grid + sub-bass radial spotlight + 36-band radial analyzer + spectrum bars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f
            val minDim = size.minDimension

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrimsonPrimary.copy(alpha = 0.24f + 0.10f * sin(phase)),
                        CrimsonDeep.copy(alpha = 0.28f),
                        ObsidianBlack.copy(alpha = 0.90f),
                        ObsidianBlack.copy(alpha = 0.98f),
                    ),
                    center = Offset(cx, cy),
                    radius = minDim * 0.95f,
                ),
            )

            // Precision hardware grid
            val gridStep = 48.dp.toPx()
            if (gridStep > 0f) {
                var gx = 0f
                while (gx <= w) {
                    drawLine(
                        color = GraphiteOutline.copy(alpha = 0.16f),
                        start = Offset(gx, 0f),
                        end = Offset(gx, h),
                        strokeWidth = 1f,
                    )
                    gx += gridStep
                }
            }

            val outerR = minDim * 0.38f
            val innerR = minDim * 0.32f

            // Precision cybernetic telemetry orbit ring with cardinal beacon nodes
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrimsonPrimary.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = outerR * 1.15f,
                ),
                radius = outerR * 1.15f,
                center = Offset(cx, cy),
            )
            val beaconAngles = listOf(0f, 90f, 180f, 270f)
            for (angle in beaconAngles) {
                val rad = (angle + orbitAngle * 0.25f) * (PI / 180.0)
                val bx = cx + outerR * cos(rad).toFloat()
                val by = cy + outerR * sin(rad).toFloat()
                drawCircle(
                    color = CrimsonHover,
                    radius = 3.5f,
                    center = Offset(bx, by),
                )
            }

            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = CrimsonPrimary.copy(alpha = 0.34f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            CrimsonPrimary.copy(alpha = 0.95f),
                            PlatinumText.copy(alpha = 0.9f),
                            CrimsonHover,
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                    ),
                    startAngle = 0f,
                    sweepAngle = 135f,
                    useCenter = false,
                    topLeft = Offset(cx - outerR, cy - outerR),
                    size = Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round),
                )
                for (tick in 0 until 24) {
                    val rad = (tick * 15.0) * (PI / 180.0)
                    val inner = outerR - if (tick % 3 == 0) 15f else 7f
                    drawLine(
                        color = if (tick % 6 == 0) CrimsonHover else AshText.copy(alpha = 0.4f),
                        start = Offset(cx + inner * cos(rad).toFloat(), cy + inner * sin(rad).toFloat()),
                        end = Offset(cx + outerR * cos(rad).toFloat(), cy + outerR * sin(rad).toFloat()),
                        strokeWidth = if (tick % 6 == 0) 3f else 1.5f,
                    )
                }
            }

            rotate(degrees = -orbitAngle * 1.45f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = CrimsonHover.copy(alpha = 0.65f),
                    startAngle = 40f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = PlatinumText.copy(alpha = 0.5f),
                    startAngle = 220f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                )
            }

            // Ascending laser embers
            for (i in 0 until 32) {
                val seedX = ((i * 67 + 19) % 100) / 100f
                val seedY = ((i * 43 + 7) % 100) / 100f
                val drift = ((phase / (2f * PI.toFloat())) * (0.25f + (i % 4) * 0.1f))
                val px = ((seedX + 0.04f * sin(phase + i)) * w).coerceIn(0f, w)
                val py = ((seedY - drift + 2f) % 1f) * h
                val radius = 2f + (i % 4) * 1.8f
                val particleAlpha = 0.28f + 0.45f * (0.5f + 0.5f * sin(phase * 1.5f + i))
                drawCircle(
                    color = if (i % 5 == 0) PlatinumText.copy(alpha = particleAlpha) else CrimsonHover.copy(alpha = particleAlpha),
                    radius = radius,
                    center = Offset(px, py),
                )
            }

            // Precision laser horizon line beneath emblem
            val horizonW = minDim * 0.58f
            val horizonY = cy + outerR * 1.08f
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        CrimsonPrimary.copy(alpha = 0.45f),
                        PlatinumText.copy(alpha = 0.85f),
                        CrimsonPrimary.copy(alpha = 0.45f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(cx - horizonW / 2f, horizonY),
                end = Offset(cx + horizonW / 2f, horizonY),
                strokeWidth = 2.dp.toPx(),
            )
            // Center telemetry status node
            drawCircle(
                color = CrimsonHover,
                radius = 3.dp.toPx(),
                center = Offset(cx, horizonY),
            )
            drawCircle(
                color = PlatinumText,
                radius = 1.5.dp.toPx(),
                center = Offset(cx, horizonY),
            )
        }

        // 3. Foreground Animated Hero Logo + Studio Initialization HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = ObsidianChip,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StudioSignalLed(color = EmeraldStatus, size = 6.dp)
                        Text(
                            text = "Red's AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlatinumText,
                        )
                    }
                }

                TextButton(
                    onClick = onFinished,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag("loading_screen_skip_button"),
                ) {
                    Text(
                        text = "Enter",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrimsonHover,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(constrainedLogoSize)
                        .graphicsLayer {
                            scaleX = heroPulse
                            scaleY = heroPulse
                            translationY = heroFloatY
                            rotationX = heroTiltX
                            rotationY = heroTiltY
                            cameraDistance = 16f * density
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val corner = size.minDimension * 0.16f
                        rotate(degrees = orbitAngle) {
                            drawRoundRect(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        CrimsonPrimary,
                                        PlatinumText.copy(alpha = 0.92f),
                                        CrimsonDeep,
                                        CrimsonHover,
                                        CrimsonPrimary,
                                    ),
                                ),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 6f),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(RoundedCornerShape(constrainedLogoSize * 0.16f))
                            .border(
                                1.5.dp,
                                CrimsonPrimary.copy(alpha = 0.75f),
                                RoundedCornerShape(constrainedLogoSize * 0.16f),
                            ),
                    ) {
                        Image(
                            bitmap = logoBitmap,
                            contentDescription = stringResource(id = R.string.app_name),
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("loading_animated_logo"),
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val startX = size.width * sheenOffset
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.24f),
                                        CrimsonHover.copy(alpha = 0.18f),
                                        Color.Transparent,
                                    ),
                                    start = Offset(startX - size.width * 0.35f, 0f),
                                    end = Offset(startX + size.width * 0.35f, size.height),
                                ),
                                blendMode = BlendMode.Screen,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = stringResource(id = R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = PlatinumText,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(id = R.string.brand_tagline),
                    style = MaterialTheme.typography.labelMedium,
                    color = CrimsonHover,
                    textAlign = TextAlign.Center,
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stageLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = AshText,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = CrimsonHover,
                    trackColor = Color.White.copy(alpha = 0.10f),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Local-first personal AI studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelText,
                )
            }
        }
    }
}
