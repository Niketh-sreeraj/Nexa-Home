package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.NexaAiCommandResult
import com.example.data.ai.NexaAiService
import com.example.data.firebase.NexaDataSource
import com.example.data.model.AiLogEntry
import com.example.data.model.AlarmEntry
import com.example.data.model.AnomalyCategory
import com.example.data.model.AnomalyEvent
import com.example.data.model.AnomalySeverity
import com.example.data.model.BleScanNode
import com.example.data.model.DeviceType
import com.example.data.model.DiscoveredWifiDevice
import com.example.data.model.EngineHealth
import com.example.data.model.EnvSample
import com.example.data.model.HomeScene
import com.example.data.model.HubConfig
import com.example.data.model.LedStatusPreset
import com.example.data.model.NexaAiModelProfile
import com.example.data.model.ScreenMode
import com.example.data.model.SentryMode
import com.example.data.model.SerialLine
import com.example.data.model.SmartDevice
import com.example.data.model.TrafficPacket
import com.example.data.network.LocalWifiInfo
import com.example.data.network.PiHealthStatus
import com.example.data.network.PiHubApiClient
import com.example.data.network.WifiDiscoveryScanner
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTurnState {
    data object Idle : AiTurnState
    data object Thinking : AiTurnState
    data class Success(val reply: String, val actionSummary: String) : AiTurnState
    data class Error(val message: String) : AiTurnState
}

data class PiLinkState(
    val checking: Boolean = false,
    val reachable: Boolean = false,
    val latencyMs: Long = 0L,
    val espNodesCount: Int = 0,
    val statusMessage: String = "Cloud Sync Active • Configure Pi / MQTT Host to connect hardware",
    val lastSnapshotBitmap: Bitmap? = null,
    val ollamaReachable: Boolean = false,
    val ollamaModels: List<String> = emptyList(),
    val mqttConnected: Boolean = false,
    val localServerRunning: Boolean = false,
)

