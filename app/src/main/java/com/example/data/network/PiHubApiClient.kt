package com.example.data.network

import android.util.Log
import com.example.data.model.BleScanNode
import com.example.data.model.EngineHealth
import com.example.data.model.SerialLine
import com.example.data.model.TrafficPacket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "PiHubApiClient"

data class PiHealthStatus(
    val online: Boolean,
    val hubVersion: String = "2.0",
    val espNodesCount: Int = 0,
    val latencyMs: Long = 0L,
    val message: String = "Connected",
)

data class PiDeviceTelemetry(
    val id: String,
    val online: Boolean,
    val powerOn: Boolean?,
    val activated: Boolean?,
    val batteryPct: Int?,
    val charging: Boolean?,
    val volumeLevel: Int?,
    val mode: String?,
    val fanSpeed: Int?,
    val uvSterilizer: Boolean?,
    val aqi: Int?,
    val pm25: Int?,
    val vocIndex: Int?,
    val filterHealth: Int?,
    val temperatureC: Double?,
    val humidityPct: Int?,
    val organicFill: Int?,
    val recyclableFill: Int?,
    val hazardousFill: Int?,
    val lidOpen: Boolean?,
    val lastSortedCategory: String?,
    val odorAlert: Boolean?,
)

data class PiHubSnapshot(
    val hubOnline: Boolean,
    val cameraPan: Int,
    val cameraTilt: Int,
    val autoTrackWifi: Boolean,
    val wifiMotionDetected: Boolean,
    val wifiMotionAngle: Int,
    val wifiMotionDistanceM: Double,
    val sentryMode: String,
    val screenMessage: String,
    val screenMode: String,
    val screenBrightness: Int,
    val speakerVolume: Int,
    val micMuted: Boolean,
    val lightsOn: Boolean?,
    val fanLevel: Int?,
    val cpuLoadPct: Int?,
    val ramUsedGb: Double?,
    val vramUsedGb: Double?,
    val devices: List<PiDeviceTelemetry> = emptyList(),
)

data class PiDiagnosticsPayload(
    val serialLines: List<SerialLine> = emptyList(),
    val engines: List<EngineHealth> = emptyList(),
)

