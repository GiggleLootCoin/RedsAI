package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.audio.MicHealthStatus
import com.example.core.audio.SmartMicState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.HairlineBottom
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianChip
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SilverText
import com.example.ui.theme.TitaniumSpecularEdge
import com.example.ui.theme.TitaniumSpecularTop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Refined deep obsidian & ambient ruby backdrop for every screen.
 * Balances subtle editorial depth with crystal-clear foreground legibility.
 */
@Composable
fun StudioAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val safeIntensity = intensity.coerceIn(0.25f, 1.4f)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_backdrop)
    } else {
        null
    }

    Box(
        modifier = modifier.background(ObsidianBlack),
    ) {
        AsyncImage(
            model = R.drawable.img_studio_backdrop,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha((0.26f * safeIntensity).coerceIn(0.14f, 0.36f)),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // Pure smoked carbon vertical vignette (neutralizes dusty backdrop tints)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.80f),
                                ObsidianBlack.copy(alpha = 0.76f),
                                ObsidianBlack.copy(alpha = 0.94f),
                            ),
                        ),
                    )
                    // Focused top-right pure cinema-red ambient bloom
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CrimsonPrimary.copy(alpha = 0.16f * safeIntensity),
                                CrimsonDeep.copy(alpha = 0.08f * safeIntensity),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.90f, size.height * 0.05f),
                            radius = size.maxDimension * 0.54f,
                        ),
                    )
                    // Subtle bottom-left brushed-gunmetal depth
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF1A1A1E).copy(alpha = 0.28f * safeIntensity),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.10f, size.height * 0.90f),
                            radius = size.maxDimension * 0.50f,
                        ),
                    )
                },
            content = content,
        )
    }
}

/**
 * Editorial flagship hero artwork banner with soft scrim, frosted pill badge,
 * and specular top hairline border.
 */
@Composable
fun StudioHeroArtworkBanner(
    @DrawableRes artworkRes: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badgeLabel: String? = null,
    height: Dp = 132.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(artworkRes) else null
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteDeep,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    TitaniumSpecularTop,
                    TitaniumSpecularEdge,
                    HairlineBottom,
                ),
            ),
        ),
        shadowElevation = 12.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            AsyncImage(
                model = artworkRes,
                contentDescription = title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Multi-stop cinematic dark scrim for high legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.92f),
                                ObsidianBlack.copy(alpha = 0.72f),
                                ObsidianBlack.copy(alpha = 0.30f),
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ObsidianBlack.copy(alpha = 0.38f),
                            ),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!badgeLabel.isNullOrBlank()) {
                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.66f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(CrimsonHover),
                                )
                                Text(
                                    text = badgeLabel.replaceFirstChar { it.uppercase() }
                                        .lowercase()
                                        .replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PlatinumText,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PlatinumText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    trailing()
                }
            }
        }
    }
}

/**
 * Refined frosted pill displaying the automatically detected working microphone.
 */
@Composable
fun StudioSmartMicPill(
    micState: SmartMicState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = micState.activeMic
    val statusColor = when {
        micState.isScanning -> AmberStatus
        active?.status == MicHealthStatus.WORKING -> EmeraldStatus
        active?.status == MicHealthStatus.LOW_SIGNAL -> AmberStatus
        active?.status == MicHealthStatus.DEAD_OR_SILENT || active?.status == MicHealthStatus.ERROR -> CrimsonHover
        else -> AshText
    }
    val label = when {
        micState.isScanning -> "Scanning…"
        active != null -> active.deviceTypeLabel
        else -> "Auto Mic"
    }
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = ObsidianChip,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.42f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StudioSignalLed(color = statusColor, pulse = micState.isScanning, size = 6.dp)
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = "Active microphone",
                tint = SilverText,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PlatinumText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Subtle animated harmonic bars for active audio playback.
 */
@Composable
fun StudioSpectrumEqualizer(
    barCount: Int = 10,
    isActive: Boolean = true,
    energy: Float = 0.65f,
    accentColor: Color = CrimsonHover,
    peakColor: Color = Color.White,
    barHeight: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "studio_eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 740 else 2400, easing = LinearEasing),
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
        val barW = (slotW * 0.52f).coerceAtLeast(2f)
        val clampedEnergy = energy.coerceIn(0.15f, 1f)

        for (i in 0 until count) {
            val harmonic = abs(sin(phase + i * 0.72f)) * 0.7f + abs(sin(phase * 1.5f - i * 0.35f)) * 0.3f
            val level = if (isActive) {
                (0.24f + 0.76f * harmonic * clampedEnergy).coerceIn(0.18f, 1f)
            } else {
                0.18f + 0.12f * harmonic
            }
            val bh = size.height * level
            val x = i * slotW + (slotW - barW) * 0.5f
            val y = (size.height - bh) / 2f

            val barColor = when {
                !isActive -> GraphiteOutline
                level > 0.86f -> peakColor.copy(alpha = 0.9f)
                level > 0.65f -> accentColor
                else -> CrimsonPrimary
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/**
 * Refined status dot with soft radial glow.
 */
@Composable
fun StudioSignalLed(
    color: Color = EmeraldStatus,
    pulse: Boolean = true,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val alpha = if (pulse) {
        val t = rememberInfiniteTransition(label = "studio_led")
        val a by t.animateFloat(
            initialValue = 0.52f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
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
                        colors = listOf(color.copy(alpha = 0.42f * alpha), Color.Transparent),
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
 * Ultra-subtle hairline divider rule fading smoothly to transparent at edges.
 */
@Composable
fun StudioLaserDivider(
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accentColor.copy(alpha = 0.14f),
                        accentColor.copy(alpha = 0.20f),
                        accentColor.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                ),
            ),
    )
}

/**
 * Kept for compatibility — now renders ultra-minimal soft dot accents instead of boxy LED bars.
 */
@Composable
fun StudioLedBarStrip(
    activeSegments: Int = 4,
    totalSegments: Int = 5,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (idx in 0 until totalSegments) {
            val lit = idx < activeSegments
            Box(
                modifier = Modifier
                    .size(if (lit) 4.dp else 3.5.dp)
                    .clip(CircleShape)
                    .background(
                        if (lit) CrimsonHover.copy(alpha = 0.72f) else GraphiteOutline,
                    ),
            )
        }
    }
}