class NexaHomeViewModel(
    private val repository: NexaDataSource,
    private val currentUserId: String,
) : ViewModel() {

    private val aiService = NexaAiService()
    private val wifiScanner = WifiDiscoveryScanner()
    private val _trafficLog = MutableStateFlow<List<TrafficPacket>>(emptyList())
    val trafficLog: StateFlow<List<TrafficPacket>> = _trafficLog.asStateFlow()

    private val piClient = PiHubApiClient { packet ->
        val updated = (_trafficLog.value + packet).takeLast(60)
        _trafficLog.value = updated
    }

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    val hubConfigState: StateFlow<UiState<HubConfig>> = repository.observeHubConfig(currentUserId)
        .map<HubConfig?, UiState<HubConfig>> { cfg ->
            UiState.Success(cfg ?: HubConfig(userId = currentUserId))
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing hubConfig", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync Hub config"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val devicesState: StateFlow<UiState<List<SmartDevice>>> = repository.observeDevices(currentUserId)
        .map<List<SmartDevice>, UiState<List<SmartDevice>>> { devices ->
            recordEnvSample(devices)
            UiState.Success(devices)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing devices", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load ESP32 devices"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val alarmsState: StateFlow<UiState<List<AlarmEntry>>> = repository.observeAlarms(currentUserId)
        .map<List<AlarmEntry>, UiState<List<AlarmEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing alarms", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load alarms"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val anomaliesState: StateFlow<UiState<List<AnomalyEvent>>> = repository.observeAnomalies(currentUserId)
        .map<List<AnomalyEvent>, UiState<List<AnomalyEvent>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing anomalies", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load alerts"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val aiLogsState: StateFlow<UiState<List<AiLogEntry>>> = repository.observeAiLogs(currentUserId)
        .map<List<AiLogEntry>, UiState<List<AiLogEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing aiLogs", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load AI logs"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _piLinkState = MutableStateFlow(PiLinkState())
    val piLinkState: StateFlow<PiLinkState> = _piLinkState.asStateFlow()

    private val _aiTurnState = MutableStateFlow<AiTurnState>(AiTurnState.Idle)
    val aiTurnState: StateFlow<AiTurnState> = _aiTurnState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _analyzingAnomalyId = MutableStateFlow<String?>(null)
    val analyzingAnomalyId: StateFlow<String?> = _analyzingAnomalyId.asStateFlow()

    private val _envHistory = MutableStateFlow<List<EnvSample>>(emptyList())
    val envHistory: StateFlow<List<EnvSample>> = _envHistory.asStateFlow()

    private val _serialLog = MutableStateFlow<List<SerialLine>>(
        listOf(
            SerialLine("--:--:--", "/dev/ttyUSB0", "Pi 8 GB + Hub ESP32-S3 link ready • awaiting telemetry")
        )
    )
    val serialLog: StateFlow<List<SerialLine>> = _serialLog.asStateFlow()

    private val _bleNodes = MutableStateFlow<List<BleScanNode>>(emptyList())
    val bleNodes: StateFlow<List<BleScanNode>> = _bleNodes.asStateFlow()

    private val _discoveredWifiDevices = MutableStateFlow<List<DiscoveredWifiDevice>>(emptyList())
    val discoveredWifiDevices: StateFlow<List<DiscoveredWifiDevice>> = _discoveredWifiDevices.asStateFlow()

    private val _isScanningWifi = MutableStateFlow(false)
    val isScanningWifi: StateFlow<Boolean> = _isScanningWifi.asStateFlow()

    private val _wifiSubnetInfo = MutableStateFlow("Tap Auto-Detect to scan your local Wi-Fi for Nexa hardware")
    val wifiSubnetInfo: StateFlow<String> = _wifiSubnetInfo.asStateFlow()

    private val _localWifiInfo = MutableStateFlow(
        LocalWifiInfo(
            connected = false,
            localIp = null,
            subnetPrefix = null,
            summary = "Checking local Wi-Fi status..."
        )
    )
    val localWifiInfo: StateFlow<LocalWifiInfo> = _localWifiInfo.asStateFlow()

    private val _engineStatuses = MutableStateFlow<List<EngineHealth>>(
        listOf(
            EngineHealth(".pt Vision Detector", "YOLOv8 / CPU", false, "Stopped • ready for waste scan"),
            EngineHealth("Whisper STT", "Voice Input", true, "Standby on USB Array Mic"),
            EngineHealth("Piper TTS", "Local Speaker", true, "Ready at 16kHz"),
            EngineHealth("Ollama LLM", "qwen2.5:3b", false, "Not checked yet"),
        )
    )
    val engineStatuses: StateFlow<List<EngineHealth>> = _engineStatuses.asStateFlow()

    private val _selectedAiProfile = MutableStateFlow(NexaAiModelProfile.HUB_ANSWER)
    val selectedAiProfile: StateFlow<NexaAiModelProfile> = _selectedAiProfile.asStateFlow()

    private val _allowWebSearch = MutableStateFlow(false)
    val allowWebSearch: StateFlow<Boolean> = _allowWebSearch.asStateFlow()

    private val _lastSpokenReply = MutableStateFlow<String?>(null)
    val lastSpokenReply: StateFlow<String?> = _lastSpokenReply.asStateFlow()

    private var pollingJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureHouseholdInitialized(currentUserId)
                .onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to initialize household"
                }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    private fun currentHub(): HubConfig =
        (hubConfigState.value as? UiState.Success)?.data ?: HubConfig(userId = currentUserId)

    private fun currentDevices(): List<SmartDevice> =
        (devicesState.value as? UiState.Success)?.data ?: emptyList()

    private fun currentAnomalies(): List<AnomalyEvent> =
        (anomaliesState.value as? UiState.Success)?.data ?: emptyList()

    private fun recordEnvSample(devices: List<SmartDevice>) {
        val purifier = devices.firstOrNull { it.deviceType == DeviceType.AIR_PURIFIER.name }
        val hubNode = devices.firstOrNull { it.deviceType == DeviceType.PI_ESP32_HUB.name }
        val temp = ((purifier?.temperatureC ?: hubNode?.temperatureC ?: 23.0)).toFloat()
        val hum = ((purifier?.humidityPct ?: hubNode?.humidityPct ?: 46)).toFloat()
        val aqi = ((purifier?.aqi ?: hubNode?.aqi ?: 28)).toFloat()
        val sample = EnvSample(timeFmt.format(Date()), temp, hum, aqi)
        val current = _envHistory.value
        val last = current.lastOrNull()
        if (last == null || last.tempC != sample.tempC || last.humidityPct != sample.humidityPct || last.aqi != sample.aqi || current.size < 2) {
            _envHistory.value = (current + sample).takeLast(15)
        }
    }

    // --- Quick Controls (Workspace 1) ---

    fun toggleLights() {
        val hub = currentHub()
        val next = !hub.lightsOn
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("lightsOn" to next))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendDeviceCommand(hub.piBaseUrl, hub.hubAuthToken, "nexa_pi_esp32_hub", mapOf("lights_on" to next))
            }
        }
    }

    fun setFanLevel(level: Int) {
        val clamped = level.coerceIn(0, 3)
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("fanLevel" to clamped))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendDeviceCommand(hub.piBaseUrl, hub.hubAuthToken, "nexa_pi_esp32_hub", mapOf("fan_level" to clamped))
            }
        }
    }

    fun togglePurifierPower() {
        val purifier = currentDevices().firstOrNull { it.deviceType == DeviceType.AIR_PURIFIER.name } ?: return
        val nextPower = !purifier.powerOn
        val nextFan = if (nextPower && purifier.fanSpeed == 0) 40 else if (!nextPower) 0 else purifier.fanSpeed
        updateDevice(purifier.id, mapOf("powerOn" to nextPower, "fanSpeed" to nextFan))
    }

    fun toggleSmartBinLid() {
        val bin = currentDevices().firstOrNull { it.deviceType == DeviceType.WASTE_BIN.name } ?: return
        updateDevice(bin.id, mapOf("lidOpen" to !bin.lidOpen))
    }

    // --- Universal All-Gadget Control Matrix (Applied to Every Node) ---

    fun toggleGadgetActivated(device: SmartDevice) {
        val next = !device.activated
        updateDevice(device.id, mapOf("activated" to next, "powerOn" to next))
        _bannerMessage.value = "${device.name} ${if (next) "activated" else "deactivated"}"
    }

    fun stepGadgetVolume(device: SmartDevice, delta: Int) {
        if (!device.supportsAudio) return
        val nextVol = (device.volumeLevel + delta).coerceIn(0, 100)
        updateDevice(device.id, mapOf("volumeLevel" to nextVol))
    }

    fun resetGadget(device: SmartDevice) {
        val hub = currentHub()
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>(
                "activated" to true,
                "powerOn" to true,
                "odorAlert" to false,
            )
            if (device.deviceType == DeviceType.WASTE_BIN.name) {
                updates["lidOpen"] = false
                updates["lastSortedCategory"] = "Reset Ready"
            }
            if (device.deviceType == DeviceType.AIR_PURIFIER.name) {
                updates["mode"] = "AUTO_AI"
                updates["fanSpeed"] = 35
            }
            repository.updateDeviceFields(currentUserId, device.id, updates)
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendDeviceCommand(hub.piBaseUrl, hub.hubAuthToken, device.id, mapOf("action" to "RESET"))
            }
            _bannerMessage.value = "Soft reset sent to ${device.name}"
        }
    }

    fun powerOffGadget(device: SmartDevice) {
        val hub = currentHub()
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>(
                "powerOn" to false,
                "activated" to false,
                "fanSpeed" to 0,
                "lidOpen" to false,
            )
            repository.updateDeviceFields(currentUserId, device.id, updates)
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendDeviceCommand(hub.piBaseUrl, hub.hubAuthToken, device.id, mapOf("action" to "POWER_OFF"))
            }
            _bannerMessage.value = "${device.name} powered off safely"
        }
    }

    // --- Vision & Robotics (Workspace 2) ---

    fun setCameraSource(source: String) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("cameraSource" to source))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendCameraStreamControl(
                    hub.piBaseUrl, hub.hubAuthToken, hub.cameraActive, source,
                    hub.servoMode, hub.faceFollow, hub.handGestures, hub.invertPan, hub.invertTilt
                )
            }
        }
    }

    fun toggleCameraActive() {
        val hub = currentHub()
        val next = !hub.cameraActive
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("cameraActive" to next))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendCameraStreamControl(
                    hub.piBaseUrl, hub.hubAuthToken, next, hub.cameraSource,
                    hub.servoMode, hub.faceFollow, hub.handGestures, hub.invertPan, hub.invertTilt
                )
            }
        }
    }

    fun setServoMode(servoMode: String) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("servoMode" to servoMode))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendCameraStreamControl(
                    hub.piBaseUrl, hub.hubAuthToken, hub.cameraActive, hub.cameraSource,
                    servoMode, hub.faceFollow, hub.handGestures, hub.invertPan, hub.invertTilt
                )
            }
        }
    }

    fun toggleVisionFlag(field: String, value: Boolean) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf(field to value))
            val updated = currentHub()
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendCameraStreamControl(
                    hub.piBaseUrl, hub.hubAuthToken, updated.cameraActive, updated.cameraSource,
                    updated.servoMode,
                    if (field == "faceFollow") value else updated.faceFollow,
                    if (field == "handGestures") value else updated.handGestures,
                    if (field == "invertPan") value else updated.invertPan,
                    if (field == "invertTilt") value else updated.invertTilt,
                )
            }
        }
    }

    fun moveCamera(pan: Int, tilt: Int, autoTrackWifi: Boolean) {
        val hub = currentHub()
        val clampedPan = pan.coerceIn(0, 180)
        val clampedTilt = tilt.coerceIn(0, 180)
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "cameraPan" to clampedPan,
                    "cameraTilt" to clampedTilt,
                    "autoTrackWifi" to autoTrackWifi,
                )
            )
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                val txPan = if (hub.invertPan) 180 - clampedPan else clampedPan
                val txTilt = if (hub.invertTilt) 180 - clampedTilt else clampedTilt
                piClient.moveCamera(hub.piBaseUrl, hub.hubAuthToken, txPan, txTilt, autoTrackWifi, hub.servoMode)
            }
        }
    }

    fun centerCamera() {
        moveCamera(90, 90, currentHub().autoTrackWifi)
        _bannerMessage.value = "Camera centered to (90°, 90°)"
    }

    fun sendMotorDrive(direction: String) {
        val hub = currentHub()
        viewModelScope.launch {
            appendSerial("/dev/ttyUSB0", "PI_HUB_DRIVE -> $direction")
            if (direction != "STOP") {
                val step = 12
                val deltaPan = when (direction) {
                    "LEFT" -> -step
                    "RIGHT" -> step
                    else -> 0
                }
                val deltaTilt = when (direction) {
                    "UP" -> step
                    "DOWN" -> -step
                    else -> 0
                }
                val nextPan = (hub.cameraPan + (if (hub.invertPan) -deltaPan else deltaPan)).coerceIn(0, 180)
                val nextTilt = (hub.cameraTilt + (if (hub.invertTilt) -deltaTilt else deltaTilt)).coerceIn(0, 180)
                repository.updateHubFields(currentUserId, mapOf("cameraPan" to nextPan, "cameraTilt" to nextTilt))
            } else {
                _bannerMessage.value = "Emergency STOP sent to Pi + ESP32-S3 drive"
            }
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendMotorDrive(hub.piBaseUrl, hub.hubAuthToken, direction)
            }
        }
    }

    fun updateWifiRadarTarget(azimuthDeg: Int, distanceM: Double, detected: Boolean) {
        val hub = currentHub()
        val clampedAngle = azimuthDeg.coerceIn(0, 359)
        val clampedDist = distanceM.coerceIn(0.0, 30.0)
        val servoPan = azimuthToServo180(clampedAngle)
        val autoAimPan = if (hub.autoTrackWifi && detected) servoPan else hub.cameraPan

        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "wifiMotionDetected" to detected,
                    "wifiMotionAngle" to clampedAngle,
                    "wifiMotionDistanceM" to clampedDist,
                    "cameraPan" to autoAimPan,
                )
            )
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable && hub.autoTrackWifi && detected) {
                piClient.moveCamera(hub.piBaseUrl, hub.hubAuthToken, autoAimPan, hub.cameraTilt, true, hub.servoMode)
            }
            if (detected && hub.sentryMode == SentryMode.AWAY.name) {
                repository.logAnomaly(
                    userId = currentUserId,
                    title = "Wi-Fi Motion Detected at $clampedAngle°",
                    description = "Movement sensed ${String.format(Locale.US, "%.1f", clampedDist)}m from Nexa Hub while Away Armed.",
                    category = AnomalyCategory.WIFI_INTRUSION,
                    severity = AnomalySeverity.HIGH,
                    sourceDevice = "Hub ESP32-S3 Wi-Fi Radar",
                    azimuthDeg = clampedAngle,
                    aiSummary = "Pending Nexa AI review.",
                    actionTaken = "Camera steered to ${autoAimPan}°"
                )
            }
        }
    }

    // --- Voice, Audio & Media (Workspace 3) ---

    fun setMicInputDevice(deviceName: String) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("micInputDevice" to deviceName))
            pushAudioCommand(hub.copy(micInputDevice = deviceName), "MIC_DEVICE")
        }
    }

    fun toggleMicActive() {
        val hub = currentHub()
        val next = !hub.micActive
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("micActive" to next, "micMuted" to !next))
            pushAudioCommand(hub.copy(micActive = next, micMuted = !next), if (next) "MIC_START" else "MIC_STOP")
        }
    }

    fun setMicGain(gain: Int) {
        val clean = gain.coerceIn(0, 100)
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("micGain" to clean))
            pushAudioCommand(hub.copy(micGain = clean), "MIC_GAIN")
        }
    }

    fun toggleWakeWord(enabled: Boolean) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("wakeWordEnabled" to enabled))
            pushAudioCommand(hub.copy(wakeWordEnabled = enabled), "WAKE_WORD")
        }
    }

    fun toggleSpeakerMute() {
        val hub = currentHub()
        val next = !hub.speakerMuted
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("speakerMuted" to next))
            pushAudioCommand(hub.copy(speakerMuted = next), "SPEAKER_MUTE")
        }
    }

    fun setMasterVolume(volume: Int) {
        val clean = volume.coerceIn(0, 100)
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("speakerVolume" to clean))
            pushAudioCommand(hub.copy(speakerVolume = clean), "VOLUME")
        }
    }

    private suspend fun pushAudioCommand(hub: HubConfig, action: String, ttsText: String? = null) {
        if (hub.piBaseUrl.isBlank() || !_piLinkState.value.reachable) return
        piClient.sendAudioCommand(
            baseUrl = hub.piBaseUrl,
            authToken = hub.hubAuthToken,
            action = action,
            ttsText = ttsText,
            volume = hub.speakerVolume,
            micMuted = hub.micMuted,
            speakerMuted = hub.speakerMuted,
            micActive = hub.micActive,
            micGain = hub.micGain,
            micDevice = hub.micInputDevice,
            wakeWordEnabled = hub.wakeWordEnabled,
            wakeWordPhrase = hub.wakeWordPhrase,
            wakeWordSensitivity = hub.wakeWordSensitivity,
            voiceLanguage = hub.voiceLanguage,
            voiceSpeechRate = hub.voiceSpeechRate,
            voicePitch = hub.voicePitch,
            voiceAutoSpeak = hub.voiceAutoSpeak,
            voiceContinuousMode = hub.voiceContinuousMode,
            voiceResponseStyle = hub.voiceResponseStyle,
        )
    }

    fun stepMasterVolume(delta: Int) {
        setMasterVolume(currentHub().speakerVolume + delta)
    }

    fun updateVoicePreferences(
        wakeWordPhrase: String? = null,
        wakeWordSensitivity: Int? = null,
        voiceLanguage: String? = null,
        voiceSpeechRate: Double? = null,
        voicePitch: Double? = null,
        voiceAutoSpeak: Boolean? = null,
        voiceContinuousMode: Boolean? = null,
        voiceResponseStyle: String? = null,
    ) {
        val hub = currentHub()
        val nextPhrase = (wakeWordPhrase ?: hub.wakeWordPhrase).trim().take(40).ifBlank { "Hey NEXA" }
        val nextSens = (wakeWordSensitivity ?: hub.wakeWordSensitivity).coerceIn(0, 100)
        val nextLang = (voiceLanguage ?: hub.voiceLanguage).trim().take(16).ifBlank { "en-US" }
        val nextRate = (voiceSpeechRate ?: hub.voiceSpeechRate).coerceIn(0.5, 2.0)
        val nextPitch = (voicePitch ?: hub.voicePitch).coerceIn(0.5, 2.0)
        val nextAutoSpeak = voiceAutoSpeak ?: hub.voiceAutoSpeak
        val nextContinuous = voiceContinuousMode ?: hub.voiceContinuousMode
        val nextStyle = (voiceResponseStyle ?: hub.voiceResponseStyle).trim().take(30).ifBlank { "Balanced" }

        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "wakeWordPhrase" to nextPhrase,
                    "wakeWordSensitivity" to nextSens,
                    "voiceLanguage" to nextLang,
                    "voiceSpeechRate" to nextRate,
                    "voicePitch" to nextPitch,
                    "voiceAutoSpeak" to nextAutoSpeak,
                    "voiceContinuousMode" to nextContinuous,
                    "voiceResponseStyle" to nextStyle,
                )
            )
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendAudioCommand(
                    baseUrl = hub.piBaseUrl,
                    authToken = hub.hubAuthToken,
                    action = "VOICE_PREFS",
                    volume = hub.speakerVolume,
                    micMuted = hub.micMuted,
                    speakerMuted = hub.speakerMuted,
                    micActive = hub.micActive,
                    micGain = hub.micGain,
                    micDevice = hub.micInputDevice,
                    wakeWordEnabled = hub.wakeWordEnabled,
                    wakeWordPhrase = nextPhrase,
                    wakeWordSensitivity = nextSens,
                    voiceLanguage = nextLang,
                    voiceSpeechRate = nextRate,
                    voicePitch = nextPitch,
                    voiceAutoSpeak = nextAutoSpeak,
                    voiceContinuousMode = nextContinuous,
                    voiceResponseStyle = nextStyle,
                )
            }
            if (wakeWordPhrase != null) {
                _bannerMessage.value = "Wake word set to \"$nextPhrase\""
            }
        }
    }

    fun setMusicFolderLabel(label: String) {
        val hub = currentHub()
        val clean = label.trim().take(160).ifBlank { "Selected Music Folder" }
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("musicFolderLabel" to clean))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendMediaCommand(hub.piBaseUrl, hub.hubAuthToken, "SET_FOLDER", clean)
            }
            _bannerMessage.value = "Music folder linked: $clean"
        }
    }

    fun sendMediaTransport(action: String) {
        val hub = currentHub()
        viewModelScope.launch {
            val nextPlaying = when (action) {
                "PLAY" -> true
                "PAUSE" -> false
                else -> hub.mediaPlaying
            }
            repository.updateHubFields(currentUserId, mapOf("mediaPlaying" to nextPlaying))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendMediaCommand(hub.piBaseUrl, hub.hubAuthToken, action)
            }
        }
    }

    fun addAlarm(timeHm: String, label: String) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.addAlarm(currentUserId, timeHm, label)
                .onSuccess { _bannerMessage.value = "Alarm added ($timeHm)" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to add alarm" }
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendAlarmSync(hub.piBaseUrl, hub.hubAuthToken, "ADD", timeHm, label)
            }
        }
    }

    fun toggleAlarmEnabled(alarm: AlarmEntry) {
        viewModelScope.launch {
            repository.updateAlarmEnabled(currentUserId, alarm.id, !alarm.enabled)
        }
    }

    fun deleteAlarm(alarm: AlarmEntry) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.deleteAlarm(currentUserId, alarm.id)
                .onSuccess { _bannerMessage.value = "Removed alarm ${alarm.timeHm}" }
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendAlarmSync(hub.piBaseUrl, hub.hubAuthToken, "DELETE", alarm.timeHm, alarm.label)
            }
        }
    }

    // --- AI Assistant & Waste (Workspace 4) ---

    fun setAiModelProfile(profile: NexaAiModelProfile) {
        _selectedAiProfile.value = profile
    }

    fun setAllowWebSearch(enabled: Boolean) {
        _allowWebSearch.value = enabled
    }

    fun toggleVisionModelRunning(modelName: String? = null) {
        val hub = currentHub()
        val nextRunning = !hub.visionModelRunning
        val activeModel = modelName ?: hub.visionModelName
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf("visionModelRunning" to nextRunning, "visionModelName" to activeModel)
            )
            updateEngineStatus(".pt Vision Detector", nextRunning, if (nextRunning) "Running $activeModel" else "Stopped")
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendVisionModelCommand(hub.piBaseUrl, hub.hubAuthToken, nextRunning, activeModel, hub.autoOpenBinOnDetect)
            }
            _bannerMessage.value = if (nextRunning) "$activeModel started" else "$activeModel stopped"
        }
    }

    fun setVisionModelName(name: String) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("visionModelName" to name))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendVisionModelCommand(hub.piBaseUrl, hub.hubAuthToken, hub.visionModelRunning, name, hub.autoOpenBinOnDetect)
            }
        }
    }

    fun setAutoOpenBinOnDetect(enabled: Boolean) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("autoOpenBinOnDetect" to enabled))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendVisionModelCommand(hub.piBaseUrl, hub.hubAuthToken, hub.visionModelRunning, hub.visionModelName, enabled)
            }
        }
    }

    fun setWasteLogFolderLabel(label: String) {
        val clean = label.trim().take(160).ifBlank { "Waste Logs Folder" }
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("wasteLogFolderLabel" to clean))
            _bannerMessage.value = "Waste log folder linked: $clean"
        }
    }

    fun captureFrameForWasteScan(attachedImage: Bitmap? = null, onSpokenReplyReady: ((String) -> Unit)? = null) {
        val hub = currentHub()
        viewModelScope.launch {
            val frame = attachedImage ?: _piLinkState.value.lastSnapshotBitmap
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendVisionModelCommand(
                    hub.piBaseUrl, hub.hubAuthToken, true, hub.visionModelName, hub.autoOpenBinOnDetect, captureScan = true
                )
            }
            sendToNexaAi(
                prompt = "Classify the waste item in view as ORGANIC, RECYCLABLE, or HAZARDOUS, and open the smart bin lid if autoOpenBinOnDetect=${hub.autoOpenBinOnDetect}.",
                voiceInput = false,
                attachedImage = frame,
                onSpokenReplyReady = onSpokenReplyReady,
            )
        }
    }

    fun sendToNexaAi(
        prompt: String,
        voiceInput: Boolean,
        attachedImage: Bitmap? = null,
        onSpokenReplyReady: ((String) -> Unit)? = null,
    ) {
        val cleanPrompt = prompt.trim().take(500)
        if (cleanPrompt.isBlank()) return

        viewModelScope.launch {
            _aiTurnState.value = AiTurnState.Thinking
            try {
                val hub = currentHub()
                val devices = currentDevices()
                val anomalies = currentAnomalies()
                val result = aiService.processAssistantCommand(
                    userPrompt = cleanPrompt,
                    hubConfig = hub,
                    devices = devices,
                    anomalies = anomalies,
                    modelProfile = _selectedAiProfile.value,
                    allowWebSearch = _allowWebSearch.value,
                    attachedImage = attachedImage,
                )

                val executedSummary = executeAiAction(result, hub, devices)
                val finalSummary = result.actionSummary.ifBlank { executedSummary }
                _lastSpokenReply.value = result.reply
                repository.addAiLog(
                    userId = currentUserId,
                    prompt = cleanPrompt,
                    reply = result.reply,
                    actionSummary = finalSummary,
                    voiceInput = voiceInput,
                )
                _aiTurnState.value = AiTurnState.Success(result.reply, finalSummary)
                onSpokenReplyReady?.invoke(result.reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Nexa AI request failed", e)
                _aiTurnState.value = AiTurnState.Error(
                    e.localizedMessage ?: "Nexa AI request failed. Check network and App Check setup."
                )
            }
        }
    }

    private fun executeAiAction(
        result: NexaAiCommandResult,
        hub: HubConfig,
        devices: List<SmartDevice>,
    ): String {
        return when (result.actionType) {
            "MOVE_CAMERA" -> {
                val pan = (result.cameraPan ?: hub.cameraPan).coerceIn(0, 180)
                val tilt = (result.cameraTilt ?: hub.cameraTilt).coerceIn(0, 180)
                val autoTrack = result.autoTrackWifi ?: hub.autoTrackWifi
                moveCamera(pan, tilt, autoTrack)
                "Camera -> Pan ${pan}°, Tilt ${tilt}°"
            }
            "CONTROL_LIGHTS" -> {
                val next = result.lightsOn ?: !hub.lightsOn
                viewModelScope.launch {
                    repository.updateHubFields(currentUserId, mapOf("lightsOn" to next))
                }
                "Lights -> ${if (next) "ON" else "OFF"}"
            }
            "CONTROL_FAN" -> {
                val level = (result.fanLevel ?: 1).coerceIn(0, 3)
                setFanLevel(level)
                "Fan -> Level $level"
            }
            "CONTROL_PURIFIER" -> {
                val purifier = devices.firstOrNull { it.deviceType == DeviceType.AIR_PURIFIER.name }
                if (purifier != null) {
                    val updates = mutableMapOf<String, Any>()
                    result.purifierPower?.let { updates["powerOn"] = it }
                    result.purifierMode?.let { updates["mode"] = it }
                    result.purifierFanSpeed?.let { updates["fanSpeed"] = it.coerceIn(0, 100) }
                    if (updates.isNotEmpty()) updateDevice(purifier.id, updates)
                    "Air Purifier Updated"
                } else ""
            }
            "CONTROL_WASTE_BIN" -> {
                val bin = devices.firstOrNull { it.deviceType == DeviceType.WASTE_BIN.name }
                if (bin != null) {
                    val updates = mutableMapOf<String, Any>()
                    val openLid = result.binLidOpen ?: (hub.autoOpenBinOnDetect && !result.binSortedCategory.isNullOrBlank())
                    updates["lidOpen"] = openLid
                    result.binSortedCategory?.let { updates["lastSortedCategory"] = it.take(40) }
                    updateDevice(bin.id, updates)
                    "Waste Bin -> ${result.binSortedCategory ?: if (openLid) "Open" else "Closed"}"
                } else ""
            }
            "CONTROL_GADGET" -> {
                val targetName = result.targetDeviceName.orEmpty().lowercase()
                val match = devices.firstOrNull { it.name.lowercase().contains(targetName) }
                if (match != null && result.targetActivate != null) {
                    updateDevice(match.id, mapOf("activated" to result.targetActivate, "powerOn" to result.targetActivate))
                    "${match.name} -> ${if (result.targetActivate) "Activated" else "Off"}"
                } else ""
            }
            "UPDATE_HUB_SCREEN" -> {
                val msg = result.screenMessage ?: hub.screenMessage
                updateHubScreen(msg, ScreenMode.MESSAGE, hub.screenBrightness)
                "Hub Screen Updated"
            }
            "SET_SENTRY_MODE" -> {
                val mode = SentryMode.fromRaw(result.sentryMode ?: hub.sentryMode)
                setSentryMode(mode)
                "Sentry -> ${mode.label}"
            }
            "ACTIVATE_SCENE" -> {
                val scene = HomeScene.fromRaw(result.scene ?: hub.activeScene)
                activateScene(scene)
                "Scene -> ${scene.label}"
            }
            else -> ""
        }
    }

    // --- Hub & Hardware Studio (Workspace 5) ---

    fun updateLedStudio(colorHex: String, preset: String, brightness: Int) {
        val hub = currentHub()
        val cleanBright = brightness.coerceIn(0, 100)
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "ledColorHex" to colorHex.take(16),
                    "ledPreset" to preset.take(30),
                    "ledBrightness" to cleanBright,
                )
            )
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendLedStudioCommand(
                    hub.piBaseUrl, hub.hubAuthToken, colorHex, preset, cleanBright, hub.computeAccelerator, hub.autoAqiRules
                )
            }
        }
    }

    fun applyLedPreset(preset: LedStatusPreset) {
        updateLedStudio(preset.hex, preset.label, currentHub().ledBrightness)
    }

    fun setComputeAccelerator(accelerator: String) {
        val hub = currentHub()
        val vram = if (accelerator == "CUDA") 1.4 else 0.0
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf("computeAccelerator" to accelerator, "vramUsedGb" to vram)
            )
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendLedStudioCommand(
                    hub.piBaseUrl, hub.hubAuthToken, hub.ledColorHex, hub.ledPreset, hub.ledBrightness, accelerator, hub.autoAqiRules
                )
            }
        }
    }

    fun toggleAutoAqiRules(enabled: Boolean) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("autoAqiRules" to enabled))
            if (enabled) {
                evaluateAutoAqiRule(currentDevices(), true)
            }
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendLedStudioCommand(
                    hub.piBaseUrl, hub.hubAuthToken, hub.ledColorHex, hub.ledPreset, hub.ledBrightness, hub.computeAccelerator, enabled
                )
            }
        }
    }

    private fun evaluateAutoAqiRule(devices: List<SmartDevice>, autoEnabled: Boolean) {
        if (!autoEnabled) return
        val purifier = devices.firstOrNull { it.deviceType == DeviceType.AIR_PURIFIER.name } ?: return
        if (purifier.aqi >= 90 && (!purifier.powerOn || purifier.fanSpeed < 85)) {
            updateDevice(purifier.id, mapOf("powerOn" to true, "mode" to "TURBO", "fanSpeed" to 90))
        }
    }

    // --- Alerts (Workspace 6) ---

    fun setSentryMode(mode: SentryMode) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(currentUserId, mapOf("sentryMode" to mode.name))
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.setSentryMode(hub.piBaseUrl, hub.hubAuthToken, mode.name)
            }
        }
    }

    fun acknowledgeAnomaly(anomalyId: String) {
        viewModelScope.launch {
            repository.updateAnomaly(currentUserId, anomalyId, acknowledged = true, actionTaken = "Acknowledged by user")
        }
    }

    fun acknowledgeAllAnomalies() {
        val active = currentAnomalies().filter { !it.acknowledged }
        if (active.isEmpty()) return
        viewModelScope.launch {
            active.forEach { anomaly ->
                repository.updateAnomaly(currentUserId, anomaly.id, acknowledged = true, actionTaken = "Cleared from Alerts Center")
            }
            _bannerMessage.value = "All alerts acknowledged"
        }
    }

    fun logCustomAnomaly(
        title: String,
        description: String,
        category: AnomalyCategory,
        severity: AnomalySeverity,
        sourceDevice: String,
        actionTaken: String = "Manual incident logged",
    ) {
        viewModelScope.launch {
            repository.logAnomaly(
                userId = currentUserId,
                title = title,
                description = description,
                category = category,
                severity = severity,
                sourceDevice = sourceDevice,
                azimuthDeg = currentHub().wifiMotionAngle,
                actionTaken = actionTaken,
            )
        }
    }

    fun analyzeAnomalyWithAi(anomaly: AnomalyEvent) {
        viewModelScope.launch {
            _analyzingAnomalyId.value = anomaly.id
            try {
                val summary = aiService.analyzeAnomalyStream(
                    anomaly = anomaly,
                    hubConfig = currentHub(),
                    devices = currentDevices(),
                    onPartialText = { _ -> }
                )
                if (summary.isNotBlank()) {
                    repository.updateAnomaly(currentUserId, anomaly.id, aiSummary = summary)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI anomaly analysis failed", e)
                _bannerMessage.value = e.localizedMessage ?: "Nexa AI analysis failed"
            } finally {
                _analyzingAnomalyId.value = null
            }
        }
    }

    // --- Diagnostics & Connectivity (Workspace 7) ---

    fun saveDiagnosticsSettings(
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
    ) {
        val cleanHost = mqttHost.trim().take(120).ifBlank { "192.168.1.40" }
        val cleanBridge = httpBridgePort.coerceIn(1, 65535)
        val constructedPiUrl = if (cleanHost.startsWith("http")) cleanHost else "http://$cleanHost:$cleanBridge"
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "hubName" to hubName.trim().take(40).ifBlank { "Nexa Living Hub" },
                    "mqttHost" to cleanHost,
                    "mqttPort" to mqttPort.coerceIn(1, 65535),
                    "httpBridgePort" to cleanBridge,
                    "piBaseUrl" to constructedPiUrl.take(200),
                    "esp32CameraUrl" to esp32CameraUrl.trim().take(200),
                    "ollamaUrl" to ollamaUrl.trim().take(200),
                    "ollamaModel" to ollamaModel.trim().take(60),
                    "localApiPort" to localApiPort.coerceIn(1, 65535),
                    "allowLanAccess" to allowLanAccess,
                    "hubAuthToken" to remoteApiToken.trim().take(128),
                )
            ).onSuccess {
                _bannerMessage.value = "Diagnostics settings saved"
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to save settings"
            }
        }
    }

    fun pingPiHub(overrideUrl: String? = null, overrideToken: String? = null) {
        val hub = currentHub()
        val url = overrideUrl ?: hub.piBaseUrl
        val token = overrideToken ?: hub.hubAuthToken
        if (url.isBlank()) {
            _piLinkState.value = _piLinkState.value.copy(
                checking = false,
                reachable = false,
                statusMessage = "Enter Pi / MQTT Host to connect hardware"
            )
            return
        }
        viewModelScope.launch {
            _piLinkState.value = _piLinkState.value.copy(checking = true)
            piClient.checkHealth(url, token)
                .onSuccess { status: PiHealthStatus ->
                    _piLinkState.value = _piLinkState.value.copy(
                        checking = false,
                        reachable = true,
                        latencyMs = status.latencyMs,
                        espNodesCount = status.espNodesCount,
                        statusMessage = "Pi Hub Connected (${status.latencyMs}ms • ${status.espNodesCount} nodes)"
                    )
                    repository.updateHubFields(currentUserId, mapOf("hubOnline" to true))
                    syncFromPiHubOnce()
                }.onFailure { err ->
                    _piLinkState.value = _piLinkState.value.copy(
                        checking = false,
                        reachable = false,
                        statusMessage = "Cloud Sync Active • Pi LAN unreachable (${err.localizedMessage ?: "timeout"})"
                    )
                    repository.updateHubFields(currentUserId, mapOf("hubOnline" to false))
                }
        }
    }

    fun connectMqtt() {
        val hub = currentHub()
        viewModelScope.launch {
            piClient.connectMqtt(hub.piBaseUrl, hub.hubAuthToken, hub.mqttHost, hub.mqttPort)
                .onSuccess {
                    _piLinkState.value = _piLinkState.value.copy(mqttConnected = true)
                    _bannerMessage.value = "MQTT broker linked (${hub.mqttHost}:${hub.mqttPort})"
                }.onFailure {
                    _piLinkState.value = _piLinkState.value.copy(mqttConnected = false)
                    _bannerMessage.value = "MQTT link failed: ${it.localizedMessage}"
                }
        }
    }

    fun refreshLocalWifiStatus(context: Context) {
        _localWifiInfo.value = wifiScanner.readLocalWifiInfo(context.applicationContext)
    }

    fun connectRaspberryPiHub(hostInput: String, bridgePortInput: Int) {
        val cleanHost = hostInput.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore('/')
            .substringBefore(':')
            .take(120)
            .ifBlank { "192.168.1.40" }
        val cleanPort = bridgePortInput.coerceIn(1, 65535)
        val piUrl = "http://$cleanHost:$cleanPort"
        val hub = currentHub()

        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "mqttHost" to cleanHost,
                    "httpBridgePort" to cleanPort,
                    "piBaseUrl" to piUrl,
                )
            )
            currentDevices().firstOrNull { it.deviceType == DeviceType.PI_ESP32_HUB.name }?.let { hubNode ->
                repository.updateDeviceFields(
                    currentUserId,
                    hubNode.id,
                    mapOf("espNodeIp" to cleanHost)
                )
            }
            _bannerMessage.value = "Connecting to Raspberry Pi + ESP32-S3 at $piUrl..."
            pingPiHub(overrideUrl = piUrl, overrideToken = hub.hubAuthToken)
        }
    }

    fun connectEspDeviceByIp(deviceId: String, deviceName: String, ipInput: String) {
        val cleanIp = ipInput.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore('/')
            .substringBefore(':')
            .take(64)
        if (cleanIp.isBlank()) {
            _bannerMessage.value = "Enter a valid local Wi-Fi IP for $deviceName"
            return
        }
        viewModelScope.launch {
            val latency = wifiScanner.probeHostReachable(cleanIp, 80).let { ms ->
                if (ms >= 0L) ms else wifiScanner.probeHostReachable(cleanIp, 8000)
            }
            val reachable = latency >= 0L
            repository.updateDeviceFields(
                currentUserId,
                deviceId,
                mapOf(
                    "espNodeIp" to cleanIp,
                    "online" to reachable,
                    "activated" to true,
                )
            )
            _bannerMessage.value = if (reachable) {
                "Connected $deviceName ($cleanIp • ${latency}ms)"
            } else {
                "Saved $deviceName IP ($cleanIp) • Node offline on LAN"
            }
        }
    }

    fun scanSameWifiDevices(context: Context) {
        refreshLocalWifiStatus(context)
        if (_isScanningWifi.value) return
        val hub = currentHub()
        val known = buildList {
            add(hub.mqttHost)
            add(hub.piBaseUrl)
            add(hub.ollamaUrl)
            currentDevices().forEach { if (it.espNodeIp.isNotBlank()) add(it.espNodeIp) }
        }
        viewModelScope.launch {
            _isScanningWifi.value = true
            _wifiSubnetInfo.value = "Scanning local Wi-Fi subnet & mDNS for Nexa devices..."
            try {
                val res = wifiScanner.scanSameWifi(context.applicationContext, known)
                _discoveredWifiDevices.value = res.devices
                _wifiSubnetInfo.value = res.statusNote
                _bannerMessage.value = res.statusNote
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Wi-Fi scan error"
                _wifiSubnetInfo.value = msg
                _bannerMessage.value = msg
            } finally {
                _isScanningWifi.value = false
            }
        }
    }

    fun connectDiscoveredWifiDevice(device: DiscoveredWifiDevice) {
        val hub = currentHub()
        viewModelScope.launch {
            when {
                device.port == 11434 -> {
                    repository.updateHubFields(currentUserId, mapOf("ollamaUrl" to device.baseUrl))
                    _bannerMessage.value = "Linked Ollama host at ${device.baseUrl}"
                    checkOllama()
                }
                device.port == 81 -> {
                    repository.updateHubFields(currentUserId, mapOf("esp32CameraUrl" to device.baseUrl))
                    _bannerMessage.value = "Linked ESP32-S3 Camera stream (${device.baseUrl})"
                }
                device.deviceType == DeviceType.PI_ESP32_HUB || device.port == 8000 || device.port == 8001 || device.port == 1883 -> {
                    val bridgePort = if (device.port == 1883) hub.httpBridgePort else device.port
                    val piUrl = "http://${device.ipAddress}:$bridgePort"
                    val mqttPort = if (device.port == 1883) 1883 else hub.mqttPort
                    repository.updateHubFields(
                        currentUserId,
                        mapOf(
                            "mqttHost" to device.ipAddress,
                            "httpBridgePort" to bridgePort,
                            "mqttPort" to mqttPort,
                            "piBaseUrl" to piUrl,
                        )
                    )
                    val hubNode = currentDevices().firstOrNull { it.deviceType == DeviceType.PI_ESP32_HUB.name }
                    if (hubNode != null) {
                        repository.updateDeviceFields(
                            currentUserId,
                            hubNode.id,
                            mapOf("espNodeIp" to device.ipAddress, "online" to true)
                        )
                    }
                    _bannerMessage.value = "Connecting to ${device.name} at ${device.ipAddress}..."
                    pingPiHub(overrideUrl = piUrl, overrideToken = hub.hubAuthToken)
                }
                else -> {
                    val existing = currentDevices().firstOrNull {
                        it.deviceType == device.deviceType.name || it.espNodeIp == device.ipAddress
                    }
                    if (existing != null) {
                        repository.updateDeviceFields(
                            currentUserId,
                            existing.id,
                            mapOf("espNodeIp" to device.ipAddress, "online" to true, "activated" to true)
                        )
                        _bannerMessage.value = "Connected ${existing.name} at ${device.ipAddress}"
                    } else {
                        repository.addCustomEspDevice(
                            userId = currentUserId,
                            name = device.name,
                            room = "Wi-Fi Auto",
                            espNodeIp = device.ipAddress,
                            deviceType = device.deviceType,
                        )
                        _bannerMessage.value = "Added & connected ${device.name} (${device.ipAddress})"
                    }
                }
            }
        }
    }

    fun scanBle() {
        val hub = currentHub()
        viewModelScope.launch {
            piClient.scanBleNodes(hub.piBaseUrl, hub.hubAuthToken)
                .onSuccess { nodes ->
                    _bleNodes.value = nodes
                    _bannerMessage.value = "BLE scan found ${nodes.size} ESP32 nodes"
                }.onFailure {
                    _bannerMessage.value = "BLE scan failed: Pi Hub unreachable on LAN"
                }
        }
    }

    fun startLocalServer() {
        val hub = currentHub()
        viewModelScope.launch {
            piClient.startLocalServer(hub.piBaseUrl, hub.hubAuthToken, hub.localApiPort, hub.allowLanAccess)
                .onSuccess {
                    _piLinkState.value = _piLinkState.value.copy(localServerRunning = true)
                    _bannerMessage.value = "Local API server started on port ${hub.localApiPort}"
                }.onFailure {
                    _bannerMessage.value = "Local server command failed: ${it.localizedMessage}"
                }
        }
    }

    fun checkOllama() {
        val hub = currentHub()
        viewModelScope.launch {
            piClient.checkOllama(hub.ollamaUrl)
                .onSuccess { models ->
                    _piLinkState.value = _piLinkState.value.copy(ollamaReachable = true, ollamaModels = models)
                    updateEngineStatus("Ollama LLM", true, "Online (${models.joinToString(", ").ifBlank { hub.ollamaModel }})")
                    _bannerMessage.value = "Ollama online (${models.size} models)"
                }.onFailure {
                    _piLinkState.value = _piLinkState.value.copy(ollamaReachable = false)
                    updateEngineStatus("Ollama LLM", false, "Unreachable at ${hub.ollamaUrl}")
                    _bannerMessage.value = "Ollama unreachable at ${hub.ollamaUrl}"
                }
        }
    }

    fun startOllama() {
        val hub = currentHub()
        viewModelScope.launch {
            piClient.startOllama(hub.piBaseUrl, hub.hubAuthToken)
                .onSuccess {
                    updateEngineStatus("Ollama LLM", true, "Started on Pi Hub")
                    _bannerMessage.value = "Ollama service started"
                }.onFailure {
                    _bannerMessage.value = "Could not start Ollama: ${it.localizedMessage}"
                }
        }
    }

    fun pullOllamaModel() {
        val hub = currentHub()
        viewModelScope.launch {
            _bannerMessage.value = "Pulling ${hub.ollamaModel}..."
            piClient.pullOllamaModel(hub.ollamaUrl, hub.ollamaModel)
                .onSuccess {
                    _bannerMessage.value = "Model ${hub.ollamaModel} pulled"
                    checkOllama()
                }.onFailure {
                    _bannerMessage.value = "Model pull failed: ${it.localizedMessage}"
                }
        }
    }

    fun sendSerialCommand(command: String) {
        val clean = command.trim()
        if (clean.isBlank()) return
        val hub = currentHub()
        viewModelScope.launch {
            appendSerial("/dev/ttyUSB0", "> $clean")
            piClient.sendSerialCommand(hub.piBaseUrl, hub.hubAuthToken, clean)
                .onSuccess { reply -> appendSerial("/dev/ttyUSB0", "< $reply") }
                .onFailure { err -> appendSerial("/dev/ttyUSB0", "! ${err.localizedMessage ?: "No USB link"}") }
        }
    }

    fun clearTrafficLog() {
        _trafficLog.value = emptyList()
    }

    private fun appendSerial(port: String, line: String) {
        val entry = SerialLine(timeFmt.format(Date()), port, line)
        _serialLog.value = (_serialLog.value + entry).takeLast(50)
    }

    private fun updateEngineStatus(name: String, running: Boolean, detail: String) {
        _engineStatuses.value = _engineStatuses.value.map { engine ->
            if (engine.name == name) engine.copy(running = running, detail = detail) else engine
        }
    }

    fun setLivePollingEnabled(enabled: Boolean) {
        pollingJob?.cancel()
        if (!enabled) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                if (_piLinkState.value.reachable) {
                    syncFromPiHubOnce()
                    refreshCameraSnapshot()
                    piClient.fetchDiagnosticsPayload(currentHub().piBaseUrl, currentHub().hubAuthToken)
                        .onSuccess { diag ->
                            if (diag.serialLines.isNotEmpty()) _serialLog.value = diag.serialLines.takeLast(50)
                            if (diag.engines.isNotEmpty()) _engineStatuses.value = diag.engines
                        }
                }
                delay(2500L)
            }
        }
    }

    private suspend fun syncFromPiHubOnce() {
        val hub = currentHub()
        if (hub.piBaseUrl.isBlank()) return
        val snapshotResult = piClient.fetchState(hub.piBaseUrl, hub.hubAuthToken)
        snapshotResult.onSuccess { snap ->
            val targetPan = if (snap.autoTrackWifi && snap.wifiMotionDetected) {
                azimuthToServo180(snap.wifiMotionAngle)
            } else {
                snap.cameraPan
            }
            val hubUpdates = mutableMapOf<String, Any>(
                "hubOnline" to true,
                "cameraPan" to targetPan.coerceIn(0, 180),
                "cameraTilt" to snap.cameraTilt.coerceIn(0, 180),
                "autoTrackWifi" to snap.autoTrackWifi,
                "wifiMotionDetected" to snap.wifiMotionDetected,
                "wifiMotionAngle" to snap.wifiMotionAngle.coerceIn(0, 359),
                "wifiMotionDistanceM" to snap.wifiMotionDistanceM.coerceIn(0.0, 30.0),
                "sentryMode" to SentryMode.fromRaw(snap.sentryMode).name,
                "screenMessage" to snap.screenMessage.take(160),
                "screenMode" to ScreenMode.fromRaw(snap.screenMode).name,
                "screenBrightness" to snap.screenBrightness.coerceIn(0, 100),
                "speakerVolume" to snap.speakerVolume.coerceIn(0, 100),
                "micMuted" to snap.micMuted,
            )
            snap.lightsOn?.let { hubUpdates["lightsOn"] = it }
            snap.fanLevel?.let { hubUpdates["fanLevel"] = it.coerceIn(0, 3) }
            snap.cpuLoadPct?.let { hubUpdates["cpuLoadPct"] = it.coerceIn(0, 100) }
            snap.ramUsedGb?.let { hubUpdates["ramUsedGb"] = it.coerceIn(0.0, 64.0) }
            snap.vramUsedGb?.let { hubUpdates["vramUsedGb"] = it.coerceIn(0.0, 64.0) }
            repository.updateHubFields(currentUserId, hubUpdates)

            snap.devices.forEach { dev ->
                val updates = mutableMapOf<String, Any>("online" to dev.online)
                dev.powerOn?.let { updates["powerOn"] = it }
                dev.activated?.let { updates["activated"] = it }
                dev.batteryPct?.let { updates["batteryPct"] = it.coerceIn(0, 100) }
                dev.charging?.let { updates["charging"] = it }
                dev.volumeLevel?.let { updates["volumeLevel"] = it.coerceIn(0, 100) }
                dev.mode?.let { updates["mode"] = it.take(30) }
                dev.fanSpeed?.let { updates["fanSpeed"] = it.coerceIn(0, 100) }
                dev.uvSterilizer?.let { updates["uvSterilizer"] = it }
                dev.aqi?.let { updates["aqi"] = it.coerceIn(0, 500) }
                dev.pm25?.let { updates["pm25"] = it.coerceIn(0, 1000) }
                dev.vocIndex?.let { updates["vocIndex"] = it.coerceIn(0, 500) }
                dev.filterHealth?.let { updates["filterHealth"] = it.coerceIn(0, 100) }
                dev.temperatureC?.let { updates["temperatureC"] = it.coerceIn(-20.0, 80.0) }
                dev.humidityPct?.let { updates["humidityPct"] = it.coerceIn(0, 100) }
                dev.organicFill?.let { updates["organicFill"] = it.coerceIn(0, 100) }
                dev.recyclableFill?.let { updates["recyclableFill"] = it.coerceIn(0, 100) }
                dev.hazardousFill?.let { updates["hazardousFill"] = it.coerceIn(0, 100) }
                dev.lidOpen?.let { updates["lidOpen"] = it }
                dev.lastSortedCategory?.let { updates["lastSortedCategory"] = it.take(40) }
                dev.odorAlert?.let { updates["odorAlert"] = it }
                repository.updateDeviceFields(currentUserId, dev.id, updates)
            }
            evaluateAutoAqiRule(currentDevices(), hub.autoAqiRules)
        }
    }

    fun refreshCameraSnapshot() {
        val hub = currentHub()
        if (hub.piBaseUrl.isBlank()) return
        viewModelScope.launch {
            piClient.fetchCameraSnapshotBytes(hub.piBaseUrl, hub.hubAuthToken)
                .onSuccess { bytes ->
                    val bmp = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    if (bmp != null) {
                        _piLinkState.value = _piLinkState.value.copy(lastSnapshotBitmap = bmp)
                    }
                }
        }
    }

    fun updateHubScreen(message: String, mode: ScreenMode, brightness: Int) {
        val cleanMsg = message.trim().take(160)
        val cleanBrightness = brightness.coerceIn(0, 100)
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf(
                    "screenMessage" to cleanMsg,
                    "screenMode" to mode.name,
                    "screenBrightness" to cleanBrightness,
                )
            ).onSuccess {
                _bannerMessage.value = "Hub screen updated"
            }
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.updateScreen(hub.piBaseUrl, hub.hubAuthToken, cleanMsg, mode.name, cleanBrightness)
            }
        }
    }

    fun updateHubAudio(volume: Int, micMuted: Boolean, speakText: String? = null, chime: Boolean = false) {
        val cleanVol = volume.coerceIn(0, 100)
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateHubFields(
                currentUserId,
                mapOf("speakerVolume" to cleanVol, "micMuted" to micMuted)
            )
            val action = when {
                chime -> "CHIME"
                !speakText.isNullOrBlank() -> "TTS"
                else -> "SETTINGS"
            }
            pushAudioCommand(hub.copy(speakerVolume = cleanVol, micMuted = micMuted), action, speakText)
            if (chime) _bannerMessage.value = "Chime sent to Nexa Hub speaker"
            else if (!speakText.isNullOrBlank()) _bannerMessage.value = "Broadcasted voice message to Hub"
        }
    }

    fun activateScene(scene: HomeScene) {
        val hub = currentHub()
        val devices = currentDevices()
        viewModelScope.launch {
            val hubUpdates = mutableMapOf<String, Any>("activeScene" to scene.name)
            when (scene) {
                HomeScene.HOME -> {
                    hubUpdates["sentryMode"] = SentryMode.HOME.name
                    hubUpdates["screenBrightness"] = 80
                    hubUpdates["screenMode"] = ScreenMode.DASHBOARD.name
                    hubUpdates["lightsOn"] = true
                }
                HomeScene.AWAY -> {
                    hubUpdates["sentryMode"] = SentryMode.AWAY.name
                    hubUpdates["autoTrackWifi"] = true
                    hubUpdates["screenMode"] = ScreenMode.CAMERA_PREVIEW.name
                    hubUpdates["lightsOn"] = false
                }
                HomeScene.SLEEP -> {
                    hubUpdates["sentryMode"] = SentryMode.HOME.name
                    hubUpdates["screenBrightness"] = 15
                    hubUpdates["screenMode"] = ScreenMode.CLOCK_WEATHER.name
                    hubUpdates["lightsOn"] = false
                }
                HomeScene.ECO -> {
                    hubUpdates["screenBrightness"] = 50
                }
            }
            repository.updateHubFields(currentUserId, hubUpdates)
            devices.filter { it.deviceType == DeviceType.AIR_PURIFIER.name }.forEach { purifier ->
                val mode = when (scene) {
                    HomeScene.SLEEP -> "SLEEP"
                    HomeScene.ECO -> "ECO"
                    else -> "AUTO_AI"
                }
                val fan = when (scene) {
                    HomeScene.SLEEP -> 20
                    HomeScene.ECO -> 30
                    HomeScene.AWAY -> 50
                    HomeScene.HOME -> 45
                }
                updateDevice(purifier.id, mapOf("powerOn" to true, "mode" to mode, "fanSpeed" to fan))
            }
            _bannerMessage.value = "${scene.label} scene activated"
        }
    }

    fun updateDevice(deviceId: String, updates: Map<String, Any>) {
        val hub = currentHub()
        viewModelScope.launch {
            repository.updateDeviceFields(currentUserId, deviceId, updates)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Device update failed" }
            if (hub.piBaseUrl.isNotBlank() && _piLinkState.value.reachable) {
                piClient.sendDeviceCommand(hub.piBaseUrl, hub.hubAuthToken, deviceId, updates)
            }
        }
    }

    fun addEsp32Device(name: String, room: String, espIp: String, type: DeviceType) {
        viewModelScope.launch {
            repository.addCustomEspDevice(currentUserId, name, room, espIp, type)
                .onSuccess { _bannerMessage.value = "Added $name to $room" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to add node" }
        }
    }

    fun removeDevice(deviceId: String) {
        viewModelScope.launch {
            repository.deleteDevice(currentUserId, deviceId)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to remove device" }
        }
    }

    private fun azimuthToServo180(azimuthDeg: Int): Int {
        val wrapped = ((azimuthDeg % 360) + 360) % 360
        val signed = if (wrapped > 180) wrapped - 360 else wrapped
        return (signed + 90).coerceIn(0, 180)
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
    }

    private companion object {
        const val TAG = "NexaHomeVM"
    }
}
