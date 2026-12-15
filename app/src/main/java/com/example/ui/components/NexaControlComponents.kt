package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DeviceType
import com.example.data.model.EnvSample
import com.example.data.model.SmartDevice
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CircularTelemetryGauge(
    title: String,
    value: Int,
    maxValue: Int,
    unit: String,
    subtitle: String,
    gaugeColor: Color,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val ratio = (value.toFloat() / maxValue.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = 250f * ratio,
        animationSpec = tween(durationMillis = 550),
        label = "gaugeSweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, nexaColors.hairline),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(104.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val strokePx = 10.dp.toPx()
                    val arcSize = Size(size.width, size.height)
                    drawArc(
                        color = trackColor,
                        startAngle = 145f,
                        sweepAngle = 250f,
                        useCenter = false,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = gaugeColor,
                        startAngle = 145f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$value",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = gaugeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiveEnvironmentChart(
    samples: List<EnvSample>,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val tempColor = MaterialTheme.colorScheme.primary
    val humColor = MaterialTheme.colorScheme.tertiary
    val aqiColor = nexaColors.healthy

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, nexaColors.hairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Live Environment Chart",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Rolling recent sensor waveform (${samples.size.coerceAtLeast(1)} samples)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChartLegendDot("°C", tempColor)
                    ChartLegendDot("Hum%", humColor)
                    ChartLegendDot("AQI", aqiColor)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(12.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Horizontal grid guides
                    listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                        val y = size.height * frac
                        drawLine(
                            color = nexaColors.hairline,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val pts = if (samples.size >= 2) samples else listOfNotNull(samples.firstOrNull(), samples.firstOrNull())
                    if (pts.size >= 2) {
                        fun drawSeries(values: List<Float>, minVal: Float, maxVal: Float, color: Color, fillArea: Boolean = false) {
                            val path = Path()
                            val stepX = size.width / (values.size - 1).coerceAtLeast(1)
                            val span = (maxVal - minVal).coerceAtLeast(1f)
                            values.forEachIndexed { idx, v ->
                                val x = idx * stepX
                                val norm = ((v - minVal) / span).coerceIn(0.05f, 0.95f)
                                val y = size.height * (1f - norm)
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            if (fillArea) {
                                val fillPath = Path().apply {
                                    addPath(path)
                                    lineTo(size.width, size.height)
                                    lineTo(0f, size.height)
                                    close()
                                }
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        listOf(color.copy(alpha = 0.22f), Color.Transparent)
                                    )
                                )
                            }
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        drawSeries(pts.map { it.tempC }, 10f, 45f, tempColor, fillArea = true)
                        drawSeries(pts.map { it.humidityPct }, 0f, 100f, humColor)
                        drawSeries(pts.map { it.aqi }, 0f, 200f, aqiColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GadgetControlMatrixCard(
    device: SmartDevice,
    onToggleActivate: () -> Unit,
    onVolumeStep: (Int) -> Unit,
    onReset: () -> Unit,
    onPowerOff: () -> Unit,
    modifier: Modifier = Modifier,
    extraContent: @Composable (() -> Unit)? = null,
) {
    val nexaColors = LocalNexaColors.current
    val type = DeviceType.fromRaw(device.deviceType)
    val statusColor = when {
        !device.activated || !device.powerOn -> MaterialTheme.colorScheme.onSurfaceVariant
        device.online -> nexaColors.healthy
        else -> nexaColors.warning
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (device.activated && device.powerOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else nexaColors.hairline
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("gadget_card_${device.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = deviceIcon(type),
                                contentDescription = device.name,
                                tint = statusColor
                            )
                        }
                    }
                    Column {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${type.label} • ${device.room} • ${device.espNodeIp.ifBlank { "LAN" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Activate Switch
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (device.activated) "Active" else "Off",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                    Switch(
                        checked = device.activated,
                        onCheckedChange = { onToggleActivate() },
                        modifier = Modifier.testTag("activate_switch_${device.id}")
                    )
                }
            }

            // Battery Capacity + Charging/USB Power Status + Audio Volume Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (device.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery capacity",
                        tint = if (device.batteryPct < 25) nexaColors.critical else nexaColors.healthy,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Battery ${device.batteryPct}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            if (device.charging) {
                                Icon(Icons.Rounded.Usb, contentDescription = null, modifier = Modifier.size(12.dp), tint = nexaColors.healthy)
                            }
                            Text(
                                text = if (device.charging) "USB / Charging" else "On Battery",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (device.supportsAudio) {
                    Text(
                        text = "Vol ${device.volumeLevel}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (extraContent != null) {
                extraContent()
            }

            // Universal Matrix Action Row: Vol -, Vol +, Reset, Power Off
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (device.supportsAudio) {
                    FilledTonalIconButton(
                        onClick = { onVolumeStep(-10) },
                        modifier = Modifier.size(48.dp).testTag("vol_down_${device.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = "Volume Down")
                    }
                    FilledTonalIconButton(
                        onClick = { onVolumeStep(10) },
                        modifier = Modifier.size(48.dp).testTag("vol_up_${device.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Volume Up")
                    }
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.height(48.dp).testTag("reset_${device.id}")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
                FilledTonalButton(
                    onClick = onPowerOff,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = nexaColors.critical.copy(alpha = 0.14f),
                        contentColor = nexaColors.critical
                    ),
                    modifier = Modifier.height(48.dp).testTag("power_off_${device.id}")
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Power Off")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NodePowerBatteryBar(
    title: String,
    device: SmartDevice?,
    onToggleActivate: (SmartDevice) -> Unit,
    onVolumeStep: ((SmartDevice, Int) -> Unit)? = null,
    onReset: (SmartDevice) -> Unit,
    onPowerOff: (SmartDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (device == null) return
    val nexaColors = LocalNexaColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, nexaColors.hairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Battery ${device.batteryPct}% • ${if (device.charging) "USB / AC Power" else "Battery"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (device.activated) "Active" else "Off", style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = device.activated,
                        onCheckedChange = { onToggleActivate(device) },
                        modifier = Modifier.testTag("bar_activate_${device.id}")
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onVolumeStep != null && device.supportsAudio) {
                    FilledTonalButton(onClick = { onVolumeStep(device, -10) }, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Vol -")
                    }
                    FilledTonalButton(onClick = { onVolumeStep(device, 10) }, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Vol +")
                    }
                }
                OutlinedButton(onClick = { onReset(device) }, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
                FilledTonalButton(
                    onClick = { onPowerOff(device) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = nexaColors.critical.copy(alpha = 0.14f),
                        contentColor = nexaColors.critical
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Power Off")
                }
            }
        }
    }
}

private fun deviceIcon(type: DeviceType): ImageVector = when (type) {
    DeviceType.PI_ESP32_HUB -> Icons.Rounded.Memory
    DeviceType.WASTE_BIN -> Icons.Rounded.DeleteOutline
    DeviceType.AIR_PURIFIER -> Icons.Rounded.Air
    DeviceType.CUSTOM_ESP32 -> Icons.Rounded.Sensors
}
