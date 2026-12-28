package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.capture.CaptureStatus
import com.example.capture.FloatingWidgetService
import com.example.input.HotkeyAction
import com.example.input.HotkeyBinding
import com.example.input.HotkeyCaptureBridge
import com.example.input.InputTriggerType
import com.example.ui.StudioViewModel
import com.example.ui.components.DynamicBootScreen
import com.example.ui.components.DynamicExitBootScreen
import com.example.ui.components.ExitApproval
import com.example.ui.components.ExitPermissionsDialog
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.DualScreenTheme
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TallyCyan

private object Routes {
    const val STUDIO = "studio"
    const val RECORDINGS = "recordings"
    const val SETTINGS = "settings"
}

private data class NavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val Destinations = listOf(
    NavDest(Routes.STUDIO, "Recorder", Icons.Rounded.Videocam, Icons.Outlined.Videocam, "nav_studio"),
    NavDest(Routes.RECORDINGS, "Recordings", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_recordings"),
    NavDest(Routes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    private val autoStartTrigger = mutableStateOf(0)
    internal var keyEventInterceptor: ((KeyEvent) -> Boolean)? = null
    internal var motionEventInterceptor: ((MotionEvent) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (intent?.getBooleanExtra(FloatingWidgetService.EXTRA_AUTO_START_CAPTURE, false) == true) {
            autoStartTrigger.value++
        }
        setContent {
            val trigger by autoStartTrigger
            DualScreenRoot(activity = this, autoStartCaptureToken = trigger)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(FloatingWidgetService.EXTRA_AUTO_START_CAPTURE, false)) {
            autoStartTrigger.value++
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyEventInterceptor?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (motionEventInterceptor?.invoke(event) == true) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
private fun DualScreenRoot(
    activity: MainActivity,
    autoStartCaptureToken: Int = 0,
    viewModel: StudioViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.STUDIO

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val allSources by viewModel.allSources.collectAsStateWithLifecycle()
    val audioChannels by viewModel.audioChannels.collectAsStateWithLifecycle()
    val detectedMics by viewModel.detectedMics.collectAsStateWithLifecycle()
    val preferredMicDeviceId by viewModel.preferredMicDeviceId.collectAsStateWithLifecycle()
    val connectedPeripherals by viewModel.connectedPeripherals.collectAsStateWithLifecycle()
    val hotkeyBindings by viewModel.hotkeyBindings.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val captureState by viewModel.captureState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingReplayMode by remember { mutableStateOf(false) }
    var showBootScreen by rememberSaveable { mutableStateOf(autoStartCaptureToken == 0) }
    var showExitPermissionsDialog by remember { mutableStateOf(false) }
    var activeExitApproval by remember { mutableStateOf<ExitApproval?>(null) }
    var exitWasCaptureActive by remember { mutableStateOf(false) }
    var exitWasWidgetVisible by remember { mutableStateOf(false) }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Keep screen on dynamically
    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {}
    }

    // Check initial hardware permissions
    fun refreshPermissions() {
        val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        notificationPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        viewModel.syncPermissions(micGranted = mic, cameraGranted = cam)
    }

    LaunchedEffect(Unit) { refreshPermissions() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissions()
        if (granted) viewModel.postBanner("Microphone ready for live VU metering & recording")
        else viewModel.postBanner("Microphone permission denied — video will record silently")
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissions()
        if (granted) viewModel.postBanner("Live Facecam preview enabled")
        else viewModel.postBanner("Camera permission denied — Facecam shows placeholder tile")
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissions()
        if (!showBootScreen && !granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            viewModel.postBanner("Notifications disabled — background recording alerts muted")
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.startRecordingWithCountdown(
                resultCode = result.resultCode,
                resultData = result.data!!,
                isReplayMode = pendingReplayMode
            )
        } else {
            viewModel.postBanner("Screen capture permission canceled")
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            viewModel.showFloatingWidget()
            viewModel.postBanner("Floating widget turned ON")
        } else {
            viewModel.postBanner("Overlay permission required for floating widget")
        }
    }

    val bootOverlayPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            viewModel.postBanner("Overlay permission granted — Floating Pill ready")
        }
    }

    fun toggleFloatingWidget() {
        if (captureState.isFloatingWidgetVisible) {
            viewModel.hideFloatingWidget()
            viewModel.postBanner("Floating widget hidden")
        } else if (Settings.canDrawOverlays(context)) {
            viewModel.showFloatingWidget()
            viewModel.postBanner("Floating widget ON — drag anywhere on screen")
        } else {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            overlayPermissionLauncher.launch(intent)
        }
    }

    fun requestScreenCapture(isReplayMode: Boolean) {
        pendingReplayMode = isReplayMode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val mpManager = context.getSystemService(MediaProjectionManager::class.java)
        screenCaptureLauncher.launch(mpManager.createScreenCaptureIntent())
    }

    LaunchedEffect(autoStartCaptureToken) {
        if (autoStartCaptureToken > 0) {
            showBootScreen = false
            requestScreenCapture(false)
        }
    }

    fun executeHotkeyAction(action: HotkeyAction) {
        when (action) {
            HotkeyAction.START_STOP_RECORDING -> {
                if (captureState.status == CaptureStatus.IDLE) {
                    requestScreenCapture(false)
                } else {
                    viewModel.stopRecording()
                }
            }
            HotkeyAction.PAUSE_RESUME_RECORDING -> {
                if (captureState.status == CaptureStatus.RECORDING || captureState.status == CaptureStatus.PAUSED) {
                    viewModel.togglePauseResume()
                }
            }
            HotkeyAction.SAVE_REPLAY -> {
                when (captureState.status) {
                    CaptureStatus.REPLAY_BUFFER -> viewModel.saveReplayClip()
                    CaptureStatus.IDLE -> requestScreenCapture(true)
                    else -> viewModel.postBanner("Stop active recording before starting Replay Buffer")
                }
            }
            HotkeyAction.TOGGLE_MIC_MUTE -> {
                if (!uiState.micPermissionGranted) {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    viewModel.toggleMicMuteLive()
                }
            }
            HotkeyAction.TOGGLE_FLOATING_WIDGET -> toggleFloatingWidget()
            HotkeyAction.TOGGLE_STUDIO_MODE -> {
                viewModel.toggleStudioMode()
                viewModel.postBanner(if (settings.studioModeEnabled) "Single View active" else "Dual View (Studio Mode) active")
            }
            HotkeyAction.TRANSITION_SCENE -> viewModel.triggerTransition()
            HotkeyAction.NEXT_SCENE -> viewModel.cycleScene(1)
            HotkeyAction.PREV_SCENE -> viewModel.cycleScene(-1)
            HotkeyAction.SWITCH_SCENE_1 -> viewModel.switchSceneByIndex(0)
            HotkeyAction.SWITCH_SCENE_2 -> viewModel.switchSceneByIndex(1)
            HotkeyAction.SWITCH_SCENE_3 -> viewModel.switchSceneByIndex(2)
            HotkeyAction.TAKE_SNAPSHOT -> {
                val rootView = activity.window.decorView.rootView
                if (rootView.width > 0 && rootView.height > 0) {
                    runCatching {
                        val bmp = android.graphics.Bitmap.createBitmap(
                            rootView.width,
                            rootView.height,
                            android.graphics.Bitmap.Config.ARGB_8888
                        )
                        val canvas = android.graphics.Canvas(bmp)
                        rootView.draw(canvas)
                        bmp
                    }.getOrNull()?.let { viewModel.saveSnapshotBitmap(it) }
                }
            }
        }
    }

    val latestKeyHandler by rememberUpdatedState<(KeyEvent) -> Boolean> { event ->
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) {
            false
        } else if (HotkeyCaptureBridge.capturingAction.value != null) {
            when {
                event.keyCode == KeyEvent.KEYCODE_ESCAPE -> {
                    HotkeyCaptureBridge.cancelCapture()
                    true
                }
                HotkeyBinding.isModifierKeyCode(event.keyCode) -> false
                event.isFromSource(InputDevice.SOURCE_MOUSE) &&
                    (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_FORWARD) -> {
                    val btn = if (event.keyCode == KeyEvent.KEYCODE_BACK) MotionEvent.BUTTON_BACK else MotionEvent.BUTTON_FORWARD
                    HotkeyCaptureBridge.deliverCapturedBinding(
                        HotkeyBinding(
                            triggerType = InputTriggerType.MOUSE_BUTTON,
                            code = btn,
                            ctrl = event.isCtrlPressed,
                            alt = event.isAltPressed,
                            shift = event.isShiftPressed,
                            meta = event.isMetaPressed
                        )
                    )
                    true
                }
                else -> {
                    HotkeyCaptureBridge.deliverCapturedBinding(
                        HotkeyBinding(
                            triggerType = InputTriggerType.KEYBOARD,
                            code = event.keyCode,
                            ctrl = event.isCtrlPressed,
                            alt = event.isAltPressed,
                            shift = event.isShiftPressed,
                            meta = event.isMetaPressed
                        )
                    )
                    true
                }
            }
        } else if (!settings.hotkeysEnabled || showBootScreen) {
            false
        } else if (event.isFromSource(InputDevice.SOURCE_MOUSE) &&
            (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_FORWARD)
        ) {
            val mappedBtn = if (event.keyCode == KeyEvent.KEYCODE_BACK) MotionEvent.BUTTON_BACK else MotionEvent.BUTTON_FORWARD
            val matched = hotkeyBindings.entries.firstOrNull { (_, binding) ->
                binding?.matchesMouseButton(mappedBtn, event.metaState) == true
            }
            if (matched != null) {
                executeHotkeyAction(matched.key)
                true
            } else {
                false
            }
        } else {
            val isFunctionKey = event.keyCode in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12
            val hasModifier = event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
            if (HotkeyCaptureBridge.isTextInputFocused && !isFunctionKey && !hasModifier) {
                false
            } else {
                val matched = hotkeyBindings.entries.firstOrNull { (_, binding) ->
                    binding?.matchesKeyEvent(event) == true
                }
                if (matched != null) {
                    executeHotkeyAction(matched.key)
                    true
                } else {
                    false
                }
            }
        }
    }

    val latestMotionHandler by rememberUpdatedState<(MotionEvent) -> Boolean> { event ->
        val isPointer = event.isFromSource(InputDevice.SOURCE_MOUSE) || event.isFromSource(InputDevice.SOURCE_STYLUS)
        if (!isPointer || event.actionMasked != MotionEvent.ACTION_BUTTON_PRESS) {
            false
        } else {
            val btn = event.actionButton
            val meta = event.metaState
            val ctrl = (meta and KeyEvent.META_CTRL_ON) != 0
            val alt = (meta and KeyEvent.META_ALT_ON) != 0
            val shift = (meta and KeyEvent.META_SHIFT_ON) != 0
            val superKey = (meta and KeyEvent.META_META_ON) != 0

            if (HotkeyCaptureBridge.capturingAction.value != null) {
                if (btn == MotionEvent.BUTTON_PRIMARY && !ctrl && !alt && !shift && !superKey) {
                    false
                } else {
                    HotkeyCaptureBridge.deliverCapturedBinding(
                        HotkeyBinding(
                            triggerType = InputTriggerType.MOUSE_BUTTON,
                            code = btn,
                            ctrl = ctrl,
                            alt = alt,
                            shift = shift,
                            meta = superKey
                        )
                    )
                    true
                }
            } else if (!settings.hotkeysEnabled || showBootScreen) {
                false
            } else if (btn == MotionEvent.BUTTON_PRIMARY && !ctrl && !alt && !shift && !superKey) {
                false
            } else {
                val matched = hotkeyBindings.entries.firstOrNull { (_, binding) ->
                    binding?.matchesMouseButton(btn, meta) == true
                }
                if (matched != null) {
                    executeHotkeyAction(matched.key)
                    true
                } else {
                    false
                }
            }
        }
    }

    DisposableEffect(activity) {
        activity.keyEventInterceptor = { ev -> latestKeyHandler(ev) }
        activity.motionEventInterceptor = { ev -> latestMotionHandler(ev) }
        onDispose {
            activity.keyEventInterceptor = null
            activity.motionEventInterceptor = null
        }
    }

    // Show user-facing feedback messages
    LaunchedEffect(uiState.statusBanner) {
        uiState.statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeBanner()
        }
    }
    LaunchedEffect(captureState.lastSavedMessage, captureState.lastErrorMessage) {
        captureState.lastSavedMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeCaptureMessages()
        }
        captureState.lastErrorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeCaptureMessages()
        }
    }

    // Intercept back press on the Studio home screen with Exit Permissions before Exit Boot
    BackHandler(
        enabled = !showBootScreen && !showExitPermissionsDialog && activeExitApproval == null && currentRoute == Routes.STUDIO
    ) {
        showExitPermissionsDialog = true
    }

    DualScreenTheme(midnightMode = settings.midnightMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = StudioSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            Destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentRoute != dest.route) {
                                            navController.navigate(dest.route) {
                                                popUpTo(Routes.STUDIO) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TallyCyan,
                                        selectedTextColor = TallyCyan,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.tag)
                                )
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
                            containerColor = StudioSurface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentRoute != dest.route) {
                                            navController.navigate(dest.route) {
                                                popUpTo(Routes.STUDIO) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.STUDIO,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.STUDIO) {
                            StudioScreen(
                                viewModel = viewModel,
                                uiState = uiState,
                                scenes = scenes,
                                allSources = allSources,
                                audioChannels = audioChannels,
                                detectedMics = detectedMics,
                                preferredMicDeviceId = preferredMicDeviceId,
                                connectedPeripherals = connectedPeripherals,
                                hotkeyBindings = hotkeyBindings,
                                settings = settings,
                                captureState = captureState,
                                onRequestScreenCapture = { isReplay -> requestScreenCapture(isReplay) },
                                onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                onToggleFloatingWidget = { toggleFloatingWidget() },
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(Routes.STUDIO) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onRequestExit = { showExitPermissionsDialog = true }
                            )
                        }
                        composable(Routes.RECORDINGS) {
                            RecordingsScreen(
                                recordings = recordings,
                                onRefresh = { viewModel.refreshRecordings() },
                                onRename = { rec, title -> viewModel.renameRecording(rec, title) },
                                onDelete = { rec -> viewModel.deleteRecording(rec) },
                                onOpenStudio = {
                                    navController.navigate(Routes.STUDIO) {
                                        popUpTo(Routes.STUDIO) { saveState = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                uiState = uiState,
                                isFloatingWidgetVisible = captureState.isFloatingWidgetVisible,
                                connectedPeripherals = connectedPeripherals,
                                hotkeyBindings = hotkeyBindings,
                                onToggleFloatingWidget = { toggleFloatingWidget() },
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onSetWidgetVisibilityMode = { viewModel.setWidgetVisibilityMode(it) },
                                onBindHotkey = { action, binding -> viewModel.setHotkeyBinding(action, binding) },
                                onResetHotkeys = { viewModel.resetHotkeysToDefaults() },
                                onOptimizeDevice = { viewModel.optimizeForCurrentDevice() },
                                onApplyRedmiNote12 = { viewModel.applyRedmiNote12Profile() },
                                onTestRtmp = { viewModel.testRtmpEndpoint() }
                            )
                        }
                    }
                }
            }
            }

            AnimatedVisibility(
                visible = showBootScreen,
                exit = fadeOut(tween(420)) + scaleOut(tween(420), targetScale = 1.06f)
            ) {
                DynamicBootScreen(
                    detectedMicCount = detectedMics.size,
                    micPermissionGranted = uiState.micPermissionGranted,
                    cameraPermissionGranted = uiState.cameraPermissionGranted,
                    notificationPermissionGranted = notificationPermissionGranted,
                    connectedPeripheralsCount = connectedPeripherals.size,
                    onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestOverlayPermission = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        bootOverlayPermissionLauncher.launch(intent)
                    },
                    onBootFinished = { showBootScreen = false }
                )
            }

            if (showExitPermissionsDialog && activeExitApproval == null) {
                ExitPermissionsDialog(
                    captureState = captureState,
                    onDismiss = { showExitPermissionsDialog = false },
                    onMinimizeOnly = {
                        showExitPermissionsDialog = false
                        activity.moveTaskToBack(true)
                    },
                    onApproveExit = { approval ->
                        showExitPermissionsDialog = false
                        exitWasCaptureActive = captureState.status != CaptureStatus.IDLE
                        exitWasWidgetVisible = captureState.isFloatingWidgetVisible
                        activeExitApproval = approval
                    }
                )
            }

            AnimatedVisibility(
                visible = activeExitApproval != null,
                enter = fadeIn(tween(240))
            ) {
                activeExitApproval?.let { approval ->
                    DynamicExitBootScreen(
                        approval = approval,
                        wasCaptureActive = exitWasCaptureActive,
                        wasWidgetVisible = exitWasWidgetVisible,
                        onExecuteTeardown = { chosen ->
                            viewModel.prepareForAppExit(
                                stopCapture = chosen.stopActiveCapture,
                                closeFloatingWidget = chosen.closeFloatingWidget
                            )
                        },
                        onExitBootFinished = {
                            val keepBackground = (exitWasCaptureActive && !approval.stopActiveCapture) ||
                                (exitWasWidgetVisible && !approval.closeFloatingWidget)
                            if (keepBackground) {
                                activity.finish()
                            } else {
                                activity.finishAndRemoveTask()
                            }
                        }
                    )
                }
            }
        }
    }
}
