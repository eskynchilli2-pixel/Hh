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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.CoralPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated ambient aurora canvas running smoothly at native refresh rate (60–120fps).
 */
@Composable
fun AmbientAuroraBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 0.22f,
) {
    val infinite = rememberInfiniteTransition(label = "aurora")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    val teal = MaterialTheme.colorScheme.primary
    val indigo = MaterialTheme.colorScheme.secondary
    val coral = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDim = size.minDimension.coerceAtLeast(1f)

        val p1 = Offset(
            x = w * (0.28f + 0.16f * cos(phase)),
            y = h * (0.22f + 0.10f * sin(phase)),
        )
        val p2 = Offset(
            x = w * (0.76f + 0.14f * sin(phase * 1.1f)),
            y = h * (0.34f + 0.12f * cos(phase * 0.9f)),
        )
        val p3 = Offset(
            x = w * (0.48f + 0.18f * cos(phase * 0.8f + 1.4f)),
            y = h * (0.68f + 0.08f * sin(phase * 1.2f)),
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(coral.copy(alpha = intensity * 0.85f), Color.Transparent),
                center = p1,
                radius = minDim * 0.65f,
            ),
            radius = minDim * 0.65f,
            center = p1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(teal.copy(alpha = intensity * 0.95f), Color.Transparent),
                center = p2,
                radius = minDim * 0.68f,
            ),
            radius = minDim * 0.68f,
            center = p2,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(indigo.copy(alpha = intensity * 0.65f), Color.Transparent),
                center = p3,
                radius = minDim * 0.72f,
            ),
            radius = minDim * 0.72f,
            center = p3,
        )
    }
}

/**
 * Custom Kairo sculpted brand mark backed by the generated adaptive emblem image.
 */
@Composable
fun KairoBrandMark(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.app_icon_kairo_white_1798519531555)
    } else null

    AsyncImage(
        model = R.drawable.app_icon_kairo_white_1798519531555,
        contentDescription = "Kairo emblem",
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
    )
}

/**
 * Smooth animated audio equalizer bars shown during active voice read-aloud or preview.
 */
@Composable
fun SpeakingWaveBars(
    color: Color,
    barCount: Int = 4,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "waveBars")
    val heights = (0 until barCount).map { index ->
        val animated by infinite.animateFloat(
            initialValue = 5f,
            targetValue = 16f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 360 + index * 95,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar_$index",
        )
        animated
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}
