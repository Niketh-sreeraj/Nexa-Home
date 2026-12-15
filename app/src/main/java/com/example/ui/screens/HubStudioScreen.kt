package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppColorPalette
import com.example.core.ThemeMode
import com.example.data.model.HubConfig
import com.example.data.model.LedStatusPreset
import com.example.data.model.SmartDevice
import com.example.ui.components.GadgetControlMatrixCard
import com.example.ui.components.ThemeAndColorPickerCard
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.UiState
import java.util.Locale

private val StudioSwatchHexes = listOf(
    "#B366FF",
    "#00F5D4",
    "#FF2E93",
    "#E11D74",
    "#C026D3",
    "#38BDF8",
    "#FFFFFF"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HubStudioScreen(
    hubState: UiState<HubConfig>,
    devicesState: UiState<List<SmartDevice>>,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    onUpdateLedStudio: (String, String, Int) -> Unit,
    onApplyLedPreset: (LedStatusPreset) -> Unit,
    onSetComputeAccelerator: (String) -> Unit,
    onToggleAutoAqiRules: (Boolean) -> Unit,
    onToggleGadgetActivated: (SmartDevice) -> Unit,
    onStepGadgetVolume: (SmartDevice, Int) -> Unit,
    onResetGadget: (SmartDevice) -> Unit,
    onPowerOffGadget: (SmartDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nexaColors = LocalNexaColors.current
    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()

    var showCustomColorPicker by remember { mutableStateOf(false) }
    var ledBrightnessSlider by remember(hub.ledBrightness) { mutableFloatStateOf(hub.ledBrightness.toFloat()) }

    val activeColor = remember(hub.ledColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(hub.ledColorHex)) }
            .getOrElse { Color(0xFFB366FF) }
    }
    var redChan by remember(hub.ledColorHex) { mutableFloatStateOf(activeColor.red * 255f) }
    var greenChan by remember(hub.ledColorHex) { mutableFloatStateOf(activeColor.green * 255f) }
    var blueChan by remember(hub.ledColorHex) { mutableFloatStateOf(activeColor.blue * 255f) }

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
                    Text("Hub & Hardware Studio", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Appearance theme, LED ring, compute runtime, Auto-AQI & unified Pi/ESP32 nodes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Appearance & Color Theme Card
            item {
                ThemeAndColorPickerCard(
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    onThemeModeChange = onThemeModeChange,
                    onColorPaletteChange = onColorPaletteChange,
                )
            }

            // Addressable LED Controls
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(activeColor)
                                        .border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape)
                                )
                                Column {
                                    Text("Addressable LED Controls", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${hub.ledPreset} • ${hub.ledColorHex} • ${hub.ledBrightness}%",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showCustomColorPicker = !showCustomColorPicker },
                                modifier = Modifier.height(48.dp).testTag("choose_custom_color_btn")
                            ) {
                                Text(if (showCustomColorPicker) "Done" else "Choose Custom Color")
                            }
                        }

                        // Color Swatch Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudioSwatchHexes.forEach { hex ->
                                val swatchColor = Color(android.graphics.Color.parseColor(hex))
                                val selected = hub.ledColorHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else nexaColors.hairline,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onUpdateLedStudio(hex, "Custom", ledBrightnessSlider.toInt())
                                        }
                                )
                            }
                        }

                        if (showCustomColorPicker) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Red ${redChan.toInt()}", style = MaterialTheme.typography.labelSmall)
                                Slider(value = redChan, onValueChange = { redChan = it }, valueRange = 0f..255f)
                                Text("Green ${greenChan.toInt()}", style = MaterialTheme.typography.labelSmall)
                                Slider(value = greenChan, onValueChange = { greenChan = it }, valueRange = 0f..255f)
                                Text("Blue ${blueChan.toInt()}", style = MaterialTheme.typography.labelSmall)
                                Slider(value = blueChan, onValueChange = { blueChan = it }, valueRange = 0f..255f)
                                val customHex = String.format(Locale.US, "#%02X%02X%02X", redChan.toInt(), greenChan.toInt(), blueChan.toInt())
                                OutlinedButton(
                                    onClick = { onUpdateLedStudio(customHex, "Custom", ledBrightnessSlider.toInt()) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Apply $customHex to Hub LEDs")
                                }
                            }
                        }

                        // Status Presets: Idle, Listening, Thinking, Muted
                        Text("Status Presets", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LedStatusPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = hub.ledPreset == preset.label,
                                    onClick = { onApplyLedPreset(preset) },
                                    label = { Text(preset.label) },
                                    modifier = Modifier.testTag("led_preset_${preset.label.lowercase()}")
                                )
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Brightness", style = MaterialTheme.typography.labelLarge)
                                Text("${ledBrightnessSlider.toInt()}%", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                            Slider(
                                value = ledBrightnessSlider,
                                onValueChange = { ledBrightnessSlider = it },
                                onValueChangeFinished = {
                                    onUpdateLedStudio(hub.ledColorHex, hub.ledPreset, ledBrightnessSlider.toInt())
                                },
                                valueRange = 0f..100f,
                                modifier = Modifier.testTag("led_brightness_slider")
                            )
                        }
                    }
                }
            }

            // Compute & Automation Rules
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
                        Text("Compute & Automation Rules", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Compute Accelerator", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("CPU", "CUDA").forEach { accel ->
                                    FilterChip(
                                        selected = hub.computeAccelerator == accel,
                                        onClick = { onSetComputeAccelerator(accel) },
                                        label = { Text(accel) },
                                        modifier = Modifier.testTag("compute_accel_$accel")
                                    )
                                }
                            }
                        }

                        // Memory / VRAM Gauge
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Memory / VRAM Gauge", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "RAM ${String.format(Locale.US, "%.1f", hub.ramUsedGb)} / 8.0 GB • VRAM ${String.format(Locale.US, "%.1f", hub.vramUsedGb)} GB",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (hub.ramUsedGb / 8.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto AQI Rules", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Automatically ramps Air Purifier fan speed when indoor AQI rises",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = hub.autoAqiRules,
                                onCheckedChange = onToggleAutoAqiRules,
                                modifier = Modifier.testTag("auto_aqi_rules_switch")
                            )
                        }
                    }
                }
            }

            // Per-Gadget Hardware Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Per-Gadget Hardware Cards", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Raspberry Pi 8 GB + Hub ESP32-S3, Smart Bin ESP32 & Air Purifier ESP32",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(devices, key = { it.id }) { device ->
                GadgetControlMatrixCard(
                    device = device,
                    onToggleActivate = { onToggleGadgetActivated(device) },
                    onVolumeStep = { delta -> onStepGadgetVolume(device, delta) },
                    onReset = { onResetGadget(device) },
                    onPowerOff = { onPowerOffGadget(device) },
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
