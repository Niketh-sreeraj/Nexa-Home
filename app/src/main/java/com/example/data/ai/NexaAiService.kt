package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AnomalyEvent
import com.example.data.model.HubConfig
import com.example.data.model.NexaAiModelProfile
import com.example.data.model.SmartDevice
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NexaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class NexaAiCommandResult(
    val reply: String,
    val actionType: String,
    val actionSummary: String,
    val cameraPan: Int?,
    val cameraTilt: Int?,
    val autoTrackWifi: Boolean?,
    val lightsOn: Boolean?,
    val fanLevel: Int?,
    val purifierPower: Boolean?,
    val purifierMode: String?,
    val purifierFanSpeed: Int?,
    val binLidOpen: Boolean?,
    val binSortedCategory: String?,
    val screenMessage: String?,
    val sentryMode: String?,
    val scene: String?,
    val targetDeviceName: String?,
    val targetActivate: Boolean?,
)

class NexaAiService {

    private val nexaSystemInstruction = content {
        text(
            "You are Nexa AI, the built-in intelligence of the Nexa Home ecosystem. " +
                "The household runs on a unified Raspberry Pi 8 GB + Hub ESP32-S3 Master Hub " +
                "(with movable 0..180 deg pan-tilt camera, Wi-Fi CSI motion radar, mic/speaker intercom, addressable status LEDs, and display screen), " +
                "a Smart Air Purifier ESP32, and a Smart AI Waste Segregation Bin ESP32. " +
                "Adapt your response style to the selected routing profile (`hub-answer`, `hub-router`, `hub-gadget`, `hub-waste`) " +
                "and the user's preferred Voice Response Style (Concise = 1 short sentence, Balanced = 1-2 crisp sentences, Detailed = helpful breakdown). " +
                "Always answer accurately and safely using the live telemetry provided. " +
                "When the user asks to control lights, fan level (0..3), air purifier, waste bin lid, " +
                "camera gimbal (0..180 deg), sentry mode, scenes, or any ESP32/Pi Hub node, populate the structured action fields. " +
                "When inspecting an image for waste segregation, classify it as ORGANIC, RECYCLABLE, or HAZARDOUS."
        )
    }

