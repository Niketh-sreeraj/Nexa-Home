package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class DeviceType(val label: String) {
    PI_ESP32_HUB("Pi 8 GB + Hub ESP32-S3"),
    WASTE_BIN("Smart Bin ESP32"),
    AIR_PURIFIER("Air Purifier ESP32"),
    CUSTOM_ESP32("ESP32 Node");

    companion object {
        fun fromRaw(raw: String): DeviceType = when (raw) {
            "PI_ESP32_HUB", "HUB_ESP32_S3", "RASPBERRY_PI" -> PI_ESP32_HUB
            "WASTE_BIN" -> WASTE_BIN
            "AIR_PURIFIER" -> AIR_PURIFIER
            else -> CUSTOM_ESP32
        }
    }
}

enum class SentryMode(val label: String) {
    DISARMED("Disarmed"),
    HOME("Home Monitor"),
    AWAY("Away Armed");

    companion object {
        fun fromRaw(raw: String): SentryMode =
            entries.firstOrNull { it.name == raw } ?: HOME
    }
}

enum class ScreenMode(val label: String) {
    CLOCK_WEATHER("Clock & Weather"),
    DASHBOARD("Home Status"),
    MESSAGE("Custom Message"),
    CAMERA_PREVIEW("Camera View");

    companion object {
        fun fromRaw(raw: String): ScreenMode =
            entries.firstOrNull { it.name == raw } ?: DASHBOARD
    }
}

enum class HomeScene(val label: String) {
    HOME("Home"),
    AWAY("Away"),
    SLEEP("Sleep"),
    ECO("Eco");

    companion object {
        fun fromRaw(raw: String): HomeScene =
            entries.firstOrNull { it.name == raw } ?: HOME
    }
}

