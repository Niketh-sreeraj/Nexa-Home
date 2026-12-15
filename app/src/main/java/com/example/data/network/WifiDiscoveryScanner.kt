package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import com.example.data.model.DeviceType
import com.example.data.model.DiscoveredWifiDevice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "WifiDiscoveryScanner"

data class WifiScanResult(
    val localIp: String?,
    val subnetPrefix: String?,
    val devices: List<DiscoveredWifiDevice>,
    val statusNote: String,
)

data class LocalWifiInfo(
    val connected: Boolean,
    val localIp: String?,
    val subnetPrefix: String?,
    val summary: String,
)

class WifiDiscoveryScanner {

    private val probeHttp = OkHttpClient.Builder()
        .connectTimeout(450, TimeUnit.MILLISECONDS)
        .readTimeout(650, TimeUnit.MILLISECONDS)
        .build()

    fun readLocalWifiInfo(context: Context): LocalWifiInfo {
        val ip = resolveLocalWifiIpv4(context)
        val prefix = ip?.substringBeforeLast('.')?.takeIf { it.count { ch -> ch == '.' } == 2 }
        return if (ip != null) {
            LocalWifiInfo(
                connected = true,
                localIp = ip,
                subnetPrefix = prefix,
                summary = "Local Wi-Fi Active • Phone IP $ip"
            )
        } else {
            LocalWifiInfo(
                connected = false,
                localIp = null,
                subnetPrefix = null,
                summary = "Not on Wi-Fi LAN • Connect phone to home Wi-Fi"
            )
        }
    }

    suspend fun probeHostReachable(host: String, port: Int = 80, timeoutMs: Int = 900): Long =
        withContext(Dispatchers.IO) {
            probeTcpPort(host, port, timeoutMs)
        }

