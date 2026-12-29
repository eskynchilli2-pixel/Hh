package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AmberThink
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.RoseError
import com.example.ui.theme.VioletAura
import java.text.NumberFormat
import java.util.Locale

fun accentColorFor(key: String): Color = when (key) {
    "coral" -> CoralPrimary
    "violet" -> VioletAura
    "amber" -> AmberThink
    "emerald" -> EmeraldOnline
    "rose" -> RoseError
    else -> CyanPulse
}

fun iconForBot(iconKey: String): ImageVector = when (iconKey) {
    "code" -> Icons.Rounded.Code
    "palette" -> Icons.Rounded.Palette
    "school" -> Icons.Rounded.School
    "favorite" -> Icons.Rounded.Favorite
    "explore" -> Icons.Rounded.Explore
    "translate" -> Icons.Rounded.Translate
    "psychology" -> Icons.Rounded.Psychology
    "restaurant" -> Icons.Rounded.Restaurant
    "bolt" -> Icons.Rounded.Bolt
    else -> Icons.Rounded.AutoAwesome
}

@Composable
fun BotAvatar(
    botId: String,
    iconKey: String,
    accentKey: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val accent = accentColorFor(accentKey)
    if (botId == "nexus_default") {
        KairoBrandMark(size = size, modifier = modifier)
        return
    }
    val drawableRes = when (botId) {
        "atlas_engineer" -> R.drawable.img_bot_atlas_1798515385209
        "muse_writer" -> R.drawable.img_bot_muse_1798515385281
        else -> null
    }

    if (drawableRes != null) {
        val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
        AsyncImage(
            model = drawableRes,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.5.dp, accent.copy(alpha = 0.55f), CircleShape),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f))
                    )
                )
                .border(1.5.dp, accent.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForBot(iconKey),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
fun CreditsBadge(
    remaining: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatted = NumberFormat.getIntegerInstance(Locale.US).format(remaining)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "Credits remaining",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = formatted,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun NeuralVoiceOrb(
    active: Boolean,
    audioLevel: Float,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "orb")
    val pulse by infinite.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 700 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.28f,
        targetValue = if (active) 0.72f else 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 600 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow",
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.33f
        val dynamicBoost = 1f + (audioLevel * 0.28f)
        val radius = baseRadius * pulse * dynamicBoost

        // Outer halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = glowAlpha),
                    secondary.copy(alpha = glowAlpha * 0.55f),
                    Color.Transparent,
                ),
                center = center,
                radius = size.minDimension * 0.52f,
            ),
            radius = size.minDimension * 0.52f,
            center = center,
        )

        // Core sphere
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(primary, secondary),
                start = Offset(center.x - radius, center.y - radius),
                end = Offset(center.x + radius, center.y + radius),
            ),
            radius = radius,
            center = center,
        )

        // Specular highlight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f),
                radius = radius * 0.55f,
            ),
            radius = radius * 0.55f,
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f),
        )
    }
}
