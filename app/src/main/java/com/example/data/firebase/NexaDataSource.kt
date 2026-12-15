package com.example.data.firebase

import com.example.data.model.AiLogEntry
import com.example.data.model.AlarmEntry
import com.example.data.model.AnomalyCategory
import com.example.data.model.AnomalyEvent
import com.example.data.model.AnomalySeverity
import com.example.data.model.DeviceType
import com.example.data.model.HubConfig
import com.example.data.model.SmartDevice
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

interface NexaDataSource {
    fun observeHubConfig(userId: String): Flow<HubConfig?>
    fun observeDevices(userId: String): Flow<List<SmartDevice>>
    fun observeAlarms(userId: String): Flow<List<AlarmEntry>>
    fun observeAnomalies(userId: String): Flow<List<AnomalyEvent>>
    fun observeAiLogs(userId: String): Flow<List<AiLogEntry>>
    suspend fun ensureHouseholdInitialized(userId: String): Result<Unit>
    suspend fun updateHubFields(userId: String, fields: Map<String, Any>): Result<Unit>
    suspend fun updateDeviceFields(userId: String, deviceId: String, fields: Map<String, Any>): Result<Unit>
    suspend fun addCustomEspDevice(
        userId: String,
        name: String,
        room: String,
        espNodeIp: String,
        deviceType: DeviceType = DeviceType.CUSTOM_ESP32,
        supportsAudio: Boolean = true,
    ): Result<Unit>
    suspend fun deleteDevice(userId: String, deviceId: String): Result<Unit>
    suspend fun addAlarm(userId: String, timeHm: String, label: String): Result<Unit>
    suspend fun updateAlarmEnabled(userId: String, alarmId: String, enabled: Boolean): Result<Unit>
    suspend fun deleteAlarm(userId: String, alarmId: String): Result<Unit>
    suspend fun logAnomaly(
        userId: String,
        title: String,
        description: String,
        category: AnomalyCategory,
        severity: AnomalySeverity,
        sourceDevice: String,
        azimuthDeg: Int = 0,
        aiSummary: String = "",
        actionTaken: String = "Logged to Alerts Center",
    ): Result<Unit>
    suspend fun updateAnomaly(
        userId: String,
        anomalyId: String,
        acknowledged: Boolean? = null,
        aiSummary: String? = null,
        actionTaken: String? = null,
    ): Result<Unit>
    suspend fun addAiLog(
        userId: String,
        prompt: String,
        reply: String,
        actionSummary: String,
        voiceInput: Boolean,
    ): Result<Unit>
}

fun defaultCombinedHardwareNodes(uid: String): List<Pair<String, SmartDevice>> = listOf(
    "nexa_pi_esp32_hub" to SmartDevice(
        id = "nexa_pi_esp32_hub",
        userId = uid,
        name = "Raspberry Pi 8 GB + Hub ESP32-S3",
        room = "Living Room Hub",
        deviceType = DeviceType.PI_ESP32_HUB.name,
        espNodeIp = "192.168.1.40",
        online = false,
        powerOn = true,
        activated = true,
        batteryPct = 100,
        charging = true,
        volumeLevel = 65,
        supportsAudio = true,
        mode = "HUB_MASTER",
        temperatureC = 23.4,
        humidityPct = 46,
        aqi = 28,
    ),
    "wastebin_esp32" to SmartDevice(
        id = "wastebin_esp32",
        userId = uid,
        name = "Smart Bin ESP32",
        room = "Kitchen",
        deviceType = DeviceType.WASTE_BIN.name,
        espNodeIp = "192.168.1.102",
        online = false,
        powerOn = true,
        activated = true,
        batteryPct = 86,
        charging = false,
        volumeLevel = 55,
        supportsAudio = true,
        mode = "AUTO_SORT",
        lastSortedCategory = "Awaiting Scan",
    ),
    "purifier_esp32" to SmartDevice(
        id = "purifier_esp32",
        userId = uid,
        name = "Air Purifier ESP32",
        room = "Living Room",
        deviceType = DeviceType.AIR_PURIFIER.name,
        espNodeIp = "192.168.1.103",
        online = false,
        powerOn = true,
        activated = true,
        batteryPct = 100,
        charging = true,
        volumeLevel = 60,
        supportsAudio = true,
        mode = "AUTO_AI",
        fanSpeed = 35,
        uvSterilizer = true,
        aqi = 28,
        pm25 = 9,
        vocIndex = 42,
        filterHealth = 98,
        temperatureC = 23.2,
        humidityPct = 47,
    ),
)