    suspend fun scanSameWifi(
        context: Context,
        knownHosts: List<String> = emptyList(),
    ): WifiScanResult = withContext(Dispatchers.IO) {
        val localIp = resolveLocalWifiIpv4(context)
        val subnetPrefix = localIp?.substringBeforeLast('.')?.takeIf {
            it.count { ch -> ch == '.' } == 2
        }

        val discoveredMap = ConcurrentHashMap<String, DiscoveredWifiDevice>()

        // 1. mDNS / NSD discovery on the local Wi-Fi network
        discoverViaMdns(context, discoveredMap)

        // 2. Concurrent TCP + HTTP service probing across known IPs and the active Wi-Fi /24 subnet
        val candidateIps = LinkedHashSet<String>()
        knownHosts.forEach { raw ->
            val cleaned = raw.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore(':')
                .substringBefore('/')
            if (cleaned.count { it == '.' } == 3) {
                candidateIps.add(cleaned)
            }
        }
        if (subnetPrefix != null) {
            // Prioritize common Pi/ESP32 static/DHCP addresses, then scan 1..254
            listOf(40, 50, 100, 101, 102, 103, 104, 105, 110, 120, 150, 200).forEach { lastOctet ->
                candidateIps.add("$subnetPrefix.$lastOctet")
            }
            for (octet in 1..254) {
                candidateIps.add("$subnetPrefix.$octet")
            }
        }

        if (candidateIps.isNotEmpty()) {
            val semaphore = Semaphore(40)
            val portsToProbe = listOf(8000, 8081, 8001, 81, 80, 11434, 1883)
            coroutineScope {
                candidateIps.map { ip ->
                    async {
                        if (ip == localIp) return@async
                        semaphore.withPermit {
                            for (port in portsToProbe) {
                                val openMs = probeTcpPort(ip, port, timeoutMs = 240)
                                if (openMs >= 0L) {
                                    val device = identifyEndpoint(ip, port, openMs, "Wi-Fi Subnet Scan")
                                    discoveredMap.putIfAbsent("${device.ipAddress}:${device.port}", device)
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }

        val results = discoveredMap.values.sortedWith(
            compareBy<DiscoveredWifiDevice> { priorityOrder(it) }.thenBy { it.latencyMs }
        )

        val note = when {
            localIp == null -> "Connect this phone to Wi-Fi to scan local Nexa devices."
            results.isEmpty() -> "Scanned $subnetPrefix.0/24 from $localIp • No active Nexa ports found."
            else -> "Scanned $subnetPrefix.0/24 • Found ${results.size} endpoint(s) on same Wi-Fi"
        }

        WifiScanResult(
            localIp = localIp,
            subnetPrefix = subnetPrefix,
            devices = results,
            statusNote = note,
        )
    }

    private fun resolveLocalWifiIpv4(context: Context): String? {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return null
            val active = cm.activeNetwork ?: return null
            val caps = cm.getNetworkCapabilities(active)
            val isWifiOrEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
            val links = cm.getLinkProperties(active)?.linkAddresses.orEmpty()
            val ipv4 = links
                .mapNotNull { it.address as? Inet4Address }
                .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
            if (ipv4 != null && (isWifiOrEthernet || ipv4.startsWith("192.168.") || ipv4.startsWith("10."))) {
                ipv4
            } else {
                ipv4
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read active Wi-Fi IPv4", e)
            null
        }
    }

    private suspend fun discoverViaMdns(
        context: Context,
        out: ConcurrentHashMap<String, DiscoveredWifiDevice>,
    ) {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = try {
            wifiMgr?.createMulticastLock("nexa_mdns_scan")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "MulticastLock unavailable: ${e.message}")
            null
        }

        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        try {
            val serviceTypes = listOf("_http._tcp.", "_mqtt._tcp.")
            serviceTypes.forEach { serviceType ->
                val listener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String) {}
                    override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                        val nameLower = serviceInfo.serviceName.lowercase()
                        val relevant = listOf("nexa", "esp", "pi", "hub", "purifier", "bin", "waste", "ollama")
                            .any { it in nameLower }
                        if (!relevant) return

                        try {
                            @Suppress("DEPRECATION")
                            nsdManager.resolveService(
                                serviceInfo,
                                object : NsdManager.ResolveListener {
                                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                                        val host = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                            resolved.hostAddresses.firstOrNull { it is Inet4Address }?.hostAddress
                                        } else {
                                            @Suppress("DEPRECATION")
                                            resolved.host?.hostAddress
                                        } ?: return
                                        val port = resolved.port.takeIf { it > 0 } ?: 8000
                                        val type = inferTypeFromText(resolved.serviceName, port)
                                        val device = DiscoveredWifiDevice(
                                            id = "mdns_${host}_$port",
                                            name = resolved.serviceName.ifBlank { type.label },
                                            ipAddress = host,
                                            port = port,
                                            baseUrl = "http://$host:$port",
                                            deviceType = type,
                                            discoverySource = "mDNS (${resolved.serviceType.trimEnd('.')})",
                                            latencyMs = 12L,
                                            statusDetail = "Advertised on local Wi-Fi",
                                        )
                                        out["$host:$port"] = device
                                    }
                                }
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "mDNS resolve error: ${e.message}")
                        }
                    }

                    override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                    override fun onDiscoveryStopped(serviceType: String) {}
                    override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                    override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
                }
                try {
                    nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                    listeners.add(listener)
                } catch (e: Exception) {
                    Log.w(TAG, "mDNS start failed for $serviceType: ${e.message}")
                }
            }
            delay(1350L)
        } catch (e: CancellationException) {
            throw e
        } finally {
            listeners.forEach { listener ->
                runCatching { nsdManager.stopServiceDiscovery(listener) }
            }
            runCatching {
                if (lock?.isHeld == true) lock.release()
            }
        }
    }