    private val actionSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Concise conversational reply to show and speak to the user"),
            "actionType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "MOVE_CAMERA",
                    "CONTROL_LIGHTS",
                    "CONTROL_FAN",
                    "CONTROL_PURIFIER",
                    "CONTROL_WASTE_BIN",
                    "CONTROL_GADGET",
                    "UPDATE_HUB_SCREEN",
                    "SET_SENTRY_MODE",
                    "ACTIVATE_SCENE"
                ),
                description = "Hardware action to execute, or NONE for informational answers"
            ),
            "actionSummary" to Schema.string(description = "Short human-readable badge like 'Purifier -> TURBO' or empty string"),
            "cameraPan" to Schema.integer(description = "Target pan angle 0..180 (90 center)", nullable = true),
            "cameraTilt" to Schema.integer(description = "Target tilt angle 0..180 (90 center)", nullable = true),
            "autoTrackWifi" to Schema.boolean(description = "Enable/disable Wi-Fi motion auto-tracking", nullable = true),
            "lightsOn" to Schema.boolean(description = "Turn household lights on or off", nullable = true),
            "fanLevel" to Schema.integer(description = "Quick fan speed level 0 (OFF) to 3", nullable = true),
            "purifierPower" to Schema.boolean(description = "Purifier power on/off", nullable = true),
            "purifierMode" to Schema.enumeration(
                values = listOf("AUTO_AI", "TURBO", "SLEEP", "ECO"),
                description = "Purifier operating mode",
            ),
            "purifierFanSpeed" to Schema.integer(description = "Purifier fan speed 0..100", nullable = true),
            "binLidOpen" to Schema.boolean(description = "Open or close smart waste bin lid", nullable = true),
            "binSortedCategory" to Schema.string(description = "Classified waste category e.g. RECYCLABLE, ORGANIC, HAZARDOUS", nullable = true),
            "screenMessage" to Schema.string(description = "Text to display on the Nexa Hub screen", nullable = true),
            "sentryMode" to Schema.enumeration(
                values = listOf("DISARMED", "HOME", "AWAY"),
                description = "Security surveillance mode",
            ),
            "scene" to Schema.enumeration(
                values = listOf("HOME", "AWAY", "SLEEP", "ECO"),
                description = "Smart home scene",
            ),
            "targetDeviceName" to Schema.string(description = "Target hardware node name when toggling a specific gadget", nullable = true),
            "targetActivate" to Schema.boolean(description = "Activate/enable switch state for target gadget", nullable = true),
        ),
        optionalProperties = listOf(
            "cameraPan",
            "cameraTilt",
            "autoTrackWifi",
            "lightsOn",
            "fanLevel",
            "purifierPower",
            "purifierMode",
            "purifierFanSpeed",
            "binLidOpen",
            "binSortedCategory",
            "screenMessage",
            "sentryMode",
            "scene",
            "targetDeviceName",
            "targetActivate",
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = actionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = nexaSystemInstruction,
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = nexaSystemInstruction,
        )
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = nexaSystemInstruction,
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = nexaSystemInstruction,
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun processAssistantCommand(
        userPrompt: String,
        hubConfig: HubConfig,
        devices: List<SmartDevice>,
        anomalies: List<AnomalyEvent>,
        modelProfile: NexaAiModelProfile = NexaAiModelProfile.HUB_ROUTER,
        allowWebSearch: Boolean = false,
        attachedImage: Bitmap? = null,
    ): NexaAiCommandResult {
        val contextSummary = buildHomeContext(hubConfig, devices, anomalies)
        val promptContent = content {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(
                "PROFILE: ${modelProfile.id} (${modelProfile.roleHint})\n" +
                    "VOICE_PREFERENCES: wake_word='${hubConfig.wakeWordPhrase}', style='${hubConfig.voiceResponseStyle}', language='${hubConfig.voiceLanguage}'\n" +
                    "WEB_SEARCH_ALLOWED: $allowWebSearch\n\n" +
                    "LIVE HOME TELEMETRY:\n$contextSummary\n\nUSER REQUEST:\n$userPrompt"
            )
        }

        val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Nexa AI returned an empty response.")
        }

        val json = JSONObject(jsonString)
        return NexaAiCommandResult(
            reply = json.optString("reply", "Done."),
            actionType = json.optString("actionType", "NONE"),
            actionSummary = json.optString("actionSummary", ""),
            cameraPan = if (json.has("cameraPan") && !json.isNull("cameraPan")) json.optInt("cameraPan") else null,
            cameraTilt = if (json.has("cameraTilt") && !json.isNull("cameraTilt")) json.optInt("cameraTilt") else null,
            autoTrackWifi = if (json.has("autoTrackWifi") && !json.isNull("autoTrackWifi")) json.optBoolean("autoTrackWifi") else null,
            lightsOn = if (json.has("lightsOn") && !json.isNull("lightsOn")) json.optBoolean("lightsOn") else null,
            fanLevel = if (json.has("fanLevel") && !json.isNull("fanLevel")) json.optInt("fanLevel") else null,
            purifierPower = if (json.has("purifierPower") && !json.isNull("purifierPower")) json.optBoolean("purifierPower") else null,
            purifierMode = if (json.has("purifierMode") && !json.isNull("purifierMode")) json.optString("purifierMode") else null,
            purifierFanSpeed = if (json.has("purifierFanSpeed") && !json.isNull("purifierFanSpeed")) json.optInt("purifierFanSpeed") else null,
            binLidOpen = if (json.has("binLidOpen") && !json.isNull("binLidOpen")) json.optBoolean("binLidOpen") else null,
            binSortedCategory = if (json.has("binSortedCategory") && !json.isNull("binSortedCategory")) json.optString("binSortedCategory") else null,
            screenMessage = if (json.has("screenMessage") && !json.isNull("screenMessage")) json.optString("screenMessage") else null,
            sentryMode = if (json.has("sentryMode") && !json.isNull("sentryMode")) json.optString("sentryMode") else null,
            scene = if (json.has("scene") && !json.isNull("scene")) json.optString("scene") else null,
            targetDeviceName = if (json.has("targetDeviceName") && !json.isNull("targetDeviceName")) json.optString("targetDeviceName") else null,
            targetActivate = if (json.has("targetActivate") && !json.isNull("targetActivate")) json.optBoolean("targetActivate") else null,
        )
    }

    suspend fun analyzeAnomalyStream(
        anomaly: AnomalyEvent,
        hubConfig: HubConfig,
        devices: List<SmartDevice>,
        onPartialText: (String) -> Unit,
    ): String {
        val contextSummary = buildHomeContext(hubConfig, devices, listOf(anomaly))
        val prompt = """
            Analyze this Nexa Home alert/incident in 2-3 clear sentences and recommend one immediate safety or hardware action:
            - Title: ${anomaly.title}
            - Category: ${anomaly.category}
            - Severity: ${anomaly.severity}
            - Source Node: ${anomaly.sourceDevice}
            - Azimuth: ${anomaly.azimuthDeg} deg
            - Action Already Taken: ${anomaly.actionTaken}
            - Details: ${anomaly.description}

            Current Home Context:
            $contextSummary
        """.trimIndent()

        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun buildHomeContext(
        hub: HubConfig,
        devices: List<SmartDevice>,
        anomalies: List<AnomalyEvent>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Hub '${hub.hubName}': online=${hub.hubOnline}, lightsOn=${hub.lightsOn}, fanLevel=${hub.fanLevel}, " +
                "pan=${hub.cameraPan}deg, tilt=${hub.cameraTilt}deg (${hub.servoMode}), autoTrackWifi=${hub.autoTrackWifi}, " +
                "wifiMotion=${hub.wifiMotionDetected} (${hub.wifiMotionAngle}deg, ${hub.wifiMotionDistanceM}m), " +
                "sentry=${hub.sentryMode}, scene=${hub.activeScene}, led=${hub.ledPreset} (${hub.ledColorHex} @ ${hub.ledBrightness}%), " +
                "visionModel=${hub.visionModelName} running=${hub.visionModelRunning}, autoAqi=${hub.autoAqiRules}, volume=${hub.speakerVolume}%"
        )
        devices.forEach { d ->
            sb.appendLine(
                "Node '${d.name}' (${d.deviceType}, room=${d.room}): online=${d.online}, activated=${d.activated}, " +
                    "power=${d.powerOn}, battery=${d.batteryPct}% charging=${d.charging}, vol=${d.volumeLevel}%, mode=${d.mode}, " +
                    "aqi=${d.aqi}, pm25=${d.pm25}, voc=${d.vocIndex}, fan=${d.fanSpeed}%, temp=${d.temperatureC}C, hum=${d.humidityPct}%, " +
                    "binOrg=${d.organicFill}%, binRec=${d.recyclableFill}%, binHaz=${d.hazardousFill}%, lidOpen=${d.lidOpen}, lastSort='${d.lastSortedCategory}'"
            )
        }
        val activeAnomalies = anomalies.filter { !it.acknowledged }.take(5)
        if (activeAnomalies.isNotEmpty()) {
            sb.appendLine("Active Alerts (${activeAnomalies.size}):")
            activeAnomalies.forEach { a ->
                sb.appendLine(" - [${a.severity}] ${a.title}: ${a.description}")
            }
        }
        return sb.toString()
    }
}
