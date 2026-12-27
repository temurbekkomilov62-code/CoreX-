package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.OrbCoreDark
import com.example.ui.theme.SparkCyan
import com.example.ui.theme.SparkTeal
import com.example.ui.theme.SparkTerracotta
import com.example.ui.theme.SparkViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CoreXOrbCanvas(
    modifier: Modifier = Modifier,
    orbSize: Dp = 128.dp,
    isActive: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "CoreXOrb")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 6500 else 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OrbRotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 900 else 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OrbPulse"
    )

    Box(
        modifier = modifier.size(orbSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(orbSize)) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)
            val maxR = size.minDimension / 2f

            // Soft outer aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SparkViolet.copy(alpha = 0.16f * pulse),
                        SparkCyan.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Outer segmented orbit arcs
            val outerStroke = maxR * 0.028f
            val arcRadius1 = maxR * 0.86f
            drawArc(
                color = SparkCyan.copy(alpha = 0.85f),
                startAngle = rotation,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius1, center.y - arcRadius1),
                size = Size(arcRadius1 * 2f, arcRadius1 * 2f),
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = SparkTerracotta.copy(alpha = 0.85f),
                startAngle = rotation + 125f,
                sweepAngle = 86f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius1, center.y - arcRadius1),
                size = Size(arcRadius1 * 2f, arcRadius1 * 2f),
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = SparkViolet.copy(alpha = 0.85f),
                startAngle = rotation + 245f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius1, center.y - arcRadius1),
                size = Size(arcRadius1 * 2f, arcRadius1 * 2f),
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )

            // Dark orb core
            val coreR = maxR * 0.63f
            drawCircle(
                color = OrbCoreDark,
                radius = coreR,
                center = center
            )
            drawCircle(
                brush = Brush.sweepGradient(listOf(SparkCyan, SparkViolet, SparkTerracotta, SparkCyan)),
                radius = coreR,
                center = center,
                style = Stroke(width = maxR * 0.022f),
                alpha = 0.6f
            )

            // Inner glowing cyan core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFA5F3FC),
                        SparkTeal.copy(alpha = 0.72f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreR * 0.42f * pulse
                ),
                radius = coreR * 0.42f * pulse,
                center = center
            )

            // Radial tick burst inside the orb
            val rayCount = 24
            val innerRay = coreR * 0.46f
            val outerRay = coreR * 0.76f
            for (i in 0 until rayCount) {
                val angleDeg = (i * (360f / rayCount)) + (if (isActive) rotation * 0.35f else 0f)
                val rad = (angleDeg * PI / 180.0).toFloat()
                val start = Offset(
                    center.x + cos(rad) * innerRay,
                    center.y + sin(rad) * innerRay
                )
                val lengthFactor = if (i % 2 == 0) outerRay else coreR * 0.66f
                val end = Offset(
                    center.x + cos(rad) * lengthFactor,
                    center.y + sin(rad) * lengthFactor
                )
                drawLine(
                    color = if (i % 2 == 0) SparkCyan else SparkViolet,
                    start = start,
                    end = end,
                    strokeWidth = maxR * 0.028f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
