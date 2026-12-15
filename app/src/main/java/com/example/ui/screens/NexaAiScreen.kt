package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AiLogEntry
import com.example.data.model.DeviceType
import com.example.data.model.HubConfig
import com.example.data.model.NexaAiModelProfile
import com.example.data.model.SmartDevice
import com.example.ui.components.NodePowerBatteryBar
import com.example.ui.theme.LocalNexaColors
import com.example.ui.viewmodel.AiTurnState
import com.example.ui.viewmodel.UiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NexaAiScreen(
    hubState: UiState<HubConfig>,
    devicesState: UiState<List<SmartDevice>>,
    aiLogsState: UiState<List<AiLogEntry>>,
    aiTurnState: AiTurnState,
    selectedModelProfile: NexaAiModelProfile,
    allowWebSearch: Boolean,
    lastSpokenReply: String?,
    pendingCameraBitmap: Bitmap?,
    onConsumeCameraBitmap: () -> Unit,
    onSelectModelProfile: (NexaAiModelProfile) -> Unit,
    onToggleWebSearch: (Boolean) -> Unit,
    onToggleVisionModel: (String?) -> Unit,
    onSetVisionModelName: (String) -> Unit,
    onToggleAutoOpenBin: (Boolean) -> Unit,
    onCaptureWasteScan: (Bitmap?, ((String) -> Unit)?) -> Unit,
    onSetWasteLogFolderLabel: (String) -> Unit,
    onToggleGadgetActivated: (SmartDevice) -> Unit,
    onStepGadgetVolume: (SmartDevice, Int) -> Unit,
    onResetGadget: (SmartDevice) -> Unit,
    onPowerOffGadget: (SmartDevice) -> Unit,
    onSendPrompt: (String, Boolean, Bitmap?, ((String) -> Unit)?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val nexaColors = LocalNexaColors.current
    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val wasteBin = devices.firstOrNull { it.deviceType == DeviceType.WASTE_BIN.name }

    var promptText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.forLanguageTag(hub.voiceLanguage)
                ttsReady = true
            }
        }
        instance
    }

    LaunchedEffect(ttsReady, hub.voiceLanguage, hub.voiceSpeechRate, hub.voicePitch) {
        if (ttsReady) {
            runCatching {
                tts.language = Locale.forLanguageTag(hub.voiceLanguage)
                tts.setSpeechRate(hub.voiceSpeechRate.toFloat().coerceIn(0.5f, 2.0f))
                tts.setPitch(hub.voicePitch.toFloat().coerceIn(0.5f, 2.0f))
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { tts.shutdown() }
    }

    LaunchedEffect(pendingCameraBitmap) {
        if (pendingCameraBitmap != null) {
            attachedBitmap = pendingCameraBitmap
            if (promptText.isBlank()) {
                promptText = "Identify waste category (ORGANIC, RECYCLABLE, or HAZARDOUS) and inspect room view."
            }
            onConsumeCameraBitmap()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = runCatching {
                if (Build.VERSION.SDK_INT >= 28) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            }.getOrNull()
            if (bmp != null) attachedBitmap = bmp
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                onSendPrompt(spoken, true, attachedBitmap) { replyText ->
                    if (ttsReady && hub.voiceAutoSpeak) tts.speak(replyText, TextToSpeech.QUEUE_FLUSH, null, "nexa_reply")
                }
                attachedBitmap = null
            }
        }
    }

    val wasteFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val folderName = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null } ?: uri.toString()
            onSetWasteLogFolderLabel(folderName)
        }
    }

    val logs = (aiLogsState as? UiState.Success)?.data ?: emptyList()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("AI Assistant & Waste", style = MaterialTheme.typography.headlineSmall)

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                // Multimodal Model Routing + Controls
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, nexaColors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Model Selector", style = MaterialTheme.typography.titleSmall)
                                OutlinedButton(
                                    onClick = {
                                        val toSpeak = lastSpokenReply ?: logs.lastOrNull()?.reply
                                        if (!toSpeak.isNullOrBlank() && ttsReady) {
                                            tts.speak(toSpeak, TextToSpeech.QUEUE_FLUSH, null, "nexa_repeat")
                                        }
                                    },
                                    enabled = !lastSpokenReply.isNullOrBlank() || logs.isNotEmpty(),
                                    modifier = Modifier.height(48.dp).testTag("repeat_last_reply_btn")
                                ) {
                                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Repeat Last Reply")
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NexaAiModelProfile.entries.forEach { profile ->
                                    FilterChip(
                                        selected = selectedModelProfile == profile,
                                        onClick = { onSelectModelProfile(profile) },
                                        label = { Text(profile.label) },
                                        modifier = Modifier.testTag("model_chip_${profile.id}")
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = allowWebSearch,
                                    onCheckedChange = onToggleWebSearch,
                                    modifier = Modifier.testTag("allow_web_search_checkbox")
                                )
                                Text("Allow Web Search", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Waste Classification & .pt Vision Controls
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, nexaColors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Waste Classification & .pt Vision", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (wasteBin != null) {
                                            "Org ${wasteBin.organicFill}% • Rec ${wasteBin.recyclableFill}% • Haz ${wasteBin.hazardousFill}% • Last: ${wasteBin.lastSortedCategory.ifBlank { "None" }}"
                                        } else "Smart Bin ready",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(".pt CPU detector", "qwen3.5:2b").forEach { modelOpt ->
                                    FilterChip(
                                        selected = hub.visionModelName == modelOpt,
                                        onClick = { onSetVisionModelName(modelOpt) },
                                        label = { Text(modelOpt) }
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onToggleVisionModel(hub.visionModelName) },
                                    colors = if (hub.visionModelRunning) {
                                        ButtonDefaults.buttonColors(containerColor = nexaColors.critical)
                                    } else {
                                        ButtonDefaults.buttonColors()
                                    },
                                    modifier = Modifier.height(48.dp).testTag("start_stop_vision_btn")
                                ) {
                                    Icon(
                                        if (hub.visionModelRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (hub.visionModelRunning) "Stop Vision Model" else "Start Vision Model")
                                }

                                FilledTonalButton(
                                    onClick = {
                                        onCaptureWasteScan(attachedBitmap) { replyText ->
                                            if (ttsReady && hub.voiceAutoSpeak) tts.speak(replyText, TextToSpeech.QUEUE_FLUSH, null, "waste_scan")
                                        }
                                    },
                                    modifier = Modifier.height(48.dp).testTag("capture_waste_scan_btn")
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Capture Frame for Scan")
                                }

                                OutlinedButton(
                                    onClick = { wasteFolderLauncher.launch(null) },
                                    modifier = Modifier.height(48.dp).testTag("open_waste_log_folder_btn")
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Waste Log Folder")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = hub.autoOpenBinOnDetect,
                                        onCheckedChange = onToggleAutoOpenBin,
                                        modifier = Modifier.testTag("auto_open_bin_checkbox")
                                    )
                                    Text("Auto-Open Bin on Detection", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = hub.wasteLogFolderLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Smart Bin Node Controls (Universal Bar)
                item {
                    NodePowerBatteryBar(
                        title = "Smart Bin Node (${wasteBin?.name ?: "Smart Bin ESP32"})",
                        device = wasteBin,
                        onToggleActivate = onToggleGadgetActivated,
                        onVolumeStep = onStepGadgetVolume,
                        onReset = onResetGadget,
                        onPowerOff = onPowerOffGadget,
                    )
                }

                // Chat & Command Log Window
                item {
                    Text("Chat & Command Log", style = MaterialTheme.typography.titleMedium)
                }

                if (logs.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Ask Nexa AI to route commands, check sensors, or scan waste items.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.widthIn(max = 520.dp)
                                ) {
                                    Text(
                                        text = entry.prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, nexaColors.hairline),
                                    modifier = Modifier.widthIn(max = 560.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(entry.reply, style = MaterialTheme.typography.bodyMedium)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (entry.actionSummary.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = nexaColors.healthy.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = entry.actionSummary,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = nexaColors.healthy,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            } else {
                                                Spacer(Modifier.width(1.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (ttsReady) tts.speak(entry.reply, TextToSpeech.QUEUE_FLUSH, null, entry.id)
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak reply")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (aiTurnState is AiTurnState.Thinking) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Nexa AI (${selectedModelProfile.label}) processing...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else if (aiTurnState is AiTurnState.Error) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = nexaColors.critical.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiTurnState.message,
                                color = nexaColors.critical,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            if (attachedBitmap != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = attachedBitmap!!.asImageBitmap(),
                        contentDescription = "Attached scan image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Text("Frame ready for classification", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { attachedBitmap = null }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove photo")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.size(48.dp).testTag("ai_pick_photo_btn")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = "Attach waste or room photo")
                }

                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, hub.voiceLanguage)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to ${hub.wakeWordPhrase}")
                        }
                        runCatching { speechLauncher.launch(intent) }
                    },
                    modifier = Modifier.size(48.dp).testTag("ai_voice_btn")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Voice Input")
                }

                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("Ask Nexa AI or send command...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )

                Button(
                    onClick = {
                        val p = promptText.trim()
                        val img = attachedBitmap
                        if (p.isNotBlank()) {
                            promptText = ""
                            attachedBitmap = null
                            onSendPrompt(p, false, img) { replyText ->
                                if (ttsReady && hub.voiceAutoSpeak) tts.speak(replyText, TextToSpeech.QUEUE_FLUSH, null, "nexa_cmd_tts")
                            }
                        }
                    },
                    enabled = promptText.isNotBlank() && aiTurnState !is AiTurnState.Thinking,
                    modifier = Modifier.height(52.dp).testTag("ai_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }
}
