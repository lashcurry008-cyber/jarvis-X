package com.example.jarvis.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.jarvis.data.AssistantPhase
import com.example.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorOrb(
    phase: AssistantPhase,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 188.dp,
) {
    val ext = LocalJarvisColors.current
    val cs = MaterialTheme.colorScheme

    val primaryColor = when (phase) {
        AssistantPhase.STANDBY -> cs.primary
        AssistantPhase.LISTENING -> ext.reactorGlow
        AssistantPhase.THINKING -> cs.tertiary
        AssistantPhase.EXECUTING -> ext.verified
        AssistantPhase.SPEAKING -> cs.primary
        AssistantPhase.AWAITING_CONFIRM -> ext.warning
        AssistantPhase.ERROR -> cs.error
    }
    val secondaryColor = when (phase) {
        AssistantPhase.THINKING -> cs.primary
        AssistantPhase.ERROR -> cs.error.copy(alpha = 0.6f)
        else -> cs.secondary
    }

    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == AssistantPhase.THINKING || phase == AssistantPhase.EXECUTING) 4200 else 14000,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_angle",
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "inner_angle",
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    AssistantPhase.LISTENING -> 650
                    AssistantPhase.SPEAKING -> 750
                    AssistantPhase.THINKING -> 900
                    else -> 2200
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val smoothRms by animateFloatAsState(
        targetValue = if (phase == AssistantPhase.LISTENING) rmsLevel.coerceIn(0.08f, 1f) else if (phase == AssistantPhase.SPEAKING) 0.45f else 0.08f,
        animationSpec = spring(stiffness = 380f),
        label = "rms_smooth",
    )

    val cd = stringResource(R.string.cd_arc_reactor_orb)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .semantics { contentDescription = cd }
            .testTag("arc_reactor_orb")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = primaryColor),
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = (0.28f + smoothRms * 0.22f).coerceAtMost(0.55f)),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR * 0.98f,
                ),
                radius = maxR * 0.98f,
                center = center,
            )

            // Outer segmented radar arcs
            val outerArcR = maxR * 0.86f
            val outerStroke = Stroke(width = maxR * 0.028f, cap = StrokeCap.Round)
            val topLeftOuter = Offset(center.x - outerArcR, center.y - outerArcR)
            val sizeOuter = Size(outerArcR * 2f, outerArcR * 2f)
            for (i in 0 until 4) {
                drawArc(
                    color = primaryColor.copy(alpha = if (i % 2 == 0) 0.78f else 0.34f),
                    startAngle = outerAngle + i * 90f,
                    sweepAngle = if (i % 2 == 0) 58f else 32f,
                    useCenter = false,
                    topLeft = topLeftOuter,
                    size = sizeOuter,
                    style = outerStroke,
                )
            }

            // Live circular waveform ticks
            val tickCount = 36
            val waveBaseR = maxR * 0.67f
            for (i in 0 until tickCount) {
                val theta = (i * (360.0 / tickCount) + innerAngle * 0.25) * PI / 180.0
                val harmonic = (sin(i * 0.9 + outerAngle * 0.09) * 0.5 + 0.5).toFloat()
                val activeBoost = when (phase) {
                    AssistantPhase.LISTENING -> smoothRms * (0.4f + harmonic * 0.9f)
                    AssistantPhase.SPEAKING -> 0.25f + harmonic * 0.6f
                    AssistantPhase.THINKING -> 0.18f + harmonic * 0.45f
                    else -> 0.08f + harmonic * 0.14f
                }
                val len = maxR * (0.04f + activeBoost * 0.13f)
                val sx = center.x + (waveBaseR - len * 0.3f) * cos(theta).toFloat()
                val sy = center.y + (waveBaseR - len * 0.3f) * sin(theta).toFloat()
                val ex = center.x + (waveBaseR + len) * cos(theta).toFloat()
                val ey = center.y + (waveBaseR + len) * sin(theta).toFloat()
                drawLine(
                    color = if (i % 3 == 0) primaryColor else secondaryColor.copy(alpha = 0.72f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = maxR * 0.018f,
                    cap = StrokeCap.Round,
                )
            }

            // Counter-rotating inner ring
            val innerArcR = maxR * 0.52f
            val topLeftInner = Offset(center.x - innerArcR, center.y - innerArcR)
            val sizeInner = Size(innerArcR * 2f, innerArcR * 2f)
            val innerStroke = Stroke(width = maxR * 0.032f, cap = StrokeCap.Round)
            for (i in 0 until 3) {
                drawArc(
                    color = primaryColor.copy(alpha = 0.85f),
                    startAngle = innerAngle + i * 120f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = topLeftInner,
                    size = sizeInner,
                    style = innerStroke,
                )
            }

            // Reactor core disk
            val coreR = maxR * 0.36f * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.92f),
                        secondaryColor.copy(alpha = 0.65f),
                        cs.surface.copy(alpha = 0.95f),
                    ),
                    center = center,
                    radius = coreR * 1.1f,
                ),
                radius = coreR,
                center = center,
            )
            drawCircle(
                color = primaryColor,
                radius = coreR,
                center = center,
                style = Stroke(width = maxR * 0.02f),
            )
        }

        val icon = when (phase) {
            AssistantPhase.STANDBY -> Icons.Rounded.Mic
            AssistantPhase.LISTENING -> Icons.Rounded.GraphicEq
            AssistantPhase.THINKING -> Icons.Rounded.AutoAwesome
            AssistantPhase.EXECUTING -> Icons.Rounded.CheckCircle
            AssistantPhase.SPEAKING -> Icons.Rounded.VolumeUp
            AssistantPhase.AWAITING_CONFIRM -> Icons.Rounded.Security
            AssistantPhase.ERROR -> Icons.Rounded.WarningAmber
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (ext.isDark) Color(0xFF04101F) else Color.White,
            modifier = Modifier.size(orbSize * 0.2f),
        )
    }
}

@Composable
fun LiveWaveformBars(
    active: Boolean,
    level: Float,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = rememberInfiniteTransition(label = "wave_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase",
    )
    val bars = 12
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(24.dp),
    ) {
        for (i in 0 until bars) {
            val factor = if (active) {
                val wave = (sin(phase + i * 0.7f) * 0.5f + 0.5f)
                (0.22f + wave * (0.35f + level.coerceIn(0f, 1f) * 0.6f)).coerceIn(0.18f, 1f)
            } else {
                0.18f
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((22f * factor).dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = barColor.copy(alpha = if (active) 0.9f else 0.35f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f),
                    )
                }
            }
        }
    }
}