class LocalGuestRepository : NexaDataSource {
    private val _hubConfig = MutableStateFlow<HubConfig?>(HubConfig(id = "primary", userId = GUEST_UID))
    private val _devices = MutableStateFlow(defaultCombinedHardwareNodes(GUEST_UID).map { it.second })
    private val _alarms = MutableStateFlow<List<AlarmEntry>>(emptyList())
    private val _anomalies = MutableStateFlow<List<AnomalyEvent>>(emptyList())
    private val _aiLogs = MutableStateFlow<List<AiLogEntry>>(emptyList())

    override fun observeHubConfig(userId: String): Flow<HubConfig?> = _hubConfig.asStateFlow()
    override fun observeDevices(userId: String): Flow<List<SmartDevice>> = _devices.asStateFlow()
    override fun observeAlarms(userId: String): Flow<List<AlarmEntry>> = _alarms.asStateFlow()
    override fun observeAnomalies(userId: String): Flow<List<AnomalyEvent>> = _anomalies.asStateFlow()
    override fun observeAiLogs(userId: String): Flow<List<AiLogEntry>> = _aiLogs.asStateFlow()

    override suspend fun ensureHouseholdInitialized(userId: String): Result<Unit> = Result.success(Unit)

    override suspend fun updateHubFields(userId: String, fields: Map<String, Any>): Result<Unit> {
        val current = _hubConfig.value ?: HubConfig(id = "primary", userId = GUEST_UID)
        _hubConfig.value = current.copy(
            hubName = (fields["hubName"] as? String) ?: current.hubName,
            piBaseUrl = (fields["piBaseUrl"] as? String) ?: current.piBaseUrl,
            hubAuthToken = (fields["hubAuthToken"] as? String) ?: current.hubAuthToken,
            hubOnline = (fields["hubOnline"] as? Boolean) ?: current.hubOnline,
            cameraPan = (fields["cameraPan"] as? Number)?.toInt() ?: current.cameraPan,
            cameraTilt = (fields["cameraTilt"] as? Number)?.toInt() ?: current.cameraTilt,
            autoTrackWifi = (fields["autoTrackWifi"] as? Boolean) ?: current.autoTrackWifi,
            wifiMotionDetected = (fields["wifiMotionDetected"] as? Boolean) ?: current.wifiMotionDetected,
            wifiMotionAngle = (fields["wifiMotionAngle"] as? Number)?.toInt() ?: current.wifiMotionAngle,
            wifiMotionDistanceM = (fields["wifiMotionDistanceM"] as? Number)?.toDouble() ?: current.wifiMotionDistanceM,
            sentryMode = (fields["sentryMode"] as? String) ?: current.sentryMode,
            screenMessage = (fields["screenMessage"] as? String) ?: current.screenMessage,
            screenMode = (fields["screenMode"] as? String) ?: current.screenMode,
            screenBrightness = (fields["screenBrightness"] as? Number)?.toInt() ?: current.screenBrightness,
            speakerVolume = (fields["speakerVolume"] as? Number)?.toInt() ?: current.speakerVolume,
            micMuted = (fields["micMuted"] as? Boolean) ?: current.micMuted,
            activeScene = (fields["activeScene"] as? String) ?: current.activeScene,
            lightsOn = (fields["lightsOn"] as? Boolean) ?: current.lightsOn,
            fanLevel = (fields["fanLevel"] as? Number)?.toInt() ?: current.fanLevel,
            cameraSource = (fields["cameraSource"] as? String) ?: current.cameraSource,
            cameraActive = (fields["cameraActive"] as? Boolean) ?: current.cameraActive,
            servoMode = (fields["servoMode"] as? String) ?: current.servoMode,
            faceFollow = (fields["faceFollow"] as? Boolean) ?: current.faceFollow,
            handGestures = (fields["handGestures"] as? Boolean) ?: current.handGestures,
            invertPan = (fields["invertPan"] as? Boolean) ?: current.invertPan,
            invertTilt = (fields["invertTilt"] as? Boolean) ?: current.invertTilt,
            micInputDevice = (fields["micInputDevice"] as? String) ?: current.micInputDevice,
            micActive = (fields["micActive"] as? Boolean) ?: current.micActive,
            micGain = (fields["micGain"] as? Number)?.toInt() ?: current.micGain,
            wakeWordEnabled = (fields["wakeWordEnabled"] as? Boolean) ?: current.wakeWordEnabled,
            speakerMuted = (fields["speakerMuted"] as? Boolean) ?: current.speakerMuted,
            musicFolderLabel = (fields["musicFolderLabel"] as? String) ?: current.musicFolderLabel,
            mediaPlaying = (fields["mediaPlaying"] as? Boolean) ?: current.mediaPlaying,
            ledColorHex = (fields["ledColorHex"] as? String) ?: current.ledColorHex,
            ledPreset = (fields["ledPreset"] as? String) ?: current.ledPreset,
            ledBrightness = (fields["ledBrightness"] as? Number)?.toInt() ?: current.ledBrightness,
            computeAccelerator = (fields["computeAccelerator"] as? String) ?: current.computeAccelerator,
            autoAqiRules = (fields["autoAqiRules"] as? Boolean) ?: current.autoAqiRules,
            visionModelRunning = (fields["visionModelRunning"] as? Boolean) ?: current.visionModelRunning,
            visionModelName = (fields["visionModelName"] as? String) ?: current.visionModelName,
            autoOpenBinOnDetect = (fields["autoOpenBinOnDetect"] as? Boolean) ?: current.autoOpenBinOnDetect,
            wasteLogFolderLabel = (fields["wasteLogFolderLabel"] as? String) ?: current.wasteLogFolderLabel,
            cpuLoadPct = (fields["cpuLoadPct"] as? Number)?.toInt() ?: current.cpuLoadPct,
            ramUsedGb = (fields["ramUsedGb"] as? Number)?.toDouble() ?: current.ramUsedGb,
            vramUsedGb = (fields["vramUsedGb"] as? Number)?.toDouble() ?: current.vramUsedGb,
            mqttHost = (fields["mqttHost"] as? String) ?: current.mqttHost,
            mqttPort = (fields["mqttPort"] as? Number)?.toInt() ?: current.mqttPort,
            httpBridgePort = (fields["httpBridgePort"] as? Number)?.toInt() ?: current.httpBridgePort,
            esp32CameraUrl = (fields["esp32CameraUrl"] as? String) ?: current.esp32CameraUrl,
            ollamaUrl = (fields["ollamaUrl"] as? String) ?: current.ollamaUrl,
            ollamaModel = (fields["ollamaModel"] as? String) ?: current.ollamaModel,
            localApiPort = (fields["localApiPort"] as? Number)?.toInt() ?: current.localApiPort,
            allowLanAccess = (fields["allowLanAccess"] as? Boolean) ?: current.allowLanAccess,
            wakeWordPhrase = (fields["wakeWordPhrase"] as? String) ?: current.wakeWordPhrase,
            wakeWordSensitivity = (fields["wakeWordSensitivity"] as? Number)?.toInt() ?: current.wakeWordSensitivity,
            voiceLanguage = (fields["voiceLanguage"] as? String) ?: current.voiceLanguage,
            voiceSpeechRate = (fields["voiceSpeechRate"] as? Number)?.toDouble() ?: current.voiceSpeechRate,
            voicePitch = (fields["voicePitch"] as? Number)?.toDouble() ?: current.voicePitch,
            voiceAutoSpeak = (fields["voiceAutoSpeak"] as? Boolean) ?: current.voiceAutoSpeak,
            voiceContinuousMode = (fields["voiceContinuousMode"] as? Boolean) ?: current.voiceContinuousMode,
            voiceResponseStyle = (fields["voiceResponseStyle"] as? String) ?: current.voiceResponseStyle,
            updatedAt = Timestamp.now(),
        )
        return Result.success(Unit)
    }

