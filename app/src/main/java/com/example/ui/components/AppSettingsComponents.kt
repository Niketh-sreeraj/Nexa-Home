package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppColorPalette
import com.example.core.ThemeMode
import com.example.data.model.DeviceType
import com.example.data.model.DiscoveredWifiDevice
import com.example.data.model.HubConfig
import com.example.data.model.SmartDevice
import com.example.data.network.LocalWifiInfo
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexaColors
import com.example.ui.viewmodel.PiLinkState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndColorPickerCard(
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val isDarkEffective = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, nexaColors.hairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("App Theme & Color Options", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${themeMode.label} • ${colorPalette.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                    )
                }
            }

            Text("Choose Accent Color Theme", style = MaterialTheme.typography.labelLarge)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppColorPalette.entries.forEach { palette ->
                    val primarySwatch = Color(if (isDarkEffective) palette.darkPrimaryHex else palette.lightPrimaryHex)
                    val secondarySwatch = Color(if (isDarkEffective) palette.darkSecondaryHex else palette.lightSecondaryHex)
                    val selected = colorPalette == palette

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else nexaColors.hairline
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onColorPaletteChange(palette) }
                            .testTag("color_palette_${palette.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(primarySwatch, secondarySwatch)))
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = palette.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LocalWifiHardwareConnectCard(
    hub: HubConfig,
    devices: List<SmartDevice>,
    piLinkState: PiLinkState,
    localWifiInfo: LocalWifiInfo,
    discoveredWifiDevices: List<DiscoveredWifiDevice>,
    isScanningWifi: Boolean,
    wifiSubnetInfo: String,
    onScanSameWifi: () -> Unit,
    onConnectWifiDevice: (DiscoveredWifiDevice) -> Unit,
    onConnectRaspberryPiHub: (String, Int) -> Unit,
    onConnectEspNode: (deviceId: String, deviceName: String, ipAddress: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val nexaColors = LocalNexaColors.current

    var piHostInput by remember(hub.mqttHost) { mutableStateOf(hub.mqttHost) }
    var piPortInput by remember(hub.httpBridgePort) { mutableStateOf(hub.httpBridgePort.toString()) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, nexaColors.hairline),
        modifier = modifier.fillMaxWidth()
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = if (localWifiInfo.connected) nexaColors.healthy else nexaColors.warning
                    )
                    Column {
                        Text("Local Wi-Fi & Hardware Connect", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = localWifiInfo.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Phone Wi-Fi")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = wifiSubnetInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onScanSameWifi,
                    enabled = !isScanningWifi,
                    modifier = Modifier.height(48.dp).testTag("settings_wifi_scan_btn")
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

            if (discoveredWifiDevices.isNotEmpty()) {
                HorizontalDivider(color = nexaColors.hairline)
                discoveredWifiDevices.forEach { found ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(found.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${found.ipAddress}:${found.port} • ${found.discoverySource} (${found.latencyMs}ms)",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(found.statusDetail, style = MaterialTheme.typography.labelSmall, color = nexaColors.healthy)
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onConnectWifiDevice(found) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Connect")
                        }
                    }
                }
            }

            HorizontalDivider(color = nexaColors.hairline)

            // Direct Raspberry Pi 8 GB + Hub ESP32-S3 Connect
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Raspberry Pi 8 GB + Hub ESP32-S3",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (piLinkState.reachable) "ONLINE" else "STANDBY",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (piLinkState.reachable) nexaColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = piHostInput,
                    onValueChange = { piHostInput = it },
                    label = { Text("Pi Local IP") },
                    singleLine = true,
                    modifier = Modifier.weight(1.6f)
                )
                OutlinedTextField(
                    value = piPortInput,
                    onValueChange = { piPortInput = it },
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                Button(
                    onClick = {
                        onConnectRaspberryPiHub(piHostInput, piPortInput.toIntOrNull() ?: 8000)
                    },
                    modifier = Modifier.height(54.dp).testTag("connect_pi_hub_btn")
                ) {
                    Text("Connect")
                }
            }

            // Direct Connect for Every ESP32 Node (Purifier, Bin, Custom ESP32s)
            val espNodes = devices.filter { it.deviceType != DeviceType.PI_ESP32_HUB.name }
            if (espNodes.isNotEmpty()) {
                HorizontalDivider(color = nexaColors.hairline)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Router, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text("ESP32 Appliance Nodes", style = MaterialTheme.typography.labelLarge)
                }

                espNodes.forEach { dev ->
                    var nodeIp by remember(dev.id, dev.espNodeIp) { mutableStateOf(dev.espNodeIp) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nodeIp,
                            onValueChange = { nodeIp = it },
                            label = { Text("${dev.name} (${if (dev.online) "Online" else "LAN IP"})") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { onConnectEspNode(dev.id, dev.name, nodeIp) },
                            modifier = Modifier.height(54.dp).testTag("connect_esp_${dev.id}")
                        ) {
                            Icon(Icons.Rounded.SettingsEthernet, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Connect")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexaSettingsModalSheet(
    hub: HubConfig,
    devices: List<SmartDevice>,
    piLinkState: PiLinkState,
    localWifiInfo: LocalWifiInfo,
    discoveredWifiDevices: List<DiscoveredWifiDevice>,
    isScanningWifi: Boolean,
    wifiSubnetInfo: String,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    userEmail: String?,
    isGuest: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    onScanSameWifi: () -> Unit,
    onConnectWifiDevice: (DiscoveredWifiDevice) -> Unit,
    onConnectRaspberryPiHub: (String, Int) -> Unit,
    onConnectEspNode: (String, String, String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nexaColors = LocalNexaColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Theme, color palette, local Wi-Fi & Raspberry Pi / ESP32 connections",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Settings")
                    }
                }
            }

            item {
                ThemeAndColorPickerCard(
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    onThemeModeChange = onThemeModeChange,
                    onColorPaletteChange = onColorPaletteChange,
                )
            }

            item {
                LocalWifiHardwareConnectCard(
                    hub = hub,
                    devices = devices,
                    piLinkState = piLinkState,
                    localWifiInfo = localWifiInfo,
                    discoveredWifiDevices = discoveredWifiDevices,
                    isScanningWifi = isScanningWifi,
                    wifiSubnetInfo = wifiSubnetInfo,
                    onScanSameWifi = onScanSameWifi,
                    onConnectWifiDevice = onConnectWifiDevice,
                    onConnectRaspberryPiHub = onConnectRaspberryPiHub,
                    onConnectEspNode = onConnectEspNode,
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isGuest) "Guest Session (Local & Wi-Fi)" else "Google Cloud Sync",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = userEmail ?: if (isGuest) "Guest mode active" else "Signed in with Google",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSignOut()
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isGuest) "Exit Guest" else "Sign Out")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
