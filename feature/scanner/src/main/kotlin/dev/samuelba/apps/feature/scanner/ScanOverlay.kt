package dev.samuelba.apps.feature.scanner

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.samuelba.apps.core.designsystem.theme.AppBrand
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

internal data class ScanFrame(val left: Dp, val top: Dp, val side: Dp)

internal fun scanFrame(width: Dp, height: Dp): ScanFrame {
    val side = min(width.value * 0.72f, height.value * 0.5f).coerceAtMost(340f)
    val top = (height.value - side) / 2f - height.value * 0.08f
    return ScanFrame(left = ((width.value - side) / 2f).dp, top = top.coerceAtLeast(96f).dp, side = side.dp)
}

@Composable
internal fun ScanOverlay(frame: ScanFrame, active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scan-line")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(SWEEP_MILLIS * 2, easing = LinearEasing), RepeatMode.Restart),
        label = "scan-line-phase",
    )
    val movingDown = phase < 1f
    val progress = FastOutSlowInEasing.transform(if (movingDown) phase else 2f - phase)
    val trail = scanTrailFraction(phase)

    Canvas(modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val left = frame.left.toPx()
        val top = frame.top.toPx()
        val side = frame.side.toPx()
        val radius = 30.dp.toPx()

        drawRect(Color(0xCC0B0920))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(side, side),
            cornerRadius = CornerRadius(radius),
            blendMode = BlendMode.Clear,
        )

        val arm = side * 0.17f
        val corners = Path().apply {
            moveTo(left, top + arm)
            arcTo(Rect(left, top, left + radius * 2, top + radius * 2), 180f, 90f, false)
            lineTo(left + arm, top)
            moveTo(left + side - arm, top)
            arcTo(Rect(left + side - radius * 2, top, left + side, top + radius * 2), 270f, 90f, false)
            lineTo(left + side, top + arm)
            moveTo(left + side, top + side - arm)
            arcTo(Rect(left + side - radius * 2, top + side - radius * 2, left + side, top + side), 0f, 90f, false)
            lineTo(left + side - arm, top + side)
            moveTo(left + arm, top + side)
            arcTo(Rect(left, top + side - radius * 2, left + radius * 2, top + side), 90f, 90f, false)
            lineTo(left, top + side - arm)
        }
        drawPath(
            path = corners,
            brush = Brush.linearGradient(
                colors = listOf(AppBrand.Violet, AppBrand.Cyan),
                start = Offset(left, top),
                end = Offset(left + side, top + side),
            ),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
        )

        if (active) {
            val inset = side * 0.08f
            val y = top + inset + (side - inset * 2) * progress
            val glow = 44.dp.toPx() * trail
            if (glow >= 1f) {
                val trailEnd = if (movingDown) y - glow else y + glow
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(AppBrand.Cyan.copy(alpha = 0.22f), Color.Transparent),
                        startY = y,
                        endY = trailEnd,
                    ),
                    topLeft = Offset(left + inset, min(y, trailEnd)),
                    size = Size(side - inset * 2, glow),
                )
            }
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, AppBrand.Cyan, AppBrand.Violet, Color.Transparent),
                    startX = left + inset,
                    endX = left + side - inset,
                ),
                topLeft = Offset(left + inset, y - 1.5.dp.toPx()),
                size = Size(side - inset * 2, 3.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

internal fun scanTrailFraction(phase: Float): Float {
    val sweep = phase.mod(1f)
    return sin(PI.toFloat() * sweep).coerceIn(0f, 1f)
}

private const val SWEEP_MILLIS = 2200