class PiHubApiClient(
    private val onTrafficPacket: ((TrafficPacket) -> Unit)? = null,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().removeSuffix("/")
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    private fun Request.Builder.withOptionalAuth(token: String): Request.Builder {
        if (token.isNotBlank()) {
            header("Authorization", "Bearer ${token.trim()}")
        }
        return this
    }

    private fun emitPacket(
        protocol: String,
        endpoint: String,
        direction: String,
        summary: String,
        ok: Boolean,
    ) {
        onTrafficPacket?.invoke(
            TrafficPacket(
                id = UUID.randomUUID().toString(),
                timestamp = timeFmt.format(Date()),
                protocol = protocol,
                endpoint = endpoint,
                direction = direction,
                summary = summary,
                ok = ok,
            )
        )
    }

    suspend fun checkHealth(baseUrl: String, authToken: String): Result<PiHealthStatus> =
        withContext(Dispatchers.IO) {
            val endpoint = "${normalizeBaseUrl(baseUrl)}/api/health"
            try {
                val start = System.currentTimeMillis()
                val req = Request.Builder().url(endpoint).withOptionalAuth(authToken).get().build()
                client.newCall(req).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    if (!resp.isSuccessful) {
                        emitPacket("HTTP", "/api/health", "RX", "HTTP ${resp.code}", false)
                        return@withContext Result.failure(IllegalStateException("Hub returned HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string().orEmpty()
                    val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                    emitPacket("HTTP", "/api/health", "RX", "200 OK (${elapsed}ms)", true)
                    Result.success(
                        PiHealthStatus(
                            online = true,
                            hubVersion = json.optString("version", "2.0"),
                            espNodesCount = json.optInt("esp_nodes", 5),
                            latencyMs = elapsed,
                            message = json.optString("status", "Nexa Raspberry Pi Hub Online")
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Pi Hub health check failed: ${e.message}")
                emitPacket("HTTP", "/api/health", "ERR", e.message ?: "Timeout", false)
                Result.failure(e)
            }
        }

    suspend fun fetchState(baseUrl: String, authToken: String): Result<PiHubSnapshot> =
        withContext(Dispatchers.IO) {
            try {
                val url = "${normalizeBaseUrl(baseUrl)}/api/state"
                val req = Request.Builder().url(url).withOptionalAuth(authToken).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        emitPacket("HTTP", "/api/state", "RX", "HTTP ${resp.code}", false)
                        return@withContext Result.failure(IllegalStateException("Hub state HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val hub = json.optJSONObject("hub") ?: json
                    val wifi = hub.optJSONObject("wifi_radar") ?: JSONObject()
                    val cam = hub.optJSONObject("camera") ?: JSONObject()
                    val screen = hub.optJSONObject("screen") ?: JSONObject()
                    val audio = hub.optJSONObject("audio") ?: JSONObject()
                    val sys = hub.optJSONObject("system") ?: JSONObject()

                    val devArray = json.optJSONArray("devices") ?: JSONArray()
                    val devices = (0 until devArray.length()).mapNotNull { idx ->
                        val d = devArray.optJSONObject(idx) ?: return@mapNotNull null
                        PiDeviceTelemetry(
                            id = d.optString("id"),
                            online = d.optBoolean("online", true),
                            powerOn = if (d.has("power_on")) d.optBoolean("power_on") else null,
                            activated = if (d.has("activated")) d.optBoolean("activated") else null,
                            batteryPct = if (d.has("battery_pct")) d.optInt("battery_pct") else null,
                            charging = if (d.has("charging")) d.optBoolean("charging") else null,
                            volumeLevel = if (d.has("volume_level")) d.optInt("volume_level") else null,
                            mode = d.optString("mode").takeIf { it.isNotBlank() },
                            fanSpeed = if (d.has("fan_speed")) d.optInt("fan_speed") else null,
                            uvSterilizer = if (d.has("uv_sterilizer")) d.optBoolean("uv_sterilizer") else null,
                            aqi = if (d.has("aqi")) d.optInt("aqi") else null,
                            pm25 = if (d.has("pm25")) d.optInt("pm25") else null,
                            vocIndex = if (d.has("voc_index")) d.optInt("voc_index") else null,
                            filterHealth = if (d.has("filter_health")) d.optInt("filter_health") else null,
                            temperatureC = if (d.has("temperature_c")) d.optDouble("temperature_c") else null,
                            humidityPct = if (d.has("humidity_pct")) d.optInt("humidity_pct") else null,
                            organicFill = if (d.has("organic_fill")) d.optInt("organic_fill") else null,
                            recyclableFill = if (d.has("recyclable_fill")) d.optInt("recyclable_fill") else null,
                            hazardousFill = if (d.has("hazardous_fill")) d.optInt("hazardous_fill") else null,
                            lidOpen = if (d.has("lid_open")) d.optBoolean("lid_open") else null,
                            lastSortedCategory = d.optString("last_sorted_category").takeIf { it.isNotBlank() },
                            odorAlert = if (d.has("odor_alert")) d.optBoolean("odor_alert") else null,
                        )
                    }

                    emitPacket("HTTP", "/api/state", "RX", "Synced ${devices.size} nodes", true)
                    Result.success(
                        PiHubSnapshot(
                            hubOnline = true,
                            cameraPan = cam.optInt("pan", hub.optInt("camera_pan", 90)),
                            cameraTilt = cam.optInt("tilt", hub.optInt("camera_tilt", 90)),
                            autoTrackWifi = wifi.optBoolean("auto_track", hub.optBoolean("auto_track_wifi", true)),
                            wifiMotionDetected = wifi.optBoolean("motion_detected", false),
                            wifiMotionAngle = wifi.optInt("angle_deg", 0),
                            wifiMotionDistanceM = wifi.optDouble("distance_m", 0.0),
                            sentryMode = hub.optString("sentry_mode", "HOME"),
                            screenMessage = screen.optString("message", "Nexa Home Ready"),
                            screenMode = screen.optString("mode", "DASHBOARD"),
                            screenBrightness = screen.optInt("brightness", 80),
                            speakerVolume = audio.optInt("volume", 65),
                            micMuted = audio.optBoolean("mic_muted", false),
                            lightsOn = if (hub.has("lights_on")) hub.optBoolean("lights_on") else null,
                            fanLevel = if (hub.has("fan_level")) hub.optInt("fan_level") else null,
                            cpuLoadPct = if (sys.has("cpu_load_pct")) sys.optInt("cpu_load_pct") else null,
                            ramUsedGb = if (sys.has("ram_used_gb")) sys.optDouble("ram_used_gb") else null,
                            vramUsedGb = if (sys.has("vram_used_gb")) sys.optDouble("vram_used_gb") else null,
                            devices = devices,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitPacket("HTTP", "/api/state", "ERR", e.message ?: "State fetch failed", false)
                Result.failure(e)
            }
        }

    suspend fun moveCamera(
        baseUrl: String,
        authToken: String,
        pan: Int,
        tilt: Int,
        autoTrackWifi: Boolean,
        servoMode: String = "POSITIONAL_180",
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/camera/move",
        JSONObject().apply {
            put("pan", pan.coerceIn(-180, 180))
            put("tilt", tilt.coerceIn(-45, 180))
            put("auto_track_wifi", autoTrackWifi)
            put("servo_mode", servoMode)
        },
        protocol = "MQTT/HTTP"
    )

    suspend fun sendCameraStreamControl(
        baseUrl: String,
        authToken: String,
        active: Boolean,
        source: String,
        servoMode: String,
        faceFollow: Boolean,
        handGestures: Boolean,
        invertPan: Boolean,
        invertTilt: Boolean,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/camera/stream_control",
        JSONObject().apply {
            put("active", active)
            put("source", source)
            put("servo_mode", servoMode)
            put("face_follow", faceFollow)
            put("hand_gestures", handGestures)
            put("invert_pan", invertPan)
            put("invert_tilt", invertTilt)
        }
    )

    suspend fun sendMotorDrive(
        baseUrl: String,
        authToken: String,
        direction: String,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/motor",
        JSONObject().apply {
            put("direction", direction)
            put("link", "pi_esp32_hub")
        },
        protocol = "PI/ESP32"
    )

    suspend fun updateScreen(
        baseUrl: String,
        authToken: String,
        message: String,
        mode: String,
        brightness: Int,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/screen",
        JSONObject().apply {
            put("message", message)
            put("mode", mode)
            put("brightness", brightness.coerceIn(0, 100))
        }
    )

    suspend fun sendAudioCommand(
        baseUrl: String,
        authToken: String,
        action: String,
        ttsText: String? = null,
        volume: Int,
        micMuted: Boolean,
        speakerMuted: Boolean = false,
        micActive: Boolean = true,
        micGain: Int = 72,
        micDevice: String = "USB Array Mic",
        wakeWordEnabled: Boolean = true,
        wakeWordPhrase: String = "Hey NEXA",
        wakeWordSensitivity: Int = 75,
        voiceLanguage: String = "en-US",
        voiceSpeechRate: Double = 1.0,
        voicePitch: Double = 1.0,
        voiceAutoSpeak: Boolean = true,
        voiceContinuousMode: Boolean = false,
        voiceResponseStyle: String = "Balanced",
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/audio",
        JSONObject().apply {
            put("action", action)
            if (!ttsText.isNullOrBlank()) put("tts_text", ttsText)
            put("volume", volume.coerceIn(0, 100))
            put("mic_muted", micMuted)
            put("speaker_muted", speakerMuted)
            put("mic_active", micActive)
            put("mic_gain", micGain.coerceIn(0, 100))
            put("mic_device", micDevice)
            put("wake_word", wakeWordEnabled)
            put("wake_word_phrase", wakeWordPhrase)
            put("wake_word_sensitivity", wakeWordSensitivity.coerceIn(0, 100))
            put("voice_language", voiceLanguage)
            put("speech_rate", voiceSpeechRate.coerceIn(0.5, 2.0))
            put("pitch", voicePitch.coerceIn(0.5, 2.0))
            put("auto_speak", voiceAutoSpeak)
            put("continuous_mode", voiceContinuousMode)
            put("response_style", voiceResponseStyle)
        }
    )

    suspend fun sendMediaCommand(
        baseUrl: String,
        authToken: String,
        action: String,
        folderLabel: String? = null,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/media/control",
        JSONObject().apply {
            put("action", action)
            if (!folderLabel.isNullOrBlank()) put("folder", folderLabel)
        }
    )

    suspend fun sendAlarmSync(
        baseUrl: String,
        authToken: String,
        action: String,
        timeHm: String,
        label: String,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/alarms",
        JSONObject().apply {
            put("action", action)
            put("time_hm", timeHm)
            put("label", label)
        }
    )

    suspend fun sendLedStudioCommand(
        baseUrl: String,
        authToken: String,
        colorHex: String,
        preset: String,
        brightness: Int,
        computeAccelerator: String,
        autoAqiRules: Boolean,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/studio",
        JSONObject().apply {
            put("led_color_hex", colorHex)
            put("led_preset", preset)
            put("led_brightness", brightness.coerceIn(0, 100))
            put("compute_accelerator", computeAccelerator)
            put("auto_aqi_rules", autoAqiRules)
        },
        protocol = "MQTT/LED"
    )

    suspend fun sendVisionModelCommand(
        baseUrl: String,
        authToken: String,
        running: Boolean,
        modelName: String,
        autoOpenBin: Boolean,
        captureScan: Boolean = false,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/vision/model",
        JSONObject().apply {
            put("running", running)
            put("model", modelName)
            put("auto_open_bin", autoOpenBin)
            put("capture_scan", captureScan)
        }
    )

    suspend fun setSentryMode(
        baseUrl: String,
        authToken: String,
        sentryMode: String,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/hub/sentry",
        JSONObject().apply {
            put("sentry_mode", sentryMode)
        }
    )

    suspend fun sendDeviceCommand(
        baseUrl: String,
        authToken: String,
        deviceId: String,
        payload: Map<String, Any>,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/devices/$deviceId/command",
        JSONObject(payload),
        protocol = "MQTT"
    )

    suspend fun connectMqtt(
        baseUrl: String,
        authToken: String,
        mqttHost: String,
        mqttPort: Int,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/mqtt/connect",
        JSONObject().apply {
            put("host", mqttHost)
            put("port", mqttPort)
        },
        protocol = "MQTT"
    )

    suspend fun startLocalServer(
        baseUrl: String,
        authToken: String,
        localApiPort: Int,
        allowLanAccess: Boolean,
    ): Result<Unit> = postJson(
        baseUrl,
        authToken,
        "/api/server/start",
        JSONObject().apply {
            put("port", localApiPort)
            put("allow_lan", allowLanAccess)
        }
    )

    suspend fun scanBleNodes(baseUrl: String, authToken: String): Result<List<BleScanNode>> =
        withContext(Dispatchers.IO) {
            val path = "/api/ble/scan"
            try {
                val url = "${normalizeBaseUrl(baseUrl)}$path"
                val req = Request.Builder().url(url).withOptionalAuth(authToken).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        emitPacket("BLE", path, "RX", "HTTP ${resp.code}", false)
                        return@withContext Result.failure(IllegalStateException("BLE scan HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string().orEmpty()
                    val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()
                    val arr = json.optJSONArray("devices") ?: JSONArray()
                    val list = (0 until arr.length()).mapNotNull { i ->
                        val item = arr.optJSONObject(i) ?: return@mapNotNull null
                        BleScanNode(
                            name = item.optString("name", "ESP32-BLE"),
                            address = item.optString("address", "00:00:00:00:00:00"),
                            rssiDbm = item.optInt("rssi", -68),
                            nodeHint = item.optString("hint", "ESP32 Node"),
                        )
                    }
                    emitPacket("BLE", path, "RX", "Found ${list.size} BLE nodes", true)
                    Result.success(list)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitPacket("BLE", path, "ERR", e.message ?: "Scan error", false)
                Result.failure(e)
            }
        }

    suspend fun sendSerialCommand(baseUrl: String, authToken: String, command: String): Result<String> =
        withContext(Dispatchers.IO) {
            val path = "/api/serial/command"
            try {
                val url = "${normalizeBaseUrl(baseUrl)}$path"
                val req = Request.Builder()
                    .url(url)
                    .withOptionalAuth(authToken)
                    .post(JSONObject().put("command", command).toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        emitPacket("SERIAL", path, "ERR", "HTTP ${resp.code}", false)
                        return@withContext Result.failure(IllegalStateException("Serial HTTP ${resp.code}"))
                    }
                    val reply = resp.body?.string().orEmpty().ifBlank { "OK" }
                    emitPacket("SERIAL", path, "TX/RX", "$command -> ${reply.take(40)}", true)
                    Result.success(reply)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitPacket("SERIAL", path, "ERR", e.message ?: "Serial failed", false)
                Result.failure(e)
            }
        }

    suspend fun checkOllama(ollamaUrl: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            val url = "${normalizeBaseUrl(ollamaUrl)}/api/tags"
            try {
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        emitPacket("OLLAMA", "/api/tags", "RX", "HTTP ${resp.code}", false)
                        return@withContext Result.failure(IllegalStateException("Ollama HTTP ${resp.code}"))
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val models = json.optJSONArray("models") ?: JSONArray()
                    val names = (0 until models.length()).mapNotNull { i ->
                        models.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }
                    }
                    emitPacket("OLLAMA", "/api/tags", "RX", "Online (${names.size} models)", true)
                    Result.success(names)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitPacket("OLLAMA", "/api/tags", "ERR", e.message ?: "Unreachable", false)
                Result.failure(e)
            }
        }

    suspend fun startOllama(baseUrl: String, authToken: String): Result<Unit> =
        postJson(baseUrl, authToken, "/api/ollama/start", JSONObject(), protocol = "OLLAMA")

    suspend fun pullOllamaModel(ollamaUrl: String, model: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val url = "${normalizeBaseUrl(ollamaUrl)}/api/pull"
            try {
                val body = JSONObject().put("name", model).put("stream", false)
                val req = Request.Builder()
                    .url(url)
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        emitPacket("OLLAMA", "/api/pull", "ERR", "HTTP ${resp.code}", false)
                        return@withContext Result.failure(IllegalStateException("Pull HTTP ${resp.code}"))
                    }
                    emitPacket("OLLAMA", "/api/pull", "TX", "Pulled $model", true)
                    Result.success(Unit)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitPacket("OLLAMA", "/api/pull", "ERR", e.message ?: "Pull error", false)
                Result.failure(e)
            }
        }

    suspend fun fetchDiagnosticsPayload(baseUrl: String, authToken: String): Result<PiDiagnosticsPayload> =
        withContext(Dispatchers.IO) {
            val path = "/api/diagnostics"
            try {
                val url = "${normalizeBaseUrl(baseUrl)}$path"
                val req = Request.Builder().url(url).withOptionalAuth(authToken).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Diagnostics HTTP ${resp.code}"))
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val serialArr = json.optJSONArray("serial") ?: JSONArray()
                    val serial = (0 until serialArr.length()).mapNotNull { i ->
                        val s = serialArr.optJSONObject(i) ?: return@mapNotNull null
                        SerialLine(
                            timestamp = s.optString("ts", timeFmt.format(Date())),
                            port = s.optString("port", "/dev/ttyACM0"),
                            line = s.optString("line", "")
                        )
                    }
                    val engArr = json.optJSONArray("engines") ?: JSONArray()
                    val engines = (0 until engArr.length()).mapNotNull { i ->
                        val e = engArr.optJSONObject(i) ?: return@mapNotNull null
                        EngineHealth(
                            name = e.optString("name", "Engine"),
                            engineType = e.optString("type", "Runtime"),
                            running = e.optBoolean("running", false),
                            detail = e.optString("detail", "")
                        )
                    }
                    Result.success(PiDiagnosticsPayload(serialLines = serial, engines = engines))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchCameraSnapshotBytes(baseUrl: String, authToken: String): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            try {
                val url = "${normalizeBaseUrl(baseUrl)}/api/hub/camera/snapshot"
                val req = Request.Builder().url(url).withOptionalAuth(authToken).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Snapshot HTTP ${resp.code}"))
                    }
                    val bytes = resp.body?.bytes()
                    if (bytes == null || bytes.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("Empty camera frame"))
                    }
                    Result.success(bytes)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun postJson(
        baseUrl: String,
        authToken: String,
        path: String,
        bodyJson: JSONObject,
        protocol: String = "HTTP",
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val url = "${normalizeBaseUrl(baseUrl)}$path"
            val req = Request.Builder()
                .url(url)
                .withOptionalAuth(authToken)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    emitPacket(protocol, path, "TX", "HTTP ${resp.code}", false)
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code} at $path"))
                }
                emitPacket(protocol, path, "TX", bodyJson.toString().take(54), true)
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emitPacket(protocol, path, "ERR", e.message ?: "Network error", false)
            Result.failure(e)
        }
    }
}
