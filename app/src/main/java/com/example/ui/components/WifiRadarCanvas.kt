package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNexaColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WifiRadarCanvas(
    cameraPanDeg: Int,
    wifiMotionDetected: Boolean,
    wifiMotionAngleDeg: Int,
    wifiMotionDistanceM: Double,
    autoTrackWifi: Boolean,
    onSelectTargetAngle: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val radarColor = nexaColors.radar
    val cameraColor = MaterialTheme.colorScheme.primary
    val alertColor = nexaColors.critical
    val hairlineColor = nexaColors.hairline
    val centerInk = MaterialTheme.colorScheme.onSurface

    val infiniteTransition = rememberInfiniteTransition(label = "radarSweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweepAngle"
    )

    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseRadius"
    )

    val animatedPan by animateFloatAsState(
        targetValue = cameraPanDeg.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "cameraPan"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.15f)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, hairlineColor, RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val rawDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI + 90.0).roundToInt()
                    val wrapped = ((rawDeg % 360) + 360) % 360
                    val signedPan = if (wrapped > 180) wrapped - 360 else wrapped
                    val servo180 = (signedPan + 90).coerceIn(0, 180)
                    onSelectTargetAngle(servo180)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            val radius = minOf(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Concentric radar rings (2m, 4m, 6m, 8m)
            listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { factor ->
                drawCircle(
                    color = hairlineColor,
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Crosshair axes
            drawLine(
                color = hairlineColor,
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = hairlineColor,
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 1.dp.toPx()
            )

            // Wi-Fi CSI Sweep Arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        radarColor.copy(alpha = 0.04f),
                        radarColor.copy(alpha = 0.22f)
                    ),
                    center = center
                ),
                startAngle = sweepAngle - 90f,
                sweepAngle = 75f,
                useCenter = true,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f)
            )

            // Camera FOV Cone (POSITIONAL_180: 90 deg = Up / -90 canvas angle)
            val camCanvasAngle = (animatedPan - 90f) - 90f
            val fovHalf = 28f
            drawArc(
                color = cameraColor.copy(alpha = 0.26f),
                startAngle = camCanvasAngle - fovHalf,
                sweepAngle = fovHalf * 2f,
                useCenter = true,
                topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 0.92f),
                size = Size(radius * 1.84f, radius * 1.84f)
            )
            val camRad = Math.toRadians(camCanvasAngle.toDouble())
            val camEnd = Offset(
                center.x + (radius * 0.92f * cos(camRad)).toFloat(),
                center.y + (radius * 0.92f * sin(camRad)).toFloat()
            )
            drawLine(
                color = cameraColor,
                start = center,
                end = camEnd,
                strokeWidth = 2.5.dp.toPx()
            )

            // Wi-Fi Motion Target Blip
            if (wifiMotionDetected) {
                val motionCanvasRad = Math.toRadians((wifiMotionAngleDeg - 90).toDouble())
                val normalizedDist = (wifiMotionDistanceM / 8.0).coerceIn(0.22, 0.92).toFloat()
                val blipOffset = Offset(
                    center.x + (radius * normalizedDist * cos(motionCanvasRad)).toFloat(),
                    center.y + (radius * normalizedDist * sin(motionCanvasRad)).toFloat()
                )
                drawLine(
                    color = if (autoTrackWifi) alertColor else radarColor,
                    start = center,
                    end = blipOffset,
                    strokeWidth = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
                drawCircle(
                    color = alertColor.copy(alpha = 0.28f),
                    radius = 18.dp.toPx() * pulseRadius,
                    center = blipOffset
                )
                drawCircle(
                    color = alertColor,
                    radius = 6.dp.toPx(),
                    center = blipOffset
                )
            }

            // Hub center node
            drawCircle(
                color = centerInk,
                radius = 7.dp.toPx(),
                center = center
            )
            drawCircle(
                color = cameraColor,
                radius = 3.5.dp.toPx(),
                center = center
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadarLegendBadge(
                color = cameraColor,
                label = "Cam ${cameraPanDeg}°"
            )
            if (wifiMotionDetected) {
                RadarLegendBadge(
                    color = alertColor,
                    label = "Motion ${wifiMotionAngleDeg}° • ${String.format("%.1f", wifiMotionDistanceM)}m"
                )
            } else {
                RadarLegendBadge(
                    color = radarColor,
                    label = "Wi-Fi Clear"
                )
            }
        }

        Text(
            text = "Tap radar ring to aim camera",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun RadarLegendBadge(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun GimbalJoystickPad(
    panDeg: Int,
    tiltDeg: Int,
    onMove: (pan: Int, tilt: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val primary = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(CircleShape)
                .background(surfaceColor)
                .border(1.5.dp, nexaColors.hairline, CircleShape)
                .pointerInput(panDeg, tiltDeg) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val r = size.width / 2f
                        val dx = ((change.position.x - r) / r).coerceIn(-1f, 1f)
                        val dy = ((change.position.y - r) / r).coerceIn(-1f, 1f)
                        val mag = hypot(dx, dy)
                        val normX = if (mag > 1f) dx / mag else dx
                        val normY = if (mag > 1f) dy / mag else dy
                        val newPan = (normX * 180f).roundToInt().coerceIn(-180, 180)
                        val newTilt = (-normY * 67f + 22f).roundToInt().coerceIn(-45, 90)
                        onMove(newPan, newTilt)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawLine(
                    color = nexaColors.hairline,
                    start = Offset(12.dp.toPx(), center.y),
                    end = Offset(size.width - 12.dp.toPx(), center.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = nexaColors.hairline,
                    start = Offset(center.x, 12.dp.toPx()),
                    end = Offset(center.x, size.height - 12.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                val xRatio = (panDeg / 180f).coerceIn(-1f, 1f)
                val yRatio = (-(tiltDeg - 22f) / 67f).coerceIn(-1f, 1f)
                val thumbOffset = Offset(
                    center.x + xRatio * (size.width * 0.34f),
                    center.y + yRatio * (size.height * 0.34f)
                )
                drawCircle(
                    color = primary.copy(alpha = 0.22f),
                    radius = 20.dp.toPx(),
                    center = thumbOffset
                )
                drawCircle(
                    color = primary,
                    radius = 10.dp.toPx(),
                    center = thumbOffset
                )
            }
        }
        Text(
            text = "Drag Gimbal • ${panDeg}° / ${tiltDeg}°",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
