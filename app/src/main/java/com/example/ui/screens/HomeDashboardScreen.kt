package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import android.content.Intent
import android.provider.Settings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AnomalyEvent
import com.example.data.model.DeviceType
import com.example.data.model.DiscoveredWifiDevice
import com.example.data.model.EnvSample
import com.example.data.model.HubConfig
import com.example.data.model.SmartDevice
import com.example.data.network.LocalWifiInfo
import com.example.ui.components.CircularTelemetryGauge
import com.example.ui.components.GadgetControlMatrixCard
import com.example.ui.components.LiveEnvironmentChart
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.PiLinkState
import com.example.ui.viewmodel.UiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    hubState: UiState<HubConfig>,
    devicesState: UiState<List<SmartDevice>>,
    anomaliesState: UiState<List<AnomalyEvent>>,
    piLinkState: PiLinkState,
    envHistory: List<EnvSample>,
    localWifiInfo: LocalWifiInfo,
    discoveredWifiDevices: List<DiscoveredWifiDevice>,
    isScanningWifi: Boolean,
    wifiSubnetInfo: String,
    onScanSameWifi: () -> Unit,
    onConnectWifiDevice: (DiscoveredWifiDevice) -> Unit,
    onOpenSettings: () -> Unit,
    onPingPi: () -> Unit,
    onToggleLights: () -> Unit,
    onSetFanLevel: (Int) -> Unit,
    onTogglePurifier: () -> Unit,
    onToggleBinLid: () -> Unit,
    onToggleGadgetActivated: (SmartDevice) -> Unit,
    onStepGadgetVolume: (SmartDevice, Int) -> Unit,
    onResetGadget: (SmartDevice) -> Unit,
    onPowerOffGadget: (SmartDevice) -> Unit,
    onAddDevice: (String, String, String, DeviceType) -> Unit,
    onOpenVisionTab: () -> Unit,
    onOpenAlertsTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val nexaColors = LocalNexaColors.current
    var showAddNodeDialog by remember { mutableStateOf(false) }

    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val activeAlerts = (anomaliesState as? UiState.Success)?.data?.count { !it.acknowledged } ?: 0

    val purifier = devices.firstOrNull { it.deviceType == DeviceType.AIR_PURIFIER.name }
    val wasteBin = devices.firstOrNull { it.deviceType == DeviceType.WASTE_BIN.name }
    val hubNode = devices.firstOrNull { it.deviceType == DeviceType.PI_ESP32_HUB.name }

    val liveTemp = purifier?.temperatureC ?: hubNode?.temperatureC ?: 23.2
    val liveHumidity = purifier?.humidityPct ?: hubNode?.humidityPct ?: 46
    val liveAqi = purifier?.aqi ?: hubNode?.aqi ?: 28
    val binFillPct = if (wasteBin != null) {
        maxOf(wasteBin.organicFill, wasteBin.recyclableFill, wasteBin.hazardousFill)
    } else 0

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Header Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_nexa_hub_hero),
                            contentDescription = "Nexa Home Hub",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(138.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(138.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.25f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Command Dashboard",
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Text(
                                        text = piLinkState.statusMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        IconButton(
                                            onClick = onOpenSettings,
                                            modifier = Modifier.size(48.dp).testTag("open_settings_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Settings,
                                                contentDescription = "App Settings",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    FilledPingButton(
                                        checking = piLinkState.checking,
                                        reachable = piLinkState.reachable,
                                        onClick = onPingPi
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Same-Wi-Fi Auto-Detection & One-Tap Connect Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Local Wi-Fi • Pi & ESP32 Connect", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${localWifiInfo.summary} • $wifiSubnetInfo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onScanSameWifi,
                                enabled = !isScanningWifi,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("dashboard_wifi_scan_btn")
                            ) {
                                if (isScanningWifi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (isScanningWifi) "Scanning" else "Auto-Detect")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                                },
                                modifier = Modifier.height(48.dp).testTag("dashboard_phone_wifi_btn")
                            ) {
                                Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Local Wi-Fi")
                            }
                            FilledTonalButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.height(48.dp).testTag("dashboard_connect_all_btn")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Themes & ESP/Pi Setup")
                            }
                        }

                        if (discoveredWifiDevices.isNotEmpty()) {
                            HorizontalDivider(color = nexaColors.hairline)
                            discoveredWifiDevices.forEach { found ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = found.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${found.ipAddress}:${found.port} • ${found.discoverySource} (${found.latencyMs}ms)",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = found.statusDetail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = nexaColors.healthy
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = { onConnectWifiDevice(found) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("connect_wifi_${found.ipAddress}_${found.port}")
                                    ) {
                                        Text("Connect")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Telemetry & Environment Gauges Row: Temp, Humidity, Circular AQI, Circular Bin Fill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniTelemetryReadout(
                        icon = Icons.Rounded.Thermostat,
                        label = "Temperature",
                        value = "${String.format(Locale.US, "%.1f", liveTemp)} °C",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MiniTelemetryReadout(
                        icon = Icons.Rounded.WaterDrop,
                        label = "Humidity",
                        value = "$liveHumidity %",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val aqiColor = when {
                        liveAqi <= 50 -> nexaColors.healthy
                        liveAqi <= 100 -> nexaColors.warning
                        else -> nexaColors.critical
                    }
                    val aqiLabel = when {
                        liveAqi <= 50 -> "Clean Air"
                        liveAqi <= 100 -> "Moderate"
                        else -> "High AQI"
                    }
                    CircularTelemetryGauge(
                        title = "Indoor AQI",
                        value = liveAqi,
                        maxValue = 250,
                        unit = "AQI",
                        subtitle = aqiLabel,
                        gaugeColor = aqiColor,
                        modifier = Modifier.weight(1f)
                    )

                    val binColor = when {
                        binFillPct >= 80 -> nexaColors.critical
                        binFillPct >= 55 -> nexaColors.warning
                        else -> nexaColors.healthy
                    }
                    CircularTelemetryGauge(
                        title = "Bin Fill (%)",
                        value = binFillPct,
                        maxValue = 100,
                        unit = "%",
                        subtitle = wasteBin?.lastSortedCategory?.ifBlank { "Ready" } ?: "Ready",
                        gaugeColor = binColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live Environment Chart
            item {
                LiveEnvironmentChart(samples = envHistory)
            }

            // System Snapshot Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("System Snapshot", style = MaterialTheme.typography.titleMedium)
                            if (activeAlerts > 0) {
                                TextButton(onClick = onOpenAlertsTab) {
                                    Text("$activeAlerts Active Alerts", color = nexaColors.critical)
                                }
                            } else {
                                TextButton(onClick = onOpenVisionTab) {
                                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Wi-Fi Radar")
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SnapshotPill("Lights", if (hub.lightsOn) "ON" else "OFF", hub.lightsOn)
                            SnapshotPill("Fan", if (hub.fanLevel == 0) "OFF" else "SPD ${hub.fanLevel}", hub.fanLevel > 0)
                            SnapshotPill("Purifier", if (purifier?.powerOn == true) "ON" else "OFF", purifier?.powerOn == true)
                            SnapshotPill("CPU Load", "${hub.cpuLoadPct}%", true)
                            SnapshotPill("RAM Used", "${String.format(Locale.US, "%.1f", hub.ramUsedGb)} GB", true)
                            SnapshotPill("Wi-Fi", if (hub.hubOnline || piLinkState.reachable) "ONLINE" else "CLOUD SYNC", hub.hubOnline || piLinkState.reachable)
                        }
                    }
                }
            }

            // Quick Device Controls
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Quick Device Controls", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onToggleLights,
                                colors = if (hub.lightsOn) {
                                    ButtonDefaults.buttonColors()
                                } else {
                                    ButtonDefaults.filledTonalButtonColors()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quick_lights_btn")
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (hub.lightsOn) "Lights: ON" else "Lights: OFF")
                            }

                            Button(
                                onClick = onTogglePurifier,
                                colors = if (purifier?.powerOn == true) {
                                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                } else {
                                    ButtonDefaults.filledTonalButtonColors()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quick_purifier_btn")
                            ) {
                                Icon(Icons.Rounded.Air, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (purifier?.powerOn == true) "Purifier: ON" else "Purifier: OFF")
                            }
                        }

                        // Fan Speed: OFF / 1 / 2 / 3
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Fan Speed", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0 to "OFF", 1 to "1", 2 to "2", 3 to "3").forEach { (level, label) ->
                                    FilterChip(
                                        selected = hub.fanLevel == level,
                                        onClick = { onSetFanLevel(level) },
                                        label = { Text(label) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quick_fan_$level")
                                    )
                                }
                            }
                        }

                        // Smart Bin Lid: OPEN LID / CLOSE LID
                        val isLidOpen = wasteBin?.lidOpen == true
                        OutlinedButton(
                            onClick = onToggleBinLid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_bin_lid_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isLidOpen) "Smart Bin Lid: CLOSE LID" else "Smart Bin Lid: OPEN LID")
                        }
                    }
                }
            }

            // All-Gadget Control Matrix Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("All-Gadget Control Matrix", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Raspberry Pi 8 GB + Hub ESP32-S3, Smart Bin & Air Purifier",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddNodeDialog = true },
                        modifier = Modifier.height(48.dp).testTag("add_esp_node_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Node")
                    }
                }
            }

            if (devicesState is UiState.Loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                items(devices, key = { it.id }) { device ->
                    GadgetControlMatrixCard(
                        device = device,
                        onToggleActivate = { onToggleGadgetActivated(device) },
                        onVolumeStep = { delta -> onStepGadgetVolume(device, delta) },
                        onReset = { onResetGadget(device) },
                        onPowerOff = { onPowerOffGadget(device) },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddNodeDialog) {
        AddHardwareNodeDialog(
            onDismiss = { showAddNodeDialog = false },
            onAdd = { name, room, ip, type ->
                onAddDevice(name, room, ip, type)
                showAddNodeDialog = false
            }
        )
    }
}

@Composable
private fun FilledPingButton(
    checking: Boolean,
    reachable: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = !checking,
        modifier = Modifier.height(48.dp).testTag("dashboard_ping_pi_btn")
    ) {
        if (checking) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(if (reachable) "Synced" else "Ping Pi")
    }
}

@Composable
private fun MiniTelemetryReadout(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, nexaColors.hairline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = tint)
                }
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun SnapshotPill(title: String, value: String, active: Boolean) {
    val nexaColors = LocalNexaColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) nexaColors.healthy.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, nexaColors.hairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (title == "Wi-Fi") Icons.Rounded.Wifi else Icons.Rounded.Memory,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (active) nexaColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("$title: $value", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AddHardwareNodeDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, DeviceType) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Bedroom") }
    var ip by remember { mutableStateOf("192.168.1.120") }
    var selectedType by remember { mutableStateOf(DeviceType.CUSTOM_ESP32) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add ESP32 / Hardware Node") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Node Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("LAN IP or Serial Port") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(DeviceType.CUSTOM_ESP32, DeviceType.AIR_PURIFIER, DeviceType.WASTE_BIN).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label.take(10)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onAdd(name, room, ip, selectedType) },
                enabled = name.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
