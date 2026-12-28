package com.stormdream.emulator.ui.emulator

import com.stormdream.emulator.utils.StormUserStorage
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.stormdream.emulator.R
import com.stormdream.emulator.data.BoxArtRepository
import com.stormdream.emulator.data.DreamPrefs
import com.stormdream.emulator.data.RaAchievementBadge
import com.stormdream.emulator.data.RaGameSession
import com.stormdream.emulator.data.RetroAchievementsClient
import com.stormdream.emulator.data.RomRepository
import com.stormdream.emulator.data.ShaderRepository
import com.stormdream.emulator.model.CheatItem
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.model.GamepadAxisBinding
import com.stormdream.emulator.model.PhysicalAction
import com.stormdream.emulator.model.RomEntry
import com.stormdream.emulator.ui.common.isSoftwareKeyboardVisible
import com.stormdream.emulator.ui.common.stormBottomSystemBarPadding
import com.stormdream.emulator.ui.common.stormHorizontalSafePadding
import com.stormdream.emulator.ui.common.stormTopSystemBarPadding
import com.stormdream.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormdream.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormdream.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormdream.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormdream.emulator.ui.emulator.overlay.computeDreamPortraitDockRect
import com.stormdream.emulator.ui.emulator.overlay.computeDreamPortraitControlsTopPx
import com.stormdream.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormdream.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormdream.emulator.ui.emulator.skin.DreamSkinId
import com.stormdream.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormdream.emulator.ui.ra.RaActiveLeaderboardData
import com.stormdream.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormdream.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormdream.emulator.ui.ra.RaMeasuredPill
import com.stormdream.emulator.ui.ra.RaMeasuredProgress
import com.stormdream.emulator.ui.ra.RaStartupSessionBanner
import com.stormdream.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormdream.emulator.ui.ra.RaUnlockToastCard
import com.stormdream.emulator.ui.ra.RaUnlockToastData
import com.stormdream.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormdream.emulator.ui.settings.SettingsActivity
import com.stormdream.emulator.ui.theme.AppOrientationManager
import com.stormdream.emulator.ui.theme.AppThemeManager
import com.stormdream.emulator.ui.theme.StormWatermelonTheme
import com.stormdream.emulator.ui.theme.Theme
import com.stormdream.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.dream.NativeCore
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableIntStateOf

class EmulatorActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        const val EXTRA_STREAMED_ROM_PATH = "extra_streamed_rom_path"
        private const val FRAME_DURATION_NS = 16_666_667L // 60.0 Hz Dreamcast/Arcade refresh
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("StormEmu", "Uncaught coroutine error", throwable)
    }
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main + activityExceptionHandler)
    private val coreLock = ReentrantLock(true)
    private val vkLock = ReentrantLock(true)

    private var nativeHandle: Long = 0L
    private var romEntry: RomEntry? = null
    private var activeRomKey: String = ""
    @Volatile private var romOverrides = RuntimeRomOverrides()
    private val romOverridesState = androidx.compose.runtime.mutableStateOf(RuntimeRomOverrides())
    private var activeSystem: ConsoleSystem = ConsoleSystem.DREAMCAST

    private fun refreshRomOverrides(rom: RomEntry? = romEntry) {
        val loaded = RuntimeRomOverrides.load(this, rom)
        romOverrides = loaded
        romOverridesState.value = loaded
    }
    private var glView: GLSurfaceView? = null
    private var vkView: SurfaceView? = null
    private var shaderSource: String = ""

    private val useVulkanState = androidx.compose.runtime.mutableStateOf(false)
    private val vulkanReady = AtomicBoolean(false)
    private val pendingVkRender = AtomicBoolean(false)
    private val vkRenderFailures = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var displayRefreshHz: Float = 60f
    @Volatile private var targetFrameDurationNs: Long = FRAME_DURATION_NS
    @Volatile private var activeGraphicsBackend: Int = 0
    @Volatile private var activeCustomDriverPath: String = ""

    private val isPaused = AtomicBoolean(false)
    private val isGamepadConnectedState = androidx.compose.runtime.mutableStateOf(false)
    private var inputManagerRef: android.hardware.input.InputManager? = null
    private var inputDeviceListener: android.hardware.input.InputManager.InputDeviceListener? = null

    @Volatile private var connectedGamepadDescriptors: List<String> = emptyList()

    private fun refreshConnectedGamepadState() {
        val im = inputManagerRef ?: getSystemService(android.hardware.input.InputManager::class.java) ?: return
        var connected = false
        val descriptors = ArrayList<String>()
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (GamepadHotkeyHelper.isPhysicalGamepadDevice(dev)) {
                connected = true
                val desc = dev.descriptor?.takeIf { it.isNotBlank() } ?: dev.name.orEmpty()
                if (desc.isNotBlank() && desc !in descriptors) descriptors.add(desc)
            }
        }
        connectedGamepadDescriptors = descriptors
        isGamepadConnectedState.value = connected
    }

    private fun resolveDevicePort(device: android.view.InputDevice?): Int =
        DreamPrefs.resolveGamepadPort(device, connectedGamepadDescriptors)

    private fun bindingsForPort(port: Int): Map<PhysicalAction, Int> {
        val p1 = cachedKeyBindingsP1.ifEmpty { GamepadHotkeyHelper.snapshotBindings(0).also { cachedKeyBindingsP1 = it } }
        if (port != 1) return p1
        val p2 = cachedKeyBindingsP2.ifEmpty { GamepadHotkeyHelper.snapshotBindings(1).also { cachedKeyBindingsP2 = it } }
        return if (p2.values.any { it != 0 }) p2 else p1
    }

    private val isRunning = AtomicBoolean(false)
    private var lastPeriodicSaveMs = 0L
    private val autoSavedOnExit = AtomicBoolean(false)
    private val fastForward = AtomicBoolean(false)
    private val fastForwardActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val touchKeyMask = AtomicInteger(0)
    private val touchTurboMask = AtomicInteger(0)
    private val player2TouchStart = AtomicBoolean(false)
    private val physicalKeyMasks = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val physicalTurboMasks = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val axisKeyMasks = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val axisTurboMasks = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val sensorKeyMask = AtomicInteger(0)
    private val rewindHeld = AtomicBoolean(false)
    private val rewindActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val slowMotionActive = AtomicBoolean(false)
    private val pendingFrameAdvance = AtomicBoolean(false)
    private val activeAxisActionsByPort = arrayOf(HashSet<PhysicalAction>(), HashSet<PhysicalAction>())
    private val axisBaselinesByPort = arrayOf(HashMap<Int, Float>(), HashMap<Int, Float>())
    @Volatile private var cachedKeyBindingsP1: Map<PhysicalAction, Int> = emptyMap()
    @Volatile private var cachedKeyBindingsP2: Map<PhysicalAction, Int> = emptyMap()
    private val pendingAnalogX = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val pendingAnalogY = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val pendingAnalogL = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val pendingAnalogR = arrayOf(AtomicInteger(0), AtomicInteger(0))
    private val pendingAnalogDirty = arrayOf(AtomicBoolean(false), AtomicBoolean(false))
    private val vmuLcdBitmapState = androidx.compose.runtime.mutableStateOf<ImageBitmap?>(null)
    private val vmuLcdScratch = IntArray(48 * 32)
    private var lastVmuLcdHash = 0
    private var jvsReleaseJob: Job? = null
    private var vmuModeReleaseJob: Job? = null

    private var emuThread: Thread? = null
    private var sensorManager: SensorManager? = null
    private var powerManager: PowerManager? = null
    private var thermalListenerObj: Any? = null
    private var vibrator: Vibrator? = null
    private var lastRumbleTimeMs = 0L
    @Volatile private var lastShakeTriggerMs = 0L
    private var shakeReleaseJob: Job? = null
    private var sessionStartMs = 0L
    private val isThermalThrottled = AtomicBoolean(false)
    @Volatile private var romSupportsTilt = false
    @Volatile private var romSupportsGyro = false
    @Volatile private var isActivityResumed = false
    @Volatile private var activeDepth3dMode = 0
    @Volatile private var depthUsesRotationVector = false
    @Volatile private var hasDepthBaseline = false
    @Volatile private var baseDepthPitch = 0f
    @Volatile private var baseDepthRoll = 0f
    @Volatile private var smoothDepthTiltX = 0f
    @Volatile private var smoothDepthTiltY = 0f
    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    private val showPauseMenuState = androidx.compose.runtime.mutableStateOf(false)
    private val showSkinPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val showOverlayPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val livePauseFrameState = androidx.compose.runtime.mutableStateOf<Bitmap?>(null)
    private val showRamFinderState = androidx.compose.runtime.mutableStateOf(false)
    private val showMultiplayerState = androidx.compose.runtime.mutableStateOf(false)
    private val showRaAccountState = androidx.compose.runtime.mutableStateOf(false)
    private val linkStatusState = androidx.compose.runtime.mutableStateOf(LinkStatusInfo())
    private val activeCoreLabelState = androidx.compose.runtime.mutableStateOf(NativeCore.CORE_BRAND_NAME)
    private val activeBackendLabelState = androidx.compose.runtime.mutableStateOf("GLES")
    private val rewindFramesState = androidx.compose.runtime.mutableIntStateOf(0)
    private val statusToastState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raSessionState = androidx.compose.runtime.mutableStateOf<RaGameSession?>(null)
    private val raHardcoreActive = AtomicBoolean(false)
    private val isBootCompleted = AtomicBoolean(false)
    private val raHardcoreActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val showSwitchToHardcoreDialogState = androidx.compose.runtime.mutableStateOf(false)
    private val raStartupBannerState = androidx.compose.runtime.mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    private val raUnlockToastState = androidx.compose.runtime.mutableStateOf<RaUnlockToastData?>(null)
    private val raMeasuredPillState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raActiveLeaderboardState = androidx.compose.runtime.mutableStateOf<RaActiveLeaderboardData?>(null)
    private val raPrimedMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaAchievementBadge>>(emptyMap())
    private val raMeasuredMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaMeasuredProgress>>(emptyMap())
    private val raRichPresenceState = androidx.compose.runtime.mutableStateOf("")
    @Volatile private var activeRaHash: String = ""
    @Volatile private var lastRaLoggedInState = false
    private var raPollJob: Job? = null
    private var raPingJob: Job? = null
    private var raBannerJob: Job? = null
    private var raUnlockToastJob: Job? = null
    private var raMeasuredPillJob: Job? = null
    private val videoWidthState = androidx.compose.runtime.mutableIntStateOf(256)
    private val videoHeightState = androidx.compose.runtime.mutableIntStateOf(240)
    private val fpsValueState = androidx.compose.runtime.mutableIntStateOf(60)

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applySoftPatchFromUri(uri)
    }

    @Volatile private var glVpX = 0
    @Volatile private var glVpY = 0
    @Volatile private var vkVpY = 0
    @Volatile private var glVpW = 1
    @Volatile private var glVpH = 1
    @Volatile private var glSurfaceW = 1
    @Volatile private var glSurfaceH = 1
    @Volatile private var activeRotationDeg = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        inputManagerRef = getSystemService(android.hardware.input.InputManager::class.java)
        refreshConnectedGamepadState()
        val devListener = object : android.hardware.input.InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepadState()
        }
        inputDeviceListener = devListener
        inputManagerRef?.registerInputDeviceListener(devListener, android.os.Handler(android.os.Looper.getMainLooper()))
        AppThemeManager.applyImmersiveFullscreen(this)
        cachedKeyBindingsP1 = GamepadHotkeyHelper.snapshotBindings(0)
        cachedKeyBindingsP2 = GamepadHotkeyHelper.snapshotBindings(1)
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        showMultiplayerState.value -> showMultiplayerState.value = false
                        showRamFinderState.value -> showRamFinderState.value = false
                        showRaAccountState.value -> showRaAccountState.value = false
                        else -> togglePauseMenu()
                    }
                }
            },
        )

        val rawJson = intent.getStringExtra(EXTRA_ROM_JSON)
        romEntry = rawJson?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
        val rom = romEntry ?: run {
            Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        activeRomKey = RomRepository.getRomStorageKey(rom)
        refreshRomOverrides()
        activeSystem = rom.consoleSystem
        videoWidthState.intValue = if (activeSystem == ConsoleSystem.VMU) 480 else 640
        videoHeightState.intValue = if (activeSystem == ConsoleSystem.VMU) 320 else 480

        ShaderRepository.ensureExtracted(this)
        shaderSource = runCatching {
            assets.open("storm_dream_lcd.glsl").bufferedReader().use { it.readText() }
        }.getOrDefault("")

        // Apply active per-game / per-system RetroArch .slangp shader immediately before renderer creation
        val initOverlay = DreamPrefs.getOverlayProfile(activeSystem)
        NativeCore.nativeSetRetroArchShader(
            ShaderRepository.resolvePlayableSlangpPath(
                this,
                romOverrides.effectiveShaderPath(initOverlay.retroArchShaderPath),
            ),
        )

        refreshDisplayHz()
        val initCfg = DreamPrefs.coreConfigState.value
        val vkSupported = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
        activeGraphicsBackend = initCfg.graphicsBackend
        activeCustomDriverPath = initCfg.customVulkanDriverPath
        val wantVulkan = initCfg.graphicsBackend == 1 && vkSupported
        useVulkanState.value = wantVulkan
        activeBackendLabelState.value = if (wantVulkan) "Vulkan" else "OpenGL"
        refreshTelemetryAsync(wantVulkan)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        romSupportsTilt = false
        romSupportsGyro = false
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        // Single active video surface allocation: create GL or Vulkan view lazily on demand
        // (avoids allocating both EGL and Vulkan surfaces concurrently on Android 13 / Mali TV boxes).

        setContent {
            val initOverlayForTheme = DreamPrefs.overlayStateFor(activeSystem).value
            val systemThemeOverride = remember(initOverlayForTheme.uiThemeKey) {
                initOverlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
            }
            StormWatermelonTheme(themeOverride = systemThemeOverride) {
                val romOv = romOverridesState.value
                val skinKey = romOv.effectiveSkinKey(DreamPrefs.skinStateFor(activeSystem).value)
                val skinDim = DreamPrefs.skinDimmingStateFor(activeSystem).intValue
                val rawOverlayProfile = DreamPrefs.overlayStateFor(activeSystem).value
                val overlayProfile = remember(rawOverlayProfile, romOv) { romOv.applyToOverlayProfile(rawOverlayProfile) }
                val coreCfg = DreamPrefs.coreConfigState.value
                val autoSkinBezel = DreamPrefs.autoSkinBezelOrientationState.value
                val aspectMode = romOv.effectiveAspect(coreCfg.aspectMode)
                val effectiveOverlayFilter = overlayProfile.shaderOverlay
                val isVulkanActive = useVulkanState.value

                LaunchedEffect(overlayProfile.retroArchShaderPath) {
                    val playable = com.stormdream.emulator.data.ShaderRepository.resolvePlayableSlangpPath(
                        this@EmulatorActivity,
                        overlayProfile.retroArchShaderPath,
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    requestVideoRender()
                }

                LaunchedEffect(
                    effectiveOverlayFilter,
                    coreCfg.fsrSharpness,
                    coreCfg.fsrQualityMode,
                    coreCfg.frameGenerationEnabled,
                ) {
                    syncPostProcessConfig()
                    requestVideoRender()
                }

                BackHandler {
                    togglePauseMenu()
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                    val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                    val isLandscape = wPx > hPx
                    val activeScreenCfg = if (isLandscape) overlayProfile.landscapeScreen else overlayProfile.portraitScreen
                    val orientationSkinId = remember(skinKey, activeSystem, coreCfg.consoleSkinEnabled, autoSkinBezel, isLandscape, romOv) {
                        val skinOn = romOv.effectiveSkinEnabled(coreCfg.consoleSkinEnabled, autoSkinBezel, isLandscape)
                        if (skinOn) DreamSkinId.fromKey(skinKey, activeSystem) else DreamSkinId.NONE
                    }

                    LaunchedEffect(activeScreenCfg.rotationDeg) {
                        activeRotationDeg = activeScreenCfg.rotationDeg
                        NativeCore.nativeGlesSetRotation(activeScreenCfg.rotationDeg)
                        requestVideoRender()
                    }

                    val vpDensity = androidx.compose.ui.platform.LocalDensity.current
                    val vpLayoutDir = androidx.compose.ui.platform.LocalLayoutDirection.current
                    val vpSafeInsets = WindowInsets.safeDrawing
                    val vpSafeL = vpSafeInsets.getLeft(vpDensity, vpLayoutDir).toFloat()
                    val vpSafeT = vpSafeInsets.getTop(vpDensity).toFloat()
                    val vpSafeR = vpSafeInsets.getRight(vpDensity, vpLayoutDir).toFloat()
                    val vpSafeB = vpSafeInsets.getBottom(vpDensity).toFloat()
                    val screenRect = remember(
                        wPx, hPx, activeSystem, orientationSkinId, aspectMode,
                        videoWidthState.intValue, videoHeightState.intValue, activeScreenCfg,
                        vpSafeL, vpSafeT, vpSafeR, vpSafeB,
                    ) {
                        computeGameViewportRect(
                            containerW = wPx,
                            containerH = hPx,
                            skinId = orientationSkinId,
                            aspectMode = aspectMode,
                            nativeW = videoWidthState.intValue,
                            nativeH = videoHeightState.intValue,
                            customScreen = activeScreenCfg,
                            safeLeftPx = vpSafeL,
                            safeTopPx = vpSafeT,
                            safeRightPx = vpSafeR,
                            safeBottomPx = vpSafeB,
                            system = activeSystem,
                        )
                    }

                    SideEffect {
                        glVpX = screenRect.left.roundToInt()
                        glVpY = (hPx - screenRect.bottom).roundToInt().coerceAtLeast(0)
                        vkVpY = screenRect.top.roundToInt().coerceAtLeast(0)
                        glVpW = screenRect.width.roundToInt().coerceAtLeast(1)
                        glVpH = screenRect.height.roundToInt().coerceAtLeast(1)
                    }

                    val videoMod = Modifier.fillMaxSize()
                    if (isVulkanActive) {
                        AndroidView(
                            factory = { ensureVkView() },
                            modifier = videoMod,
                        )
                    } else {
                        AndroidView(
                            factory = { ensureGlView() },
                            modifier = videoMod,
                        )
                    }

                    val effectiveSkinId = remember(orientationSkinId, activeScreenCfg, screenRect, wPx, hPx) {
                        val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                            activeScreenCfg.screenPreset == 2 ||
                            (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                        if (isFullscreenMode && activeScreenCfg.hideSkinInFullscreen) DreamSkinId.NONE else orientationSkinId
                    }

                    ConsoleSkinOverlayView(
                        skinId = effectiveSkinId,
                        screenRect = screenRect,
                        dimmingPercent = skinDim,
                        modifier = Modifier.fillMaxSize(),
                        skinKeyOverride = if (effectiveSkinId != DreamSkinId.NONE) skinKey else null,
                    )
                    val effectiveBezelStyle = romOv.effectiveBezelStyle(overlayProfile.bezelStyle, autoSkinBezel, isLandscape)
                    val showBezel = if (romOv.overrides.bezelOverride.isNotEmpty()) {
                        !effectiveBezelStyle.equals("none", ignoreCase = true)
                    } else if (autoSkinBezel) {
                        isLandscape
                    } else {
                        effectiveSkinId == DreamSkinId.NONE
                    }
                    if (showBezel &&
                        com.stormdream.emulator.ui.emulator.skin.SystemBezelStyle.fromKey(effectiveBezelStyle) !=
                        com.stormdream.emulator.ui.emulator.skin.SystemBezelStyle.NONE
                    ) {
                        val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                            activeScreenCfg.screenPreset == 2 ||
                            (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                        if (!isFullscreenMode || !activeScreenCfg.hideSkinInFullscreen) {
                            com.stormdream.emulator.ui.emulator.skin.ConsoleBezelOverlayView(
                                system = activeSystem,
                                profile = overlayProfile.copy(bezelStyle = effectiveBezelStyle),
                                screenRect = screenRect,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    val isGamepadConn = isGamepadConnectedState.value
                    val hideGameplayForGamepad = coreCfg.hideTouchOnGamepad && isGamepadConn
                    androidx.compose.animation.AnimatedVisibility(
                        visible = coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad),
                        enter = androidx.compose.animation.fadeIn(tween(200)),
                        exit = androidx.compose.animation.fadeOut(tween(200)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    VirtualGamepadOverlay(
                        system = activeSystem,
                        profile = overlayProfile,
                        fastForwardActive = fastForwardActiveState.value,
                        fastForwardSpeed = coreCfg.fastForwardMultiplier,
                        onSelectFastForwardSpeed = { speed ->
                            DreamPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = speed) }
                            if (fastForward.get()) {
                                applyFastForwardState(true)
                            }
                            val speedLbl = if (speed % 1f == 0f) "${speed.roundToInt()}x" else "${String.format(java.util.Locale.US, "%.1f", speed)}x"
                            showToast("${getString(R.string.ff_speed_menu_title)}: $speedLbl")
                        },
                        rewindActive = rewindActiveState.value,
                        rewindSpeed = coreCfg.rewindSpeed,
                        onSelectRewindSpeed = { speed ->
                            DreamPrefs.updateCoreConfig { it.copy(rewindSpeed = speed) }
                            val lbl = if (speed < 0.75f) "0.5x" else "${speed.roundToInt()}x"
                            showToast("${getString(R.string.key_rewind)}: $lbl")
                        },
                        onKeyMaskChanged = { mask ->
                            touchKeyMask.set(mask)
                            pushCombinedKeys()
                        },
                        onPlayer2StartChanged = { pressed ->
                            player2TouchStart.set(pressed)
                            pushCombinedKeys()
                        },
                        onAnalogStickChanged = { ax, ay ->
                            pendingAnalogX[0].set((ax * 32767f).roundToInt().coerceIn(-32768, 32767))
                            pendingAnalogY[0].set((ay * 32767f).roundToInt().coerceIn(-32768, 32767))
                            pendingAnalogDirty[0].set(true)
                        },
                        onQuickSave = { saveStateSlot(0) },
                        onQuickLoad = { loadStateSlot(0) },
                        onToggleFastForward = {
                            val next = !fastForward.get()
                            val mult = applyFastForwardState(next)
                            showToast(if (next) getString(R.string.toast_ff_on_fmt, mult.toInt()) else getString(R.string.toast_ff_off))
                        },
                        onRewindTap = { performRewindStep() },
                        onOpenMenu = { togglePauseMenu() },
                        onTakeScreenshot = { captureScreenshot() },
                        onTurboMaskChanged = { mask ->
                            touchTurboMask.set(mask)
                        },
                        hideGameplayControls = hideGameplayForGamepad,
                        onSetFastForwardActive = { active -> applyFastForwardState(active) },
                        onSetRewindActive = { active -> applyRewindState(active) },
                        screenRect = screenRect,
                    )
                    }

                    if (coreCfg.showTranslateButton) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 50.dp, end = 12.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0A0D16))
                                .border(1.dp, Color(0x8800E5FF), CircleShape)
                                .clickable { showToast(getString(R.string.ctrl_show_translate_title)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = stringResource(R.string.ctrl_show_translate_title),
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (activeSystem == ConsoleSystem.DREAMCAST) {
                        val isPortraitPip = hPx > wPx
                        if (isPortraitPip) {
                            val pipRects = remember(wPx, hPx, activeSystem, overlayProfile, vpSafeL, vpSafeT, vpSafeR, vpSafeB, vpDensity.density) {
                                computeOverlayControlRects(
                                    width = wPx.toFloat(),
                                    height = hPx.toFloat(),
                                    system = activeSystem,
                                    profile = overlayProfile,
                                    safeLeftPx = vpSafeL,
                                    safeTopPx = vpSafeT,
                                    safeRightPx = vpSafeR,
                                    safeBottomPx = vpSafeB,
                                    densityPx = vpDensity.density,
                                )
                            }
                            val pipControlsTopPx = computeDreamPortraitControlsTopPx(activeSystem, overlayProfile, pipRects)
                            val pipDockRect = computeDreamPortraitDockRect(
                                screenRect = screenRect,
                                controlsTopPx = pipControlsTopPx,
                                viewportW = wPx.toFloat(),
                                viewportH = hPx.toFloat(),
                                safeLeftPx = vpSafeL,
                                safeTopPx = vpSafeT,
                                safeRightPx = vpSafeR,
                                densityPx = vpDensity.density,
                            )
                            val dockBottom = if (coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad)) {
                                pipDockRect.bottom
                            } else {
                                screenRect.bottom
                            }
                            val vmuEstHeightPx = with(vpDensity) { 68.dp.toPx() }
                            val vmuTopPx = (dockBottom + with(vpDensity) { 8.dp.toPx() })
                                .coerceAtMost((pipControlsTopPx - vmuEstHeightPx - with(vpDensity) { 4.dp.toPx() }).coerceAtLeast(dockBottom + with(vpDensity) { 6.dp.toPx() }))
                            val defFracY = ((vmuTopPx + vmuEstHeightPx * 0.5f) / hPx.toFloat().coerceAtLeast(1f)).coerceIn(0.08f, 0.90f)
                            VmuLcdPipOverlay(
                                vmuBitmapState = vmuLcdBitmapState,
                                compact = true,
                                visible = coreCfg.showVmuPip,
                                onToggleVisible = { show -> DreamPrefs.updateCoreConfig { it.copy(showVmuPip = show) } },
                                containerW = wPx.toFloat(),
                                containerH = hPx.toFloat(),
                                savedXFraction = coreCfg.vmuPipXPortrait,
                                savedYFraction = coreCfg.vmuPipYPortrait,
                                defaultXFraction = 0.50f,
                                defaultYFraction = defFracY,
                                minTopPx = dockBottom + with(vpDensity) { 6.dp.toPx() },
                                maxBottomPx = hPx.toFloat() - vpSafeB - with(vpDensity) { 4.dp.toPx() },
                                minLeftPx = vpSafeL + with(vpDensity) { 4.dp.toPx() },
                                maxRightPx = wPx.toFloat() - vpSafeR - with(vpDensity) { 4.dp.toPx() },
                                onPositionCommitted = { fx, fy ->
                                    DreamPrefs.updateCoreConfig { it.copy(vmuPipXPortrait = fx, vmuPipYPortrait = fy) }
                                },
                                modifier = Modifier.align(Alignment.TopStart),
                            )
                        } else {
                            // Landscape default: place cleanly below A/X beside START in the right wing (fallback to R-Y gap or left wing),
                            // clamping minTopPx below hotkeys and R so stale saved drag coordinates cannot collide with them.
                            val pipRectsLand = remember(wPx, hPx, activeSystem, overlayProfile, vpSafeL, vpSafeT, vpSafeR, vpSafeB, vpDensity.density) {
                                computeOverlayControlRects(
                                    width = wPx.toFloat(),
                                    height = hPx.toFloat(),
                                    system = activeSystem,
                                    profile = overlayProfile,
                                    safeLeftPx = vpSafeL,
                                    safeTopPx = vpSafeT,
                                    safeRightPx = vpSafeR,
                                    safeBottomPx = vpSafeB,
                                    densityPx = vpDensity.density,
                                )
                            }
                            val vmuEstWPx = with(vpDensity) { 78.dp.toPx() }
                            val vmuEstHPx = with(vpDensity) { 70.dp.toPx() }
                            val padPx = with(vpDensity) { 4.dp.toPx() }
                            val hkClusterBottomPx = vpSafeT + with(vpDensity) { 104.dp.toPx() }
                            val rBottomPx = pipRectsLand.shoulderRCenter.y + pipRectsLand.shoulderRH * 0.5f
                            val yTopPx = pipRectsLand.btnYCenter.y - pipRectsLand.btnYRadius
                            val axBottomPx = maxOf(
                                pipRectsLand.btnACenter.y + pipRectsLand.btnARadius,
                                pipRectsLand.btnXCenter.y + pipRectsLand.btnXRadius,
                            )
                            val startLeftPx = pipRectsLand.startCenter.x - pipRectsLand.startW * 0.5f
                            val aLeftPx = pipRectsLand.btnACenter.x - pipRectsLand.btnARadius
                            val xBottomPx = pipRectsLand.btnXCenter.y + pipRectsLand.btnXRadius
                            val bottomRightSlotW = startLeftPx - screenRect.right - padPx * 2f
                            val bottomRightSlotH = (hPx - vpSafeB - padPx) - (axBottomPx + padPx)
                            val useBottomRightBesideStart = bottomRightSlotW >= vmuEstWPx * 0.92f && bottomRightSlotH >= vmuEstHPx * 0.92f
                            val besideAStartW = minOf(aLeftPx, startLeftPx) - screenRect.right - padPx * 2f
                            val besideAStartH = (hPx - vpSafeB - padPx) - (xBottomPx + padPx)
                            val useBottomRightBesideAAndStart = !useBottomRightBesideStart &&
                                besideAStartW >= vmuEstWPx * 0.92f && besideAStartH >= vmuEstHPx * 0.92f
                            val rightGapRY = yTopPx - rBottomPx
                            val useRightGapRY = !useBottomRightBesideStart && !useBottomRightBesideAAndStart && rightGapRY >= vmuEstHPx + padPx * 2f
                            val defLandCenterX = when {
                                useBottomRightBesideStart -> (screenRect.right + startLeftPx) * 0.5f
                                useBottomRightBesideAAndStart -> (screenRect.right + minOf(aLeftPx, startLeftPx)) * 0.5f
                                useRightGapRY -> (maxOf(screenRect.right + padPx, wPx - vpSafeR - with(vpDensity) { 108.dp.toPx() }) + (wPx - vpSafeR - padPx)) * 0.5f
                                (screenRect.left - vpSafeL) >= vmuEstWPx + padPx * 2f -> (vpSafeL + minOf(screenRect.left, vpSafeL + with(vpDensity) { 112.dp.toPx() })) * 0.5f
                                else -> wPx - vpSafeR - vmuEstWPx * 0.5f - padPx
                            }
                            val defLandCenterY = when {
                                useBottomRightBesideStart -> ((axBottomPx + padPx) + (hPx - vpSafeB - padPx)) * 0.5f
                                useBottomRightBesideAAndStart -> ((xBottomPx + padPx) + (hPx - vpSafeB - padPx)) * 0.5f
                                useRightGapRY -> (maxOf(hkClusterBottomPx + padPx, rBottomPx + padPx) + (yTopPx - padPx)) * 0.5f
                                else -> {
                                    val dpadBot = pipRectsLand.dpadCenter.y + pipRectsLand.dpadRadius
                                    val auxTop = pipRectsLand.dpadAuxCenter.y - pipRectsLand.dpadAuxRadius
                                    if (auxTop - dpadBot >= vmuEstHPx + padPx * 2f) (dpadBot + auxTop) * 0.5f
                                    else (pipRectsLand.shoulderLCenter.y + pipRectsLand.shoulderLH * 0.5f + pipRectsLand.dpadCenter.y - pipRectsLand.dpadRadius) * 0.5f
                                }
                            }
                            val defLandX = (defLandCenterX / wPx.toFloat().coerceAtLeast(1f)).coerceIn(0.05f, 0.96f)
                            val defLandY = (defLandCenterY / hPx.toFloat().coerceAtLeast(1f)).coerceIn(0.32f, 0.94f)
                            val clampedMinTopPx = maxOf(hkClusterBottomPx + padPx * 1.5f, rBottomPx + padPx * 1.5f)
                            VmuLcdPipOverlay(
                                vmuBitmapState = vmuLcdBitmapState,
                                compact = true,
                                visible = coreCfg.showVmuPip,
                                onToggleVisible = { show -> DreamPrefs.updateCoreConfig { it.copy(showVmuPip = show) } },
                                containerW = wPx.toFloat(),
                                containerH = hPx.toFloat(),
                                savedXFraction = coreCfg.vmuPipXLandscape,
                                savedYFraction = coreCfg.vmuPipYLandscape,
                                defaultXFraction = defLandX,
                                defaultYFraction = defLandY,
                                minTopPx = clampedMinTopPx,
                                maxBottomPx = hPx.toFloat() - vpSafeB - padPx,
                                minLeftPx = vpSafeL + padPx,
                                maxRightPx = wPx.toFloat() - vpSafeR - padPx,
                                onPositionCommitted = { fx, fy ->
                                    DreamPrefs.updateCoreConfig { it.copy(vmuPipXLandscape = fx, vmuPipYLandscape = fy) }
                                },
                                modifier = Modifier.align(Alignment.TopStart),
                            )
                        }
                    }

                    if (coreCfg.showFpsCounter) {
                        val fpsAlign = when (coreCfg.fpsCounterPosition) {
                            1 -> Alignment.TopEnd
                            2 -> Alignment.BottomStart
                            3 -> Alignment.BottomEnd
                            else -> Alignment.TopStart
                        }
                        val isTop = coreCfg.fpsCounterPosition == 0 || coreCfg.fpsCounterPosition == 1
                        EmulatorFpsBadge(
                            fpsState = fpsValueState,
                            modifier = Modifier
                                .align(fpsAlign)
                                .then(if (isTop) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
                                .stormHorizontalSafePadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }

                    // RetroAchievements Section E Startup Mode Banner
                    AnimatedVisibility(
                        visible = raStartupBannerState.value != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .stormTopSystemBarPadding()
                            .stormHorizontalSafePadding()
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                    ) {
                        raStartupBannerState.value?.let { (sess, hc) ->
                            RaStartupSessionBanner(session = sess, hardcore = hc)
                        }
                    }

                    // RetroAchievements Achievement Unlocked Toast
                    val notifAlign = if (DreamPrefs.getRaNotifPosition() == "bottom") Alignment.BottomCenter else Alignment.TopCenter
                    AnimatedVisibility(
                        visible = raUnlockToastState.value != null,
                        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        modifier = Modifier
                            .align(notifAlign)
                            .then(
                                if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding()
                                else Modifier.stormBottomSystemBarPadding()
                            )
                            .stormHorizontalSafePadding()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        raUnlockToastState.value?.let { toast ->
                            RaUnlockToastCard(toast = toast)
                        }
                    }

                    // RetroAchievements Primed Challenge Indicators
                    if (DreamPrefs.isRaChallengeIndicators() && raPrimedMapState.value.isNotEmpty()) {
                        RaChallengeOverlayStrip(
                            primed = raPrimedMapState.value.values.toList(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 12.dp, end = 12.dp),
                        )
                    }

                    // RetroAchievements Measured Progress Pill
                    if (DreamPrefs.isRaProgressIndicators()) {
                        raMeasuredPillState.value?.let { pillText ->
                            RaMeasuredPill(
                                text = pillText,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .stormTopSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(top = 12.dp, start = 12.dp),
                            )
                        }
                    }

                    // RetroAchievements Active Leaderboard Tracker Pill
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        raActiveLeaderboardState.value?.let { lbData ->
                            RaLeaderboardTrackerPill(
                                lb = lbData,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .stormBottomSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(end = 12.dp, bottom = 14.dp),
                            )
                        }
                    }

                    statusToastState.value?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .stormBottomSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(bottom = 22.dp, start = 16.dp, end = 16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xEB1D5FD6), Color(0xEB2563EB))))
                                .border(1.5.dp, Color(0xCC60A5FA), RoundedCornerShape(14.dp))
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(msg, color = Color.White, fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }


                    // Wave 2: Floating In-Game SGW Walkthrough Overlay (never pauses gameplay)
                    StormWalkthroughHudHost(
                        gameTitle = rom.displayTitle,
                        platformName = "Dreamcast",
                        sgwPlatformId = 226,
                        isRaHardcore = raHardcoreActiveState.value,
                        onApplyCheat = { chTitle, chCode ->
                            if (raHardcoreActive.get()) false
                            else {
                                val rKey = RomRepository.getRomStorageKey(rom)
                                val list = DreamPrefs.getCheatsForRom(rKey).toMutableList()
                                val existingIdx = list.indexOfFirst { it.code.trim().equals(chCode.trim(), ignoreCase = true) }
                                if (existingIdx >= 0) {
                                    list[existingIdx] = list[existingIdx].copy(enabled = true)
                                } else {
                                    list.add(CheatItem(id = "wt_${System.currentTimeMillis()}", name = chTitle, code = chCode.trim(), enabled = true))
                                }
                                DreamPrefs.saveCheatsForRom(rKey, list)
                                applyCheats(list)
                                true
                            }
                        },
                    )

                    if (showPauseMenuState.value) {
                        val coverPath = remember(rom) {
                            BoxArtRepository.getCachedBoxArtPath(this@EmulatorActivity, rom, allowLibretro = true, allowRa = true)
                        }
                        PauseMenuOverlay(
                            rom = rom,
                            system = activeSystem,
                            boxArtPath = coverPath,
                            sessionStartMs = sessionStartMs,
                            activeCoreName = activeCoreLabelState.value,
                            activeBackendLabel = activeBackendLabelState.value,
                            fastForwardActive = fastForwardActiveState.value,
                            rewindAvailableFrames = rewindFramesState.intValue,
                            raSession = raSessionState.value,
                            raHardcoreActive = raHardcoreActiveState.value,
                            raRichPresence = raRichPresenceState.value,
                            raPrimedIds = raPrimedMapState.value.keys,
                            raMeasuredMap = raMeasuredMapState.value,
                            linkStatus = linkStatusState.value,
                            onResume = { setPaused(false) },
                            onQuickSave = { slot -> saveStateSlot(slot) },
                            onQuickLoad = { slot -> loadStateSlot(slot) },
                            onSaveSlot = { slot -> saveStateSlot(slot) },
                            onLoadSlot = { slot -> loadStateSlot(slot) },
                            onRewindStep = { performRewindStep() },
                            onToggleFastForward = {
                                val next = !fastForward.get()
                                applyFastForwardState(next)
                            },
                            onToggleHardcoreMode = { targetHc -> requestRaModeSwitch(targetHc) },
                            onHardcoreBlocked = { msg -> showToast(msg) },
                            onOpenSkinPicker = { showSkinPickerState.value = true },
                            onOpenOverlayPicker = { showOverlayPickerState.value = true },
                            onOpenLayoutEditor = {
                                val intent = Intent(this@EmulatorActivity, LayoutEditorActivity::class.java).apply {
                                    putExtra("system", activeSystem.name)
                                }
                                startActivity(intent)
                            },
                            onOpenRamFinder = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_ram_finder))
                                } else {
                                    showRamFinderState.value = true
                                }
                            },
                            onOpenMultiplayer = { showMultiplayerState.value = true },
                            onOpenRaAccount = { showRaAccountState.value = true },
                            onFdsFlipSide = if (activeSystem == ConsoleSystem.DREAMCAST) {
                                {
                                    coreLock.withLock {
                                        if (nativeHandle != 0L) NativeCore.nativeDiscSwap(nativeHandle, -1)
                                    }
                                    showToast(getString(R.string.action_disc_next))
                                    setPaused(false)
                                }
                            } else null,
                            onFdsEjectInsert = if (activeSystem in setOf(ConsoleSystem.NAOMI, ConsoleSystem.NAOMI2, ConsoleSystem.ATOMISWAVE, ConsoleSystem.HIKARU, ConsoleSystem.SYSTEM_SP)) {
                                {
                                    // Pulse JVS Test cleanly and auto-release so Hikaru/System SP NEVER latch stuck
                                    jvsReleaseJob?.cancel()
                                    jvsReleaseJob = activityScope.launch(Dispatchers.Default) {
                                        coreLock.withLock {
                                            if (nativeHandle != 0L) NativeCore.nativeSetJvsService(nativeHandle, true, false)
                                        }
                                        delay(120L)
                                        coreLock.withLock {
                                            if (nativeHandle != 0L) NativeCore.nativeSetJvsService(nativeHandle, false, false)
                                        }
                                    }
                                    showToast(getString(R.string.action_jvs_test))
                                    setPaused(false)
                                }
                            } else null,
                            onInsertCoin = if (activeSystem in setOf(ConsoleSystem.NAOMI, ConsoleSystem.NAOMI2, ConsoleSystem.ATOMISWAVE, ConsoleSystem.HIKARU, ConsoleSystem.SYSTEM_SP)) {
                                {
                                    coreLock.withLock {
                                        if (nativeHandle != 0L) NativeCore.nativeInsertCoin(nativeHandle, 0)
                                    }
                                    showToast(getString(R.string.action_coin))
                                    setPaused(false)
                                }
                            } else null,
                            onMicPulse = if (activeSystem == ConsoleSystem.VMU) {
                                {
                                    vmuModeReleaseJob?.cancel()
                                    vmuModeReleaseJob = activityScope.launch(Dispatchers.Default) {
                                        coreLock.withLock {
                                            if (nativeHandle != 0L) NativeCore.nativeVmuSetButtons(nativeHandle, NativeCore.KEY_VMU_MODE)
                                        }
                                        delay(110L)
                                        coreLock.withLock {
                                            if (nativeHandle != 0L) NativeCore.nativeVmuSetButtons(nativeHandle, 0)
                                        }
                                    }
                                    setPaused(false)
                                }
                            } else null,
                            onConfigApplied = { applyCoreConfig() },
                            onCheatsUpdated = { list -> applyCheats(list) },
                            onApplySoftPatch = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_patch))
                                } else {
                                    patchPickerLauncher.launch(arrayOf("*/*"))
                                }
                            },
                            onTakeScreenshot = { captureScreenshot() },
                            onOpenSettings = {
                                startActivity(
                                    Intent(this@EmulatorActivity, SettingsActivity::class.java).apply {
                                        putExtra("in_game", true)
                                    }
                                )
                            },
                            onReset = {
                                coreLock.withLock {
                                    if (nativeHandle != 0L) {
                                        NativeCore.nativeReset(nativeHandle)
                                        NativeCore.raReset(nativeHandle)
                                    }
                                }
                                raPrimedMapState.value = emptyMap()
                                raMeasuredMapState.value = emptyMap()
                                raActiveLeaderboardState.value = null
                                setPaused(false)
                            },
                            onExit = {
                                performAutoSaveIfConfigured(force = true)
                                flushSram()
                                finish()
                            },
                            liveFrameBitmap = livePauseFrameState.value,
                        )
                    }

                    if (showMultiplayerState.value) {
                        MultiplayerDialog(
                            nativeHandle = nativeHandle,
                            romTitle = rom.displayTitle,
                            onConfigChanged = { applyCoreConfig() },
                            onDismiss = { showMultiplayerState.value = false },
                        )
                    }

                    if (showSkinPickerState.value) {
                        ConsoleSkinPickerDialog(
                            initialSystem = activeSystem,
                            onDismiss = { showSkinPickerState.value = false },
                        )
                    }

                    if (showOverlayPickerState.value) {
                        OverlayPickerDialog(
                            initialSystem = activeSystem,
                            liveFrameBitmap = livePauseFrameState.value,
                            onShaderChanged = { sys, path ->
                                if (sys == activeSystem) {
                                    NativeCore.nativeSetRetroArchShader(path)
                                    requestVideoRender()
                                }
                            },
                            onDismiss = { showOverlayPickerState.value = false },
                        )
                    }

                    if (showRamFinderState.value) {
                        val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
                        RamCheatFinderDialog(
                            system = activeSystem,
                            onResetSearch = { region, size ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeMemSearchReset(nativeHandle, region, size) else 0
                                }
                            },
                            onFilterSearch = { op, target ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeMemSearchFilter(nativeHandle, op, target) else 0
                                }
                            },
                            onFetchResults = {
                                coreLock.withLock {
                                    if (nativeHandle == 0L) emptyList() else {
                                        val addrs = IntArray(64)
                                        val vals = IntArray(64)
                                        val n = NativeCore.nativeMemSearchGetResults(nativeHandle, addrs, vals)
                                        (0 until n).map { idx -> RamSearchHit(addrs[idx], vals[idx]) }
                                    }
                                }
                            },
                            onWriteValue = { region, offset, value, size ->
                                coreLock.withLock {
                                    nativeHandle != 0L && NativeCore.nativeWriteMemory(nativeHandle, region, offset, value, size) == 0
                                }
                            },
                            onAddAsCheat = { name, code ->
                                val cur = DreamPrefs.getCheatsForRom(romKey)
                                val next = cur + CheatItem(UUID.randomUUID().toString(), name, code, true)
                                DreamPrefs.saveCheatsForRom(romKey, next)
                                applyCheats(next)
                            },
                            onDismiss = { showRamFinderState.value = false },
                        )
                    }

                    if (showRaAccountState.value) {
                        RetroAchievementsAccountDialog(
                            onHardcoreChanged = { wantsHardcore ->
                                if (raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) {
                                    requestRaModeSwitch(wantsHardcore)
                                } else {
                                    DreamPrefs.setRaHardcore(wantsHardcore)
                                    if (wantsHardcore) DreamPrefs.setRaRichPresence(true)
                                }
                            },
                            onDismiss = {
                                showRaAccountState.value = false
                                refreshRaSessionAsync()
                            },
                        )
                    }

                    if (showSwitchToHardcoreDialogState.value) {
                        RaSwitchToHardcoreConfirmDialog(
                            onConfirm = {
                                showSwitchToHardcoreDialogState.value = false
                                executeSwitchToHardcore()
                            },
                            onDismiss = {
                                showSwitchToHardcoreDialogState.value = false
                                DreamPrefs.setRaHardcore(false)
                            },
                        )
                    }
                }
            }
        }

        bootNativeCore(rom)
    }

    private fun ensureGlView(): GLSurfaceView = glView ?: createGlSurfaceView().also { glView = it }

    private fun ensureVkView(): SurfaceView = vkView ?: createVulkanSurfaceView().also { vkView = it }

    private fun createGlSurfaceView(): GLSurfaceView = GLSurfaceView(this).apply {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                NativeCore.nativeGlesInit(shaderSource)
                val playable = ShaderRepository.resolvePlayableSlangpPath(
                    this@EmulatorActivity,
                    romOverrides.effectiveShaderPath(DreamPrefs.getOverlayProfile(activeSystem).retroArchShaderPath),
                )
                NativeCore.nativeSetRetroArchShader(playable)
                syncPostProcessConfig()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                NativeCore.nativeGlesResize(glSurfaceW, glSurfaceH)
                updateSurfaceFrameRateHint(DreamPrefs.coreConfigState.value.frameGenerationEnabled)
            }

            override fun onDrawFrame(gl: GL10?) {
                val h = nativeHandle
                if (h == 0L) return
                val cfg = DreamPrefs.coreConfigState.value
                val romOv = romOverrides
                val overlayProf = DreamPrefs.getOverlayProfile(activeSystem)
                val displayMode = romOv.effectiveFilter(overlayProf.shaderOverlay)
                val ghosting = 0f
                val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
                val isGray = false
                val effectiveAspect = romOv.effectiveAspect(cfg.aspectMode)
                val intScale = effectiveAspect == 1
                coreLock.withLock {
                    NativeCore.nativeGlesRender(
                        h, glVpX, glVpY, glVpW, glVpH,
                        displayMode, ghosting, ccStrength, isGray, intScale,
                    )
                }
            }
        })
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
    }

    private fun createVulkanSurfaceView(): SurfaceView = SurfaceView(this).apply {
        holder.addCallback(object : SurfaceHolder.Callback {
            private fun tryInitVulkanSurface(holder: SurfaceHolder, fallbackOnFail: Boolean) {
                val driverPath = DreamPrefs.coreConfigState.value.customVulkanDriverPath
                val ok = vkLock.withLock {
                    NativeCore.nativeVkInit(
                        holder.surface,
                        driverPath,
                        applicationInfo.nativeLibraryDir,
                        cacheDir.absolutePath,
                    )
                }
                if (ok) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(true)
                    activeBackendLabelState.value = "Vulkan"
                    val playable = ShaderRepository.resolvePlayableSlangpPath(
                        this@EmulatorActivity,
                        romOverrides.effectiveShaderPath(DreamPrefs.getOverlayProfile(activeSystem).retroArchShaderPath),
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    syncPostProcessConfig()
                    pendingVkRender.set(true)
                    refreshTelemetryAsync(true)
                } else if (fallbackOnFail) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(false)
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.onResume()
                    showToast(getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }

            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                if (frame != null && frame.width() > 0 && frame.height() > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = false)
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                refreshDisplayHz()
                if (!vulkanReady.get() && useVulkanState.value && width > 0 && height > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = true)
                }
                if (vulkanReady.get()) {
                    vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                    updateSurfaceFrameRateHint(DreamPrefs.coreConfigState.value.frameGenerationEnabled)
                    pendingVkRender.set(true)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
            }
        })
    }


    private fun syncViewportForSurface(width: Int, height: Int) {
        val cw = width.coerceAtLeast(1)
        val ch = height.coerceAtLeast(1)
        val isLand = cw > ch
        val cfg = DreamPrefs.coreConfigState.value
        val romOv = romOverrides
        val ov = DreamPrefs.getOverlayProfile(activeSystem)
        val activeScreen = if (isLand) ov.landscapeScreen else ov.portraitScreen
        val skinKey = romOv.effectiveSkinKey(DreamPrefs.getSkinKey(activeSystem))
        val autoSkinBezel = DreamPrefs.autoSkinBezelOrientationState.value
        val skinOn = romOv.effectiveSkinEnabled(cfg.consoleSkinEnabled, autoSkinBezel, isLand)
        val skinId = if (skinOn) com.stormdream.emulator.ui.emulator.skin.DreamSkinId.fromKey(skinKey, activeSystem) else com.stormdream.emulator.ui.emulator.skin.DreamSkinId.NONE
        val rect = com.stormdream.emulator.ui.emulator.skin.computeGameViewportRect(
            containerW = cw,
            containerH = ch,
            skinId = skinId,
            aspectMode = romOv.effectiveAspect(cfg.aspectMode),
            nativeW = videoWidthState.intValue,
            nativeH = videoHeightState.intValue,
            customScreen = activeScreen,
            system = activeSystem,
        )
        glVpX = kotlin.math.round(rect.left).toInt()
        glVpY = kotlin.math.round(ch - rect.bottom).toInt().coerceAtLeast(0)
        vkVpY = kotlin.math.round(rect.top).toInt().coerceAtLeast(0)
        glVpW = kotlin.math.round(rect.width).toInt().coerceAtLeast(1)
        glVpH = kotlin.math.round(rect.height).toInt().coerceAtLeast(1)
    }

    private fun refreshDisplayHz(): Float {
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display?.refreshRate ?: 60f
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay?.refreshRate ?: 60f
            }
        }.getOrDefault(60f)
        displayRefreshHz = hz
        return hz
    }

    private fun refreshTelemetryAsync(@Suppress("UNUSED_PARAMETER") expectVulkan: Boolean) {
        activityScope.launch(Dispatchers.IO) {
            val tel = com.stormdream.emulator.vulkandriver.VulkanDriverRepository.readGraphicsTelemetry(this@EmulatorActivity)
            val vkLabel = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.let { ver ->
                if (ver.isNotBlank()) "Vulkan $ver" else "Vulkan"
            }
            val glesLabel = if (tel.glesVersion.isNotBlank()) "GLES ${tel.glesVersion}" else "GLES"
            withContext(Dispatchers.Main) {
                activeBackendLabelState.value = if (useVulkanState.value) vkLabel else glesLabel
            }
        }
    }

    private fun fallbackToOpenGlFromVulkan() {
        vulkanReady.set(false)
        vkRenderFailures.set(0)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        runOnUiThread {
            if (useVulkanState.value) {
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                glView?.let { gl -> gl.post { gl.onResume() } }
                showToast(getString(R.string.toast_vulkan_fallback))
                refreshTelemetryAsync(false)
            }
        }
    }

    private fun renderVulkanFrame() {
        if (!vulkanReady.get() || nativeHandle == 0L) return
        val cfg = DreamPrefs.coreConfigState.value
        val romOv = romOverrides
        val overlayProf = DreamPrefs.getOverlayProfile(activeSystem)
        val displayMode = romOv.effectiveFilter(overlayProf.shaderOverlay)
        val ghosting = 0f
        val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
        val isGray = false
        val effectiveAspect = romOv.effectiveAspect(cfg.aspectMode)
        val intScale = effectiveAspect == 1
        var rendered = true
        vkLock.withLock {
            if (vulkanReady.get()) {
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        rendered = NativeCore.nativeVkRender(
                            nativeHandle,
                            glVpX,
                            vkVpY,
                            glVpW,
                            glVpH,
                            displayMode,
                            activeRotationDeg,
                            ghosting,
                            ccStrength,
                            isGray,
                            intScale,
                        )
                    }
                }
            }
        }
        if (rendered) {
            vkRenderFailures.set(0)
        } else if (vkRenderFailures.incrementAndGet() >= 45) {
            fallbackToOpenGlFromVulkan()
        }
    }

    private fun requestVideoRender() {
        if (useVulkanState.value) {
            if (Thread.currentThread() === emuThread) {
                renderVulkanFrame()
            } else {
                pendingVkRender.set(true)
            }
        } else {
            glView?.requestRender()
        }
    }

    private fun bootNativeCore(rom: RomEntry) {
        isBootCompleted.set(false)
        val seedLoggedIn = RetroAchievementsClient.isLoggedIn()
        val seedHc = seedLoggedIn && DreamPrefs.isRaHardcore()
        lastRaLoggedInState = seedLoggedIn
        raHardcoreActive.set(seedHc)
        raHardcoreActiveState.value = seedHc
        activityScope.launch(Dispatchers.IO) {
            val streamedPath = intent.getStringExtra(EXTRA_STREAMED_ROM_PATH)?.trim().orEmpty()
            val cachedRom = if (streamedPath.isNotEmpty() && java.io.File(streamedPath).isFile) {
                java.io.File(streamedPath)
            } else {
                RomRepository.materializeRomToCache(this@EmulatorActivity, rom)
            }
            if (cachedRom == null) {
                activityScope.launch(Dispatchers.Main) {
                    Toast.makeText(this@EmulatorActivity, getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                    finish()
                }
                return@launch
            }

            val patchFile = if (rom.softPatchUri.isNotBlank()) {
                RomRepository.materializeUriToCache(
                    this@EmulatorActivity,
                    Uri.parse(rom.softPatchUri),
                    "patches",
                )
            } else null

            val h = NativeCore.nativeCreate()
            if (h == 0L) {
                activityScope.launch(Dispatchers.Main) { finish() }
                return@launch
            }

            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            raHardcoreActive.set(raActiveHardcore)
            runOnUiThread { raHardcoreActiveState.value = raActiveHardcore }

            coreLock.withLock {
                nativeHandle = h
                applyCoreConfigLocked(h, rom)
                val rc = NativeCore.nativeLoadRomFile(h, cachedRom.absolutePath)
                if (rc != 0) {
                    NativeCore.nativeDestroy(h)
                    nativeHandle = 0L
                    activityScope.launch(Dispatchers.Main) {
                        Toast.makeText(this@EmulatorActivity, getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        finish()
                    }
                    return@launch
                }
                // Guarantee JVS Test/Service switches are unlatched on boot (prevents Hikaru/System SP stuck test menu)
                NativeCore.nativeSetJvsService(h, false, false)

                if (patchFile != null) {
                    NativeCore.nativeApplyPatchFile(h, patchFile.absolutePath)
                }

                val sramFile = RomRepository.getSramFile(this@EmulatorActivity, rom)
                if (sramFile.exists() && sramFile.length() > 0L) {
                    NativeCore.nativeLoadSramFile(h, sramFile.absolutePath)
                }

                val wh = IntArray(2)
                val nativeFps = NativeCore.nativeGetVideoInfo(h, wh)
                if (wh[0] > 0 && wh[1] > 0) {
                    videoWidthState.intValue = wh[0]
                    videoHeightState.intValue = wh[1]
                }
                if (nativeFps in 30f..120f) {
                    targetFrameDurationNs = (1_000_000_000.0 / nativeFps.toDouble()).toLong()
                } else {
                    targetFrameDurationNs = FRAME_DURATION_NS
                }

                NativeCore.getRomInfo(h)?.let { info ->
                    val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
                    activeCoreLabelState.value = coreName
                    RetroAchievementsClient.currentCoreName = coreName
                }

                // Sync Hardcore gatekeeper BEFORE running any frames (never load save states or cheats in Hardcore)
                NativeCore.setHardcoreMode(h, raActiveHardcore)
                if (raActiveHardcore || !romOverrides.effectiveCheatsEnabled()) {
                    NativeCore.nativeCheatsClear(h)
                } else {
                    val cheats = DreamPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                    applyCheatsLocked(h, cheats)
                }

                NativeCore.nativeSetAudioLatencyMs(h, romOverrides.effectiveAudioLatencyMs(DreamPrefs.coreConfigState.value.audioLatencyMs))
                NativeCore.nativeSetAudioStereoPanorama(h, romOverrides.effectiveStereoPanorama(DreamPrefs.coreConfigState.value.audioStereoPanorama))
                NativeCore.nativeAudioStart(h)
                if (DreamPrefs.coreConfigState.value.audioMuted) {
                    NativeCore.nativeAudioPause(true)
                }
                val bootCfg = DreamPrefs.coreConfigState.value
                lastPeriodicSaveMs = System.currentTimeMillis()
                autoSavedOnExit.set(false)
                if (bootCfg.autoLoadOnStart && !raActiveHardcore) {
                    val autoFile = RomRepository.getStateFile(this@EmulatorActivity, rom, 0)
                    if (autoFile.exists() && autoFile.length() > 0L) {
                        if (NativeCore.nativeLoadStateFile(h, autoFile.absolutePath) == 0) {
                            requestVideoRender()
                        }
                    }
                }
            }

            sessionStartMs = System.currentTimeMillis()
            syncPostProcessConfig()
            startEmulationLoop()
                isBootCompleted.set(true)

            // Lookup RetroAchievements & activate live rcheevos runtime if signed in
            lastRaLoggedInState = RetroAchievementsClient.isLoggedIn()
            if (lastRaLoggedInState) {
                val loadedHash = coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
                }
                val raHash = loadedHash?.takeIf { it.isNotBlank() }
                    ?: NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                if (!raHash.isNullOrBlank()) {
                    activeRaHash = raHash
                    val session = RetroAchievementsClient.lookupGameSession(raHash)
                    if (session != null) {
                        raSessionState.value = session
                        val activeHc = raHardcoreActive.get()
                        RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                activateRaRuntimeLocked(nativeHandle, session, activeHc)
                            }
                        }
                        showRaStartupBanner(session, activeHc)
                        startRaLoops()
                    }
                }
            }
        }
    }

    private fun refreshRaSessionAsync() {
        val rom = romEntry ?: return
        if (!RetroAchievementsClient.isLoggedIn()) {
            raPollJob?.cancel()
            raPingJob?.cancel()
            raSessionState.value = null
            if (raHardcoreActive.get()) {
                raHardcoreActive.set(false)
                runOnUiThread { raHardcoreActiveState.value = false }
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, false)
                        NativeCore.raClearAll(nativeHandle)
                    }
                }
            }
            return
        }
        activityScope.launch(Dispatchers.IO) {
            val loadedHash = coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: RomRepository.materializeRomToCache(this@EmulatorActivity, rom)?.let { cachedRom ->
                    NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                }
                ?: return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            val wasNull = raSessionState.value == null
            raSessionState.value = session
            if (wasNull) {
                val activeHc = RetroAchievementsClient.isHardcore()
                raHardcoreActive.set(activeHc)
                runOnUiThread { raHardcoreActiveState.value = activeHc }
                RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, activeHc)
                        applyCoreConfigLocked(nativeHandle, rom)
                        if (activeHc) NativeCore.nativeCheatsClear(nativeHandle)
                        activateRaRuntimeLocked(nativeHandle, session, activeHc)
                    }
                }
                showRaStartupBanner(session, activeHc)
                startRaLoops()
            }
        }
    }

    private fun sleepUntilNs(targetNs: Long, thermalThrottle: Boolean) {
        var remainingNs = targetNs - System.nanoTime()
        if (remainingNs <= 0L) return
        if (thermalThrottle) {
            LockSupport.parkNanos(remainingNs)
            return
        }
        if (remainingNs > 2_000_000L) {
            LockSupport.parkNanos(remainingNs - 1_500_000L)
        }
        while (isRunning.get() && !isPaused.get()) {
            remainingNs = targetNs - System.nanoTime()
            if (remainingNs <= 0L) break
            if (remainingNs > 400_000L) {
                Thread.yield()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Thread.onSpinWait()
            } else {
                Thread.yield()
            }
        }
    }

    @Volatile private var lastHintedFrameRate: Float = -1f

    private fun updateSurfaceFrameRateHint(frameGenEnabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || displayRefreshHz < 75f) return
        val targetRate = if (frameGenEnabled) 120f else 60f
        if (lastHintedFrameRate == targetRate) return
        runOnUiThread {
            val activeSurface = if (useVulkanState.value) {
                vkView?.holder?.surface
            } else {
                glView?.holder?.surface
            }
            if (activeSurface != null && activeSurface.isValid) {
                runCatching {
                    activeSurface.setFrameRate(targetRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                    lastHintedFrameRate = targetRate
                }
            }
        }
    }

    private fun syncPostProcessConfig() {
        val cfg = DreamPrefs.coreConfigState.value
        val overlayProf = DreamPrefs.getOverlayProfile(activeSystem)
        val effectiveFilter = romOverrides.effectiveFilter(overlayProf.shaderOverlay)
        val fsrMode = when (effectiveFilter) {
            NativeCore.FILTER_FSR1 -> 1
            NativeCore.FILTER_FSR3 -> 2
            else -> 0
        }
        runCatching {
            NativeCore.nativeSetPostProcess(
                fsrMode,
                cfg.fsrSharpness.coerceIn(0, 100) / 100f,
                cfg.fsrQualityMode.coerceIn(0, 5),
                cfg.frameGenerationEnabled,
            )
        }
        if (!cfg.frameGenerationEnabled) {
            runCatching { NativeCore.nativeSetFrameGenAlpha(0.0f) }
        }
        val dMode = cfg.depth3dMode.coerceIn(0, 3)
        val dStrength = cfg.depth3dStrength.coerceIn(25, 100) / 100f
        runCatching { NativeCore.nativeSetDepth3d(dMode, dStrength) }
        if (dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) {
            smoothDepthTiltX = 0f
            smoothDepthTiltY = 0f
            hasDepthBaseline = false
            runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
        }
        if (dMode != activeDepth3dMode) {
            activeDepth3dMode = dMode
            if (isActivityResumed) {
                registerMotionSensorsIfNeeded()
            }
        }
        updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)
    }

    private fun startEmulationLoop() {
        isRunning.set(true)
        emuThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)
            var nextTickNs = System.nanoTime()
            var frameCounter = 0
            var fpsFrameCount = 0
            var fpsLastMs = System.currentTimeMillis()
            var wasRewinding = false
            var rewindAccum = 0f
            var ffStepAccum = 0f
            var lastFastForwardMult = 1.0f

            while (isRunning.get()) {
                if (isPaused.get() || nativeHandle == 0L) {
                    if (pendingFrameAdvance.compareAndSet(true, false) && nativeHandle != 0L) {
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                pushCombinedKeysLocked(turboPulse = false)
                                NativeCore.nativeRunFrame(nativeHandle)
                            }
                        }
                        requestVideoRender()
                    }
                    if (nativeHandle != 0L && useVulkanState.value && pendingVkRender.compareAndSet(true, false)) {
                        renderVulkanFrame()
                    }
                    try {
                        Thread.sleep(16)
                    } catch (_: InterruptedException) {
                        break
                    }
                    nextTickNs = System.nanoTime()
                    continue
                }

                val ff = fastForward.get()
                val cfg = DreamPrefs.coreConfigState.value
                val fm = cfg.fastForwardMultiplier
                val ffIsMax = ff && (fm <= 0f || fm >= 10f)
                val ffIsSlow = ff && !ffIsMax && fm < 0.75f
                val mult = when {
                    ffIsMax -> 8
                    ffIsSlow -> 1
                    ff -> {
                        ffStepAccum += fm.coerceIn(1.0f, 6.0f)
                        val s = ffStepAccum.toInt().coerceIn(1, 6)
                        ffStepAccum -= s.toFloat()
                        s.coerceAtLeast(1)
                    }
                    else -> {
                        ffStepAccum = 0f
                        1
                    }
                }
                var rumble = 0f
                val isRewindingHeld = rewindHeld.get() && !raHardcoreActive.get()

                if (isRewindingHeld) {
                    if (!wasRewinding) {
                        wasRewinding = true
                        rewindAccum = 0.0f
                        NativeCore.nativeSetRewindActive(nativeHandle, true)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                    } else {
                        val m = cfg.rewindSpeed.coerceIn(0.5f, 4.0f)
                        val rwRate = when {
                            m <= 0.55f -> 0.10f
                            m <= 1.05f -> 0.25f
                            m <= 1.55f -> 0.50f
                            m <= 2.05f -> 1.00f
                            m <= 3.05f -> 2.00f
                            else -> 3.50f
                        }
                        val effInterval = cfg.rewindInterval.coerceAtLeast(1).toFloat()
                        rewindAccum += rwRate / effInterval
                    }
                    val rwSteps = rewindAccum.toInt()
                    var bufferEmpty = false
                    if (rwSteps > 0) {
                        rewindAccum -= rwSteps
                        var didRewind = false
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                for (s in 0 until rwSteps) {
                                    val rc = NativeCore.nativeRewindStep(nativeHandle)
                                    if (rc == 0) {
                                        didRewind = true
                                    } else {
                                        bufferEmpty = true
                                        break
                                    }
                                }
                                val avail = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                                runOnUiThread { rewindFramesState.intValue = avail }
                                if (avail <= 0) bufferEmpty = true
                            }
                        }
                        if (didRewind) {
                            requestVideoRender()
                        }
                    }
                    if (bufferEmpty) {
                        rewindHeld.set(false)
                        runOnUiThread { rewindActiveState.value = false }
                        wasRewinding = false
                        rewindAccum = 0f
                        NativeCore.nativeSetRewindActive(nativeHandle, false)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                    }
                    frameCounter++
                    val remainingNs = nextTickNs + targetFrameDurationNs - System.nanoTime()
                    if (remainingNs > 0L) {
                        sleepUntilNs(System.nanoTime() + remainingNs.coerceAtMost(targetFrameDurationNs), isThermalThrottled.get())
                    }
                    nextTickNs = System.nanoTime()
                    continue
                }
                if (wasRewinding) {
                    wasRewinding = false
                    rewindAccum = 0f
                    NativeCore.nativeSetRewindActive(nativeHandle, false)
                    NativeCore.nativeAudioPause(shouldMuteAudio())
                }

                val effFfMult = when {
                    ffIsMax -> 16.0f
                    ffIsSlow || slowMotionActive.get() -> 0.5f
                    ff -> fm.coerceIn(1.0f, 6.0f)
                    else -> 1.0f
                }
                if (effFfMult != lastFastForwardMult) {
                    lastFastForwardMult = effFfMult
                    coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, effFfMult)
                    }
                }

                val turboHz = cfg.turboRateHz.coerceIn(5, 30)
                val halfPeriod = (30 / turboHz).coerceAtLeast(1)
                val turboPulse = ((frameCounter / halfPeriod) % 2) == 0

                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        for (p in 0..1) {
                            if (pendingAnalogDirty[p].compareAndSet(true, false)) {
                                NativeCore.nativeSetPlayerAnalog(
                                    nativeHandle,
                                    p,
                                    pendingAnalogX[p].get(),
                                    pendingAnalogY[p].get(),
                                    pendingAnalogL[p].get(),
                                    pendingAnalogR[p].get(),
                                )
                            }
                        }
                        pushCombinedKeysLocked(turboPulse)
                        for (i in 0 until mult) {
                            NativeCore.nativeRunFrame(nativeHandle)
                        }
                        if (activeSystem == ConsoleSystem.DREAMCAST && cfg.showVmuPip && (frameCounter % 4 == 0)) {
                            val ok = NativeCore.nativeGetVmuLcd(nativeHandle, vmuLcdScratch, false)
                            if (ok > 0) {
                                val hash = vmuLcdScratch.contentHashCode()
                                if (hash != lastVmuLcdHash) {
                                    lastVmuLcdHash = hash
                                    val bmp = Bitmap.createBitmap(48, 32, Bitmap.Config.ARGB_8888)
                                    bmp.setPixels(vmuLcdScratch, 0, 48, 0, 0, 48, 32)
                                    vmuLcdBitmapState.value = bmp.asImageBitmap()
                                }
                            }
                        }
                    }
                }
                if (activeSystem == ConsoleSystem.NAOMI2) {
                    Thread.yield()
                }

                val skip = cfg.frameSkip.coerceIn(0, 4)
                val thermalThrottle = isThermalThrottled.get()
                val shouldRender = skip == 0 || (frameCounter % (skip + 1)) == 0
                val canHalfFrameGen = !useVulkanState.value || displayRefreshHz >= 85f
                val frameGenActive = cfg.frameGenerationEnabled && canHalfFrameGen && !ff && !thermalThrottle && skip == 0

                if (shouldRender) {
                    pendingVkRender.set(false)
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    requestVideoRender()
                } else if (useVulkanState.value && pendingVkRender.compareAndSet(true, false)) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    renderVulkanFrame()
                } else if (!frameGenActive) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                }

                frameCounter++
                fpsFrameCount++
                val nowFpsMs = System.currentTimeMillis()
                val elapsedFpsMs = nowFpsMs - fpsLastMs
                if (elapsedFpsMs >= 500L) {
                    val measured = ((fpsFrameCount * 1000L) / elapsedFpsMs).toInt().coerceAtLeast(0)
                    fpsValueState.intValue = measured
                    fpsFrameCount = 0
                    fpsLastMs = nowFpsMs
                }
                if (frameCounter % 300 == 0) {
                    flushSramIfDirty()
                    performAutoSaveIfConfigured(force = false)
                }

                val stepDurationNs = if (slowMotionActive.get() || ffIsSlow) targetFrameDurationNs * 2L else targetFrameDurationNs
                if (!ffIsMax) {
                    nextTickNs += stepDurationNs
                    val remainingBefore = nextTickNs - System.nanoTime()
                    if (remainingBefore < -stepDurationNs * 4) {
                        nextTickNs = System.nanoTime()
                    } else if (remainingBefore > 0L) {
                        if (frameGenActive) {
                            val midTickNs = nextTickNs - (stepDurationNs / 2L)
                            sleepUntilNs(midTickNs, thermalThrottle)
                            if (isRunning.get() && !isPaused.get() && !fastForward.get()) {
                                NativeCore.nativeSetFrameGenAlpha(0.5f)
                                requestVideoRender()
                            }
                        }
                        sleepUntilNs(nextTickNs, thermalThrottle)
                    }
                } else {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    nextTickNs = System.nanoTime()
                }
            }
        }, "StormDreamEmuThread").apply { start() }
    }

    private fun applyCoreConfig() {
        val rom = romEntry ?: return
        refreshRomOverrides()
        coreLock.withLock {
            if (nativeHandle != 0L) applyCoreConfigLocked(nativeHandle, rom)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        syncPostProcessConfig()
        requestVideoRender()
    }

    private fun applyCoreConfigLocked(h: Long, @Suppress("UNUSED_PARAMETER") rom: RomEntry) {
        val cfg = DreamPrefs.coreConfigState.value
        val romOv = romOverrides
        val overlayProf = DreamPrefs.getOverlayProfile(activeSystem)
        val effFilter = romOv.effectiveFilter(overlayProf.shaderOverlay)
        val hc = raHardcoreActive.get()
        val thermalThrottle = isThermalThrottled.get()
        val effRunAhead = if (thermalThrottle) 0 else cfg.runAheadFrames
        val effRewindEnabled = if (hc) false else cfg.rewindEnabled
        val effCompilerMode = romOv.effectiveCompilerMode(cfg)
        val effResScale = romOv.effectiveResolutionScale(cfg.resolutionScale, thermalThrottle)
        val effPerPixelAlpha = romOv.effectivePerPixelAlpha(cfg.perPixelAlpha)

        NativeCore.nativeSetConfig(
            h,
            effCompilerMode,
            cfg.regionMode,
            effResScale,
            cfg.widescreenHack,
            effPerPixelAlpha,
            cfg.cableType,
            cfg.vmuPalette,
            cfg.enableVmuAudio,
            if (effFilter == NativeCore.FILTER_FSR3) 2 else if (effFilter == NativeCore.FILTER_FSR1) 1 else 0,
            cfg.fsrQualityMode,
            cfg.biosDcDir.ifBlank { StormUserStorage.resolveSubdir(this, "bios").absolutePath },
            cfg.vmuBiosPath,
            cfg.colorCorrectionMode,
            effFilter,
            cfg.audioHighpassMode,
            cfg.audioInterpMode,
            cfg.channelVolumes.toFloatArray(),
            cfg.masterVolume,
            effRunAhead,
            effRewindEnabled,
            cfg.rewindBufferMb,
            cfg.rewindInterval,
            cfg.dynamicRateControl,
            cfg.drcMaxSkew,
            DreamPrefs.getEffectiveOptimizationProfile(),
        )
        NativeCore.nativeSetUpscale(
            h,
            effResScale,
            if (thermalThrottle) NativeCore.UPSCALE_NONE else cfg.upscaleMode,
        )
        NativeCore.nativeSetAudioLatencyMs(h, romOv.effectiveAudioLatencyMs(cfg.audioLatencyMs))
        NativeCore.nativeSetAudioStereoPanorama(h, romOv.effectiveStereoPanorama(cfg.audioStereoPanorama))
        NativeCore.nativeSetPerformance(h, if (hc) 100 else cfg.cpuOverclockPct, cfg.frameSkip)
        val wh = IntArray(2)
        val nativeFps = NativeCore.nativeGetVideoInfo(h, wh)
        if (nativeFps in 30f..120f) {
            targetFrameDurationNs = (1_000_000_000.0 / nativeFps.toDouble()).toLong()
        }
        NativeCore.getRomInfo(h)?.let { info ->
            val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
            activeCoreLabelState.value = coreName
            RetroAchievementsClient.currentCoreName = coreName
        }
    }

    private fun refreshLinkStatus(): LinkStatusInfo {
        val st = LinkStatusInfo()
        linkStatusState.value = st
        return st
    }

    private fun applyCheats(cheats: List<CheatItem>) {
        if (raHardcoreActive.get()) {
            coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.nativeCheatsClear(nativeHandle)
            }
            showToast(getString(R.string.ra_hardcore_blocked_cheats))
            return
        }
        coreLock.withLock {
            if (nativeHandle != 0L) {
                if (romOverrides.effectiveCheatsEnabled()) applyCheatsLocked(nativeHandle, cheats)
                else NativeCore.nativeCheatsClear(nativeHandle)
            }
        }
    }

    private fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { c ->
            if (c.enabled) {
                c.code.split(Regex("\r?\n"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { line ->
                        NativeCore.nativeCheatAdd(h, c.name, line, true)
                    }
            }
        }
    }

    private fun saveStateSlot(slot: Int) {
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        val thumbFile = RomRepository.getStateThumbFile(this, rom, slot)
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeSaveStateFile(nativeHandle, file.absolutePath)
            if (rc == 0) {
                val progFile = java.io.File("${file.absolutePath}.raprog")
                if (raSessionState.value != null) {
                    val progBytes = NativeCore.raSerializeProgress(nativeHandle)
                    if (progBytes != null && progBytes.isNotEmpty()) {
                        runCatching { progFile.writeBytes(progBytes) }
                    } else if (progFile.exists()) {
                        progFile.delete()
                    }
                }
                val wh = IntArray(2)
                NativeCore.nativeGetVideoInfo(nativeHandle, wh)
                val w = wh[0].coerceAtLeast(160)
                val h = wh[1].coerceAtLeast(144)
                val px = IntArray(w * h)
                if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) == 0) {
                    for (i in px.indices) {
                        val v = px[i]
                        val r = v and 0xFF
                        val g = (v ushr 8) and 0xFF
                        val b = (v ushr 16) and 0xFF
                        px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.setPixels(px, 0, w, 0, 0, w, h)
                    runCatching {
                        FileOutputStream(thumbFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    }
                    bmp.recycle()
                }
                showToast(if (slot == 0) getString(R.string.toast_quicksave_ok) else getString(R.string.toast_slot_saved_fmt, slot))
            }
        }
    }

    private fun captureLiveFrameBitmap(): Bitmap? {
        return coreLock.withLock {
            if (nativeHandle == 0L) return@withLock null
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(nativeHandle, wh)
            val w = wh[0].coerceAtLeast(160)
            val h = wh[1].coerceAtLeast(144)
            val px = IntArray(w * h)
            if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) != 0) {
                return@withLock null
            }
            for (i in px.indices) {
                val v = px[i]
                val r = v and 0xFF
                val g = (v ushr 8) and 0xFF
                val b = (v ushr 16) and 0xFF
                px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            runCatching {
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(px, 0, w, 0, 0, w, h)
                }
            }.getOrNull()
        }
    }

    private fun captureScreenshot() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(nativeHandle, wh)
            val w = wh[0].coerceAtLeast(160)
            val h = wh[1].coerceAtLeast(144)
            val px = IntArray(w * h)
            if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) == 0) {
                for (i in px.indices) {
                    val v = px[i]
                    val r = v and 0xFF
                    val g = (v ushr 8) and 0xFF
                    val b = (v ushr 16) and 0xFF
                    px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.setPixels(px, 0, w, 0, 0, w, h)
                val dir = StormUserStorage.resolveSubdir(this, "screenshots")
                val safeTitle = rom.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
                val outFile = java.io.File(dir, "${safeTitle}_${System.currentTimeMillis()}.png")
                val saved = runCatching {
                    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    true
                }.getOrDefault(false)
                bmp.recycle()
                showToast(if (saved) getString(R.string.toast_screenshot_saved_fmt, outFile.name) else getString(R.string.toast_screenshot_fail))
            }
        }
    }

    private fun applySoftPatchFromUri(uri: Uri) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_patch))
            return
        }
        val cachePatch = java.io.File(cacheDir, "active_soft_patch_${System.currentTimeMillis()}.patch")
        val copied = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(cachePatch).use { output -> input.copyTo(output) }
            }
            cachePatch.exists() && cachePatch.length() > 4L
        }.getOrDefault(false)
        if (!copied) {
            cachePatch.delete()
            showToast(getString(R.string.toast_patch_read_fail))
            return
        }
        val rc = coreLock.withLock {
            if (nativeHandle == 0L) -1 else NativeCore.nativeApplyPatchFile(nativeHandle, cachePatch.absolutePath)
        }
        cachePatch.delete()
        if (rc == 0) {
            setPaused(false)
            showToast(getString(R.string.toast_patch_applied))
        } else {
            showToast(getString(R.string.toast_patch_incompatible))
        }
    }

    private fun loadStateSlot(slot: Int) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        if (!file.exists()) {
            showToast(getString(R.string.toast_slot_empty_fmt, slot))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeLoadStateFile(nativeHandle, file.absolutePath)
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_load_state))
            } else if (rc == 0) {
                val progFile = java.io.File("${file.absolutePath}.raprog")
                if (progFile.exists() && raSessionState.value != null) {
                    runCatching {
                        val bytes = progFile.readBytes()
                        if (bytes.isNotEmpty()) {
                            NativeCore.raDeserializeProgress(nativeHandle, bytes)
                        }
                    }
                }
                requestVideoRender()
                showToast(if (slot == 0) getString(R.string.toast_quickload_ok) else getString(R.string.toast_slot_loaded_fmt, slot))
            }
        }
    }

    private fun performRewindStep() {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            NativeCore.nativeFlushRewindAudio(nativeHandle)
            val rc = NativeCore.nativeRewindStep(nativeHandle)
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_rewind))
            } else if (rc == 0) {
                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                requestVideoRender()
            } else {
                showToast(getString(R.string.toast_rewind_empty))
            }
        }
    }

    private fun shouldMuteAudio(): Boolean {
        val cfg = DreamPrefs.coreConfigState.value
        return isPaused.get() || cfg.audioMuted || rewindHeld.get() || (fastForward.get() && cfg.muteAudioOnFastForward)
    }

    private fun performAutoSaveIfConfigured(force: Boolean) {
        val rom = romEntry ?: return
        if (nativeHandle == 0L || raHardcoreActive.get()) return
        val cfg = DreamPrefs.coreConfigState.value
        val now = System.currentTimeMillis()
        val shouldSave = if (force) {
            cfg.autoSaveOnExit && autoSavedOnExit.compareAndSet(false, true)
        } else {
            val min = cfg.periodicAutoSaveMin
            min > 0 && (now - lastPeriodicSaveMs) >= min * 60_000L
        }
        if (!shouldSave) return
        val autoFile = RomRepository.getStateFile(this, rom, 0)
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeSaveStateFile(nativeHandle, autoFile.absolutePath)
                lastPeriodicSaveMs = now
            }
        }
    }

    private fun applyFastForwardState(enabled: Boolean): Float {
        if (enabled && rewindHeld.get()) {
            applyRewindState(false, silent = true)
        }
        fastForward.set(enabled)
        fastForwardActiveState.value = enabled
        val cfg = DreamPrefs.coreConfigState.value
        val rawMult = if (enabled) cfg.fastForwardMultiplier else 1.0f
        val mult = if (raHardcoreActive.get() && rawMult in 0.01f..0.99f) 1.0f else rawMult
        val nativeMult = when {
            !enabled -> 1.0f
            mult <= 0f || mult >= 10.0f -> 16.0f
            mult < 0.75f -> 0.5f
            else -> mult.coerceIn(1.0f, 6.0f)
        }
        coreLock.withLock {
            if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, nativeMult)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        return mult
    }

    private fun applyRewindState(enabled: Boolean, silent: Boolean = false): Boolean {
        if (enabled) {
            if (raHardcoreActive.get()) {
                rewindHeld.set(false)
                rewindActiveState.value = false
                if (!silent) showToast(getString(R.string.ra_hardcore_blocked_rewind))
                return false
            }
            val avail = coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.nativeRewindAvailableFrames(nativeHandle) else 0
            }
            if (avail <= 0) {
                rewindHeld.set(false)
                rewindActiveState.value = false
                if (!silent) showToast(getString(R.string.toast_rewind_empty))
                return false
            }
            if (fastForward.get()) {
                applyFastForwardState(false)
            }
        }
        rewindHeld.set(enabled)
        rewindActiveState.value = enabled
        if (nativeHandle != 0L) {
            NativeCore.nativeSetRewindActive(nativeHandle, enabled)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        return enabled
    }

    private fun togglePauseMenu() {
        setPaused(!showPauseMenuState.value)
    }

    private fun setPaused(paused: Boolean) {
        if (paused && rewindHeld.get()) {
            applyRewindState(false, silent = true)
        }
        isPaused.set(paused)
        showPauseMenuState.value = paused
        NativeCore.nativeAudioPause(shouldMuteAudio())
        if (paused) {
            coreLock.withLock {
                if (nativeHandle != 0L) {
                    rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                }
            }
            livePauseFrameState.value = captureLiveFrameBitmap()
            flushSramIfDirty()
        } else if (!showOverlayPickerState.value) {
            livePauseFrameState.value = null
        }
    }

    private var lastDiscNextPressed = false

    private fun pushCombinedKeysLocked(turboPulse: Boolean = false) {
        if (nativeHandle == 0L) return
        val tMask = touchKeyMask.get()
        val tTurbo = if (turboPulse) touchTurboMask.get() else 0
        val p1Turbo = if (turboPulse) (physicalTurboMasks[0].get() or axisTurboMasks[0].get() or tTurbo) else 0
        val p2Turbo = if (turboPulse) (physicalTurboMasks[1].get() or axisTurboMasks[1].get()) else 0
        val p1Keys = tMask or
            physicalKeyMasks[0].get() or
            sensorKeyMask.get() or
            axisKeyMasks[0].get() or
            p1Turbo
        val p2Keys = physicalKeyMasks[1].get() or
            axisKeyMasks[1].get() or
            (if (player2TouchStart.get()) NativeCore.KEY_START else 0) or
            p2Turbo
        val discPressed = ((p1Keys or p2Keys) and NativeCore.KEY_DISC_NEXT) != 0
        if (discPressed && !lastDiscNextPressed) {
            val rc = NativeCore.nativeDiscSwap(nativeHandle, -1)
            if (rc == 0) {
                showToast(getString(R.string.action_disc_next))
            }
        }
        lastDiscNextPressed = discPressed
        NativeCore.nativeSetKeys(nativeHandle, p1Keys)
        NativeCore.nativeSetPlayerKeys(nativeHandle, 0, p1Keys)
        NativeCore.nativeSetPlayerKeys(nativeHandle, 1, p2Keys)
    }

    private fun pushCombinedKeys() {
        pushCombinedKeysLocked(turboPulse = false)
    }

    private fun flushSramIfDirty() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L && NativeCore.nativeIsSramDirty(nativeHandle)) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
    }

    private fun flushSram() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
        if (sessionStartMs > 0L) {
            val deltaSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
            sessionStartMs = System.currentTimeMillis()
            val list = DreamPrefs.getCachedRoms().map {
                if (it.uriString == rom.uriString) {
                    it.copy(
                        lastPlayedEpochMs = System.currentTimeMillis(),
                        totalPlaySeconds = it.totalPlaySeconds + deltaSec,
                    )
                } else it
            }
            DreamPrefs.saveCachedRoms(list)
        }
    }

    private fun showToast(msg: String) {
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg
            kotlinx.coroutines.delay(1800)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }

    private fun registerMotionSensorsIfNeeded() {
        val mgr = sensorManager ?: return
        mgr.unregisterListener(this)
        depthUsesRotationVector = false
        hasDepthBaseline = false
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        val wantDepthParallax = DreamPrefs.coreConfigState.value.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX

        val rotSensor = if (wantDepthParallax) {
            mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        } else null
        if (rotSensor != null) {
            depthUsesRotationVector = true
            mgr.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME)
        }

        if (wantDepthParallax && !depthUsesRotationVector) {
            mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                mgr.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalListenerApi29() {
        val pm = powerManager ?: return
        val initialThrottled = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        if (isThermalThrottled.getAndSet(initialThrottled) != initialThrottled) {
            applyCoreConfig()
        }
        val listener = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
            ?: PowerManager.OnThermalStatusChangedListener { status ->
                val throttle = status >= PowerManager.THERMAL_STATUS_MODERATE
                if (isThermalThrottled.getAndSet(throttle) != throttle) {
                    activityScope.launch(Dispatchers.IO) { applyCoreConfig() }
                }
            }.also { thermalListenerObj = it }
        runCatching { pm.addThermalStatusListener(listener) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalListenerApi29() {
        val pm = powerManager ?: return
        val listener = thermalListenerObj as? PowerManager.OnThermalStatusChangedListener ?: return
        runCatching { pm.removeThermalStatusListener(listener) }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        refreshConnectedGamepadState()
        cachedKeyBindingsP1 = GamepadHotkeyHelper.snapshotBindings(0)
        cachedKeyBindingsP2 = GamepadHotkeyHelper.snapshotBindings(1)
        axisBaselinesByPort.forEach { it.clear() }
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
        refreshDisplayHz()
        val resumeCfg = DreamPrefs.coreConfigState.value
        val vkSupported = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
        val wantVulkanResume = resumeCfg.graphicsBackend == 1 && vkSupported
        val backendChanged = resumeCfg.graphicsBackend != activeGraphicsBackend
        val driverChanged = resumeCfg.customVulkanDriverPath != activeCustomDriverPath
        if (backendChanged || driverChanged) {
            activeGraphicsBackend = resumeCfg.graphicsBackend
            activeCustomDriverPath = resumeCfg.customVulkanDriverPath
            if (wantVulkanResume) {
                if (!useVulkanState.value) {
                    glView?.onPause()
                    useVulkanState.value = true
                    activeBackendLabelState.value = "Vulkan"
                    refreshTelemetryAsync(true)
                } else if (driverChanged) {
                    val surface = vkView?.holder?.surface
                    if (surface != null && surface.isValid) {
                        val ok = vkLock.withLock {
                            NativeCore.nativeVkDestroy()
                            NativeCore.nativeVkInit(
                                surface,
                                resumeCfg.customVulkanDriverPath,
                                applicationInfo.nativeLibraryDir,
                                cacheDir.absolutePath,
                            )
                        }
                        vkRenderFailures.set(0)
                        vulkanReady.set(ok)
                        if (ok) {
                            vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                            pendingVkRender.set(true)
                            refreshTelemetryAsync(true)
                        } else {
                            useVulkanState.value = false
                            activeBackendLabelState.value = "GLES"
                            showToast(getString(R.string.toast_vulkan_fallback))
                            refreshTelemetryAsync(false)
                        }
                    } else {
                        showToast(getString(R.string.toast_vulkan_fallback))
                    }
                }
            } else if (useVulkanState.value) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                refreshTelemetryAsync(false)
            }
        }
        if (!useVulkanState.value) glView?.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            registerThermalListenerApi29()
        }
        if (isBootCompleted.get() && nativeHandle != 0L) {
            val isLoggedInNow = RetroAchievementsClient.isLoggedIn()
            val wantHardcore = isLoggedInNow && DreamPrefs.isRaHardcore()
            val wasHardcore = raHardcoreActive.get()
            if (wantHardcore && !wasHardcore) {
                executeSwitchToHardcore()
            } else if (!wantHardcore && wasHardcore) {
                performSwitchToCasual(persistPref = false)
            } else if (!isLoggedInNow && raSessionState.value != null) {
                refreshRaSessionAsync()
            } else if (isLoggedInNow && !lastRaLoggedInState && raSessionState.value == null) {
                refreshRaSessionAsync()
            }
            lastRaLoggedInState = isLoggedInNow
        }
        refreshRomOverrides()
        val playableResumeShader = ShaderRepository.resolvePlayableSlangpPath(
            this,
            romOverrides.effectiveShaderPath(DreamPrefs.getOverlayProfile(activeSystem).retroArchShaderPath),
        )
        NativeCore.nativeSetRetroArchShader(playableResumeShader)
        applyCoreConfig()
        requestVideoRender()
        if (!showPauseMenuState.value) {
            isPaused.set(false)
            NativeCore.nativeAudioPause(shouldMuteAudio())
        }
        registerMotionSensorsIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        isPaused.set(true)
        shakeReleaseJob?.cancel()
        sensorKeyMask.set(0)
        pushCombinedKeys()
        NativeCore.nativeAudioPause(true)
        if (isFinishing) {
            performAutoSaveIfConfigured(force = true)
        }
        flushSram()
        sensorManager?.unregisterListener(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            unregisterThermalListenerApi29()
        }
        if (!useVulkanState.value) glView?.onPause()
    }

    override fun onStop() {
        super.onStop()
        flushSram()
    }

    override fun onDestroy() {
        performAutoSaveIfConfigured(force = true)
        shakeReleaseJob?.cancel()
        sensorKeyMask.set(0)
        isRunning.set(false)
        isPaused.set(false)
        pendingVkRender.set(false)
        val thread = emuThread
        emuThread = null
        thread?.interrupt()
        val handleToDestroy = nativeHandle
        nativeHandle = 0L
        val vkDestroyed = AtomicBoolean(false)
        // Perform thread join + SRAM flush + GPU/core teardown strictly sequentially off the Main UI thread
        // so vkDestroy / glesDestroy never race against in-flight emulation rendering.
        Thread({
            runCatching { thread?.join(6000L) }
            runCatching { flushSram() }
            coreLock.withLock {
                if (handleToDestroy != 0L) {
                    runCatching { NativeCore.nativeDestroy(handleToDestroy) }
                }
            }
            if (vkDestroyed.compareAndSet(false, true)) {
                vulkanReady.set(false)
                vkLock.withLock { runCatching { NativeCore.nativeVkDestroy() } }
                glView?.queueEvent { runCatching { NativeCore.nativeGlesDestroy() } }
            }
        }, "StormCoreTeardown").start()
        RetroAchievementsClient.currentCoreName = null
        com.stormdream.emulator.netplay.StormNetplaySessionHub.stopRelaySession()
        activityScope.cancel()
        inputDeviceListener?.let { l -> inputManagerRef?.unregisterInputDeviceListener(l) }
        super.onDestroy()
    }

    private fun updateDepthParallaxTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) {
            baseDepthRoll = rawRoll
            baseDepthPitch = rawPitch
            hasDepthBaseline = true
            return
        }
        val targetX = ((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f)
        val targetY = ((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f)
        smoothDepthTiltX += (targetX - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (targetY - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(
            smoothDepthTiltX.coerceIn(-1f, 1f),
            smoothDepthTiltY.coerceIn(-1f, 1f),
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || nativeHandle == 0L) return
        val cfg = DreamPrefs.coreConfigState.value
        val wantDepthParallax = cfg.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> if (wantDepthParallax) {
                SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
                val dispRot = @Suppress("DEPRECATION") windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                val (axisX, axisY) = when (dispRot) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(depthRotMatrix, axisX, axisY, depthRemappedMatrix)
                SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
                updateDepthParallaxTilt(depthOrientAngles[2], depthOrientAngles[1])
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (wantDepthParallax && !depthUsesRotationVector) {
                    val dispRot = @Suppress("DEPRECATION") windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    val ax = event.values[0] / 9.81f
                    val ay = event.values[1] / 9.81f
                    val (rx, ry) = when (dispRot) {
                        Surface.ROTATION_90 -> -ay to ax
                        Surface.ROTATION_180 -> -ax to -ay
                        Surface.ROTATION_270 -> ay to -ax
                        else -> ax to ay
                    }
                    updateDepthParallaxTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyDown(keyCode, event)
        val port = resolveDevicePort(event?.device)
        val bindings = bindingsForPort(port)
        val matches = PhysicalAction.entries.filter { action ->
            GamepadHotkeyHelper.matchesKeyCodeWithTriggerFallback(bindings[action] ?: 0, keyCode)
        }
        if (matches.isNotEmpty()) {
            var updatedMask = false
            matches.forEach { matched ->
                if (matched.isTurbo && matched.coreKeyMask != 0) {
                    physicalTurboMasks[port].updateAndGet { it or matched.coreKeyMask }
                    updatedMask = true
                } else if (matched.coreKeyMask != 0) {
                    physicalKeyMasks[port].updateAndGet { it or matched.coreKeyMask }
                    updatedMask = true
                } else if (event?.repeatCount == 0) {
                    handleHotkey(matched, pressed = true)
                }
            }
            if (updatedMask) pushCombinedKeys()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            togglePauseMenu()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyUp(keyCode, event)
        val port = resolveDevicePort(event?.device)
        val bindings = bindingsForPort(port)
        val matches = PhysicalAction.entries.filter { action ->
            GamepadHotkeyHelper.matchesKeyCodeWithTriggerFallback(bindings[action] ?: 0, keyCode)
        }
        if (matches.isNotEmpty()) {
            var updatedMask = false
            matches.forEach { matched ->
                if (matched.isTurbo && matched.coreKeyMask != 0) {
                    physicalTurboMasks[port].updateAndGet { it and matched.coreKeyMask.inv() }
                    updatedMask = true
                } else if (matched.coreKeyMask != 0) {
                    physicalKeyMasks[port].updateAndGet { it and matched.coreKeyMask.inv() }
                    updatedMask = true
                } else {
                    handleHotkey(matched, pressed = false)
                }
            }
            if (updatedMask) pushCombinedKeys()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(ev)
        }
        if (GamepadHotkeyHelper.isGamepadOrJoystick(ev.source) && handleGamepadMotionEvent(ev)) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null && GamepadHotkeyHelper.isGamepadOrJoystick(event.source) && handleGamepadMotionEvent(event)) {
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun handleGamepadMotionEvent(event: MotionEvent): Boolean {
        val port = resolveDevicePort(event.device)
        val baselines = axisBaselinesByPort[port]
        val activeAxisActions = activeAxisActionsByPort[port]
        if (baselines.isEmpty()) {
            for (axis in GamepadHotkeyHelper.ALL_CAPTURABLE_AXES) {
                val raw = event.getAxisValue(axis)
                baselines[axis] = if (GamepadHotkeyHelper.isTriggerAxis(axis) && raw <= -0.5f) -1f else 0f
            }
        }
        val bindings = bindingsForPort(port)
        var customKeyBits = 0
        var customTurboBits = 0
        val boundAxes = HashSet<Int>()

        PhysicalAction.entries.forEach { action ->
            val mapped = bindings[action] ?: 0
            val axis: Int
            val positive: Boolean
            when {
                GamepadAxisBinding.isAxis(mapped) -> {
                    axis = GamepadAxisBinding.axisCode(mapped)
                    positive = GamepadAxisBinding.isPositive(mapped)
                }
                mapped == KeyEvent.KEYCODE_BUTTON_L2 -> {
                    axis = MotionEvent.AXIS_LTRIGGER
                    positive = true
                }
                mapped == KeyEvent.KEYCODE_BUTTON_R2 -> {
                    axis = MotionEvent.AXIS_RTRIGGER
                    positive = true
                }
                else -> return@forEach
            }
            boundAxes.add(axis)
            val value = GamepadHotkeyHelper.readAxisWithFallback(event, axis, baselines)
            val wasPressed = action in activeAxisActions
            val pressed = GamepadHotkeyHelper.evaluateHysteresis(value, positive, wasPressed)
            if (action.isTurbo && action.coreKeyMask != 0) {
                if (pressed) customTurboBits = customTurboBits or action.coreKeyMask
            } else if (action.coreKeyMask != 0) {
                if (pressed) customKeyBits = customKeyBits or action.coreKeyMask
            } else {
                if (pressed && !wasPressed) {
                    activeAxisActions.add(action)
                    handleHotkey(action, pressed = true)
                } else if (!pressed && wasPressed) {
                    activeAxisActions.remove(action)
                    handleHotkey(action, pressed = false)
                }
            }
        }
        axisKeyMasks[port].set(customKeyBits)
        axisTurboMasks[port].set(customTurboBits)

        val hatX = if (MotionEvent.AXIS_HAT_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = if (MotionEvent.AXIS_HAT_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stickX = if (MotionEvent.AXIS_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = if (MotionEvent.AXIS_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_Y)
        val lTrigBound = MotionEvent.AXIS_LTRIGGER in boundAxes || MotionEvent.AXIS_BRAKE in boundAxes
        val rTrigBound = MotionEvent.AXIS_RTRIGGER in boundAxes || MotionEvent.AXIS_GAS in boundAxes
        val stickDz = (DreamPrefs.coreConfigState.value.gamepadDeadzonePercent / 100f).coerceIn(0f, 0.35f)
        val sx = if (kotlin.math.abs(stickX) > stickDz) (stickX * 32767f).roundToInt().coerceIn(-32768, 32767) else 0
        val sy = if (kotlin.math.abs(stickY) > stickDz) (stickY * 32767f).roundToInt().coerceIn(-32768, 32767) else 0
        val lTrig = if (lTrigBound) 0 else (GamepadHotkeyHelper.readAxisWithFallback(event, MotionEvent.AXIS_LTRIGGER, baselines) * 255f).roundToInt().coerceIn(0, 255)
        val rTrig = if (rTrigBound) 0 else (GamepadHotkeyHelper.readAxisWithFallback(event, MotionEvent.AXIS_RTRIGGER, baselines) * 255f).roundToInt().coerceIn(0, 255)
        pendingAnalogX[port].set(sx)
        pendingAnalogY[port].set(sy)
        pendingAnalogL[port].set(lTrig)
        pendingAnalogR[port].set(rTrig)
        pendingAnalogDirty[port].set(true)

        val ax = if (kotlin.math.abs(hatX) > 0.3f) hatX else stickX
        val ay = if (kotlin.math.abs(hatY) > 0.3f) hatY else stickY
        val dirThresh = maxOf(0.45f, stickDz + 0.15f)

        var maskBits = 0
        if (ax < -dirThresh) maskBits = maskBits or NativeCore.KEY_LEFT
        if (ax > dirThresh) maskBits = maskBits or NativeCore.KEY_RIGHT
        if (ay < -dirThresh) maskBits = maskBits or NativeCore.KEY_UP
        if (ay > dirThresh) maskBits = maskBits or NativeCore.KEY_DOWN

        val axisControlled = NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT or
            NativeCore.KEY_UP or NativeCore.KEY_DOWN
        physicalKeyMasks[port].updateAndGet { (it and axisControlled.inv()) or maskBits }
        pushCombinedKeys()
        return true
    }

    private fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        val cfg = DreamPrefs.coreConfigState.value
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                if (cfg.fastForwardMode == com.stormdream.emulator.model.FastForwardMode.HOLD.prefValue) {
                    applyFastForwardState(pressed)
                } else if (pressed) {
                    val next = !fastForward.get()
                    val mult = applyFastForwardState(next)
                    showToast(if (next) getString(R.string.toast_ff_on_fmt, mult.toInt()) else getString(R.string.toast_ff_off))
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> applyFastForwardState(pressed)
            PhysicalAction.SLOW_MOTION -> if (pressed) {
                val next = !slowMotionActive.get()
                slowMotionActive.set(next)
                showToast(getString(if (next) R.string.hotkey_slow_motion else R.string.toast_ff_off))
            }
            PhysicalAction.FRAME_ADVANCE -> if (pressed) {
                if (!isPaused.get()) setPaused(true)
                pendingFrameAdvance.set(true)
            }
            PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> if (pressed) togglePauseMenu()
            PhysicalAction.TOGGLE_SOFT_INPUT -> if (pressed) {
                DreamPrefs.updateCoreConfig { it.copy(showTouchControls = !it.showTouchControls) }
            }
            PhysicalAction.SCREEN_VIEW_LOCK -> if (pressed) {
                DreamPrefs.updateCoreConfig { it.copy(screenViewLocked = !it.screenViewLocked) }
                showToast(getString(if (DreamPrefs.coreConfigState.value.screenViewLocked) R.string.screen_view_locked_toast else R.string.screen_view_unlocked_toast))
            }
            PhysicalAction.LOCK_ROTATION -> if (pressed) {
                val curOrient = DreamPrefs.getAppOrientation()
                val nextOrient = if (curOrient == com.stormdream.emulator.model.AppOrientation.AUTO) {
                    if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                        com.stormdream.emulator.model.AppOrientation.LANDSCAPE
                    } else {
                        com.stormdream.emulator.model.AppOrientation.PORTRAIT
                    }
                } else {
                    com.stormdream.emulator.model.AppOrientation.AUTO
                }
                DreamPrefs.setAppOrientation(nextOrient)
                AppOrientationManager.applyToActivity(this)
                showToast(getString(R.string.hotkey_lock_rotation))
            }
            PhysicalAction.CYCLE_LAYOUT -> if (pressed) {
                val presets = listOf(
                    com.stormdream.emulator.model.OverlayLayoutPreset.CLASSIC_HANDHELD,
                    com.stormdream.emulator.model.OverlayLayoutPreset.WIDE_GRIP,
                    com.stormdream.emulator.model.OverlayLayoutPreset.COMPACT_MINIMAL,
                    com.stormdream.emulator.model.OverlayLayoutPreset.FLOATING_GLASS,
                )
                val curKey = DreamPrefs.getOverlayProfile(activeSystem).layoutPreset
                val curIdx = presets.indexOfFirst { it.key.equals(curKey, ignoreCase = true) }.coerceAtLeast(0)
                val nextPreset = presets[(curIdx + 1) % presets.size]
                DreamPrefs.updateOverlayProfile(activeSystem) { it.copy(layoutPreset = nextPreset.key) }
                showToast(getString(R.string.hotkey_cycle_layout))
            }
            PhysicalAction.TAKE_SCREENSHOT -> if (pressed) captureScreenshot()
            PhysicalAction.RESET_ROM -> if (pressed) {
                val h = nativeHandle
                if (h != 0L) NativeCore.nativeReset(h)
            }
            PhysicalAction.REWIND -> {
                applyRewindState(pressed, silent = true)
                if (pressed) performRewindStep()
            }
            PhysicalAction.QUICK_SAVE -> if (pressed) saveStateSlot(DreamPrefs.getActiveQuickSlot())
            PhysicalAction.QUICK_LOAD -> if (pressed) loadStateSlot(DreamPrefs.getActiveQuickSlot())
            PhysicalAction.SAVE_SLOT_PREV -> if (pressed) {
                val prev = ((DreamPrefs.getActiveQuickSlot() - 2 + 10) % 10) + 1
                DreamPrefs.setActiveQuickSlot(prev)
                showToast(getString(R.string.slot_label_fmt, prev))
            }
            PhysicalAction.SAVE_SLOT_NEXT -> if (pressed) {
                val next = (DreamPrefs.getActiveQuickSlot() % 10) + 1
                DreamPrefs.setActiveQuickSlot(next)
                showToast(getString(R.string.slot_label_fmt, next))
            }
            else -> {}
        }
    }

    private fun activateRaRuntimeLocked(h: Long, session: RaGameSession, hardcore: Boolean) {
        NativeCore.raClearAll(h)
        for (ach in session.achievements) {
            val alreadyUnlocked = if (hardcore) ach.unlockedHardcore else ach.unlocked
            if (ach.flags == 3 && ach.memAddr.isNotBlank() && !alreadyUnlocked) {
                NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
            }
        }
        for (lb in session.leaderboards) {
            if (!lb.hidden && lb.mem.isNotBlank()) {
                NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format)
            }
        }
        if (session.richPresencePatch.isNotBlank() && (hardcore || DreamPrefs.isRaRichPresence())) {
            NativeCore.raActivateRichPresence(h, session.richPresencePatch)
        }
    }

    private fun showRaStartupBanner(session: RaGameSession, hardcore: Boolean) {
        raBannerJob?.cancel()
        raBannerJob = activityScope.launch(Dispatchers.Main) {
            raStartupBannerState.value = session to hardcore
            delay(4000L)
            raStartupBannerState.value = null
        }
    }

    private fun showRaUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        if (!DreamPrefs.isRaNotifications()) return
        raUnlockToastJob?.cancel()
        raUnlockToastJob = activityScope.launch(Dispatchers.Main) {
            raUnlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(5000L)
            raUnlockToastState.value = null
        }
    }

    private fun showRaMeasuredPill(text: String) {
        if (!DreamPrefs.isRaProgressIndicators()) return
        raMeasuredPillJob?.cancel()
        raMeasuredPillJob = activityScope.launch(Dispatchers.Main) {
            raMeasuredPillState.value = text
            delay(2800L)
            raMeasuredPillState.value = null
        }
    }

    private fun startRaLoops() {
        raPollJob?.cancel()
        raPingJob?.cancel()

        raPollJob = activityScope.launch(Dispatchers.Default) {
            while (isActive && isRunning.get()) {
                delay(100L)
                if (isPaused.get() || nativeHandle == 0L) continue
                val events = mutableListOf<String>()
                var rpText = ""
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        while (true) {
                            val ev = NativeCore.raPollEvent(nativeHandle) ?: break
                            events.add(ev)
                        }
                        rpText = NativeCore.raGetRichPresence(nativeHandle).orEmpty()
                    }
                }
                if (rpText.isNotBlank() || events.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (rpText.isNotBlank()) {
                            raRichPresenceState.value = rpText
                        }
                        for (ev in events) {
                            handleRaEvent(ev)
                        }
                    }
                }
            }
        }

        raPingJob = activityScope.launch(Dispatchers.IO) {
            delay(5_000L)
            while (isActive && isRunning.get()) {
                val sess = raSessionState.value
                val hash = activeRaHash
                if (sess != null && hash.isNotBlank() && nativeHandle != 0L) {
                    val rp = coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.raGetRichPresence(nativeHandle).orEmpty() else ""
                    }
                    if (rp.isNotBlank()) {
                        runOnUiThread { raRichPresenceState.value = rp }
                    }
                    runCatching { RetroAchievementsClient.sendPing(sess.gameId, hash, rp, raHardcoreActive.get()) }
                }
                delay(120_000L)
            }
        }
    }

    private fun handleRaEvent(rawEvent: String) {
        val parts = rawEvent.split('|', limit = 5)
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val value = parts.getOrNull(2)?.toLongOrNull() ?: 0L
        val target = parts.getOrNull(3)?.toLongOrNull() ?: 0L
        val formatted = parts.getOrNull(4) ?: ""
        val sess = raSessionState.value ?: return
        val isHc = raHardcoreActive.get()

        when (type) {
            NativeCore.RA_EVT_ACH_TRIGGERED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                val updatedList = sess.achievements.map {
                    if (it.id == id) {
                        it.copy(
                            unlocked = true,
                            unlockedCasual = true,
                            unlockedHardcore = it.unlockedHardcore || isHc,
                        )
                    } else it
                }
                raSessionState.value = sess.copy(achievements = updatedList)
                raPrimedMapState.value = raPrimedMapState.value - id
                raMeasuredMapState.value = raMeasuredMapState.value - id
                coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raDeactivateAchievement(nativeHandle, id)
                }
                showRaUnlockToast(ach, isHc)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.awardAchievement(id, isHc, hash)
                }
            }
            NativeCore.RA_EVT_ACH_PRIMED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                raPrimedMapState.value = raPrimedMapState.value + (id to ach)
            }
            NativeCore.RA_EVT_ACH_UNPRIMED, NativeCore.RA_EVT_ACH_RESET -> {
                raPrimedMapState.value = raPrimedMapState.value - id
            }
            NativeCore.RA_EVT_ACH_MEASURED -> {
                val ach = sess.achievements.firstOrNull { it.id == id }
                raMeasuredMapState.value = raMeasuredMapState.value + (id to RaMeasuredProgress(value, target, formatted))
                val label = formatted.ifBlank { "$value/$target" }
                showRaMeasuredPill(if (ach != null) "${ach.title}: $label" else label)
            }
            NativeCore.RA_EVT_LBOARD_STARTED, NativeCore.RA_EVT_LBOARD_UPDATED -> {
                if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                    val lb = sess.leaderboards.firstOrNull { it.id == id }
                    val scoreLabel = formatted.ifBlank { value.toString() }
                    raActiveLeaderboardState.value = RaActiveLeaderboardData(
                        id = id,
                        title = lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id),
                        scoreText = scoreLabel,
                    )
                }
            }
            NativeCore.RA_EVT_LBOARD_CANCELED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
            }
            NativeCore.RA_EVT_LBOARD_TRIGGERED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
                val lb = sess.leaderboards.firstOrNull { it.id == id }
                val scoreLabel = formatted.ifBlank { value.toString() }
                if (isHc) {
                    val hash = activeRaHash.ifBlank { sess.gameHash }
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.submitLeaderboard(id, value.toInt(), hash, true)
                    }
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        showToast(getString(R.string.ra_lb_submitted_fmt, lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id), scoreLabel))
                    }
                }
            }
        }
    }

    private fun requestRaModeSwitch(targetHardcore: Boolean) {
        if (targetHardcore == raHardcoreActive.get()) {
            DreamPrefs.setRaHardcore(targetHardcore)
            return
        }
        if (!targetHardcore) {
            // Hardcore -> Casual allowed immediately without console reset
            performSwitchToCasual(persistPref = true)
        } else {
            // Casual -> Hardcore MUST confirm full console reset
            showSwitchToHardcoreDialogState.value = true
        }
    }

    private fun performSwitchToCasual(persistPref: Boolean = true) {
        if (persistPref) {
            DreamPrefs.setRaHardcore(false)
        }
        raHardcoreActive.set(false)
        raHardcoreActiveState.value = false
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.setHardcoreMode(nativeHandle, false)
                romEntry?.let { rom ->
                    applyCoreConfigLocked(nativeHandle, rom)
                    if (romOverrides.effectiveCheatsEnabled()) {
                        val cheats = DreamPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                        applyCheatsLocked(nativeHandle, cheats)
                    } else {
                        NativeCore.nativeCheatsClear(nativeHandle)
                    }
                }
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, false) }
            }
        }
        showToast(getString(R.string.ra_switched_casual_toast))
        val sess = raSessionState.value
        if (RetroAchievementsClient.isLoggedIn()) {
            if (sess != null) {
                showRaStartupBanner(sess, false)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                if (hash.isNotBlank()) {
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.startSession(sess.gameId, hash, false)
                    }
                }
            } else {
                refreshRaSessionAsync()
            }
        } else {
            refreshRaSessionAsync()
        }
    }

    private fun executeSwitchToHardcore() {
        DreamPrefs.setRaHardcore(true)
        DreamPrefs.setRaRichPresence(true)
        raHardcoreActive.set(true)
        raHardcoreActiveState.value = true
        raPrimedMapState.value = emptyMap()
        raMeasuredMapState.value = emptyMap()
        raActiveLeaderboardState.value = null

        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeCheatsClear(nativeHandle)
                if (fastForward.get()) {
                    val clamped = DreamPrefs.coreConfigState.value.fastForwardMultiplier.coerceAtLeast(1.0f)
                    NativeCore.nativeSetFastForward(nativeHandle, clamped)
                }
                romEntry?.let { applyCoreConfigLocked(nativeHandle, it) }
                NativeCore.setHardcoreMode(nativeHandle, true)
                NativeCore.nativeReset(nativeHandle)
                NativeCore.raReset(nativeHandle)
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, true) }
            }
        }

        refreshLinkStatus()
        requestVideoRender()
        showToast(getString(R.string.ra_switched_hardcore_toast))
        val sess = raSessionState.value
        if (sess != null) {
            showRaStartupBanner(sess, true)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.startSession(sess.gameId, hash, true)
                }
            }
            startRaLoops()
        } else if (RetroAchievementsClient.isLoggedIn()) {
            refreshRaSessionAsync()
        }
    }
}

@Composable
private fun EmulatorFpsBadge(
    fpsState: androidx.compose.runtime.IntState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xAA05070E))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = "${fpsState.intValue} FPS",
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
        )
    }
}
