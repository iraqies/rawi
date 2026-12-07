package com.iraqies.rawi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The animated microphone waveform: bars react to the live input level while a
 * travelling wave keeps the shape breathing.
 */
@Composable
fun LiveWaveform(
    level: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 56,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val smoothed by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "waveLevel",
    )
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "wavePhase",
    )

    Canvas(modifier) {
        if (barCount <= 0) return@Canvas
        val slot = size.width / barCount
        val barWidth = slot * 0.52f
        repeat(barCount) { index ->
            val centerDistance = abs(index - (barCount - 1) / 2f) / ((barCount - 1) / 2f).coerceAtLeast(1f)
            val envelope = 1f - centerDistance * 0.7f
            val wobble = 0.5f + 0.5f * sin(phase + index * 0.55f)
            val amplitude = 0.12f + 0.88f * smoothed
            val height = (size.height * amplitude * envelope * (0.45f + 0.55f * wobble))
                .coerceAtLeast(size.height * 0.05f)
            drawRoundRect(
                color = color.copy(alpha = (0.3f + 0.7f * envelope * wobble).coerceIn(0f, 1f)),
                topLeft = Offset(index * slot + (slot - barWidth) / 2f, (size.height - height) / 2f),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/** Low-opacity waveform skyline used inside the gradient hero card. */
@Composable
fun HeroWaves(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    barCount: Int = 22,
) {
    val transition = rememberInfiniteTransition(label = "hero")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "heroPhase",
    )

    Canvas(modifier) {
        val slot = size.width / barCount
        val barWidth = slot * 0.38f
        repeat(barCount) { index ->
            val height = size.height * (0.10f + 0.22f * abs(sin(phase + index * 0.42f)))
            drawRoundRect(
                color = color.copy(alpha = 0.12f),
                topLeft = Offset(index * slot + (slot - barWidth) / 2f, size.height - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/** Expanding rings behind the processing icon. */
@Composable
fun PulsingRings(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    ringCount: Int = 3,
) {
    val transition = rememberInfiniteTransition(label = "rings")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Restart),
        label = "ringProgress",
    )

    Canvas(modifier) {
        repeat(ringCount) { index ->
            val p = (progress + index.toFloat() / ringCount) % 1f
            val radius = size.minDimension / 2f * (0.42f + 0.58f * p)
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.30f),
                radius = radius,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

/** Soft drifting radial glows for screen backgrounds. */
@Composable
fun GlowBackground(
    modifier: Modifier = Modifier,
    first: Color = MaterialTheme.colorScheme.primary,
    second: Color = MaterialTheme.colorScheme.tertiary,
) {
    val transition = rememberInfiniteTransition(label = "glow")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "drift",
    )

    Canvas(modifier) {
        val radius = size.minDimension * 0.55f
        val center1 = Offset(size.width * (0.12f + 0.3f * drift), size.height * 0.10f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(first.copy(alpha = 0.20f), Color.Transparent),
                center = center1,
                radius = radius,
            ),
            radius = radius,
            center = center1,
        )
        val center2 = Offset(size.width * (0.92f - 0.25f * drift), size.height * (0.5f + 0.1f * drift))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(second.copy(alpha = 0.14f), Color.Transparent),
                center = center2,
                radius = radius * 0.9f,
            ),
            radius = radius * 0.9f,
            center = center2,
        )
    }
}

/**
 * Material 3 Expressive style wavy progress: a travelling sine wave whose
 * wave amplitude grows with the progress value.
 */
@Composable
fun WavyProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    amplitude: Dp = 3.dp,
    wavelength: Dp = 22.dp,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "wavyProgress",
    )
    val transition = rememberInfiniteTransition(label = "wavy")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "wavyPhase",
    )

    Canvas(modifier.fillMaxWidth().height(20.dp)) {
        val amplitudePx = amplitude.toPx()
        val wavelengthPx = wavelength.toPx()
        val centerY = size.height / 2f
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)

        fun wavePath(fraction: Float, height: Float, phaseOffset: Float): Path {
            val path = Path()
            val endX = size.width * fraction
            path.moveTo(0f, centerY)
            var x = 0f
            while (x < endX) {
                val y = centerY + sin((x / wavelengthPx) * 2 * PI.toFloat() + phaseOffset) * height
                path.lineTo(x, y)
                x += 2f
            }
            path.lineTo(endX, centerY + sin((endX / wavelengthPx) * 2 * PI.toFloat() + phaseOffset) * height)
            return path
        }

        drawPath(wavePath(1f, amplitudePx * 0.55f, phase), trackColor, style = stroke)
        if (animated > 0f) {
            drawPath(wavePath(animated, amplitudePx, phase + PI.toFloat()), color, style = stroke)
        }
    }
}
