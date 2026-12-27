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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.example.R
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-HD animated launch/loading screen built around the full 1254x1254 Red's AI emblem:
 * - Animated layered logo backdrop (scaled neural-brain glow, counter-motion echo, vignette)
 * - 60fps GPU-drawn orbital telemetry rings, crimson energy arcs, floating particles & waveform
 * - 3D-tilting, breathing hero logo with rotating sweep halo & diagonal specular sheen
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
            0.58f to "Preparing unrestricted GIF & MP4 engines...",
            0.86f to "Initializing edge compute & memory vault...",
            1.0f to "Ready",
        )
        val stepDelay = (autoCompleteDurationMs / steps.size).coerceAtLeast(180L)
        for ((target, label) in steps) {
            stageLabel = label
            progress = target
            delay(stepDelay)
        }
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "reds_ultra_hd_loading")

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
        targetValue = 0.27f,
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
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_pulse",
    )
    val heroFloatY by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_float_y",
    )
    val heroTiltY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_tilt_y",
    )
    val heroTiltX by infiniteTransition.animateFloat(
        initialValue = 3.5f,
        targetValue = -3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero_logo_tilt_x",
    )

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    val sheenOffset by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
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

        // 1. Animated Ultra-HD Logo Background Layer (scaled breathing emblem + counter-echo)
        Image(
            bitmap = logoBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = bgScale
                    scaleY = bgScale
                    rotationZ = bgRotation
                    alpha = bgAlpha
                },
        )

        Image(
            bitmap = logoBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = bgScale * 1.32f
                    scaleY = bgScale * 1.32f
                    rotationZ = -bgRotation * 1.6f
                    alpha = bgAlpha * 0.42f
                },
        )

        // 2. Deep atmospheric gradient vignette + animated GPU vector rings, particles, and waveform
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f
            val minDim = size.minDimension

            // Radial crimson core + obsidian edge vignette
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrimsonPrimary.copy(alpha = 0.18f + 0.08f * sin(phase)),
                        CrimsonDeep.copy(alpha = 0.24f),
                        ObsidianBlack.copy(alpha = 0.90f),
                        ObsidianBlack.copy(alpha = 0.98f),
                    ),
                    center = Offset(cx, cy),
                    radius = minDim * 0.95f,
                ),
            )

            // Counter-rotating concentric telemetry rings around the hero logo
            val outerR = minDim * 0.37f
            val innerR = minDim * 0.31f

            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = CrimsonPrimary.copy(alpha = 0.28f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            CrimsonPrimary.copy(alpha = 0.9f),
                            Color.White.copy(alpha = 0.85f),
                            CrimsonHover,
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                    ),
                    startAngle = 0f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(cx - outerR, cy - outerR),
                    size = Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round),
                )
                // Precision tick markers
                for (tick in 0 until 24) {
                    val rad = (tick * 15.0) * (PI / 180.0)
                    val inner = outerR - if (tick % 3 == 0) 14f else 7f
                    drawLine(
                        color = if (tick % 6 == 0) CrimsonHover else AshText.copy(alpha = 0.35f),
                        start = Offset(cx + inner * cos(rad).toFloat(), cy + inner * sin(rad).toFloat()),
                        end = Offset(cx + outerR * cos(rad).toFloat(), cy + outerR * sin(rad).toFloat()),
                        strokeWidth = if (tick % 6 == 0) 3f else 1.5f,
                    )
                }
            }

            rotate(degrees = -orbitAngle * 1.4f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = CrimsonHover.copy(alpha = 0.55f),
                    startAngle = 40f,
                    sweepAngle = 85f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = PlatinumText.copy(alpha = 0.45f),
                    startAngle = 220f,
                    sweepAngle = 60f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round),
                )
            }

            // Ascending neural embers / particles across the background
            for (i in 0 until 32) {
                val seedX = ((i * 67 + 19) % 100) / 100f
                val seedY = ((i * 43 + 7) % 100) / 100f
                val drift = ((phase / (2f * PI.toFloat())) * (0.25f + (i % 4) * 0.1f))
                val px = ((seedX + 0.04f * sin(phase + i)) * w).coerceIn(0f, w)
                val py = ((seedY - drift + 2f) % 1f) * h
                val radius = 2f + (i % 4) * 1.8f
                val particleAlpha = 0.25f + 0.45f * (0.5f + 0.5f * sin(phase * 1.5f + i))
                drawCircle(
                    color = if (i % 5 == 0) PlatinumText.copy(alpha = particleAlpha) else CrimsonHover.copy(alpha = particleAlpha),
                    radius = radius,
                    center = Offset(px, py),
                )
            }

            // Animated neural waveform bars echoing the Red's AI logo spectrum
            val barCount = 29
            val waveWidth = minDim * 0.56f
            val waveStartX = cx - waveWidth / 2f
            val waveBaseY = cy + outerR * 1.06f
            val spacing = waveWidth / barCount
            for (b in 0 until barCount) {
                val distFromCenter = kotlin.math.abs(b - barCount / 2f) / (barCount / 2f)
                val envelope = (1f - distFromCenter * 0.78f).coerceAtLeast(0.15f)
                val osc = 0.45f + 0.55f * kotlin.math.abs(sin(phase * 2f + b * 0.45f))
                val barH = minDim * 0.055f * envelope * osc
                val bx = waveStartX + b * spacing
                drawRoundRect(
                    color = if (distFromCenter < 0.25f) CrimsonHover else CrimsonPrimary.copy(alpha = 0.85f),
                    topLeft = Offset(bx, waveBaseY - barH / 2f),
                    size = Size((spacing * 0.48f).coerceAtLeast(3f), barH),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }
        }

        // 3. Foreground Animated Hero Logo + Initialization HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top minimal badge + Skip action for immediate responsiveness
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = GraphiteElevated.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, GraphiteOutline),
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Text(
                        text = "RED'S AI · CORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = AshText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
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
                        color = PlatinumText,
                    )
                }
            }

            // Centerpiece 3D-animated ultra-HD Red's AI logo with rotating glow border & specular sweep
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
                    // Rotating sweep-glow frame
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val corner = size.minDimension * 0.20f
                        rotate(degrees = orbitAngle) {
                            drawRoundRect(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        CrimsonPrimary,
                                        PlatinumText.copy(alpha = 0.9f),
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
                            .clip(RoundedCornerShape(constrainedLogoSize * 0.20f))
                            .border(
                                1.5.dp,
                                CrimsonPrimary.copy(alpha = 0.65f),
                                RoundedCornerShape(constrainedLogoSize * 0.20f),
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

                        // Animated diagonal specular light glint across the hero emblem
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val startX = size.width * sheenOffset
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.22f),
                                        CrimsonHover.copy(alpha = 0.16f),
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

            // Bottom loading stage & progress indicator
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
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = CrimsonPrimary,
                    trackColor = GraphiteElevated,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Local-First · Unrestricted Media Engine",
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelText,
                )
            }
        }
    }
}
