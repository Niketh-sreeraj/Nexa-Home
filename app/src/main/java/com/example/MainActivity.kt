package com.example

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.signOut
import com.example.core.AppColorPalette
import com.example.core.AppPreferences
import com.example.core.ThemeMode
import com.example.core.configureAppCheck
import com.example.data.firebase.LocalGuestRepository
import com.example.data.firebase.NexaRepository
import com.example.data.model.HubConfig
import com.example.ui.components.NexaSettingsModalSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.HubCamRadarScreen
import com.example.ui.screens.HubStudioScreen
import com.example.ui.screens.NexaAiScreen
import com.example.ui.screens.SecurityAnomaliesScreen
import com.example.ui.screens.VoiceAudioMediaScreen
import com.example.ui.theme.LocalNexaColors
import com.example.ui.theme.NexaHomeTheme
import com.example.ui.viewmodel.NexaHomeViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_VISION = "vision"
const val ROUTE_VOICE_MEDIA = "voice_media"
const val ROUTE_AI_WASTE = "ai_waste"
const val ROUTE_STUDIO = "studio"
const val ROUTE_ALERTS = "alerts"
const val ROUTE_DIAGNOSTICS = "diagnostics"

private data class WorkspaceTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NexaWorkspaces = listOf(
    WorkspaceTab(ROUTE_DASHBOARD, "Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    WorkspaceTab(ROUTE_VISION, "Vision", Icons.Rounded.Radar, Icons.Outlined.Radar),
    WorkspaceTab(ROUTE_VOICE_MEDIA, "Voice & Media", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    WorkspaceTab(ROUTE_AI_WASTE, "AI & Waste", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    WorkspaceTab(ROUTE_STUDIO, "Studio", Icons.Rounded.Tune, Icons.Outlined.Tune),
    WorkspaceTab(ROUTE_ALERTS, "Alerts", Icons.Rounded.Shield, Icons.Outlined.Shield),
    WorkspaceTab(ROUTE_DIAGNOSTICS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val appPrefs = remember(context) { AppPreferences(context.applicationContext) }
            val themeMode by appPrefs.themeMode.collectAsStateWithLifecycle()
            val colorPalette by appPrefs.colorPalette.collectAsStateWithLifecycle()

            NexaHomeTheme(themeMode = themeMode, colorPalette = colorPalette) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NexaAppRoot(
                        appPrefs = appPrefs,
                        themeMode = themeMode,
                        colorPalette = colorPalette,
                        onThemeModeChange = { appPrefs.setThemeMode(it) },
                        onColorPaletteChange = { appPrefs.setColorPalette(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NexaAppRoot(
    appPrefs: AppPreferences,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val guestModeActive by appPrefs.guestModeActive.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                NexaAuthenticatedShell(
                    currentUserId = user.uid,
                    userEmail = user.email,
                    isGuest = false,
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    onThemeModeChange = onThemeModeChange,
                    onColorPaletteChange = onColorPaletteChange,
                    onSignedOut = {
                        appPrefs.setGuestModeActive(false)
                        currentUser = null
                    }
                )
            }
        }
        guestModeActive -> {
            key(LocalGuestRepository.GUEST_UID) {
                NexaAuthenticatedShell(
                    currentUserId = LocalGuestRepository.GUEST_UID,
                    userEmail = "Guest Session (Local & Same Wi-Fi)",
                    isGuest = true,
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    onThemeModeChange = onThemeModeChange,
                    onColorPaletteChange = onColorPaletteChange,
                    onSignedOut = { appPrefs.setGuestModeActive(false) }
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    appPrefs.setGuestModeActive(false)
                    currentUser = Firebase.auth.currentUser
                },
                onSignInAsGuest = { appPrefs.setGuestModeActive(true) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexaAuthenticatedShell(
    currentUserId: String,
    userEmail: String?,
    isGuest: Boolean,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (AppColorPalette) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NexaHomeViewModel = viewModel(
        key = "${currentUserId}_$isGuest",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isGuest) {
                    LocalGuestRepository()
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    NexaRepository(db)
                }
                NexaHomeViewModel(
                    repository = dataSource,
                    currentUserId = currentUserId,
                )
            }
        }
    )

    val hubState by viewModel.hubConfigState.collectAsStateWithLifecycle()
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val alarmsState by viewModel.alarmsState.collectAsStateWithLifecycle()
    val anomaliesState by viewModel.anomaliesState.collectAsStateWithLifecycle()
    val aiLogsState by viewModel.aiLogsState.collectAsStateWithLifecycle()
    val piLinkState by viewModel.piLinkState.collectAsStateWithLifecycle()
    val aiTurnState by viewModel.aiTurnState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val analyzingAnomalyId by viewModel.analyzingAnomalyId.collectAsStateWithLifecycle()
    val envHistory by viewModel.envHistory.collectAsStateWithLifecycle()
    val trafficLog by viewModel.trafficLog.collectAsStateWithLifecycle()
    val serialLog by viewModel.serialLog.collectAsStateWithLifecycle()
    val bleNodes by viewModel.bleNodes.collectAsStateWithLifecycle()
    val discoveredWifiDevices by viewModel.discoveredWifiDevices.collectAsStateWithLifecycle()
    val isScanningWifi by viewModel.isScanningWifi.collectAsStateWithLifecycle()
    val wifiSubnetInfo by viewModel.wifiSubnetInfo.collectAsStateWithLifecycle()
    val localWifiInfo by viewModel.localWifiInfo.collectAsStateWithLifecycle()
    val engineStatuses by viewModel.engineStatuses.collectAsStateWithLifecycle()
    val selectedAiProfile by viewModel.selectedAiProfile.collectAsStateWithLifecycle()
    val allowWebSearch by viewModel.allowWebSearch.collectAsStateWithLifecycle()
    val lastSpokenReply by viewModel.lastSpokenReply.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshLocalWifiStatus(context)
    }

    var showSettingsSheet by remember { mutableStateOf(false) }

    val activeAlertsCount = (anomaliesState as? UiState.Success)?.data?.count { !it.acknowledged } ?: 0
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val selectedIndex = NexaWorkspaces.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    var pendingCameraBitmapForAi by remember { mutableStateOf<Bitmap?>(null) }

    fun navigateToWorkspace(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    Surface(
                        tonalElevation = 4.dp,
                        shadowElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column {
                            HorizontalDivider(color = LocalNexaColors.current.hairline)
                            PrimaryScrollableTabRow(
                                selectedTabIndex = selectedIndex,
                                edgePadding = 8.dp,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                NexaWorkspaces.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    Tab(
                                        selected = selected,
                                        onClick = { navigateToWorkspace(tab.route) },
                                        text = { Text(tab.label, maxLines = 1) },
                                        icon = { WorkspaceIconWithBadge(tab, selected, activeAlertsCount) },
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        NexaWorkspaces.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToWorkspace(tab.route) },
                                icon = {
                                    WorkspaceIconWithBadge(tab, selected, activeAlertsCount)
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f).fillMaxSize()
                ) {
                    composable(ROUTE_DASHBOARD) {
                        HomeDashboardScreen(
                            hubState = hubState,
                            devicesState = devicesState,
                            anomaliesState = anomaliesState,
                            piLinkState = piLinkState,
                            envHistory = envHistory,
                            localWifiInfo = localWifiInfo,
                            discoveredWifiDevices = discoveredWifiDevices,
                            isScanningWifi = isScanningWifi,
                            wifiSubnetInfo = wifiSubnetInfo,
                            onScanSameWifi = { viewModel.scanSameWifiDevices(context) },
                            onConnectWifiDevice = { viewModel.connectDiscoveredWifiDevice(it) },
                            onOpenSettings = {
                                viewModel.refreshLocalWifiStatus(context)
                                showSettingsSheet = true
                            },
                            onPingPi = { viewModel.pingPiHub() },
                            onToggleLights = { viewModel.toggleLights() },
                            onSetFanLevel = { viewModel.setFanLevel(it) },
                            onTogglePurifier = { viewModel.togglePurifierPower() },
                            onToggleBinLid = { viewModel.toggleSmartBinLid() },
                            onToggleGadgetActivated = { viewModel.toggleGadgetActivated(it) },
                            onStepGadgetVolume = { d, delta -> viewModel.stepGadgetVolume(d, delta) },
                            onResetGadget = { viewModel.resetGadget(it) },
                            onPowerOffGadget = { viewModel.powerOffGadget(it) },
                            onAddDevice = { name, room, ip, type ->
                                viewModel.addEsp32Device(name, room, ip, type)
                            },
                            onOpenVisionTab = { navigateToWorkspace(ROUTE_VISION) },
                            onOpenAlertsTab = { navigateToWorkspace(ROUTE_ALERTS) },
                        )
                    }

                    composable(ROUTE_VISION) {
                        HubCamRadarScreen(
                            hubState = hubState,
                            devicesState = devicesState,
                            piLinkState = piLinkState,
                            onSetLivePolling = { viewModel.setLivePollingEnabled(it) },
                            onSetCameraSource = { viewModel.setCameraSource(it) },
                            onToggleCameraActive = { viewModel.toggleCameraActive() },
                            onSetServoMode = { viewModel.setServoMode(it) },
                            onToggleVisionFlag = { f, v -> viewModel.toggleVisionFlag(f, v) },
                            onMoveCamera = { pan, tilt, autoTrack ->
                                viewModel.moveCamera(pan, tilt, autoTrack)
                            },
                            onCenterCamera = { viewModel.centerCamera() },
                            onSendMotorDrive = { viewModel.sendMotorDrive(it) },
                            onUpdateWifiRadarPing = { angle, dist, detected ->
                                viewModel.updateWifiRadarTarget(angle, dist, detected)
                            },
                            onToggleGadgetActivated = { viewModel.toggleGadgetActivated(it) },
                            onStepGadgetVolume = { d, delta -> viewModel.stepGadgetVolume(d, delta) },
                            onResetGadget = { viewModel.resetGadget(it) },
                            onPowerOffGadget = { viewModel.powerOffGadget(it) },
                            onInspectCameraWithAi = { bmp ->
                                pendingCameraBitmapForAi = bmp
                                navigateToWorkspace(ROUTE_AI_WASTE)
                            }
                        )
                    }

                    composable(ROUTE_VOICE_MEDIA) {
                        VoiceAudioMediaScreen(
                            hubState = hubState,
                            alarmsState = alarmsState,
                            onSetMicDevice = { viewModel.setMicInputDevice(it) },
                            onToggleMicActive = { viewModel.toggleMicActive() },
                            onSetMicGain = { viewModel.setMicGain(it) },
                            onToggleWakeWord = { viewModel.toggleWakeWord(it) },
                            onUpdateVoicePreferences = { phrase, sens, lang, rate, pitch, autoSpeak, continuous, style ->
                                viewModel.updateVoicePreferences(
                                    wakeWordPhrase = phrase,
                                    wakeWordSensitivity = sens,
                                    voiceLanguage = lang,
                                    voiceSpeechRate = rate,
                                    voicePitch = pitch,
                                    voiceAutoSpeak = autoSpeak,
                                    voiceContinuousMode = continuous,
                                    voiceResponseStyle = style,
                                )
                            },
                            onPushToTalkTranscript = { transcript ->
                                viewModel.sendToNexaAi(transcript, true, null, null)
                            },
                            onToggleSpeakerMute = { viewModel.toggleSpeakerMute() },
                            onStepMasterVolume = { viewModel.stepMasterVolume(it) },
                            onSetMasterVolume = { viewModel.setMasterVolume(it) },
                            onSetMusicFolderLabel = { viewModel.setMusicFolderLabel(it) },
                            onSendMediaTransport = { viewModel.sendMediaTransport(it) },
                            onAddAlarm = { hm, lbl -> viewModel.addAlarm(hm, lbl) },
                            onToggleAlarmEnabled = { viewModel.toggleAlarmEnabled(it) },
                            onDeleteAlarms = { list -> list.forEach { viewModel.deleteAlarm(it) } },
                        )
                    }

                    composable(ROUTE_AI_WASTE) {
                        NexaAiScreen(
                            hubState = hubState,
                            devicesState = devicesState,
                            aiLogsState = aiLogsState,
                            aiTurnState = aiTurnState,
                            selectedModelProfile = selectedAiProfile,
                            allowWebSearch = allowWebSearch,
                            lastSpokenReply = lastSpokenReply,
                            pendingCameraBitmap = pendingCameraBitmapForAi,
                            onConsumeCameraBitmap = { pendingCameraBitmapForAi = null },
                            onSelectModelProfile = { viewModel.setAiModelProfile(it) },
                            onToggleWebSearch = { viewModel.setAllowWebSearch(it) },
                            onToggleVisionModel = { viewModel.toggleVisionModelRunning(it) },
                            onSetVisionModelName = { viewModel.setVisionModelName(it) },
                            onToggleAutoOpenBin = { viewModel.setAutoOpenBinOnDetect(it) },
                            onCaptureWasteScan = { bmp, onSpoken ->
                                viewModel.captureFrameForWasteScan(bmp, onSpoken)
                            },
                            onSetWasteLogFolderLabel = { viewModel.setWasteLogFolderLabel(it) },
                            onToggleGadgetActivated = { viewModel.toggleGadgetActivated(it) },
                            onStepGadgetVolume = { d, delta -> viewModel.stepGadgetVolume(d, delta) },
                            onResetGadget = { viewModel.resetGadget(it) },
                            onPowerOffGadget = { viewModel.powerOffGadget(it) },
                            onSendPrompt = { prompt, voice, img, onSpoken ->
                                viewModel.sendToNexaAi(prompt, voice, img, onSpoken)
                            }
                        )
                    }

                    composable(ROUTE_STUDIO) {
                        HubStudioScreen(
                            hubState = hubState,
                            devicesState = devicesState,
                            themeMode = themeMode,
                            colorPalette = colorPalette,
                            onThemeModeChange = onThemeModeChange,
                            onColorPaletteChange = onColorPaletteChange,
                            onUpdateLedStudio = { hex, preset, bright ->
                                viewModel.updateLedStudio(hex, preset, bright)
                            },
                            onApplyLedPreset = { viewModel.applyLedPreset(it) },
                            onSetComputeAccelerator = { viewModel.setComputeAccelerator(it) },
                            onToggleAutoAqiRules = { viewModel.toggleAutoAqiRules(it) },
                            onToggleGadgetActivated = { viewModel.toggleGadgetActivated(it) },
                            onStepGadgetVolume = { d, delta -> viewModel.stepGadgetVolume(d, delta) },
                            onResetGadget = { viewModel.resetGadget(it) },
                            onPowerOffGadget = { viewModel.powerOffGadget(it) },
                        )
                    }

                    composable(ROUTE_ALERTS) {
                        SecurityAnomaliesScreen(
                            hubState = hubState,
                            anomaliesState = anomaliesState,
                            analyzingAnomalyId = analyzingAnomalyId,
                            onSetSentryMode = { viewModel.setSentryMode(it) },
                            onAcknowledgeAll = { viewModel.acknowledgeAllAnomalies() },
                            onAcknowledgeAnomaly = { viewModel.acknowledgeAnomaly(it) },
                            onAnalyzeAnomaly = { viewModel.analyzeAnomalyWithAi(it) },
                            onLogAnomaly = { title, desc, cat, sev, src ->
                                viewModel.logCustomAnomaly(title, desc, cat, sev, src)
                            },
                        )
                    }

                    composable(ROUTE_DIAGNOSTICS) {
                        DiagnosticsScreen(
                            hubState = hubState,
                            devicesState = devicesState,
                            piLinkState = piLinkState,
                            localWifiInfo = localWifiInfo,
                            trafficLog = trafficLog,
                            serialLog = serialLog,
                            bleNodes = bleNodes,
                            discoveredWifiDevices = discoveredWifiDevices,
                            isScanningWifi = isScanningWifi,
                            wifiSubnetInfo = wifiSubnetInfo,
                            engineStatuses = engineStatuses,
                            userEmail = userEmail,
                            isGuest = isGuest,
                            themeMode = themeMode,
                            colorPalette = colorPalette,
                            onThemeModeChange = onThemeModeChange,
                            onColorPaletteChange = onColorPaletteChange,
                            onScanSameWifi = { viewModel.scanSameWifiDevices(context) },
                            onConnectWifiDevice = { viewModel.connectDiscoveredWifiDevice(it) },
                            onConnectRaspberryPiHub = { host, port ->
                                viewModel.connectRaspberryPiHub(host, port)
                            },
                            onConnectEspNode = { id, name, ip ->
                                viewModel.connectEspDeviceByIp(id, name, ip)
                            },
                            onSaveSettings = { name, mqttHost, mqttPort, bridgePort, camUrl, olUrl, olModel, apiPort, lan, token ->
                                viewModel.saveDiagnosticsSettings(
                                    name, mqttHost, mqttPort, bridgePort, camUrl, olUrl, olModel, apiPort, lan, token
                                )
                            },
                            onConnectMqtt = { viewModel.connectMqtt() },
                            onScanBle = { viewModel.scanBle() },
                            onPingPiHttp = { viewModel.pingPiHub() },
                            onStartLocalServer = { viewModel.startLocalServer() },
                            onCheckOllama = { viewModel.checkOllama() },
                            onStartOllama = { viewModel.startOllama() },
                            onPullOllamaModel = { viewModel.pullOllamaModel() },
                            onSendSerialCommand = { viewModel.sendSerialCommand(it) },
                            onClearTraffic = { viewModel.clearTrafficLog() },
                            onSignOut = {
                                viewModel.setLivePollingEnabled(false)
                                if (isGuest) {
                                    onSignedOut()
                                } else {
                                    signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                }
                            }
                        )
                    }
                }
            }
        }

        if (showSettingsSheet) {
            val currentHub = (hubState as? UiState.Success)?.data ?: HubConfig(userId = currentUserId)
            val currentDevices = (devicesState as? UiState.Success)?.data ?: emptyList()
            NexaSettingsModalSheet(
                hub = currentHub,
                devices = currentDevices,
                piLinkState = piLinkState,
                localWifiInfo = localWifiInfo,
                discoveredWifiDevices = discoveredWifiDevices,
                isScanningWifi = isScanningWifi,
                wifiSubnetInfo = wifiSubnetInfo,
                themeMode = themeMode,
                colorPalette = colorPalette,
                userEmail = userEmail,
                isGuest = isGuest,
                onThemeModeChange = onThemeModeChange,
                onColorPaletteChange = onColorPaletteChange,
                onScanSameWifi = { viewModel.scanSameWifiDevices(context) },
                onConnectWifiDevice = { viewModel.connectDiscoveredWifiDevice(it) },
                onConnectRaspberryPiHub = { host, port ->
                    viewModel.connectRaspberryPiHub(host, port)
                },
                onConnectEspNode = { id, name, ip ->
                    viewModel.connectEspDeviceByIp(id, name, ip)
                },
                onSignOut = {
                    viewModel.setLivePollingEnabled(false)
                    if (isGuest) {
                        onSignedOut()
                    } else {
                        signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                    }
                },
                onDismiss = { showSettingsSheet = false },
            )
        }
    }
}

@Composable
private fun WorkspaceIconWithBadge(
    tab: WorkspaceTab,
    selected: Boolean,
    alertsCount: Int,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab.route == ROUTE_ALERTS && alertsCount > 0) {
        BadgedBox(badge = { Badge { Text("$alertsCount") } }) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
