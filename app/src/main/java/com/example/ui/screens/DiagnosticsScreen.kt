package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.AppColorPalette
import com.example.core.ThemeMode
import com.example.data.model.BleScanNode
import com.example.data.model.DiscoveredWifiDevice
import com.example.data.model.EngineHealth
import com.example.data.model.HubConfig
import com.example.data.model.SerialLine
import com.example.data.model.SmartDevice
import com.example.data.model.TrafficPacket
import com.example.data.network.LocalWifiInfo
import com.example.ui.components.LocalWifiHardwareConnectCard
import com.example.ui.components.ThemeAndColorPickerCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNexaColors
import com.example.ui.viewmodel.PiLinkState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    hubState: UiState<HubConfig>,
    devicesState: UiState<List<SmartDevice>>,
    piLinkState: PiLinkState,
    localWifiInfo: LocalWifiInfo,
    trafficLog: List<TrafficPacket>,
    serialLog: List<SerialLine>,
    bleNodes: List<BleScanNode>,
    discoveredWifiDevices: List<DiscoveredWifiDevice>,
    isScanningWifi: Boolean,
    wifiSubnetInfo: String,
    engineStatuses: List<EngineHealth>,
    userEmail: String?,
    isGuest: Boolean,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    onScanSameWifi: () -> Unit,
    onConnectWifiDevice: (DiscoveredWifiDevice) -> Unit,
    onConnectRaspberryPiHub: (String, Int) -> Unit,
    onConnectEspNode: (String, String, String) -> Unit,
    onSaveSettings: (
        hubName: String,
        mqttHost: String,
        mqttPort: Int,
        httpBridgePort: Int,
        esp32CameraUrl: String,
        ollamaUrl: String,
        ollamaModel: String,
        localApiPort: Int,
        allowLanAccess: Boolean,
        remoteApiToken: String,
    ) -> Unit,
    onConnectMqtt: () -> Unit,
    onScanBle: () -> Unit,
    onPingPiHttp: () -> Unit,
    onStartLocalServer: () -> Unit,
    onCheckOllama: () -> Unit,
    onStartOllama: () -> Unit,
    onPullOllamaModel: () -> Unit,
    onSendSerialCommand: (String) -> Unit,
    onClearTraffic: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()

    var hubNameInput by remember(hub.hubName) { mutableStateOf(hub.hubName) }
    var mqttHostInput by remember(hub.mqttHost) { mutableStateOf(hub.mqttHost) }
    var mqttPortInput by remember(hub.mqttPort) { mutableStateOf(hub.mqttPort.toString()) }
    var httpBridgeInput by remember(hub.httpBridgePort) { mutableStateOf(hub.httpBridgePort.toString()) }
    var cameraUrlInput by remember(hub.esp32CameraUrl) { mutableStateOf(hub.esp32CameraUrl) }
    var ollamaUrlInput by remember(hub.ollamaUrl) { mutableStateOf(hub.ollamaUrl) }
    var ollamaModelInput by remember(hub.ollamaModel) { mutableStateOf(hub.ollamaModel) }
    var localApiPortInput by remember(hub.localApiPort) { mutableStateOf(hub.localApiPort.toString()) }
    var allowLanChecked by remember(hub.allowLanAccess) { mutableStateOf(hub.allowLanAccess) }
    var tokenInput by remember(hub.hubAuthToken) { mutableStateOf(hub.hubAuthToken) }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var serialCommandInput by remember { mutableStateOf("STATUS") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Settings & Diagnostics", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = piLinkState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // App Theme & Multi-Color Picker
            item {
                ThemeAndColorPickerCard(
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    onThemeModeChange = onThemeModeChange,
                    onColorPaletteChange = onColorPaletteChange,
                )
            }

            // Local Wi-Fi, Auto-Detect & Direct Pi / ESP32 Connect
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

            // Backend & Endpoint Configuration
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Backend & Endpoint Configuration", style = MaterialTheme.typography.titleMedium)

                        OutlinedTextField(
                            value = hubNameInput,
                            onValueChange = { hubNameInput = it },
                            label = { Text("Hub Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = mqttHostInput,
                                onValueChange = { mqttHostInput = it },
                                label = { Text("Pi / MQTT Host") },
                                singleLine = true,
                                modifier = Modifier.weight(2f)
                            )
                            OutlinedTextField(
                                value = mqttPortInput,
                                onValueChange = { mqttPortInput = it },
                                label = { Text("MQTT Port") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = httpBridgeInput,
                                onValueChange = { httpBridgeInput = it },
                                label = { Text("HTTP Bridge Port (8000 / 8081)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = localApiPortInput,
                                onValueChange = { localApiPortInput = it },
                                label = { Text("Local API Port (8001 / 8765)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = httpBridgeInput == "8000", onClick = { httpBridgeInput = "8000" }, label = { Text("Bridge 8000") })
                            FilterChip(selected = httpBridgeInput == "8081", onClick = { httpBridgeInput = "8081" }, label = { Text("Bridge 8081") })
                            FilterChip(selected = localApiPortInput == "8001", onClick = { localApiPortInput = "8001" }, label = { Text("API 8001") })
                            FilterChip(selected = localApiPortInput == "8765", onClick = { localApiPortInput = "8765" }, label = { Text("API 8765") })
                        }

                        OutlinedTextField(
                            value = cameraUrlInput,
                            onValueChange = { cameraUrlInput = it },
                            label = { Text("ESP32 Camera URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = ollamaUrlInput,
                                onValueChange = { ollamaUrlInput = it },
                                label = { Text("Ollama URL") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = ollamaModelInput,
                                onValueChange = { ollamaModelInput = it },
                                label = { Text("Ollama Model") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("Remote API Token (optional)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = allowLanChecked,
                                onCheckedChange = { allowLanChecked = it },
                                modifier = Modifier.testTag("allow_lan_checkbox")
                            )
                            Text("Allow LAN Access", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Connection & Engine Actions
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, nexaColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Connection & Engine Actions", style = MaterialTheme.typography.titleMedium)

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onSaveSettings(
                                        hubNameInput,
                                        mqttHostInput,
                                        mqttPortInput.toIntOrNull() ?: 1883,
                                        httpBridgeInput.toIntOrNull() ?: 8000,
                                        cameraUrlInput,
                                        ollamaUrlInput,
                                        ollamaModelInput,
                                        localApiPortInput.toIntOrNull() ?: 8001,
                                        allowLanChecked,
                                        tokenInput
                                    )
                                },
                                modifier = Modifier.height(48.dp).testTag("diag_save_settings_btn")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save settings")
                            }

                            OutlinedButton(onClick = onConnectMqtt, modifier = Modifier.height(48.dp).testTag("diag_connect_mqtt_btn")) {
                                Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Connect MQTT")
                            }

                            OutlinedButton(onClick = onScanBle, modifier = Modifier.height(48.dp).testTag("diag_scan_ble_btn")) {
                                Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scan BLE")
                            }

                            OutlinedButton(onClick = onPingPiHttp, modifier = Modifier.height(48.dp).testTag("diag_ping_pi_btn")) {
                                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ping Pi HTTP")
                            }

                            OutlinedButton(onClick = onStartLocalServer, modifier = Modifier.height(48.dp).testTag("diag_start_server_btn")) {
                                Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start local server")
                            }

                            OutlinedButton(onClick = onCheckOllama, modifier = Modifier.height(48.dp).testTag("diag_check_ollama_btn")) {
                                Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Check Ollama")
                            }

                            OutlinedButton(onClick = onStartOllama, modifier = Modifier.height(48.dp).testTag("diag_start_ollama_btn")) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start Ollama")
                            }

                            OutlinedButton(onClick = onPullOllamaModel, modifier = Modifier.height(48.dp).testTag("diag_pull_model_btn")) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pull configured model")
                            }
                        }
                    }
                }
            }

            // Live Inspection Tabs: Traffic, USB Serial, BLE Scan, Engines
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
                        Text("Live Inspection", style = MaterialTheme.typography.titleMedium)

                        val tabTitles = listOf("Traffic", "USB Serial", "BLE Scan", "Engines")
                        PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                            tabTitles.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTabIndex == index,
                                    onClick = { selectedTabIndex = index },
                                    text = { Text(title, maxLines = 1) },
                                    modifier = Modifier.testTag("diag_tab_$index")
                                )
                            }
                        }

                        when (selectedTabIndex) {
                            0 -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("MQTT & HTTP Packet Log (${trafficLog.size})", style = MaterialTheme.typography.labelLarge)
                                    OutlinedButton(onClick = onClearTraffic, modifier = Modifier.height(40.dp)) {
                                        Text("Clear")
                                    }
                                }
                                if (trafficLog.isEmpty()) {
                                    Text(
                                        text = "No packets logged yet. Tap Ping Pi HTTP, Connect MQTT, or Check Ollama.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        trafficLog.reversed().take(20).forEach { pkt ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                    .padding(8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${pkt.timestamp} [${pkt.protocol}/${pkt.direction}]",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = if (pkt.ok) nexaColors.healthy else nexaColors.critical
                                                )
                                                Text(
                                                    text = "${pkt.endpoint}: ${pkt.summary}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            1 -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = serialCommandInput,
                                        onValueChange = { serialCommandInput = it },
                                        label = { Text("Pi 8 GB <-> Hub ESP32-S3 Serial") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { onSendSerialCommand(serialCommandInput) },
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send Serial")
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    serialLog.reversed().take(20).forEach { line ->
                                        Text(
                                            text = "${line.timestamp} (${line.port}) ${line.line}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                        )
                                    }
                                }
                            }

                            2 -> {
                                if (bleNodes.isEmpty()) {
                                    Text(
                                        text = "No BLE devices scanned yet. Tap Scan BLE to discover nearby ESP32 provisioning nodes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        bleNodes.forEach { node ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column {
                                                        Text(node.name, style = MaterialTheme.typography.titleSmall)
                                                        Text("${node.address} • ${node.nodeHint}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                    Text(
                                                        "${node.rssiDbm} dBm",
                                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            3 -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    engineStatuses.forEach { engine ->
                                        val statusColor = if (engine.running) nexaColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${engine.name} (${engine.engineType})", style = MaterialTheme.typography.titleSmall)
                                                    Text(engine.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = statusColor.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = if (engine.running) "RUNNING" else "STOPPED",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = statusColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Account & Session Card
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
                                text = if (isGuest) "Guest Session (Local & Wi-Fi)" else "Google Cloud Sync Account",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = userEmail ?: if (isGuest) "Guest mode active" else "Signed in with Google",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.height(48.dp).testTag("sign_out_btn")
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
