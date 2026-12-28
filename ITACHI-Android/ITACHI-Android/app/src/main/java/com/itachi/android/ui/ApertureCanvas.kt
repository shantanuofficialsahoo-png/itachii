package com.itachi.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itachi.android.core.AssistantMood
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time 60 FPS mechanical iris / Aperture Eye matching ITACHI's cockpit.jpg (Signal Cyan)
 * and deep-focus.jpg (Original MIT-licensed 12-line Gold Orbital Lattice).
 */
@Composable
fun ApertureEye(
    mood: AssistantMood,
    deepFocus: Boolean,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 260.dp,
    onTap: (() -> Unit)? = null
) {
    val activeGold = deepFocus || mood == AssistantMood.DEEP_FOCUS
    val primary by animateColorAsState(
        targetValue = when {
            mood == AssistantMood.ERROR -> ItachiColors.Danger
            activeGold -> ItachiColors.Gold
            else -> ItachiColors.Signal
        },
        animationSpec = tween(500),
        label = "aperturePrimary"
    )
    val bright by animateColorAsState(
        targetValue = when {
            mood == AssistantMood.ERROR -> ItachiColors.Danger
            activeGold -> ItachiColors.GoldBright
            else -> ItachiColors.SignalBright
        },
        animationSpec = tween(500),
        label = "apertureBright"
    )

    val speedFactor = when (mood) {
        AssistantMood.THINKING, AssistantMood.DEEP_FOCUS -> 10000
        AssistantMood.LISTENING, AssistantMood.SPEAKING -> 14000
        else -> 26000
    }

    val inf = rememberInfiniteTransition(label = "apertureLoop")
    val spinCw by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(speedFactor, easing = LinearEasing)),
        label = "spinCw"
    )
    val spinCcw by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween((speedFactor * 0.72f).toInt(), easing = LinearEasing)),
        label = "spinCcw"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .size(size)
            .let { m ->
                if (onTap != null) {
                    m.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTap
                    )
                } else m
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f
            val reactivity = 1f + (audioLevel * 0.14f)

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.24f), primary.copy(alpha = 0.06f), Color.Transparent),
                    center = c,
                    radius = r * 0.98f * pulse
                ),
                radius = r * 0.98f,
                center = c
            )

            // Corner HUD reticle brackets
            drawReticleBrackets(c, r * 0.94f, primary.copy(alpha = 0.78f))

            // Outer degree tick ring
            rotate(degrees = spinCw * 0.25f, pivot = c) {
                for (i in 0 until 72) {
                    val angle = (i * 5.0) * PI / 180.0
                    val major = i % 6 == 0
                    val inner = r * (if (major) 0.75f else 0.78f)
                    val outer = r * 0.82f
                    drawLine(
                        color = primary.copy(alpha = if (major) 0.75f else 0.28f),
                        start = Offset(c.x + cos(angle).toFloat() * inner, c.y + sin(angle).toFloat() * inner),
                        end = Offset(c.x + cos(angle).toFloat() * outer, c.y + sin(angle).toFloat() * outer),
                        strokeWidth = if (major) 2.2f else 1.2f
                    )
                }
            }

            // Outer segmented telemetry arcs
            rotate(degrees = spinCw, pivot = c) {
                val arcR = r * 0.71f
                val tl = Offset(c.x - arcR, c.y - arcR)
                val sz = Size(arcR * 2f, arcR * 2f)
                for (start in listOf(12f, 118f, 224f, 305f)) {
                    drawArc(
                        color = bright.copy(alpha = 0.85f),
                        startAngle = start,
                        sweepAngle = 44f,
                        useCenter = false,
                        topLeft = tl,
                        size = sz,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Butt)
                    )
                }
            }

            // Counter-rotating precision inner gimbal
            rotate(degrees = spinCcw, pivot = c) {
                val arcR = r * 0.61f
                val tl = Offset(c.x - arcR, c.y - arcR)
                val sz = Size(arcR * 2f, arcR * 2f)
                drawCircle(color = primary.copy(alpha = 0.22f), radius = arcR, center = c, style = Stroke(1.5f))
                for (start in listOf(0f, 90f, 180f, 270f)) {
                    drawArc(
                        color = primary.copy(alpha = 0.75f),
                        startAngle = start + 14f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = tl,
                        size = sz,
                        style = Stroke(width = 3.2f)
                    )
                }
            }

            // Deep Focus sweeping orbital ellipses (inspired by deep-focus.jpg)
            if (activeGold) {
                for (tilt in listOf(-28f, 34f, 92f)) {
                    rotate(degrees = spinCw * 0.55f + tilt, pivot = c) {
                        drawOval(
                            color = bright.copy(alpha = 0.34f),
                            topLeft = Offset(c.x - r * 0.68f, c.y - r * 0.28f),
                            size = Size(r * 1.36f, r * 0.56f),
                            style = Stroke(width = 1.6f)
                        )
                    }
                }
            }

            // Outer iris casing
            drawCircle(
                color = Color(0xFF0A141E),
                radius = r * 0.49f * reactivity,
                center = c
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(bright.copy(alpha = 0.55f), primary.copy(alpha = 0.22f), Color(0xFF04070B)),
                    center = c,
                    radius = r * 0.49f * reactivity
                ),
                radius = r * 0.49f * reactivity,
                center = c
            )
            drawCircle(
                color = primary.copy(alpha = 0.9f),
                radius = r * 0.49f * reactivity,
                center = c,
                style = Stroke(width = 2.6f)
            )

            // Mechanical iris striations / 12-line deep focus lattice
            if (activeGold) {
                rotate(degrees = spinCcw * 0.8f, pivot = c) {
                    val latticeR = r * 0.43f * reactivity
                    for (i in 0 until 12) {
                        val a1 = (i * 30.0) * PI / 180.0
                        val a2 = ((i + 5) * 30.0) * PI / 180.0
                        drawLine(
                            color = ItachiColors.GoldBright.copy(alpha = 0.72f),
                            start = Offset(c.x + cos(a1).toFloat() * latticeR, c.y + sin(a1).toFloat() * latticeR),
                            end = Offset(c.x + cos(a2).toFloat() * latticeR, c.y + sin(a2).toFloat() * latticeR),
                            strokeWidth = 1.7f
                        )
                    }
                    // Inner geometric rosette ring
                    for (i in 0 until 12) {
                        val a = (i * 30.0) * PI / 180.0
                        drawCircle(
                            color = ItachiColors.Ice.copy(alpha = 0.82f),
                            radius = r * 0.02f,
                            center = Offset(c.x + cos(a).toFloat() * r * 0.30f, c.y + sin(a).toFloat() * r * 0.30f)
                        )
                    }
                }
            } else {
                // Fine radial iris fibres + 9 mechanical aperture leaves
                rotate(degrees = spinCw * 0.35f, pivot = c) {
                    for (i in 0 until 48) {
                        val a = (i * 7.5) * PI / 180.0
                        val rIn = r * 0.24f * reactivity
                        val rOut = r * 0.46f * reactivity
                        drawLine(
                            color = primary.copy(alpha = if (i % 4 == 0) 0.55f else 0.22f),
                            start = Offset(c.x + cos(a).toFloat() * rIn, c.y + sin(a).toFloat() * rIn),
                            end = Offset(c.x + cos(a).toFloat() * rOut, c.y + sin(a).toFloat() * rOut),
                            strokeWidth = if (i % 4 == 0) 2.0f else 1.1f
                        )
                    }
                }
            }

            // Inner lens aperture ring
            val pupilR = r * (when (mood) {
                AssistantMood.LISTENING -> 0.20f + audioLevel * 0.08f
                AssistantMood.SPEAKING -> 0.21f + audioLevel * 0.09f
                else -> 0.19f
            }) * pulse

            drawCircle(color = Color(0xFF030508), radius = r * 0.25f * reactivity, center = c)
            drawCircle(
                color = primary.copy(alpha = 0.9f),
                radius = r * 0.25f * reactivity,
                center = c,
                style = Stroke(width = 2.0f)
            )

            // Glowing pupil core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ItachiColors.Ice, bright, primary.copy(alpha = 0.3f), Color.Transparent),
                    center = c,
                    radius = pupilR * 1.45f
                ),
                radius = pupilR * 1.35f,
                center = c
            )
            drawCircle(
                color = ItachiColors.Ice.copy(alpha = 0.95f),
                radius = pupilR * 0.38f,
                center = c
            )

            // Crisp specular lens glint
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = r * 0.032f,
                center = Offset(c.x - r * 0.08f, c.y - r * 0.08f)
            )
        }
    }
}

private fun DrawScope.drawReticleBrackets(center: Offset, half: Float, color: Color) {
    val len = half * 0.16f
    val stroke = 2.6f
    val l = center.x - half
    val r = center.x + half
    val t = center.y - half
    val b = center.y + half

    // Top-left
    drawLine(color, Offset(l, t), Offset(l + len, t), stroke)
    drawLine(color, Offset(l, t), Offset(l, t + len), stroke)
    // Top-right
    drawLine(color, Offset(r, t), Offset(r - len, t), stroke)
    drawLine(color, Offset(r, t), Offset(r, t + len), stroke)
    // Bottom-left
    drawLine(color, Offset(l, b), Offset(l + len, b), stroke)
    drawLine(color, Offset(l, b), Offset(l, b - len), stroke)
    // Bottom-right
    drawLine(color, Offset(r, b), Offset(r - len, b), stroke)
    drawLine(color, Offset(r, b), Offset(r, b - len), stroke)
}