    override suspend fun updateDeviceFields(userId: String, deviceId: String, fields: Map<String, Any>): Result<Unit> {
        _devices.value = _devices.value.map { dev ->
            if (dev.id != deviceId) dev
            else dev.copy(
                name = (fields["name"] as? String) ?: dev.name,
                room = (fields["room"] as? String) ?: dev.room,
                espNodeIp = (fields["espNodeIp"] as? String) ?: dev.espNodeIp,
                online = (fields["online"] as? Boolean) ?: dev.online,
                powerOn = (fields["powerOn"] as? Boolean) ?: dev.powerOn,
                activated = (fields["activated"] as? Boolean) ?: dev.activated,
                batteryPct = (fields["batteryPct"] as? Number)?.toInt() ?: dev.batteryPct,
                charging = (fields["charging"] as? Boolean) ?: dev.charging,
                volumeLevel = (fields["volumeLevel"] as? Number)?.toInt() ?: dev.volumeLevel,
                mode = (fields["mode"] as? String) ?: dev.mode,
                fanSpeed = (fields["fanSpeed"] as? Number)?.toInt() ?: dev.fanSpeed,
                uvSterilizer = (fields["uvSterilizer"] as? Boolean) ?: dev.uvSterilizer,
                aqi = (fields["aqi"] as? Number)?.toInt() ?: dev.aqi,
                pm25 = (fields["pm25"] as? Number)?.toInt() ?: dev.pm25,
                vocIndex = (fields["vocIndex"] as? Number)?.toInt() ?: dev.vocIndex,
                filterHealth = (fields["filterHealth"] as? Number)?.toInt() ?: dev.filterHealth,
                temperatureC = (fields["temperatureC"] as? Number)?.toDouble() ?: dev.temperatureC,
                humidityPct = (fields["humidityPct"] as? Number)?.toInt() ?: dev.humidityPct,
                organicFill = (fields["organicFill"] as? Number)?.toInt() ?: dev.organicFill,
                recyclableFill = (fields["recyclableFill"] as? Number)?.toInt() ?: dev.recyclableFill,
                hazardousFill = (fields["hazardousFill"] as? Number)?.toInt() ?: dev.hazardousFill,
                lidOpen = (fields["lidOpen"] as? Boolean) ?: dev.lidOpen,
                lastSortedCategory = (fields["lastSortedCategory"] as? String) ?: dev.lastSortedCategory,
                odorAlert = (fields["odorAlert"] as? Boolean) ?: dev.odorAlert,
                updatedAt = Timestamp.now(),
            )
        }
        return Result.success(Unit)
    }

