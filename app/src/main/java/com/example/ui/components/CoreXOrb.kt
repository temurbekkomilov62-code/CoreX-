package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
    val transition = rememberInfiniteTransition(label = "CoreXOrb2027")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 5600 else 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OrbRotation"
    )
    val counterRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 8400 else 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OrbCounterRotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 950 else 2400, easing = FastOutSlowInEasing),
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

            // Multi-layer volumetric 2027 aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SparkViolet.copy(alpha = (if (isActive) 0.24f else 0.16f) * pulse),
                        SparkCyan.copy(alpha = 0.10f),
                        SparkTerracotta.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Outer segmented orbit arcs + glowing satellite nodes
            val outerStroke = maxR * 0.026f
            val arcRadius1 = maxR * 0.89f
            val arcConfigs = listOf(
                Triple(rotation, 76f, SparkCyan),
                Triple(rotation + 125f, 84f, SparkTerracotta),
                Triple(rotation + 245f, 78f, SparkViolet)
            )
            arcConfigs.forEach { (startDeg, sweep, color) ->
                drawArc(
                    color = color.copy(alpha = 0.88f),
                    startAngle = startDeg,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius1, center.y - arcRadius1),
                    size = Size(arcRadius1 * 2f, arcRadius1 * 2f),
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                )
                val tipRad = ((startDeg + sweep) * PI / 180.0).toFloat()
                val tipPos = Offset(
                    center.x + cos(tipRad) * arcRadius1,
                    center.y + sin(tipRad) * arcRadius1
                )
                drawCircle(
                    color = color.copy(alpha = 0.95f),
                    radius = maxR * 0.028f,
                    center = tipPos
                )
            }

            // Counter-rotating subtle inner telemetry ring
            val arcRadius2 = maxR * 0.77f
            drawArc(
                color = SparkTeal.copy(alpha = 0.42f),
                startAngle = counterRotation,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius2, center.y - arcRadius2),
                size = Size(arcRadius2 * 2f, arcRadius2 * 2f),
                style = Stroke(width = maxR * 0.015f, cap = StrokeCap.Round)
            )
            drawArc(
                color = SparkViolet.copy(alpha = 0.36f),
                startAngle = counterRotation + 180f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius2, center.y - arcRadius2),
                size = Size(arcRadius2 * 2f, arcRadius2 * 2f),
                style = Stroke(width = maxR * 0.015f, cap = StrokeCap.Round)
            )

            // Dark obsidian orb core with luminous rim
            val coreR = maxR * 0.61f
            drawCircle(
                color = OrbCoreDark,
                radius = coreR,
                center = center
            )
            drawCircle(
                brush = Brush.sweepGradient(listOf(SparkCyan, SparkViolet, SparkTerracotta, SparkCyan)),
                radius = coreR,
                center = center,
                style = Stroke(width = maxR * 0.024f),
                alpha = 0.72f
            )

            // Inner glowing cyan-violet plasma core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFCFFAFE),
                        SparkTeal.copy(alpha = 0.78f),
                        SparkViolet.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreR * 0.46f * pulse
                ),
                radius = coreR * 0.46f * pulse,
                center = center
            )

            // Subtle glass specular highlight at top-left
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - coreR * 0.28f, center.y - coreR * 0.32f),
                    radius = coreR * 0.42f
                ),
                radius = coreR * 0.42f,
                center = Offset(center.x - coreR * 0.28f, center.y - coreR * 0.32f)
            )

            // Radial spectral burst inside the orb
            val rayCount = 24
            val innerRay = coreR * 0.46f
            val outerRay = coreR * 0.78f
            for (i in 0 until rayCount) {
                val angleDeg = (i * (360f / rayCount)) + (if (isActive) rotation * 0.4f else rotation * 0.08f)
                val rad = (angleDeg * PI / 180.0).toFloat()
                val start = Offset(
                    center.x + cos(rad) * innerRay,
                    center.y + sin(rad) * innerRay
                )
                val lengthFactor = if (i % 2 == 0) outerRay else coreR * 0.65f
                val end = Offset(
                    center.x + cos(rad) * lengthFactor,
                    center.y + sin(rad) * lengthFactor
                )
                drawLine(
                    color = when {
                        i % 3 == 0 -> SparkCyan
                        i % 3 == 1 -> SparkViolet
                        else -> SparkTerracotta
                    }.copy(alpha = if (i % 2 == 0) 0.92f else 0.58f),
                    start = start,
                    end = end,
                    strokeWidth = maxR * 0.026f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
