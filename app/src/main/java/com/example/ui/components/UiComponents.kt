package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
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
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.GraphiteOutlineStrong
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText
import com.example.ui.theme.TitaniumSpecularTop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RedsAiEmblem(
    size: Dp = 40.dp,
    glow: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val corner = size * 0.22f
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
                                radius = this.size.maxDimension * 0.9f,
                            ),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(corner))
            .border(
                width = if (glow) 1.5.dp else 1.dp,
                brush = Brush.linearGradient(
                    colors = if (glow) {
                        listOf(CrimsonHover, GraphiteOutlineStrong, CrimsonPrimary)
                    } else {
                        listOf(TitaniumSpecularTop, GraphiteOutline)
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
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = GraphiteElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    TitaniumSpecularTop,
                    dotColor.copy(alpha = 0.45f),
                ),
            ),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            StudioSignalLed(
                color = dotColor,
                pulse = health == ProviderHealth.READY || health == ProviderHealth.DEGRADED,
                size = 6.dp,
            )
            Text(
                text = label.uppercase(),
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
            color = GraphiteElevated,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.55f)),
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(AmberStatus.copy(alpha = 0.08f), Color.Transparent),
                        ),
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = "Offline mode",
                    tint = AmberStatus,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    TitaniumSpecularTop,
                    GraphiteOutlineStrong,
                    CrimsonPrimary.copy(alpha = 0.45f),
                ),
            ),
        ),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.background(
                Brush.horizontalGradient(
                    colors = listOf(
                        CrimsonPrimary.copy(alpha = 0.14f),
                        GraphiteSurface,
                        GraphiteDeep,
                    ),
                ),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(CrimsonHover, CrimsonPrimary, CrimsonPrimary.copy(alpha = 0.25f)),
                            ),
                        ),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText,
                        )
                        StudioLedBarStrip(activeSegments = 4, totalSegments = 5)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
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
            StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.65f))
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
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        segments.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        color = Color(0xFF06070B),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GraphiteOutlineStrong),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (block.language.isNotBlank()) block.language.uppercase() else "CODE // STREAM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonHover,
                                )
                                StudioLedBarStrip(activeSegments = 3, totalSegments = 4)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = PlatinumText,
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = "▸",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonPrimary,
                                        modifier = Modifier.padding(top = 4.dp),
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
                withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) {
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
                        background = CrimsonContainer.copy(alpha = 0.65f),
                        color = PlatinumText,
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
