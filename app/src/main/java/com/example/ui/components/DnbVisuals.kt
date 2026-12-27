package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full-screen DnB sound-system rack & sub-bass oscilloscope backdrop.
 * Keeps foreground text crisp against obsidian black while injecting technical depth.
 */
@Composable
fun DnbSubBassBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    showOscilloscopeWave: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val safeIntensity = intensity.coerceIn(0.2f, 1.5f)
    Box(
        modifier = modifier
            .background(ObsidianBlack)
            .drawBehind {
                val w = size.width
                val h = size.height

                // Sub-bass upper-center radial stage wash
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CrimsonDeep.copy(alpha = 0.22f * safeIntensity),
                            CrimsonPrimary.copy(alpha = 0.06f * safeIntensity),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, h * 0.08f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )

                // Precision rack grid lines
                val step = 44.dp.toPx()
                if (step > 0f) {
                    var x = 0f
                    while (x <= w) {
                        drawLine(
                            color = GraphiteOutline.copy(alpha = 0.20f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1f,
                        )
                        x += step
                    }
                    var y = 0f
                    while (y <= h) {
                        drawLine(
                            color = GraphiteOutline.copy(alpha = 0.16f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                        )
                        y += step
                    }
                }

                // Bottom-edge ambient sub-bass crimson horizon + wave trace
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            CrimsonDeep.copy(alpha = 0.12f * safeIntensity),
                        ),
                        startY = h * 0.65f,
                        endY = h,
                    ),
                )

                if (showOscilloscopeWave && w > 0f && h > 0f) {
                    val baseY = h * 0.88f
                    val amp = 14.dp.toPx() * safeIntensity
                    val wavePath = Path().apply {
                        moveTo(0f, baseY)
                        val steps = 48
                        for (i in 0..steps) {
                            val t = i.toFloat() / steps.toFloat()
                            val px = w * t
                            val env = sin(t * PI).toFloat()
                            val py = baseY + sin(t * PI * 6.0).toFloat() * amp * env
                            lineTo(px, py)
                        }
                    }
                    drawPath(
                        path = wavePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                CrimsonPrimary.copy(alpha = 0.22f * safeIntensity),
                                CrimsonHover.copy(alpha = 0.26f * safeIntensity),
                                Color.Transparent,
                            ),
                        ),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            },
        content = content,
    )
}

/**
 * Animated DnB VU / Harmonic Spectrum Equalizer strip for headers, live voice, and active audio playback.
 */
@Composable
fun DnbSpectrumEqualizer(
    barCount: Int = 12,
    isActive: Boolean = true,
    energy: Float = 0.65f,
    accentColor: Color = CrimsonPrimary,
    peakColor: Color = AmberStatus,
    barHeight: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "dnb_eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 690 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eq_phase",
    )

    Canvas(
        modifier = modifier
            .height(barHeight)
            .width((barCount * 5).dp),
    ) {
        val count = barCount.coerceAtLeast(3)
        val slotW = size.width / count
        val barW = (slotW * 0.58f).coerceAtLeast(2f)
        val clampedEnergy = energy.coerceIn(0.15f, 1f)

        for (i in 0 until count) {
            val harmonic = abs(sin(phase + i * 0.72f)) * 0.7f + abs(sin(phase * 1.5f - i * 0.35f)) * 0.3f
            val level = if (isActive) {
                (0.24f + 0.76f * harmonic * clampedEnergy).coerceIn(0.18f, 1f)
            } else {
                0.16f + 0.12f * harmonic
            }
            val bh = size.height * level
            val x = i * slotW + (slotW - barW) * 0.5f
            val y = size.height - bh

            val barColor = when {
                !isActive -> GraphiteOutline.copy(alpha = 0.85f)
                level > 0.84f -> peakColor
                level > 0.68f -> CrimsonHover
                else -> accentColor
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(1.5f, 1.5f),
            )
        }
    }
}

/**
 * Glowing DnB status LED with halo bloom.
 */
@Composable
fun DnbSignalLed(
    color: Color = EmeraldStatus,
    pulse: Boolean = true,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val alpha = if (pulse) {
        val t = rememberInfiniteTransition(label = "dnb_led")
        val a by t.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 860, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "led_alpha",
        )
        a
    } else {
        1f
    }

    Box(
        modifier = modifier
            .size(size * 1.9f)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.55f * alpha), Color.Transparent),
                        center = center,
                        radius = this.size.maxDimension * 0.55f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha)),
        )
    }
}

/**
 * Thin glowing DnB laser-crimson divider line beneath headers or above footers.
 */
@Composable
fun DnbLaserDivider(
    modifier: Modifier = Modifier,
    accentColor: Color = CrimsonPrimary,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.5.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accentColor.copy(alpha = 0.8f),
                        PlatinumText.copy(alpha = 0.5f),
                        accentColor.copy(alpha = 0.8f),
                        Color.Transparent,
                    ),
                ),
            ),
    )
}

/**
 * Compact segmented hardware LED badge row (static minimal footprint).
 */
@Composable
fun DnbLedBarStrip(
    activeSegments: Int = 5,
    totalSegments: Int = 6,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (idx in 0 until totalSegments) {
            val lit = idx < activeSegments
            val segColor = when {
                !lit -> GraphiteOutline
                idx >= totalSegments - 1 -> AmberStatus
                idx >= totalSegments - 2 -> CrimsonHover
                else -> CrimsonPrimary
            }
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(segColor),
            )
        }
    }
}
