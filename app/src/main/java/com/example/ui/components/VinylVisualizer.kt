package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.WaveTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VinylVisualizer(
    isPlaying: Boolean,
    waveTheme: WaveTheme,
    size: Dp = 232.dp,
    modifier: Modifier = Modifier
) {
    var wavePhase by remember { mutableFloatStateOf(0f) }
    var vinylRotation by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastTime = 0L
        while (true) {
            withFrameNanos { frameTime ->
                if (lastTime != 0L) {
                    val dt = (frameTime - lastTime) / 1_000_000_000f
                    val dtClamped = dt.coerceIn(0f, 0.05f)
                    wavePhase += if (isPlaying) dtClamped * 3.3f else dtClamped * 0.9f
                    if (isPlaying) {
                        vinylRotation = (vinylRotation + dtClamped * 30f) % 360f
                    }
                }
                lastTime = frameTime
            }
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val minDim = minOf(this.size.width, this.size.height)
            val baseRadius = minDim * 0.355f
            val segments = 64

            val freqValues = FloatArray(segments)
            var bassSum = 0f

            if (isPlaying) {
                for (i in 0 until segments) {
                    val sim = abs(sin(wavePhase * 1.4f + i * 0.25f)) * 0.65f +
                        abs(cos(wavePhase * 2.1f - i * 0.15f)) * 0.35f
                    freqValues[i] = sim
                    if (i < 10) bassSum += sim
                }
            } else {
                for (i in 0 until segments) {
                    freqValues[i] = 0.08f + sin(wavePhase + i * 0.2f) * 0.04f
                }
            }

            val bassIntensity = if (isPlaying) (bassSum / 10f).coerceIn(0f, 1f) else 0f
            val discScale = if (isPlaying) 1f + bassIntensity * 0.05f else 1f

            val outerPoints = ArrayList<Offset>(segments)
            val innerPoints = ArrayList<Offset>(segments)
            val ampScale = minDim * 0.085f
            val innerAmpScale = minDim * 0.056f

            for (i in 0 until segments) {
                val angle = (i.toFloat() / segments) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
                val amp = freqValues[i]
                val ripple1 = sin(i * 0.35f + wavePhase * 1.8f) * (if (isPlaying) minDim * 0.012f else minDim * 0.004f)
                val ripple2 = cos(i * 0.25f - wavePhase * 1.5f) * (if (isPlaying) minDim * 0.010f else minDim * 0.004f)

                val r1 = baseRadius + amp * ampScale + ripple1
                val r2 = baseRadius - (minDim * 0.008f) + amp * innerAmpScale + ripple2

                outerPoints.add(Offset(cx + cos(angle) * r1, cy + sin(angle) * r1))
                innerPoints.add(Offset(cx + cos(angle) * r2, cy + sin(angle) * r2))
            }

            val (stroke1, stroke2) = resolveWaveColors(waveTheme, wavePhase * 28f)

            // Outer glow + crisp wave strokes
            val innerPath = buildSmoothClosedPath(innerPoints)
            val outerPath = buildSmoothClosedPath(outerPoints)

            drawPath(
                path = innerPath,
                color = stroke2.copy(alpha = 0.22f),
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = innerPath,
                color = stroke2,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )

            drawPath(
                path = outerPath,
                color = stroke1.copy(alpha = 0.26f),
                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = outerPath,
                color = stroke1,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Spinning Vinyl Disc
            val discRadius = minDim * 0.32f * discScale
            rotate(degrees = vinylRotation, pivot = Offset(cx, cy)) {
                // Soft drop shadow
                drawCircle(
                    color = Color.Black.copy(alpha = 0.65f),
                    radius = discRadius + 4.dp.toPx(),
                    center = Offset(cx, cy + 3.dp.toPx())
                )
                // Disc body
                drawCircle(
                    color = Color(0xFF111116),
                    radius = discRadius,
                    center = Offset(cx, cy)
                )
                // Outer rim border
                drawCircle(
                    color = Color(0xFF2C3142),
                    radius = discRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx())
                )
                // Vinyl grooves
                var grooveR = discRadius * 0.45f
                while (grooveR < discRadius * 0.94f) {
                    drawCircle(
                        color = Color(0xFF1E222E),
                        radius = grooveR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    grooveR += 4.dp.toPx()
                }
                // Subtle diagonal specular highlight on disc
                drawArc(
                    color = Color.White.copy(alpha = 0.06f),
                    startAngle = -35f,
                    sweepAngle = 55f,
                    useCenter = true,
                    topLeft = Offset(cx - discRadius * 0.88f, cy - discRadius * 0.88f),
                    size = androidx.compose.ui.geometry.Size(discRadius * 1.76f, discRadius * 1.76f)
                )
                // Center cyan vinyl label
                val labelRadius = discRadius * 0.35f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF0F172A)),
                        center = Offset(cx, cy),
                        radius = labelRadius
                    ),
                    radius = labelRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xFF0F172A),
                    radius = labelRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 4.dp.toPx())
                )
                // Center spindle hole
                drawCircle(
                    color = Color(0xFF0B111E),
                    radius = discRadius * 0.075f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

private fun resolveWaveColors(theme: WaveTheme, hueShift: Float): Pair<Color, Color> {
    return when (theme) {
        WaveTheme.CYAN -> Color(0xFF00F5D4) to Color(0x8C38BDF8)
        WaveTheme.WHITE -> Color(0xFFFFFFFF) to Color(0x8CE2E8F0)
        WaveTheme.RAINBOW -> {
            val h1 = (hueShift % 360f + 360f) % 360f
            val h2 = ((hueShift + 120f) % 360f + 360f) % 360f
            Color.hsl(h1, 0.95f, 0.62f) to Color.hsl(h2, 0.95f, 0.62f, alpha = 0.6f)
        }
        WaveTheme.PINK -> Color(0xFFFF2E88) to Color(0x99C084FC)
    }
}

private fun buildSmoothClosedPath(points: List<Offset>): Path {
    val path = Path()
    val n = points.size
    if (n < 3) return path
    val last = points[n - 1]
    val first = points[0]
    path.moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
    for (i in 0 until n) {
        val p0 = points[i]
        val p1 = points[(i + 1) % n]
        path.quadraticTo(p0.x, p0.y, (p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
    }
    path.close()
    return path
}
