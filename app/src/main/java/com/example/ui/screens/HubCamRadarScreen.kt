package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.DeviceType
import com.example.data.model.HubConfig
import com.example.data.model.SmartDevice
import com.example.ui.components.NodePowerBatteryBar
import com.example.ui.components.WifiRadarCanvas
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.PiLinkState
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HubCamRadarScreen(
    hubState: UiState<HubConfig>,
    devicesState: UiState<List<SmartDevice>>,
    piLinkState: PiLinkState,
    onSetLivePolling: (Boolean) -> Unit,
    onSetCameraSource: (String) -> Unit,
    onToggleCameraActive: () -> Unit,
    onSetServoMode: (String) -> Unit,
    onToggleVisionFlag: (String, Boolean) -> Unit,
    onMoveCamera: (Int, Int, Boolean) -> Unit,
    onCenterCamera: () -> Unit,
    onSendMotorDrive: (String) -> Unit,
    onUpdateWifiRadarPing: (Int, Double, Boolean) -> Unit,
    onToggleGadgetActivated: (SmartDevice) -> Unit,
    onStepGadgetVolume: (SmartDevice, Int) -> Unit,
    onResetGadget: (SmartDevice) -> Unit,
    onPowerOffGadget: (SmartDevice) -> Unit,
    onInspectCameraWithAi: (Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val camNode = devices.firstOrNull { it.deviceType == DeviceType.PI_ESP32_HUB.name }

    DisposableEffect(Unit) {
        onSetLivePolling(true)
        onDispose { onSetLivePolling(false) }
    }

    var sourceMenuExpanded by remember { mutableStateOf(false) }
    var panSlider by remember(hub.cameraPan) { mutableFloatStateOf(hub.cameraPan.coerceIn(0, 180).toFloat()) }
    var tiltSlider by remember(hub.cameraTilt) { mutableFloatStateOf(hub.cameraTilt.coerceIn(0, 180).toFloat()) }
    var radarPingAngle by remember(hub.wifiMotionAngle) { mutableFloatStateOf(hub.wifiMotionAngle.toFloat()) }
    var radarPingDistance by remember(hub.wifiMotionDistanceM) { mutableFloatStateOf(hub.wifiMotionDistanceM.toFloat().coerceIn(0.5f, 12f)) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Camera & Stream Controls
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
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
                            Text("Vision & Robotics", style = MaterialTheme.typography.headlineSmall)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (piLinkState.reachable && hub.cameraActive) {
                                    nexaColors.healthy.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (piLinkState.reachable) "${piLinkState.latencyMs}ms Stream" else "Cloud / Standby",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        // Camera Source Dropdown + Start/Stop Camera Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = sourceMenuExpanded,
                                onExpandedChange = { sourceMenuExpanded = !sourceMenuExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = hub.cameraSource,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Camera Source") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceMenuExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = sourceMenuExpanded,
                                    onDismissRequest = { sourceMenuExpanded = false }
                                ) {
                                    listOf("Webcam 0", "ESP32-S3 Stream").forEach { src ->
                                        DropdownMenuItem(
                                            text = { Text(src) },
                                            onClick = {
                                                onSetCameraSource(src)
                                                sourceMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onToggleCameraActive,
                                colors = if (hub.cameraActive) {
                                    ButtonDefaults.buttonColors(containerColor = nexaColors.critical)
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("start_stop_camera_btn")
                            ) {
                                Icon(
                                    if (hub.cameraActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (hub.cameraActive) "Stop Camera" else "Start Camera")
                            }
                        }

                        // Servo Mode Selector (POSITIONAL_180)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Servo Mode", style = MaterialTheme.typography.labelLarge)
                            FilterChip(
                                selected = hub.servoMode == "POSITIONAL_180",
                                onClick = { onSetServoMode("POSITIONAL_180") },
                                label = { Text("POSITIONAL_180") },
                                modifier = Modifier.testTag("servo_mode_chip")
                            )
                        }

                        // Live Preview Canvas with Wi-Fi / Stream signal indicator
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = piLinkState.lastSnapshotBitmap
                            if (bmp != null && hub.cameraActive) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Live Nexa Hub camera feed",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = if (hub.cameraActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (!hub.cameraActive) {
                                            "Camera stream paused"
                                        } else {
                                            "${hub.cameraSource} ready • ${hub.esp32CameraUrl}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Pan ${hub.cameraPan}° • Tilt ${hub.cameraTilt}°",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onInspectCameraWithAi(piLinkState.lastSnapshotBitmap) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send Frame to Nexa AI & Waste Classifier")
                        }
                    }
                }
            }

            // Wi-Fi CSI Motion Radar + Auto-Track Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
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
                            Column {
                                Text("Wi-Fi Wave Motion Radar", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (hub.wifiMotionDetected) {
                                        "Motion at ${hub.wifiMotionAngle}° (${String.format("%.1f", hub.wifiMotionDistanceM)}m)"
                                    } else {
                                        "Auto-moves camera toward room movement"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Track", style = MaterialTheme.typography.labelMedium)
                                Switch(
                                    checked = hub.autoTrackWifi,
                                    onCheckedChange = { enabled ->
                                        onMoveCamera(hub.cameraPan, hub.cameraTilt, enabled)
                                    },
                                    modifier = Modifier.testTag("wifi_auto_track_switch")
                                )
                            }
                        }

                        WifiRadarCanvas(
                            cameraPanDeg = hub.cameraPan,
                            wifiMotionDetected = hub.wifiMotionDetected,
                            wifiMotionAngleDeg = hub.wifiMotionAngle,
                            wifiMotionDistanceM = hub.wifiMotionDistanceM,
                            autoTrackWifi = hub.autoTrackWifi,
                            onSelectTargetAngle = { servoPan ->
                                onMoveCamera(servoPan, hub.cameraTilt, hub.autoTrackWifi)
                            }
                        )

                        // Wi-Fi CSI Angle Trigger / Calibration
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Wave Azimuth ${radarPingAngle.roundToInt()}° • ${String.format("%.1f", radarPingDistance)}m", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = radarPingAngle,
                                    onValueChange = { radarPingAngle = it },
                                    valueRange = 0f..359f
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    onUpdateWifiRadarPing(radarPingAngle.roundToInt(), radarPingDistance.toDouble(), !hub.wifiMotionDetected)
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (hub.wifiMotionDetected) "Clear Wave" else "Trigger Wave")
                            }
                        }
                    }
                }
            }

            // AI Vision Toggles
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("AI Vision Toggles", style = MaterialTheme.typography.titleMedium)
                        VisionToggleRow("Face Follow", hub.faceFollow) { onToggleVisionFlag("faceFollow", it) }
                        VisionToggleRow("Hand Gestures", hub.handGestures) { onToggleVisionFlag("handGestures", it) }
                        VisionToggleRow("Invert Pan", hub.invertPan) { onToggleVisionFlag("invertPan", it) }
                        VisionToggleRow("Invert Tilt", hub.invertTilt) { onToggleVisionFlag("invertTilt", it) }
                    }
                }
            }

            // Pan, Tilt & Drive Motor Controls (Pi 8 GB + Hub ESP32-S3)
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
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
                            Text("Pan, Tilt & Drive (Pi + ESP32-S3)", style = MaterialTheme.typography.titleMedium)
                            FilledTonalButton(
                                onClick = onCenterCamera,
                                modifier = Modifier.height(48.dp).testTag("center_camera_btn")
                            ) {
                                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Center (90°, 90°)")
                            }
                        }

                        Column {
                            Text(
                                text = "Pan: ${panSlider.roundToInt()}° (0°–180°)",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            Slider(
                                value = panSlider,
                                onValueChange = { panSlider = it },
                                onValueChangeFinished = {
                                    onMoveCamera(panSlider.roundToInt(), tiltSlider.roundToInt(), hub.autoTrackWifi)
                                },
                                valueRange = 0f..180f,
                                modifier = Modifier.testTag("pan_slider_180")
                            )
                        }

                        Column {
                            Text(
                                text = "Tilt: ${tiltSlider.roundToInt()}° (0°–180°)",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            Slider(
                                value = tiltSlider,
                                onValueChange = { tiltSlider = it },
                                onValueChangeFinished = {
                                    onMoveCamera(panSlider.roundToInt(), tiltSlider.roundToInt(), hub.autoTrackWifi)
                                },
                                valueRange = 0f..180f,
                                modifier = Modifier.testTag("tilt_slider_180")
                            )
                        }

                        // Directional Motor Pad: Left, Up, STOP (Emergency Stop), Down, Right
                        Text("Directional Motor Pad", style = MaterialTheme.typography.labelLarge)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { onSendMotorDrive("UP") },
                                modifier = Modifier.width(120.dp).height(48.dp).testTag("motor_up")
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up")
                                Text("Up")
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = { onSendMotorDrive("LEFT") },
                                    modifier = Modifier.height(48.dp).testTag("motor_left")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Left")
                                    Text("Left")
                                }
                                Button(
                                    onClick = { onSendMotorDrive("STOP") },
                                    colors = ButtonDefaults.buttonColors(containerColor = nexaColors.critical),
                                    modifier = Modifier.height(48.dp).testTag("motor_stop")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "Emergency Stop")
                                    Spacer(Modifier.width(4.dp))
                                    Text("STOP")
                                }
                                FilledTonalButton(
                                    onClick = { onSendMotorDrive("RIGHT") },
                                    modifier = Modifier.height(48.dp).testTag("motor_right")
                                ) {
                                    Text("Right")
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Right")
                                }
                            }
                            FilledTonalButton(
                                onClick = { onSendMotorDrive("DOWN") },
                                modifier = Modifier.width(120.dp).height(48.dp).testTag("motor_down")
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down")
                                Text("Down")
                            }
                        }
                    }
                }
            }

            // Node Power & Battery Bar for Combined Pi 8 GB + Hub ESP32-S3 Camera & Drive
            item {
                NodePowerBatteryBar(
                    title = "Master Hub Camera & Drive (${camNode?.name ?: "Pi 8 GB + Hub ESP32-S3"})",
                    device = camNode,
                    onToggleActivate = onToggleGadgetActivated,
                    onVolumeStep = onStepGadgetVolume,
                    onReset = onResetGadget,
                    onPowerOff = onPowerOffGadget,
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun VisionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag("toggle_${label.lowercase().replace(" ", "_")}")
        )
    }
}
