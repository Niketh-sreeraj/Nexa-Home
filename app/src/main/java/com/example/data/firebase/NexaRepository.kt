package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AiLogEntry
import com.example.data.model.AlarmEntry
import com.example.data.model.AnomalyCategory
import com.example.data.model.AnomalyEvent
import com.example.data.model.AnomalySeverity
import com.example.data.model.DeviceType
import com.example.data.model.HubConfig
import com.example.data.model.ScreenMode
import com.example.data.model.SentryMode
import com.example.data.model.SmartDevice
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : NexaDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    override fun observeHubConfig(userId: String): Flow<HubConfig?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Mismatched userId" }
        val docRef = db.collection("users").document(uid).collection("hubConfig").document("primary")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(HubConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path, uid)
                    throw error
                }
        )
    }

    override fun observeDevices(userId: String): Flow<List<SmartDevice>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Mismatched userId" }
        val colRef = db.collection("users").document(uid).collection("devices")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SmartDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filterNot { it.deviceType == "ARDUINO_UNO" || it.id == "arduino_uno" }
                        .sortedBy { deviceSortOrder(it.deviceType, it.name) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    override fun observeAlarms(userId: String): Flow<List<AlarmEntry>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Mismatched userId" }
        val colRef = db.collection("users").document(uid).collection("alarms")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AlarmEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.timeHm }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    override fun observeAnomalies(userId: String): Flow<List<AnomalyEvent>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Mismatched userId" }
        val colRef = db.collection("users").document(uid).collection("anomalies")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AnomalyEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    override fun observeAiLogs(userId: String): Flow<List<AiLogEntry>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Mismatched userId" }
        val colRef = db.collection("users").document(uid).collection("aiLogs")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING).limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AiLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    private fun deviceSortOrder(type: String, name: String): String {
        val rank = when (DeviceType.fromRaw(type)) {
            DeviceType.PI_ESP32_HUB -> "0"
            DeviceType.WASTE_BIN -> "1"
            DeviceType.AIR_PURIFIER -> "2"
            DeviceType.CUSTOM_ESP32 -> "3"
        }
        return "$rank-$name"
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    override suspend fun ensureHouseholdInitialized(userId: String): Result<Unit> {
        var docPath = "users/$userId/hubConfig/primary"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val userDoc = db.collection("users").document(uid)
            val hubRef = userDoc.collection("hubConfig").document("primary")
            docPath = hubRef.path
            val hubSnap = hubRef.get().await()
            if (!hubSnap.exists()) {
                val defaultHub = HubConfig(
                    userId = uid,
                    hubName = "Nexa Living Hub",
                    piBaseUrl = "http://192.168.1.40:8000",
                    hubOnline = false,
                    autoTrackWifi = true,
                    sentryMode = SentryMode.HOME.name,
                    screenMessage = "Nexa Home Ready",
                    screenMode = ScreenMode.DASHBOARD.name,
                )
                hubRef.set(defaultHub.toCreateMap(uid)).await()
            } else if (!hubSnap.contains("wakeWordPhrase")) {
                hubRef.update(
                    mapOf(
                        "wakeWordPhrase" to "Hey NEXA",
                        "wakeWordSensitivity" to 75,
                        "voiceLanguage" to "en-US",
                        "voiceSpeechRate" to 1.0,
                        "voicePitch" to 1.0,
                        "voiceAutoSpeak" to true,
                        "voiceContinuousMode" to false,
                        "voiceResponseStyle" to "Balanced",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val devicesRef = userDoc.collection("devices")
            val existingIds = devicesRef.get().await().documents.map { it.id }.toSet()

            // Remove deprecated separate Arduino Uno / unmerged Pi + ESP32-S3 docs
            listOf("arduino_uno", "hub_esp32_s3", "raspberry_pi_8gb").forEach { legacyId ->
                if (legacyId in existingIds) {
                    runCatching { devicesRef.document(legacyId).delete().await() }
                }
            }

            val defaults = defaultCombinedHardwareNodes(uid)
            defaults.forEach { (docId, device) ->
                if (docId !in existingIds) {
                    docPath = devicesRef.document(docId).path
                    devicesRef.document(docId).set(device.toCreateMap(uid)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateHubFields(userId: String, fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/$userId/hubConfig/primary"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val hubRef = db.collection("users").document(uid).collection("hubConfig").document("primary")
            docPath = hubRef.path
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            hubRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateDeviceFields(userId: String, deviceId: String, fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(deviceId.isNotBlank()) { "Device ID must not be blank" }
            val devRef = db.collection("users").document(uid).collection("devices").document(deviceId)
            docPath = devRef.path
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            devRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addCustomEspDevice(
        userId: String,
        name: String,
        room: String,
        espNodeIp: String,
        deviceType: DeviceType,
        supportsAudio: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId/devices"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val trimmedName = name.trim().take(50)
            val trimmedRoom = room.trim().take(40)
            require(trimmedName.isNotEmpty()) { "Device name cannot be empty" }
            require(trimmedRoom.isNotEmpty()) { "Room cannot be empty" }

            val devRef = db.collection("users").document(uid).collection("devices").document()
            docPath = devRef.path
            val device = SmartDevice(
                userId = uid,
                name = trimmedName,
                room = trimmedRoom,
                deviceType = deviceType.name,
                espNodeIp = espNodeIp.trim().take(64),
                online = false,
                powerOn = false,
                activated = true,
                batteryPct = 100,
                charging = true,
                volumeLevel = if (supportsAudio) 60 else 0,
                supportsAudio = supportsAudio,
                mode = "ACTIVE",
            )
            devRef.set(device.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteDevice(userId: String, deviceId: String): Result<Unit> {
        var docPath = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val devRef = db.collection("users").document(uid).collection("devices").document(deviceId)
            docPath = devRef.path
            devRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addAlarm(userId: String, timeHm: String, label: String): Result<Unit> {
        var docPath = "users/$userId/alarms"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanTime = timeHm.trim().take(8).ifBlank { "07:30" }
            val cleanLabel = label.trim().take(60).ifBlank { "Hub Alarm" }
            val alarmRef = db.collection("users").document(uid).collection("alarms").document()
            docPath = alarmRef.path
            val payload = mapOf(
                "userId" to uid,
                "timeHm" to cleanTime,
                "label" to cleanLabel,
                "enabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            alarmRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateAlarmEnabled(userId: String, alarmId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/$userId/alarms/$alarmId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val alarmRef = db.collection("users").document(uid).collection("alarms").document(alarmId)
            docPath = alarmRef.path
            alarmRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAlarm(userId: String, alarmId: String): Result<Unit> {
        var docPath = "users/$userId/alarms/$alarmId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val alarmRef = db.collection("users").document(uid).collection("alarms").document(alarmId)
            docPath = alarmRef.path
            alarmRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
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
        var docPath = "users/$userId/anomalies"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val anomRef = db.collection("users").document(uid).collection("anomalies").document()
            docPath = anomRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(80).ifBlank { "Anomaly Alert" },
                "description" to description.trim().take(400).ifBlank { "Sensor threshold exceeded." },
                "category" to category.name,
                "severity" to severity.name,
                "sourceDevice" to sourceDevice.trim().take(60).ifBlank { "Nexa Hub" },
                "azimuthDeg" to azimuthDeg.coerceIn(0, 359),
                "aiSummary" to aiSummary.trim().take(500),
                "actionTaken" to actionTaken.trim().take(200),
                "acknowledged" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            anomRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateAnomaly(
        userId: String,
        anomalyId: String,
        acknowledged: Boolean?,
        aiSummary: String?,
        actionTaken: String?,
    ): Result<Unit> {
        var docPath = "users/$userId/anomalies/$anomalyId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val anomRef = db.collection("users").document(uid).collection("anomalies").document(anomalyId)
            docPath = anomRef.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (acknowledged != null) updates["acknowledged"] = acknowledged
            if (aiSummary != null) updates["aiSummary"] = aiSummary.trim().take(500)
            if (actionTaken != null) updates["actionTaken"] = actionTaken.trim().take(200)
            anomRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addAiLog(
        userId: String,
        prompt: String,
        reply: String,
        actionSummary: String,
        voiceInput: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId/aiLogs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val logRef = db.collection("users").document(uid).collection("aiLogs").document()
            docPath = logRef.path
            val payload = mapOf(
                "userId" to uid,
                "prompt" to prompt.trim().take(500).ifBlank { "Voice command" },
                "reply" to reply.trim().take(2000).ifBlank { "Done." },
                "actionSummary" to actionSummary.trim().take(200),
                "voiceInput" to voiceInput,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            logRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