    private fun probeTcpPort(ip: String, port: Int, timeoutMs: Int): Long {
        val start = System.currentTimeMillis()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                (System.currentTimeMillis() - start).coerceAtLeast(1L)
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun identifyEndpoint(
        ip: String,
        port: Int,
        latencyMs: Long,
        source: String,
    ): DiscoveredWifiDevice {
        if (port == 1883) {
            return DiscoveredWifiDevice(
                id = "wifi_${ip}_1883",
                name = "Nexa MQTT Broker / Pi Hub",
                ipAddress = ip,
                port = port,
                baseUrl = "http://$ip:8000",
                deviceType = DeviceType.PI_ESP32_HUB,
                discoverySource = source,
                latencyMs = latencyMs,
                statusDetail = "MQTT Broker Ready ($ip:1883)",
            )
        }

        if (port == 11434) {
            val tagsBody = tryHttpGet("http://$ip:11434/api/tags")
            val modelCount = if (tagsBody != null) {
                runCatching { JSONObject(tagsBody).optJSONArray("models")?.length() ?: 0 }.getOrDefault(0)
            } else 0
            return DiscoveredWifiDevice(
                id = "wifi_${ip}_11434",
                name = "Ollama Local AI Host",
                ipAddress = ip,
                port = port,
                baseUrl = "http://$ip:11434",
                deviceType = DeviceType.PI_ESP32_HUB,
                discoverySource = source,
                latencyMs = latencyMs,
                statusDetail = if (tagsBody != null) "Ollama API ($modelCount models)" else "Port 11434 open",
            )
        }

        if (port == 81) {
            return DiscoveredWifiDevice(
                id = "wifi_${ip}_81",
                name = "Hub ESP32-S3 Camera Stream",
                ipAddress = ip,
                port = port,
                baseUrl = "http://$ip:81/stream",
                deviceType = DeviceType.PI_ESP32_HUB,
                discoverySource = source,
                latencyMs = latencyMs,
                statusDetail = "MJPEG Stream :81",
            )
        }

        // Probe Nexa Pi Hub health or ESP32 node status endpoint
        val healthBody = tryHttpGet("http://$ip:$port/api/health")
        if (healthBody != null) {
            val json = runCatching { JSONObject(healthBody) }.getOrNull()
            val statusText = json?.optString("status")?.takeIf { it.isNotBlank() } ?: "Nexa Hub API Ready"
            val explicitType = json?.optString("device_type").orEmpty()
            val inferred = if (explicitType.isNotBlank()) {
                DeviceType.fromRaw(explicitType)
            } else {
                inferTypeFromText(statusText, port)
            }
            return DiscoveredWifiDevice(
                id = "wifi_${ip}_$port",
                name = json?.optString("name")?.takeIf { it.isNotBlank() } ?: inferred.label,
                ipAddress = ip,
                port = port,
                baseUrl = "http://$ip:$port",
                deviceType = inferred,
                discoverySource = source,
                latencyMs = latencyMs,
                statusDetail = statusText,
            )
        }

        val fallbackType = if (port == 8000 || port == 8001) DeviceType.PI_ESP32_HUB else DeviceType.CUSTOM_ESP32
        return DiscoveredWifiDevice(
            id = "wifi_${ip}_$port",
            name = "${fallbackType.label} ($ip)",
            ipAddress = ip,
            port = port,
            baseUrl = "http://$ip:$port",
            deviceType = fallbackType,
            discoverySource = source,
            latencyMs = latencyMs,
            statusDetail = "HTTP port $port active",
        )
    }

    private fun tryHttpGet(url: String): String? {
        return try {
            val req = Request.Builder().url(url).get().build()
            probeHttp.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun inferTypeFromText(text: String, port: Int): DeviceType {
        val lower = text.lowercase()
        return when {
            "bin" in lower || "waste" in lower -> DeviceType.WASTE_BIN
            "purifier" in lower || "aqi" in lower -> DeviceType.AIR_PURIFIER
            "pi" in lower || "hub" in lower || port == 8000 || port == 8001 || port == 1883 || port == 81 || port == 11434 ->
                DeviceType.PI_ESP32_HUB
            else -> DeviceType.CUSTOM_ESP32
        }
    }

    private fun priorityOrder(device: DiscoveredWifiDevice): Int = when {
        device.port == 8000 -> 0
        device.port == 1883 -> 1
        device.port == 11434 -> 2
        device.deviceType == DeviceType.WASTE_BIN -> 3
        device.deviceType == DeviceType.AIR_PURIFIER -> 4
        else -> 5
    }
}