    override suspend fun addCustomEspDevice(
        userId: String,
        name: String,
        room: String,
        espNodeIp: String,
        deviceType: DeviceType,
        supportsAudio: Boolean,
    ): Result<Unit> {
        val node = SmartDevice(
            id = "esp_${UUID.randomUUID().toString().take(8)}",
            userId = GUEST_UID,
            name = name.trim().take(50).ifBlank { "ESP32 Node" },
            room = room.trim().take(40).ifBlank { "Home" },
            deviceType = deviceType.name,
            espNodeIp = espNodeIp.trim().take(64),
            online = true,
            powerOn = true,
            activated = true,
            batteryPct = 100,
            charging = true,
            volumeLevel = if (supportsAudio) 60 else 0,
            supportsAudio = supportsAudio,
            mode = "ACTIVE",
        )
        _devices.value = _devices.value + node
        return Result.success(Unit)
    }

    override suspend fun deleteDevice(userId: String, deviceId: String): Result<Unit> {
        _devices.value = _devices.value.filterNot { it.id == deviceId }
        return Result.success(Unit)
    }

    override suspend fun addAlarm(userId: String, timeHm: String, label: String): Result<Unit> {
        val entry = AlarmEntry(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            timeHm = timeHm.trim().take(8).ifBlank { "07:30" },
            label = label.trim().take(60).ifBlank { "Hub Alarm" },
            enabled = true,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now(),
        )
        _alarms.value = (_alarms.value + entry).sortedBy { it.timeHm }
        return Result.success(Unit)
    }

    override suspend fun updateAlarmEnabled(userId: String, alarmId: String, enabled: Boolean): Result<Unit> {
        _alarms.value = _alarms.value.map { if (it.id == alarmId) it.copy(enabled = enabled) else it }
        return Result.success(Unit)
    }

    override suspend fun deleteAlarm(userId: String, alarmId: String): Result<Unit> {
        _alarms.value = _alarms.value.filterNot { it.id == alarmId }
        return Result.success(Unit)
    }

    override suspend fun logAnomaly(
        userId: String,
        title: String,
        description: String,
        category: AnomalyCategory,
        severity: AnomalySeverity,
        sourceDevice: String,
        azimuthDeg: Int,
        aiSummary: String,
        actionTaken: String,
    ): Result<Unit> {
        val ev = AnomalyEvent(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            title = title,
            description = description,
            category = category.name,
            severity = severity.name,
            sourceDevice = sourceDevice,
            azimuthDeg = azimuthDeg,
            aiSummary = aiSummary,
            actionTaken = actionTaken,
            acknowledged = false,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now(),
        )
        _anomalies.value = listOf(ev) + _anomalies.value
        return Result.success(Unit)
    }

    override suspend fun updateAnomaly(
        userId: String,
        anomalyId: String,
        acknowledged: Boolean?,
        aiSummary: String?,
        actionTaken: String?,
    ): Result<Unit> {
        _anomalies.value = _anomalies.value.map { a ->
            if (a.id != anomalyId) a
            else a.copy(
                acknowledged = acknowledged ?: a.acknowledged,
                aiSummary = aiSummary ?: a.aiSummary,
                actionTaken = actionTaken ?: a.actionTaken,
                updatedAt = Timestamp.now(),
            )
        }
        return Result.success(Unit)
    }

    override suspend fun addAiLog(
        userId: String,
        prompt: String,
        reply: String,
        actionSummary: String,
        voiceInput: Boolean,
    ): Result<Unit> {
        val log = AiLogEntry(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            prompt = prompt,
            reply = reply,
            actionSummary = actionSummary,
            voiceInput = voiceInput,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now(),
        )
        _aiLogs.value = (_aiLogs.value + log).takeLast(40)
        return Result.success(Unit)
    }

    companion object {
        const val GUEST_UID = "guest_local_session"
    }
}
