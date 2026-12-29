package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ProviderHealth
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSubtleGlow
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassElevatedBottom
import com.example.ui.theme.GlassElevatedTop
import com.example.ui.theme.GlassSurfaceBottom
import com.example.ui.theme.GlassSurfaceTop
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.HairlineBottom
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianButtonDisabled
import com.example.ui.theme.ObsidianButtonMuted
import com.example.ui.theme.ObsidianChip
import com.example.ui.theme.ObsidianCodeBg
import com.example.ui.theme.ObsidianCodeHeader
import com.example.ui.theme.ObsidianInlineCodeRed
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianInputFocused
import com.example.ui.theme.ObsidianOfflineBanner
import com.example.ui.theme.ObsidianSheet
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.RubyGradientEnd
import com.example.ui.theme.RubyGradientStart
import com.example.ui.theme.SilverText
import com.example.ui.theme.SteelText
import com.example.ui.theme.TitaniumSpecularEdge
import com.example.ui.theme.TitaniumSpecularTop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Shared luxury geometry & design tokens
val LuxuryCardShape = RoundedCornerShape(22.dp)
val LuxuryChipShape = RoundedCornerShape(50)
val LuxuryButtonShape = RoundedCornerShape(50)
val LuxuryInputShape = RoundedCornerShape(16.dp)
val LuxuryDialogShape = RoundedCornerShape(26.dp)

@Composable
fun luxuryChipColors(
    selectedContainerColor: Color = CrimsonContainer,
    containerColor: Color = ObsidianChip,
): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = containerColor,
    labelColor = SilverText,
    iconColor = AshText,
    selectedContainerColor = selectedContainerColor,
    selectedLabelColor = PlatinumText,
    selectedLeadingIconColor = CrimsonHover,
)

fun luxuryChipBorder(
    selected: Boolean,
    enabled: Boolean = true,
): BorderStroke = BorderStroke(
    width = 1.dp,
    color = when {
        !enabled -> GraphiteOutline.copy(alpha = 0.4f)
        selected -> CrimsonPrimary.copy(alpha = 0.78f)
        else -> TitaniumSpecularEdge
    },
)

@Composable
fun luxuryTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = ObsidianInputFocused,
    unfocusedContainerColor = ObsidianInput,
    disabledContainerColor = ObsidianSheet,
    focusedBorderColor = CrimsonPrimary.copy(alpha = 0.85f),
    unfocusedBorderColor = TitaniumSpecularEdge,
    focusedLabelColor = CrimsonHover,
    unfocusedLabelColor = AshText,
    focusedTextColor = PlatinumText,
    unfocusedTextColor = PlatinumText,
    focusedPlaceholderColor = SteelText,
    unfocusedPlaceholderColor = SteelText,
    cursorColor = CrimsonHover,
)

/**
 * Flagship frosted glass card with subtle vertical surface gradient and
 * specular top hairline rim.
 */
@Composable
fun LuxuryGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = LuxuryCardShape,
    elevated: Boolean = false,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bgBrush = Brush.verticalGradient(
        colors = if (elevated) {
            listOf(GlassElevatedTop, GlassElevatedBottom)
        } else {
            listOf(GlassSurfaceTop, GlassSurfaceBottom)
        },
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.982f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "card_press_scale",
    )

    val borderBrush = if (highlighted) {
        Brush.verticalGradient(
            colors = listOf(
                CrimsonHover.copy(alpha = 0.72f),
                CrimsonPrimary.copy(alpha = 0.34f),
                TitaniumSpecularEdge,
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                TitaniumSpecularTop,
                TitaniumSpecularEdge,
                HairlineBottom,
            ),
        )
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(),
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            ),
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = if (elevated || highlighted) 12.dp else 6.dp,
    ) {
        Column(
            modifier = Modifier
                .background(bgBrush)
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Award-grade anodized true-red gradient CTA button with tactile press spring.
 */
@Composable
fun LuxuryPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = LuxuryButtonShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "primary_btn_scale",
    )
    val brush = if (enabled) {
        Brush.verticalGradient(colors = listOf(RubyGradientStart, CrimsonPrimary, RubyGradientEnd))
    } else {
        Brush.verticalGradient(colors = listOf(GraphiteElevated, GraphiteElevated))
    }
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick,
            ),
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            brush = if (enabled) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.08f),
                    ),
                )
            } else {
                Brush.verticalGradient(listOf(GraphiteOutline, GraphiteOutline))
            },
        ),
        shadowElevation = if (enabled) 8.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .background(brush)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/**
 * Refined translucent carbon-glass secondary button.
 */
@Composable
fun LuxurySecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = LuxuryButtonShape,
    accentBorder: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = ObsidianButtonMuted,
            contentColor = PlatinumText,
            disabledContainerColor = ObsidianButtonDisabled,
            disabledContentColor = SteelText,
        ),
        border = BorderStroke(
            1.dp,
            accentBorder ?: TitaniumSpecularEdge,
        ),
        contentPadding = contentPadding,
        modifier = modifier.height(48.dp),
        content = content,
    )
}

/**
 * Minimal frosted pill badge for categories, statuses, and metadata.
 */
