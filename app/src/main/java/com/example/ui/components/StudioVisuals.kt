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
import com.example.ui.theme.GraphiteOutlineStrong
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.TitaniumSpecularTop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * High-resolution luxury obsidian & crimson architectural backdrop.
 * Uses Coil AsyncImage to decode bundled artwork off the UI thread while maintaining
 * crisp foreground contrast on every screen.
 */
@Composable
fun StudioAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val safeIntensity = intensity.coerceIn(0.25f, 1.5f)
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
                .alpha((0.58f * safeIntensity).coerceIn(0.32f, 0.85f)),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // Subtle obsidian contrast scrim + soft top/bottom crimson depth
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.56f),
                                ObsidianBlack.copy(alpha = 0.42f),
                                ObsidianBlack.copy(alpha = 0.72f),
                            ),
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CrimsonDeep.copy(alpha = 0.16f * safeIntensity),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.08f),
                            radius = size.maxDimension * 0.6f,
                        ),
                    )
                },
            content = content,
        )
    }
}

/**
 * Luxury photography hero banner card used on major destinations
 * (Memory Vault, Motion Studio, History, and Chat welcome).
 */
@Composable
fun StudioHeroArtworkBanner(
    @DrawableRes artworkRes: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badgeLabel: String? = null,
    height: Dp = 128.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(artworkRes) else null
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteDeep,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    TitaniumSpecularTop,
                    GraphiteOutlineStrong,
                    CrimsonPrimary.copy(alpha = 0.42f),
                ),
            ),
        ),
        shadowElevation = 10.dp,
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
            // Left-heavy dark editorial scrim so display text stays crystal legible
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.90f),
                                ObsidianBlack.copy(alpha = 0.68f),
                                ObsidianBlack.copy(alpha = 0.25f),
                            ),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!badgeLabel.isNullOrBlank()) {
                        Surface(
                            color = CrimsonContainer.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, CrimsonHover.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = badgeLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = PlatinumText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = PlatinumText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AshText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    trailing()
                }
            }
            StudioLaserDivider(
                accentColor = CrimsonPrimary.copy(alpha = 0.72f),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * Compact status pill displaying the automatically detected working microphone.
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
        micState.isScanning -> "Scanning mics..."
        active != null -> active.deviceTypeLabel
        else -> "Auto Mic"
    }
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = GraphiteDeep.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StudioSignalLed(color = statusColor, pulse = micState.isScanning, size = 6.dp)
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = "Active microphone",
                tint = PlatinumText,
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
 * Animated Studio VU / Harmonic Spectrum Equalizer strip for active audio playback.
 */
@Composable
fun StudioSpectrumEqualizer(
    barCount: Int = 12,
    isActive: Boolean = true,
    energy: Float = 0.65f,
    accentColor: Color = CrimsonPrimary,
    peakColor: Color = AmberStatus,
    barHeight: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "studio_eq")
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
 * Glowing studio status LED with halo bloom.
 */
@Composable
fun StudioSignalLed(
    color: Color = EmeraldStatus,
    pulse: Boolean = true,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val alpha = if (pulse) {
        val t = rememberInfiniteTransition(label = "studio_led")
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
 * Thin glowing studio laser-crimson divider line beneath headers or above footers.
 */
@Composable
fun StudioLaserDivider(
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
 * Compact segmented hardware LED badge row.
 */
@Composable
fun StudioLedBarStrip(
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
