package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.media.MotionFrameRenderer
import com.example.domain.model.MotionProjectSpec
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.PlatinumText
import kotlinx.coroutines.delay

@Composable
fun StudioPreviewPlayer(
    spec: MotionProjectSpec,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var elapsedMs by remember { mutableLongStateOf(0L) }

    val (targetW, targetH) = spec.qualityPreset.resolveDimensions(spec.aspectRatio, spec.format)
    // Preview renders at clean capped preview dimensions for silky 60fps UI responsiveness
    val previewW = (spec.aspectRatio.ratioWidth * 180).coerceIn(240, 480)
    val previewH = (previewW * spec.aspectRatio.ratioHeight) / spec.aspectRatio.ratioWidth

    var photoCache by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
    val uriKey = remember(spec.scenes) { spec.scenes.mapNotNull { it.photoUriString }.joinToString("|") }

    LaunchedEffect(uriKey, previewW, previewH) {
        val old = photoCache
        photoCache = MotionFrameRenderer.loadSceneBitmaps(context, spec.scenes, previewW, previewH)
        old.values.forEach { bmp ->
            if (bmp !in photoCache.values && !bmp.isRecycled) bmp.recycle()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            photoCache.values.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    val totalDurationMs = spec.totalDurationMs.coerceAtLeast(400L)

    LaunchedEffect(isPlaying, totalDurationMs, spec.fps) {
        val stepMs = (1000L / spec.fps.coerceIn(12, 30)).coerceAtLeast(32L)
        while (isPlaying) {
            delay(stepMs)
            elapsedMs = (elapsedMs + stepMs) % totalDurationMs
        }
    }

    val frameBitmap = remember(previewW, previewH) {
        Bitmap.createBitmap(previewW, previewH, Bitmap.Config.ARGB_8888)
    }
    DisposableEffect(frameBitmap) {
        onDispose {
            if (!frameBitmap.isRecycled) frameBitmap.recycle()
        }
    }

    val renderedImageBitmap = remember(
        elapsedMs,
        spec,
        photoCache,
        previewW,
        previewH,
    ) {
        val canvas = Canvas(frameBitmap)
        MotionFrameRenderer.renderFrameAtTime(
            canvas = canvas,
            width = previewW,
            height = previewH,
            spec = spec,
            elapsedMs = elapsedMs,
            photoCache = photoCache,
        )
        frameBitmap.asImageBitmap()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteDeep,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StudioSignalLed(color = CrimsonPrimary, pulse = isPlaying, size = 6.dp)
                    Text(
                        text = "LIVE DECK // PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonPrimary,
                    )
                }
                StudioLedBarStrip(activeSegments = if (isPlaying) 5 else 2, totalSegments = 6)
                Text(
                    text = "${targetW}x$targetH · ${spec.fps} FPS · ${spec.format.extension.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AshText,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 210.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = renderedImageBitmap,
                    contentDescription = "Motion Studio live preview",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(
                            (spec.aspectRatio.ratioWidth.toFloat() / spec.aspectRatio.ratioHeight.toFloat())
                                .coerceIn(0.56f, 1.85f),
                        ),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier.testTag("studio_preview_play_pause"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                        tint = PlatinumText,
                    )
                }

                IconButton(
                    onClick = {
                        elapsedMs = 0L
                        isPlaying = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Restart preview",
                        tint = AshText,
                    )
                }

                Slider(
                    value = (elapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { fraction ->
                        isPlaying = false
                        elapsedMs = (fraction * totalDurationMs).toLong()
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = CrimsonPrimary,
                        activeTrackColor = CrimsonPrimary,
                        inactiveTrackColor = GraphiteElevated,
                    ),
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = String.format(java.util.Locale.US, "%.1fs", totalDurationMs / 1000f),
                    style = MaterialTheme.typography.labelSmall,
                    color = AshText,
                )
            }
        }
    }
}