enum class AnomalyCategory(val label: String) {
    WIFI_INTRUSION("Wi-Fi Radar"),
    AIR_HAZARD("Air Hazard"),
    BIN_ALERT("Waste Bin"),
    FIRE_ALERT("Fire / Thermal"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String): AnomalyCategory =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class AnomalySeverity(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String): AnomalySeverity =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class NexaAiModelProfile(val id: String, val label: String, val roleHint: String) {
    HUB_ANSWER("hub-answer", "hub-answer", "Direct household Q&A & status"),
    HUB_ROUTER("hub-router", "hub-router", "Intent routing & multi-device commands"),
    HUB_GADGET("hub-gadget", "hub-gadget", "Pi 8 GB + Hub ESP32-S3, Bin & Purifier control"),
    HUB_WASTE("hub-waste", "hub-waste", "Waste segregation & .pt classification");

    companion object {
        fun fromId(id: String): NexaAiModelProfile =
            entries.firstOrNull { it.id == id } ?: HUB_ANSWER
    }
}

enum class LedStatusPreset(val label: String, val hex: String) {
    IDLE("Idle", "#00F5D4"),
    LISTENING("Listening", "#B366FF"),
    THINKING("Thinking", "#FF2E93"),
    MUTED("Muted", "#FF4D6D"),
}

@Keep
@IgnoreExtraProperties
data class HubConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val hubName: String = "Nexa Living Hub",
    val piBaseUrl: String = "http://192.168.1.40:8000",
    val hubAuthToken: String = "",
    val hubOnline: Boolean = false,
    val cameraPan: Int = 90,
    val cameraTilt: Int = 90,
    val autoTrackWifi: Boolean = true,
    val wifiMotionDetected: Boolean = false,
    val wifiMotionAngle: Int = 0,
    val wifiMotionDistanceM: Double = 0.0,
    val sentryMode: String = SentryMode.HOME.name,
    val screenMessage: String = "Nexa Home Ready",
    val screenMode: String = ScreenMode.DASHBOARD.name,
    val screenBrightness: Int = 80,
    val speakerVolume: Int = 65,
    val micMuted: Boolean = false,
    val activeScene: String = HomeScene.HOME.name,
    val lightsOn: Boolean = true,
    val fanLevel: Int = 1,
    val cameraSource: String = "Webcam 0",
    val cameraActive: Boolean = true,
    val servoMode: String = "POSITIONAL_180",
    val faceFollow: Boolean = false,
    val handGestures: Boolean = false,
    val invertPan: Boolean = false,
    val invertTilt: Boolean = false,
    val micInputDevice: String = "USB Array Mic",
    val micActive: Boolean = true,
    val micGain: Int = 72,
    val wakeWordEnabled: Boolean = true,
    val speakerMuted: Boolean = false,
    val musicFolderLabel: String = "No folder selected",
    val mediaPlaying: Boolean = false,
    val ledColorHex: String = "#B366FF",
    val ledPreset: String = "Listening",
    val ledBrightness: Int = 80,
    val computeAccelerator: String = "CPU",
    val autoAqiRules: Boolean = true,
    val visionModelRunning: Boolean = false,
    val visionModelName: String = ".pt CPU detector",
    val autoOpenBinOnDetect: Boolean = true,
    val wasteLogFolderLabel: String = "No folder selected",
    val cpuLoadPct: Int = 22,
    val ramUsedGb: Double = 2.6,
    val vramUsedGb: Double = 0.0,
    val mqttHost: String = "192.168.1.40",
    val mqttPort: Int = 1883,
    val httpBridgePort: Int = 8000,
    val esp32CameraUrl: String = "http://192.168.1.101:81/stream",
    val ollamaUrl: String = "http://192.168.1.50:11434",
    val ollamaModel: String = "qwen2.5:3b",
    val localApiPort: Int = 8001,
    val allowLanAccess: Boolean = true,
    val wakeWordPhrase: String = "Hey NEXA",
    val wakeWordSensitivity: Int = 75,
    val voiceLanguage: String = "en-US",
    val voiceSpeechRate: Double = 1.0,
    val voicePitch: Double = 1.0,
    val voiceAutoSpeak: Boolean = true,
    val voiceContinuousMode: Boolean = false,
    val voiceResponseStyle: String = "Balanced",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "hubName" to hubName.take(40).ifBlank { "Nexa Living Hub" },
        "piBaseUrl" to piBaseUrl.take(200),
        "hubAuthToken" to hubAuthToken.take(128),
        "hubOnline" to hubOnline,
        "cameraPan" to cameraPan.coerceIn(-180, 180),
        "cameraTilt" to cameraTilt.coerceIn(-45, 180),
        "autoTrackWifi" to autoTrackWifi,
        "wifiMotionDetected" to wifiMotionDetected,
        "wifiMotionAngle" to wifiMotionAngle.coerceIn(0, 359),
        "wifiMotionDistanceM" to wifiMotionDistanceM.coerceIn(0.0, 30.0),
        "sentryMode" to SentryMode.fromRaw(sentryMode).name,
        "screenMessage" to screenMessage.take(160),
        "screenMode" to ScreenMode.fromRaw(screenMode).name,
        "screenBrightness" to screenBrightness.coerceIn(0, 100),
        "speakerVolume" to speakerVolume.coerceIn(0, 100),
        "micMuted" to micMuted,
        "activeScene" to HomeScene.fromRaw(activeScene).name,
        "lightsOn" to lightsOn,
        "fanLevel" to fanLevel.coerceIn(0, 3),
        "cameraSource" to cameraSource.take(40),
        "cameraActive" to cameraActive,
        "servoMode" to servoMode.take(30),
        "faceFollow" to faceFollow,
        "handGestures" to handGestures,
        "invertPan" to invertPan,
        "invertTilt" to invertTilt,
        "micInputDevice" to micInputDevice.take(60),
        "micActive" to micActive,
        "micGain" to micGain.coerceIn(0, 100),
        "wakeWordEnabled" to wakeWordEnabled,
        "speakerMuted" to speakerMuted,
        "musicFolderLabel" to musicFolderLabel.take(160),
        "mediaPlaying" to mediaPlaying,
        "ledColorHex" to ledColorHex.take(16),
        "ledPreset" to ledPreset.take(30),
        "ledBrightness" to ledBrightness.coerceIn(0, 100),
        "computeAccelerator" to computeAccelerator.take(20),
        "autoAqiRules" to autoAqiRules,
        "visionModelRunning" to visionModelRunning,
        "visionModelName" to visionModelName.take(60),
        "autoOpenBinOnDetect" to autoOpenBinOnDetect,
        "wasteLogFolderLabel" to wasteLogFolderLabel.take(160),
        "cpuLoadPct" to cpuLoadPct.coerceIn(0, 100),
        "ramUsedGb" to ramUsedGb.coerceIn(0.0, 64.0),
        "vramUsedGb" to vramUsedGb.coerceIn(0.0, 64.0),
        "mqttHost" to mqttHost.take(120),
        "mqttPort" to mqttPort.coerceIn(1, 65535),
        "httpBridgePort" to httpBridgePort.coerceIn(1, 65535),
        "esp32CameraUrl" to esp32CameraUrl.take(200),
        "ollamaUrl" to ollamaUrl.take(200),
        "ollamaModel" to ollamaModel.take(60),
        "localApiPort" to localApiPort.coerceIn(1, 65535),
        "allowLanAccess" to allowLanAccess,
        "wakeWordPhrase" to wakeWordPhrase.take(40).ifBlank { "Hey NEXA" },
        "wakeWordSensitivity" to wakeWordSensitivity.coerceIn(0, 100),
        "voiceLanguage" to voiceLanguage.take(16).ifBlank { "en-US" },
        "voiceSpeechRate" to voiceSpeechRate.coerceIn(0.5, 2.0),
        "voicePitch" to voicePitch.coerceIn(0.5, 2.0),
        "voiceAutoSpeak" to voiceAutoSpeak,
        "voiceContinuousMode" to voiceContinuousMode,
        "voiceResponseStyle" to voiceResponseStyle.take(30).ifBlank { "Balanced" },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class SmartDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val room: String = "Living Room",
    val deviceType: String = DeviceType.CUSTOM_ESP32.name,
    val espNodeIp: String = "",
    val online: Boolean = false,
    val powerOn: Boolean = false,
    val activated: Boolean = true,
    val batteryPct: Int = 100,
    val charging: Boolean = true,
    val volumeLevel: Int = 60,
    val supportsAudio: Boolean = true,
    val mode: String = "AUTO_AI",
    val fanSpeed: Int = 0,
    val uvSterilizer: Boolean = false,
    val aqi: Int = 0,
    val pm25: Int = 0,
    val vocIndex: Int = 0,
    val filterHealth: Int = 100,
    val temperatureC: Double = 23.0,
    val humidityPct: Int = 46,
    val organicFill: Int = 0,
    val recyclableFill: Int = 0,
    val hazardousFill: Int = 0,
    val lidOpen: Boolean = false,
    val lastSortedCategory: String = "",
    val odorAlert: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.take(50).ifBlank { "ESP32 Node" },
        "room" to room.take(40).ifBlank { "Living Room" },
        "deviceType" to DeviceType.fromRaw(deviceType).name,
        "espNodeIp" to espNodeIp.take(64),
        "online" to online,
        "powerOn" to powerOn,
        "activated" to activated,
        "batteryPct" to batteryPct.coerceIn(0, 100),
        "charging" to charging,
        "volumeLevel" to volumeLevel.coerceIn(0, 100),
        "supportsAudio" to supportsAudio,
        "mode" to mode.take(30).ifBlank { "AUTO_AI" },
        "fanSpeed" to fanSpeed.coerceIn(0, 100),
        "uvSterilizer" to uvSterilizer,
        "aqi" to aqi.coerceIn(0, 500),
        "pm25" to pm25.coerceIn(0, 1000),
        "vocIndex" to vocIndex.coerceIn(0, 500),
        "filterHealth" to filterHealth.coerceIn(0, 100),
        "temperatureC" to temperatureC.coerceIn(-20.0, 80.0),
        "humidityPct" to humidityPct.coerceIn(0, 100),
        "organicFill" to organicFill.coerceIn(0, 100),
        "recyclableFill" to recyclableFill.coerceIn(0, 100),
        "hazardousFill" to hazardousFill.coerceIn(0, 100),
        "lidOpen" to lidOpen,
        "lastSortedCategory" to lastSortedCategory.take(40),
        "odorAlert" to odorAlert,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AlarmEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val timeHm: String = "07:30",
    val label: String = "Morning Wakeup",
    val enabled: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AnomalyEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = AnomalyCategory.SYSTEM.name,
    val severity: String = AnomalySeverity.MEDIUM.name,
    val sourceDevice: String = "Nexa Hub",
    val azimuthDeg: Int = 0,
    val aiSummary: String = "",
    val actionTaken: String = "",
    val acknowledged: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val reply: String = "",
    val actionSummary: String = "",
    val voiceInput: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class EnvSample(
    val timestampLabel: String,
    val tempC: Float,
    val humidityPct: Float,
    val aqi: Float,
)

data class TrafficPacket(
    val id: String,
    val timestamp: String,
    val protocol: String,
    val endpoint: String,
    val direction: String,
    val summary: String,
    val ok: Boolean,
)

data class SerialLine(
    val timestamp: String,
    val port: String,
    val line: String,
)

data class BleScanNode(
    val name: String,
    val address: String,
    val rssiDbm: Int,
    val nodeHint: String,
)

data class EngineHealth(
    val name: String,
    val engineType: String,
    val running: Boolean,
    val detail: String,
)

data class DiscoveredWifiDevice(
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int,
    val baseUrl: String,
    val deviceType: DeviceType,
    val discoverySource: String,
    val latencyMs: Long,
    val statusDetail: String,
)
