package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AlarmEntry
import com.example.data.model.HubConfig
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.UiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceAudioMediaScreen(
    hubState: UiState<HubConfig>,
    alarmsState: UiState<List<AlarmEntry>>,
    onSetMicDevice: (String) -> Unit,
    onToggleMicActive: () -> Unit,
    onSetMicGain: (Int) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onUpdateVoicePreferences: (
        wakeWordPhrase: String?,
        wakeWordSensitivity: Int?,
        voiceLanguage: String?,
        voiceSpeechRate: Double?,
        voicePitch: Double?,
        voiceAutoSpeak: Boolean?,
        voiceContinuousMode: Boolean?,
        voiceResponseStyle: String?,
    ) -> Unit,
    onPushToTalkTranscript: (String) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onStepMasterVolume: (Int) -> Unit,
    onSetMasterVolume: (Int) -> Unit,
    onSetMusicFolderLabel: (String) -> Unit,
    onSendMediaTransport: (String) -> Unit,
    onAddAlarm: (String, String) -> Unit,
    onToggleAlarmEnabled: (AlarmEntry) -> Unit,
    onDeleteAlarms: (List<AlarmEntry>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val nexaColors = LocalNexaColors.current
    val hub = (hubState as? UiState.Success)?.data ?: HubConfig()
    val alarms = (alarmsState as? UiState.Success)?.data ?: emptyList()

    var deviceDropdownExpanded by remember { mutableStateOf(false) }
    var micGainSlider by remember(hub.micGain) { mutableFloatStateOf(hub.micGain.toFloat()) }
    var masterVolSlider by remember(hub.speakerVolume) { mutableFloatStateOf(hub.speakerVolume.toFloat()) }
    var customWakeWord by remember(hub.wakeWordPhrase) { mutableStateOf(hub.wakeWordPhrase) }
    var wakeSensSlider by remember(hub.wakeWordSensitivity) { mutableFloatStateOf(hub.wakeWordSensitivity.toFloat()) }
    var speechRateSlider by remember(hub.voiceSpeechRate) { mutableFloatStateOf(hub.voiceSpeechRate.toFloat()) }
    var pitchSlider by remember(hub.voicePitch) { mutableFloatStateOf(hub.voicePitch.toFloat()) }
    var selectedTimeHm by remember { mutableStateOf("07:30") }
    var alarmLabel by remember { mutableStateOf("Morning Briefing") }
    var showTimePicker by remember { mutableStateOf(false) }
    var selectedAlarmIds by remember { mutableStateOf(setOf<String>()) }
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

    LaunchedEffect(ttsReady, hub.voiceLanguage, speechRateSlider, pitchSlider) {
        if (ttsReady) {
            runCatching {
                tts.language = Locale.forLanguageTag(hub.voiceLanguage)
                tts.setSpeechRate(speechRateSlider.coerceIn(0.5f, 2.0f))
                tts.setPitch(pitchSlider.coerceIn(0.5f, 2.0f))
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { tts.shutdown() }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                onPushToTalkTranscript(spoken)
            }
        }
    }

    val musicFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val folderName = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null } ?: uri.toString()
            onSetMusicFolderLabel(folderName)
        }
    }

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
                    Text("Voice, Audio & Media", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Hub microphone array, intercom speaker, local playback & alarms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Microphone Controls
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
                        Text("Microphone Controls", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = deviceDropdownExpanded,
                                onExpandedChange = { deviceDropdownExpanded = !deviceDropdownExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = hub.micInputDevice,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Input Device") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = deviceDropdownExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = deviceDropdownExpanded,
                                    onDismissRequest = { deviceDropdownExpanded = false }
                                ) {
                                    listOf(
                                        "USB Array Mic",
                                        "Hub ESP32-S3 PDM Mic",
                                        "Phone Intercom Mic"
                                    ).forEach { dev ->
                                        DropdownMenuItem(
                                            text = { Text(dev) },
                                            onClick = {
                                                onSetMicDevice(dev)
                                                deviceDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onToggleMicActive,
                                colors = if (hub.micActive) {
                                    ButtonDefaults.buttonColors(containerColor = nexaColors.critical)
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("start_stop_mic_btn")
                            ) {
                                Icon(
                                    if (hub.micActive) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (hub.micActive) "Stop Mic" else "Start Mic")
                            }
                        }

                        // Input Level slider & meter
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Input Level / Gain", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${micGainSlider.toInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (hub.micActive) (micGainSlider / 100f).coerceIn(0f, 1f) else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Slider(
                                value = micGainSlider,
                                onValueChange = { micGainSlider = it },
                                onValueChangeFinished = { onSetMicGain(micGainSlider.toInt()) },
                                valueRange = 0f..100f,
                                modifier = Modifier.testTag("mic_level_slider")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, hub.voiceLanguage)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say \"${hub.wakeWordPhrase}\" or speak to Nexa")
                                    }
                                    runCatching { speechLauncher.launch(intent) }
                                },
                                modifier = Modifier.height(48.dp).testTag("push_to_talk_btn")
                            ) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Push to Talk")
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Wake Word", style = MaterialTheme.typography.labelLarge)
                                Switch(
                                    checked = hub.wakeWordEnabled,
                                    onCheckedChange = onToggleWakeWord,
                                    modifier = Modifier.testTag("wake_word_switch")
                                )
                            }
                        }
                    }
                }
            }

            // Voice Assistant Preferences & Customizable Wake Word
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
                                Text("Voice Assistant Preferences", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Active Wake Word: \"${hub.wakeWordPhrase}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    if (ttsReady) {
                                        tts.speak(
                                            "${hub.wakeWordPhrase} ready. ${hub.voiceResponseStyle} voice assistant active.",
                                            TextToSpeech.QUEUE_FLUSH,
                                            null,
                                            "nexa_voice_test"
                                        )
                                    }
                                },
                                modifier = Modifier.height(48.dp).testTag("test_voice_prefs_btn")
                            ) {
                                Text("Test Voice")
                            }
                        }

                        Text("Wake Word Presets (Tap or Customize)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("NEXA", "Hey NEXA").forEach { preset ->
                                FilterChip(
                                    selected = hub.wakeWordPhrase.equals(preset, ignoreCase = true),
                                    onClick = {
                                        customWakeWord = preset
                                        onUpdateVoicePreferences(preset, null, null, null, null, null, null, null)
                                    },
                                    label = { Text(preset) },
                                    modifier = Modifier.testTag("wake_preset_${preset.lowercase().replace(" ", "_")}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customWakeWord,
                                onValueChange = { customWakeWord = it },
                                label = { Text("Custom Wake Word") },
                                placeholder = { Text("e.g. Hey NEXA") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("custom_wake_word_input")
                            )
                            Button(
                                onClick = {
                                    if (customWakeWord.isNotBlank()) {
                                        onUpdateVoicePreferences(customWakeWord, null, null, null, null, null, null, null)
                                    }
                                },
                                enabled = customWakeWord.isNotBlank(),
                                modifier = Modifier.height(54.dp).testTag("save_wake_word_btn")
                            ) {
                                Text("Set")
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Wake Word Sensitivity", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${wakeSensSlider.toInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                            }
                            Slider(
                                value = wakeSensSlider,
                                onValueChange = { wakeSensSlider = it },
                                onValueChangeFinished = {
                                    onUpdateVoicePreferences(null, wakeSensSlider.toInt(), null, null, null, null, null, null)
                                },
                                valueRange = 0f..100f,
                                modifier = Modifier.testTag("wake_word_sensitivity_slider")
                            )
                        }

                        Text("Assistant Language", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("en-US" to "English (US)", "en-IN" to "English (IN)", "en-GB" to "English (UK)").forEach { (code, label) ->
                                FilterChip(
                                    selected = hub.voiceLanguage == code,
                                    onClick = { onUpdateVoicePreferences(null, null, code, null, null, null, null, null) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Response Style", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Concise", "Balanced", "Detailed").forEach { style ->
                                FilterChip(
                                    selected = hub.voiceResponseStyle == style,
                                    onClick = { onUpdateVoicePreferences(null, null, null, null, null, null, null, style) },
                                    label = { Text(style) }
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Speech Rate", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${String.format(Locale.US, "%.1f", speechRateSlider)}x",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                            }
                            Slider(
                                value = speechRateSlider,
                                onValueChange = { speechRateSlider = it },
                                onValueChangeFinished = {
                                    onUpdateVoicePreferences(null, null, null, speechRateSlider.toDouble(), null, null, null, null)
                                },
                                valueRange = 0.5f..2.0f
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Voice Pitch", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${String.format(Locale.US, "%.1f", pitchSlider)}x",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                                )
                            }
                            Slider(
                                value = pitchSlider,
                                onValueChange = { pitchSlider = it },
                                onValueChangeFinished = {
                                    onUpdateVoicePreferences(null, null, null, null, pitchSlider.toDouble(), null, null, null)
                                },
                                valueRange = 0.5f..2.0f
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Speak AI Replies", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = hub.voiceAutoSpeak,
                                onCheckedChange = {
                                    onUpdateVoicePreferences(null, null, null, null, null, it, null, null)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Continuous Conversation", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = hub.voiceContinuousMode,
                                onCheckedChange = {
                                    onUpdateVoicePreferences(null, null, null, null, null, null, it, null)
                                }
                            )
                        }
                    }
                }
            }

            // Speaker & Volume Controls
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
                            Text("Speaker & Volume Controls", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (hub.speakerMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Speaker Mute",
                                    tint = if (hub.speakerMuted) nexaColors.critical else MaterialTheme.colorScheme.primary
                                )
                                Text(if (hub.speakerMuted) "Muted" else "Unmuted", style = MaterialTheme.typography.labelLarge)
                                Switch(
                                    checked = hub.speakerMuted,
                                    onCheckedChange = { onToggleSpeakerMute() },
                                    modifier = Modifier.testTag("speaker_mute_switch")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { onStepMasterVolume(-10) },
                                modifier = Modifier.height(48.dp).testTag("master_vol_down_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Vol -")
                            }
                            Text(
                                text = "Master Volume ${masterVolSlider.toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = { onStepMasterVolume(10) },
                                modifier = Modifier.height(48.dp).testTag("master_vol_up_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Vol +")
                            }
                        }

                        Slider(
                            value = masterVolSlider,
                            onValueChange = { masterVolSlider = it },
                            onValueChangeFinished = { onSetMasterVolume(masterVolSlider.toInt()) },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("master_vol_slider")
                        )
                    }
                }
            }

            // Local Media & Alarms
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
                        Text("Local Media", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { musicFolderLauncher.launch(null) },
                                modifier = Modifier.height(48.dp).testTag("choose_music_folder_btn")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Music Folder")
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = hub.musicFolderLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onSendMediaTransport("PREVIOUS") },
                                modifier = Modifier.height(48.dp).testTag("media_prev_btn")
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                                Text("Previous")
                            }
                            Button(
                                onClick = { onSendMediaTransport("PLAY") },
                                modifier = Modifier.height(48.dp).testTag("media_play_btn")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play")
                                Text("Play")
                            }
                            FilledTonalButton(
                                onClick = { onSendMediaTransport("PAUSE") },
                                modifier = Modifier.height(48.dp).testTag("media_pause_btn")
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = "Pause")
                                Text("Pause")
                            }
                            FilledTonalButton(
                                onClick = { onSendMediaTransport("NEXT") },
                                modifier = Modifier.height(48.dp).testTag("media_next_btn")
                            ) {
                                Text("Next")
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                            }
                        }
                    }
                }
            }

            // Alarms Card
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
                            Text("Alarms (HH:MM)", style = MaterialTheme.typography.titleMedium)
                            if (selectedAlarmIds.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = {
                                        val toRemove = alarms.filter { it.id in selectedAlarmIds }
                                        onDeleteAlarms(toRemove)
                                        selectedAlarmIds = emptySet()
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = nexaColors.critical.copy(alpha = 0.14f),
                                        contentColor = nexaColors.critical
                                    ),
                                    modifier = Modifier.height(48.dp).testTag("remove_selected_alarms_btn")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove selected (${selectedAlarmIds.size})")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier.height(54.dp).testTag("alarm_time_picker_btn")
                            ) {
                                Icon(Icons.Rounded.AccessAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(selectedTimeHm, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                            OutlinedTextField(
                                value = alarmLabel,
                                onValueChange = { alarmLabel = it },
                                label = { Text("Alarm Label") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onAddAlarm(selectedTimeHm, alarmLabel)
                                },
                                modifier = Modifier.height(54.dp).testTag("add_alarm_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }

                        if (alarms.isEmpty()) {
                            Text(
                                text = "No alarms scheduled. Pick HH:MM and tap Add.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                alarms.forEach { alarm ->
                                    val isChecked = alarm.id in selectedAlarmIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                            .clickable {
                                                selectedAlarmIds = if (isChecked) {
                                                    selectedAlarmIds - alarm.id
                                                } else {
                                                    selectedAlarmIds + alarm.id
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    selectedAlarmIds = if (checked) selectedAlarmIds + alarm.id else selectedAlarmIds - alarm.id
                                                }
                                            )
                                            Column {
                                                Text(
                                                    alarm.timeHm,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                                )
                                                Text(alarm.label, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        Switch(
                                            checked = alarm.enabled,
                                            onCheckedChange = { onToggleAlarmEnabled(alarm) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showTimePicker) {
        val parts = selectedTimeHm.split(":")
        val initH = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val initM = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 30
        val pickerState = rememberTimePickerState(initialHour = initH, initialMinute = initM, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Alarm Time (HH:MM)") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(onClick = {
                    selectedTimeHm = String.format(Locale.US, "%02d:%02d", pickerState.hour, pickerState.minute)
                    showTimePicker = false
                }) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}