@Composable
fun LuxuryBadge(
    text: String,
    accentColor: Color = CrimsonHover,
    containerColor: Color = accentColor.copy(alpha = 0.14f),
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun RedsAiEmblem(
    size: Dp = 40.dp,
    glow: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val corner = size * 0.27f
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (glow) {
                    Modifier.drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(CrimsonSubtleGlow, Color.Transparent),
                                center = Offset(this.size.width / 2f, this.size.height / 2f),
                                radius = this.size.maxDimension * 0.95f,
                            ),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(corner))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = if (glow) {
                        listOf(Color.White.copy(alpha = 0.36f), CrimsonHover.copy(alpha = 0.65f), CrimsonPrimary.copy(alpha = 0.35f))
                    } else {
                        listOf(TitaniumSpecularTop, TitaniumSpecularEdge)
                    },
                ),
                shape = RoundedCornerShape(corner),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.reds_ai_logo),
            contentDescription = stringResource(id = R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
fun ProviderStatusChip(
    health: ProviderHealth,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dotColor = when (health) {
        ProviderHealth.READY -> EmeraldStatus
        ProviderHealth.DEGRADED -> AmberStatus
        ProviderHealth.OFFLINE -> SteelText
        ProviderHealth.ERROR -> ErrorCrimson
        ProviderHealth.PLANNED -> AshText
    }
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = ObsidianChip,
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 1.dp,
            color = TitaniumSpecularEdge,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StudioSignalLed(
                color = dotColor,
                pulse = health == ProviderHealth.READY || health == ProviderHealth.DEGRADED,
                size = 6.dp,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PlatinumText,
            )
        }
    }
}

@Composable
fun OfflineLocalBanner(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            color = ObsidianOfflineBanner,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.36f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(AmberStatus.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = "Offline mode",
                        tint = AmberStatus,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.offline_banner_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = PlatinumText,
                    )
                    Text(
                        text = stringResource(id = R.string.offline_banner_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = AshText,
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeaderCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    LuxuryGlassCard(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = PlatinumText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AshText,
                )
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                trailing()
            }
        }
    }
}

@Composable
fun FormattedMessageText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val segments = splitMarkdownBlocks(text)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        segments.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        color = ObsidianCodeBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, TitaniumSpecularEdge),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianCodeHeader)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = block.language.ifBlank { "code" }.lowercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = CrimsonHover,
                                )
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = PlatinumText,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
                is MarkdownBlock.TextBlock -> {
                    val lines = block.text.lines()
                    lines.forEach { rawLine ->
                        val line = rawLine.trimEnd()
                        when {
                            line.startsWith("### ") -> {
                                Text(
                                    text = parseInlineStyles(line.removePrefix("### ").trim()),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                )
                            }
                            line.startsWith("## ") -> {
                                Text(
                                    text = parseInlineStyles(line.removePrefix("## ").trim()),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PlatinumText,
                                )
                            }
                            line.startsWith("# ") -> {
                                Text(
                                    text = parseInlineStyles(line.removePrefix("# ").trim()),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PlatinumText,
                                )
                            }
                            line.startsWith("- ") || line.startsWith("* ") -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 9.dp)
                                            .size(5.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(CrimsonHover),
                                    )
                                    Text(
                                        text = parseInlineStyles(line.drop(2).trim()),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = color,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            line.isNotBlank() -> {
                                Text(
                                    text = parseInlineStyles(line),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = color,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface MarkdownBlock {
    data class TextBlock(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
}

private fun splitMarkdownBlocks(input: String): List<MarkdownBlock> {
    val result = mutableListOf<MarkdownBlock>()
    var cursor = 0
    while (cursor < input.length) {
        val openIdx = input.indexOf("```", cursor)
        if (openIdx == -1) {
            val tail = input.substring(cursor).trim()
            if (tail.isNotEmpty()) result += MarkdownBlock.TextBlock(tail)
            break
        }
        if (openIdx > cursor) {
            val head = input.substring(cursor, openIdx).trim()
            if (head.isNotEmpty()) result += MarkdownBlock.TextBlock(head)
        }
        val lineEnd = input.indexOf('\n', openIdx + 3)
        val closeIdx = input.indexOf("```", openIdx + 3)
        if (closeIdx == -1) {
            val rem = input.substring(openIdx + 3).trim()
            if (rem.isNotEmpty()) result += MarkdownBlock.TextBlock(rem)
            break
        }
        val lang = if (lineEnd != -1 && lineEnd < closeIdx) {
            input.substring(openIdx + 3, lineEnd).trim()
        } else {
            ""
        }
        val codeStart = if (lineEnd != -1 && lineEnd < closeIdx) lineEnd + 1 else openIdx + 3
        val code = input.substring(codeStart, closeIdx).trimEnd()
        result += MarkdownBlock.CodeBlock(lang, code)
        cursor = closeIdx + 3
    }
    if (result.isEmpty()) result += MarkdownBlock.TextBlock(input)
    return result
}

private fun parseInlineStyles(text: String) = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        if (text.startsWith("**", i)) {
            val end = text.indexOf("**", i + 2)
            if (end != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = PlatinumText)) {
                    append(text.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (text[i] == '*' && (i + 1 < text.length && text[i + 1] != ' ')) {
            val end = text.indexOf('*', i + 1)
            if (end != -1 && end > i + 1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end != -1 && end > i + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        background = ObsidianInlineCodeRed,
                        color = CrimsonHover,
                    ),
                ) {
                    append(" ${text.substring(i + 1, end)} ")
                }
                i = end + 1
                continue
            }
        }
        append(text[i])
        i++
    }
}

fun formatRelativeTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Never"
    val diff = System.currentTimeMillis() - epochMs
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(epochMs))
    }
}
