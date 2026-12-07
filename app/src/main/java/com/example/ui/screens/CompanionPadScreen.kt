package com.example.ui.screens

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.companion.CompanionPhase
import com.example.companion.TvCompanionManager
import com.example.streaming.StreamLinkState
import com.example.ui.theme.BgDark
import com.example.ui.theme.LineBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.RetroBlue
import com.example.ui.theme.RetroGreen
import com.example.ui.theme.RetroPurple
import com.example.ui.theme.RetroRed
import com.example.ui.theme.RetroYellow
import com.example.ui.theme.TextDim
import com.example.ui.theme.TextInk
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.RumbleEvent
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAG_COMPANION = "CompanionPadScreen"

/**
 * Full-screen PS1 DualShock controller shown when connected via PIN 77777 QR deep link.
 * Whenever a PS1 game is launched from Web TV, GLRetroView (pcsx_rearmed) executes behind the
 * opaque DualShock shell and streams 60fps HD video + 48kHz stereo audio to the TV via WebRTC.
 */
@Composable
fun CompanionPadScreen(
    roomCode: String,
    onRequestAudioCapture: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val uiState by TvCompanionManager.state.collectAsStateWithLifecycle()

    var vibrationEnabled by remember { mutableStateOf(true) }
    var autoAudioPromptTriggered by remember { mutableStateOf(false) }

    val vibrator = remember(context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    fun triggerClickHaptic() {
        if (!vibrationEnabled || vibrator == null || !vibrator.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, 85))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(18L)
            }
        }
    }

    fun triggerRumble(strengthStrong: Float, strengthWeak: Float) {
        if (!vibrationEnabled || vibrator == null || !vibrator.hasVibrator()) return
        val peak = maxOf(strengthStrong, strengthWeak)
        if (peak < 0.05f) return
        val ms = (45 + (peak.coerceIn(0f, 1f) * 180f)).toLong()
        val amp = (peak.coerceIn(0.15f, 1f) * 255).toInt().coerceIn(1, 255)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        }
    }

    LaunchedEffect(roomCode) {
        TvCompanionManager.connectToRoom(context, roomCode)
    }

    // Automatically request TV AudioPlaybackCapture permission once upon entering Companion mode
    LaunchedEffect(uiState.needsAudioPermissionPrompt) {
        if (uiState.needsAudioPermissionPrompt && !autoAudioPromptTriggered) {
            autoAudioPromptTriggered = true
            onRequestAudioCapture()
        }
    }

    BackHandler {
        TvCompanionManager.disconnect(sendExitSignal = true)
        onExit()
    }

    val romFile = uiState.romFile
    val corePath = uiState.corePath

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        // =========================================================================
        // 1. BACKGROUND Z-LAYER: Headless-visual GLRetroView (pcsx_rearmed)
        //    Rendered at full 4:3 clarity for PixelCopy WebRTC capture, hidden
        //    visually underneath the opaque DualShock controller shell.
        // =========================================================================
        if (romFile != null && corePath != null) {
            androidx.compose.runtime.key(corePath, romFile.absolutePath, uiState.activeLaunchId) {
                BackgroundPs1RetroHost(
                    romFile = romFile,
                    corePath = corePath,
                    parentLifecycleOwner = lifecycleOwner,
                    onFirstFrame = { view -> TvCompanionManager.onFirstRetroFrameRendered(view) },
                    onRumble = { ev -> triggerRumble(ev.strengthStrong, ev.strengthWeak) },
                    onError = { msg -> TvCompanionManager.onRetroError(msg) }
                )
            }
        }

        // =========================================================================
        // 2. FOREGROUND Z-LAYER: Opaque PS1 DualShock Studio Controller
        // =========================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E2232),
                            Color(0xFF10121C),
                            BgDark
                        )
                    )
                )
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top HUD: Room status + background download/stream pill + Audio TV + Exit
                CompanionTopHud(
                    roomCode = uiState.roomCode.ifBlank { roomCode },
                    isSocketConnected = uiState.isSocketConnected,
                    phase = uiState.phase,
                    gameTitle = uiState.activeGame?.title,
                    downloadProgress = uiState.downloadProgress,
                    statusMessage = uiState.statusMessage,
                    linkState = uiState.streamLinkState,
                    isAudioStreaming = uiState.isAudioStreaming,
                    needsAudioPrompt = uiState.needsAudioPermissionPrompt,
                    vibrationEnabled = vibrationEnabled,
                    onRequestAudioCapture = onRequestAudioCapture,
                    onToggleVibration = { vibrationEnabled = !vibrationEnabled },
                    onReconnectStream = { TvCompanionManager.retryWebRtcOffer() },
                    onExit = {
                        TvCompanionManager.disconnect(sendExitSignal = true)
                        onExit()
                    }
                )

                // DualShock Controller Body
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 6.dp)
                ) {
                    val compact = maxHeight < 300.dp
                    val shoulderH = if (compact) 48.dp else 52.dp
                    val dpadSize = minOf(maxHeight * 0.56f, maxWidth * 0.24f).coerceIn(112.dp, 168.dp)
                    val diamondSize = dpadSize
                    val stickSize = minOf(maxHeight * 0.36f, maxWidth * 0.16f).coerceIn(76.dp, 114.dp)

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Shoulders + SELECT / START
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DualShockShoulderButton(
                                    label = "L2",
                                    width = 76.dp,
                                    height = shoulderH,
                                    testTag = "pad_btn_l2",
                                    onStateChange = { down ->
                                        if (down) triggerClickHaptic()
                                        TvCompanionManager.sendButtonInput("L2", down)
                                    }
                                )
                                DualShockShoulderButton(
                                    label = "L1",
                                    width = 76.dp,
                                    height = shoulderH,
                                    testTag = "pad_btn_l1",
                                    onStateChange = { down ->
                                        if (down) triggerClickHaptic()
                                        TvCompanionManager.sendButtonInput("L1", down)
                                    }
                                )
                            }

                            // Center SELECT / HOME / START cluster
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DualShockCenterPill(
                                    label = "SELECT",
                                    testTag = "pad_btn_select",
                                    onStateChange = { down ->
                                        if (down) triggerClickHaptic()
                                        TvCompanionManager.sendButtonInput("SELECT", down)
                                    }
                                )
                                if (uiState.activeGame == null) {
                                    Surface(
                                        color = PanelDark,
                                        shape = RoundedCornerShape(99.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .border(1.dp, RetroYellow.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                            .clickable {
                                                triggerClickHaptic()
                                                TvCompanionManager.sendMenuHomeToTv()
                                            }
                                            .testTag("pad_btn_tv_menu")
                                    ) {
                                        Text(
                                            text = "MENÚ TV",
                                            color = RetroYellow,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                                DualShockCenterPill(
                                    label = "START",
                                    testTag = "pad_btn_start",
                                    onStateChange = { down ->
                                        if (down) triggerClickHaptic()
                                        TvCompanionManager.sendButtonInput("START", down)
                                    }
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DualShockShoulderButton(
                                    label = "R1",
                                    width = 76.dp,
                                    height = shoulderH,
                                    testTag = "pad_btn_r1",
                                    onStateChange = { down ->
                                        if (down) triggerClickHaptic()
                                        TvCompanionManager.sendButtonInput("R1", down)
                                    }
                                )
                                DualShockShoulderButton(
                                    label = "R2",
                                    width = 76.dp,
                                    height = shoulderH,
                                    testTag = "pad_btn_r2",
                                    onStateChange = { down ->
                                        if (down) triggerClickHaptic()
                                        TvCompanionManager.sendButtonInput("R2", down)
                                    }
                                )
                            }
                        }

                        // Main Deck: D-Pad + Dual Analog Sticks + Action Diamond
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: PS1 Directional D-Pad
                            DualShockDPad(
                                size = dpadSize,
                                onDirectionChanged = { dir, down ->
                                    if (down) triggerClickHaptic()
                                    TvCompanionManager.sendButtonInput(dir, down)
                                }
                            )

                            // Center: Dual Analog Sticks (L / R)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 28.dp),
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.padding(top = if (compact) 14.dp else 28.dp)
                            ) {
                                DualShockAnalogStick(
                                    label = "L",
                                    size = stickSize,
                                    testTag = "pad_stick_left",
                                    onAxis = { x, y -> TvCompanionManager.sendAxisInput("L", x, y) }
                                )
                                DualShockAnalogStick(
                                    label = "R",
                                    size = stickSize,
                                    testTag = "pad_stick_right",
                                    onAxis = { x, y -> TvCompanionManager.sendAxisInput("R", x, y) }
                                )
                            }

                            // Right: Signature PlayStation Triangle / Circle / Cross / Square
                            DualShockFaceButtons(
                                size = diamondSize,
                                onButtonChange = { btn, down ->
                                    if (down) triggerClickHaptic()
                                    TvCompanionManager.sendButtonInput(btn, down)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundPs1RetroHost(
    romFile: File,
    corePath: String,
    parentLifecycleOwner: LifecycleOwner,
    onFirstFrame: (GLRetroView) -> Unit,
    onRumble: (RumbleEvent) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val retroHolder = remember {
        object {
            var view: GLRetroView? = null
            var registry: LifecycleRegistry? = null
            var parentObserver: LifecycleEventObserver? = null
            var destroyed = AtomicBoolean(false)
        }
    }

    fun cleanup() {
        val targetView = retroHolder.view
        if (!retroHolder.destroyed.compareAndSet(false, true)) return
        TvCompanionManager.attachRetroView(null)

        runCatching {
            retroHolder.parentObserver?.let { parentLifecycleOwner.lifecycle.removeObserver(it) }
            retroHolder.parentObserver = null
        }
        runCatching { targetView?.audioEnabled = false }

        var destroyedOnGl = false
        if (targetView != null) {
            val isResumed = retroHolder.registry?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true
            val hasSurface = runCatching {
                targetView.isAttachedToWindow && targetView.holder?.surface?.isValid == true
            }.getOrDefault(false)
            if (isResumed && hasSurface) {
                runCatching {
                    targetView.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                    val latch = CountDownLatch(1)
                    val done = AtomicBoolean(false)
                    targetView.queueEvent {
                        try {
                            runCatching {
                                GLRetroView::class.java
                                    .getDeclaredField("isEmulationReady")
                                    .apply { isAccessible = true }
                                    .setBoolean(targetView, false)
                            }
                            targetView.onDestroy()
                            done.set(true)
                        } catch (e: Exception) {
                            Log.w(TAG_COMPANION, "Error destroying companion GLRetroView on GLThread", e)
                        } finally {
                            latch.countDown()
                        }
                    }
                    latch.await(1000L, TimeUnit.MILLISECONDS)
                    destroyedOnGl = done.get()
                }
            }
        }

        if (destroyedOnGl) {
            runCatching { targetView?.onPause() }
            retroHolder.registry = null
        } else {
            runCatching {
                retroHolder.registry?.let { reg ->
                    if (reg.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        reg.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    }
                    if (reg.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        reg.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                    }
                    if (reg.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                        reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                    }
                }
            }
            retroHolder.registry = null
            runCatching { targetView?.onDestroy() }
        }
        retroHolder.view = null
    }

    DisposableEffect(corePath, romFile.absolutePath) {
        onDispose { cleanup() }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(4f / 3f),
            factory = { ctx ->
                val systemDir = File(ctx.filesDir, "system").apply { if (!exists()) mkdirs() }
                val savesDir = File(ctx.filesDir, "saves").apply { if (!exists()) mkdirs() }

                val viewData = GLRetroViewData(ctx).apply {
                    coreFilePath = corePath
                    gameFilePath = romFile.absolutePath
                    systemDirectory = systemDir.absolutePath
                    savesDirectory = savesDir.absolutePath
                    shader = ShaderConfig.Sharp
                    preferLowLatencyAudio = false
                    variables = arrayOf(
                        Variable("pcsx_rearmed_vibration", "enabled", "")
                    )
                }

                retroHolder.destroyed = AtomicBoolean(false)
                lateinit var registry: LifecycleRegistry
                val scopedOwner = object : LifecycleOwner {
                    override val lifecycle: Lifecycle get() = registry
                }
                registry = LifecycleRegistry(scopedOwner).apply {
                    handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                }
                retroHolder.registry = registry

                GLRetroView(ctx, viewData).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    isFocusable = false
                    isFocusableInTouchMode = false
                    onCreate(scopedOwner)
                    retroHolder.view = this
                    TvCompanionManager.attachRetroView(this)

                    val parentState = parentLifecycleOwner.lifecycle.currentState
                    if (parentState.isAtLeast(Lifecycle.State.STARTED)) {
                        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
                    }
                    if (parentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                    }

                    val forwarder = LifecycleEventObserver { _, event ->
                        if (!retroHolder.destroyed.get()) {
                            when (event) {
                                Lifecycle.Event.ON_START,
                                Lifecycle.Event.ON_RESUME,
                                Lifecycle.Event.ON_PAUSE,
                                Lifecycle.Event.ON_STOP -> runCatching { registry.handleLifecycleEvent(event) }
                                else -> Unit
                            }
                        }
                    }
                    retroHolder.parentObserver = forwarder
                    parentLifecycleOwner.lifecycle.addObserver(forwarder)

                    var firstFrameEmitted = false
                    coroutineScope.launch {
                        getGLRetroEvents()
                            .catch { e -> Log.w(TAG_COMPANION, "GLRetro events error", e) }
                            .collect {
                                if (!firstFrameEmitted) {
                                    firstFrameEmitted = true
                                    runCatching {
                                        val controllers = getControllers()
                                        controllers.forEachIndexed { port, portList ->
                                            if (port < 4 && portList.isNotEmpty()) {
                                                val ds = portList.firstOrNull {
                                                    it.description?.contains("dualshock", ignoreCase = true) == true
                                                } ?: portList.firstOrNull {
                                                    it.description?.contains("analog", ignoreCase = true) == true
                                                }
                                                if (ds != null) setControllerType(port, ds.id)
                                            }
                                        }
                                    }
                                    onFirstFrame(this@apply)
                                }
                            }
                    }

                    coroutineScope.launch {
                        getRumbleEvents()
                            .catch { e -> Log.w(TAG_COMPANION, "Rumble flow error", e) }
                            .collect { ev -> onRumble(ev) }
                    }

                    coroutineScope.launch {
                        getGLRetroErrors()
                            .catch { e -> Log.e(TAG_COMPANION, "GLRetro error flow", e) }
                            .collect { code ->
                                onError("Error PS1 (#$code) al arrancar ${romFile.name}")
                            }
                    }
                }
            }
        )
    }
}

@Composable
private fun CompanionTopHud(
    roomCode: String,
    isSocketConnected: Boolean,
    phase: CompanionPhase,
    gameTitle: String?,
    downloadProgress: Float,
    statusMessage: String,
    linkState: StreamLinkState,
    isAudioStreaming: Boolean,
    needsAudioPrompt: Boolean,
    vibrationEnabled: Boolean,
    onRequestAudioCapture: () -> Unit,
    onToggleVibration: () -> Unit,
    onReconnectStream: () -> Unit,
    onExit: () -> Unit
) {
    val dotColor by animateColorAsState(
        targetValue = when {
            !isSocketConnected -> RetroRed
            linkState == StreamLinkState.LIVE -> RetroGreen
            phase == CompanionPhase.LOADING_ROM || phase == CompanionPhase.BOOTING -> RetroYellow
            else -> RetroBlue
        },
        label = "hudDot"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Room & live game load/stream pill
        Row(
            modifier = Modifier.weight(1f, fill = false),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = PanelDark.copy(alpha = 0.92f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.border(1.dp, LineBorder, RoundedCornerShape(99.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "SALA $roomCode",
                        color = TextInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            Surface(
                color = PanelDark.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .border(
                        1.dp,
                        when (phase) {
                            CompanionPhase.STREAMING -> RetroGreen.copy(alpha = 0.55f)
                            CompanionPhase.ERROR -> RetroRed.copy(alpha = 0.7f)
                            else -> LineBorder
                        },
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (phase == CompanionPhase.LOADING_ROM || phase == CompanionPhase.BOOTING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = RetroYellow
                            )
                        } else if (phase == CompanionPhase.STREAMING) {
                            Icon(
                                imageVector = Icons.Default.Cast,
                                contentDescription = stringResource(R.string.stream_notif_title),
                                tint = RetroGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = when (phase) {
                                CompanionPhase.STANDBY -> stringResource(R.string.companion_waiting_label)
                                CompanionPhase.LOADING_ROM ->
                                    "${gameTitle ?: "PS1"} · ${downloadProgress.roundToInt()}%"
                                CompanionPhase.BOOTING ->
                                    "Arrancando ${gameTitle ?: "PS1"}…"
                                CompanionPhase.STREAMING ->
                                    if (isAudioStreaming) "TV HD 60fps + Audio" else "TV HD 60fps"
                                CompanionPhase.ERROR -> statusMessage.ifBlank { "Error de juego" }
                            },
                            color = TextInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (phase == CompanionPhase.LOADING_ROM) {
                        Spacer(modifier = Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .width(150.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = RetroYellow,
                            trackColor = LineBorder
                        )
                    }
                }
            }
        }

        // Right: Audio TV CTA + Vibration + Reconnect + Exit
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (needsAudioPrompt) {
                Button(
                    onClick = onRequestAudioCapture,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RetroBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("companion_enable_audio_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.companion_enable_audio_cta),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.companion_enable_audio_cta),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (phase == CompanionPhase.STREAMING && linkState != StreamLinkState.LIVE) {
                IconButton(
                    onClick = onReconnectStream,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PanelDark)
                        .border(1.dp, RetroYellow.copy(alpha = 0.6f), CircleShape)
                        .testTag("companion_reconnect_stream")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reconectar vídeo a la TV",
                        tint = RetroYellow
                    )
                }
            }

            IconButton(
                onClick = onToggleVibration,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(PanelDark)
                    .border(
                        1.dp,
                        if (vibrationEnabled) RetroBlue.copy(alpha = 0.65f) else LineBorder,
                        CircleShape
                    )
                    .testTag("companion_vibration_toggle")
            ) {
                Icon(
                    imageVector = Icons.Default.Vibration,
                    contentDescription = if (vibrationEnabled) "Desactivar vibración" else "Activar vibración",
                    tint = if (vibrationEnabled) RetroBlue else TextDim
                )
            }

            Button(
                onClick = onExit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PanelDark,
                    contentColor = TextInk
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(48.dp)
                    .border(1.dp, LineBorder, RoundedCornerShape(99.dp))
                    .testTag("companion_exit_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = stringResource(R.string.companion_exit_label),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Salir",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DualShockShoulderButton(
    label: String,
    width: Dp,
    height: Dp,
    testTag: String,
    onStateChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
            .background(
                Brush.verticalGradient(
                    if (pressed) {
                        listOf(Color(0xFF474C5E), Color(0xFF282C38))
                    } else {
                        listOf(Color(0xFF6B7082), Color(0xFF3A3E4D))
                    }
                )
            )
            .border(
                1.5.dp,
                if (pressed) RetroBlue else Color(0xFF8B90A6),
                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            )
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onStateChange(true)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                        } while (ev.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        onStateChange(false)
                    }
                }
            }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (pressed) RetroYellow else Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun DualShockCenterPill(
    label: String,
    testTag: String,
    onStateChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(48.dp)
            .padding(vertical = 8.dp)
            .width(72.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(if (pressed) Color(0xFF3E4254) else Color(0xFF242836))
            .border(1.5.dp, if (pressed) RetroYellow else LineBorder, RoundedCornerShape(99.dp))
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onStateChange(true)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                        } while (ev.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        onStateChange(false)
                    }
                }
            }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (pressed) RetroYellow else TextDim,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun DualShockDPad(
    size: Dp,
    onDirectionChanged: (String, Boolean) -> Unit
) {
    var activeDirs by remember { mutableStateOf(emptySet<String>()) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    fun updateFromOffset(offset: Offset) {
        if (boxSize.width <= 0 || boxSize.height <= 0) return
        val cx = boxSize.width / 2f
        val cy = boxSize.height / 2f
        val dx = offset.x - cx
        val dy = offset.y - cy
        val r = minOf(cx, cy)
        val dist = hypot(dx, dy)
        val next = mutableSetOf<String>()
        if (dist > r * 0.18f) {
            val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
            if (angle in -67.5..67.5) next.add("RIGHT")
            if (angle >= 112.5 || angle <= -112.5) next.add("LEFT")
            if (angle in 22.5..157.5) next.add("DOWN")
            if (angle in -157.5..-22.5) next.add("UP")
        }
        if (next != activeDirs) {
            (activeDirs - next).forEach { dir -> onDirectionChanged(dir, false) }
            (next - activeDirs).forEach { dir -> onDirectionChanged(dir, true) }
            activeDirs = next
        }
    }

    fun releaseAll() {
        activeDirs.forEach { dir -> onDirectionChanged(dir, false) }
        activeDirs = emptySet()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    updateFromOffset(down.position)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val active = ev.changes.firstOrNull { it.pressed }
                            if (active == null) break
                            updateFromOffset(active.position)
                        }
                    } finally {
                        releaseAll()
                    }
                }
            }
            .testTag("pad_dpad")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val armW = w * 0.34f
            val leftX = (w - armW) / 2f
            val topY = (h - armW) / 2f

            // Outer circular well
            drawCircle(
                color = Color(0xFF0A0C12),
                radius = w * 0.49f
            )
            drawCircle(
                color = Color(0xFF282C3D),
                radius = w * 0.49f,
                style = Stroke(width = 3f)
            )

            // Cross Arms
            drawRoundRect(
                color = Color(0xFF2E3242),
                topLeft = Offset(w * 0.08f, topY),
                size = androidx.compose.ui.geometry.Size(w * 0.84f, armW),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = Color(0xFF2E3242),
                topLeft = Offset(leftX, h * 0.08f),
                size = androidx.compose.ui.geometry.Size(armW, h * 0.84f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
            )

            // Direction highlight glows
            val hiColor = Color(0xFF38BDF8)
            val baseArrow = Color(0xFF6B7186)

            fun arrow(dir: String, cx: Float, cy: Float, angle: Float) {
                val active = dir in activeDirs
                val r = armW * 0.24f
                val rad = Math.toRadians(angle.toDouble())
                val p1 = Offset(cx + cos(rad).toFloat() * r, cy + sin(rad).toFloat() * r)
                val p2 = Offset(
                    cx + cos(rad + 2.3).toFloat() * r,
                    cy + sin(rad + 2.3).toFloat() * r
                )
                val p3 = Offset(
                    cx + cos(rad - 2.3).toFloat() * r,
                    cy + sin(rad - 2.3).toFloat() * r
                )
                val path = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    close()
                }
                drawPath(path, color = if (active) hiColor else baseArrow)
            }

            arrow("UP", w / 2f, h * 0.20f, -90f)
            arrow("DOWN", w / 2f, h * 0.80f, 90f)
            arrow("LEFT", w * 0.20f, h / 2f, 180f)
            arrow("RIGHT", w * 0.80f, h / 2f, 0f)

            // Center pivot dimple
            drawCircle(
                color = Color(0xFF1A1D28),
                radius = armW * 0.28f
            )
        }
    }
}

@Composable
private fun DualShockAnalogStick(
    label: String,
    size: Dp,
    testTag: String,
    onAxis: (Float, Float) -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    var isTouching by remember { mutableStateOf(false) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .onSizeChanged { boxSize = it }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF0A0B10), Color(0xFF202432))
                    )
                )
                .border(
                    1.5.dp,
                    if (isTouching) RetroBlue else Color(0xFF34394B),
                    CircleShape
                )
                .pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isTouching = true
                        fun push(pos: Offset) {
                            val r = (minOf(boxSize.width, boxSize.height) * 0.34f).coerceAtLeast(1f)
                            val cx = boxSize.width / 2f
                            val cy = boxSize.height / 2f
                            val dx = pos.x - cx
                            val dy = pos.y - cy
                            val dist = hypot(dx, dy)
                            val scale = if (dist > r) r / dist else 1f
                            val clampedX = dx * scale
                            val clampedY = dy * scale
                            knobX = clampedX
                            knobY = clampedY
                            onAxis((clampedX / r).coerceIn(-1f, 1f), (clampedY / r).coerceIn(-1f, 1f))
                        }
                        push(down.position)
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val active = ev.changes.firstOrNull { it.pressed } ?: break
                                push(active.position)
                            }
                        } finally {
                            isTouching = false
                            knobX = 0f
                            knobY = 0f
                            onAxis(0f, 0f)
                        }
                    }
                }
                .testTag(testTag)
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                    .size(size * 0.66f)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF53586C), Color(0xFF2B2F3D), Color(0xFF151822))
                        )
                    )
                    .border(1.5.dp, if (isTouching) RetroBlue else Color(0xFF666C84), CircleShape)
            )
        }
        Text(
            text = label,
            color = TextDim,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private enum class Ps1Symbol {
    TRIANGLE, CIRCLE, CROSS, SQUARE
}

@Composable
private fun DualShockFaceButtons(
    size: Dp,
    onButtonChange: (String, Boolean) -> Unit
) {
    val btnSize = (size * 0.36f).coerceAtLeast(48.dp)
    Box(modifier = Modifier.size(size)) {
        Ps1FaceButton(
            name = "TRIANGLE",
            symbol = Ps1Symbol.TRIANGLE,
            accent = RetroGreen,
            size = btnSize,
            testTag = "pad_btn_triangle",
            modifier = Modifier.align(Alignment.TopCenter),
            onStateChange = { down -> onButtonChange("TRIANGLE", down) }
        )
        Ps1FaceButton(
            name = "CIRCLE",
            symbol = Ps1Symbol.CIRCLE,
            accent = RetroRed,
            size = btnSize,
            testTag = "pad_btn_circle",
            modifier = Modifier.align(Alignment.CenterEnd),
            onStateChange = { down -> onButtonChange("CIRCLE", down) }
        )
        Ps1FaceButton(
            name = "CROSS",
            symbol = Ps1Symbol.CROSS,
            accent = RetroBlue,
            size = btnSize,
            testTag = "pad_btn_cross",
            modifier = Modifier.align(Alignment.BottomCenter),
            onStateChange = { down -> onButtonChange("CROSS", down) }
        )
        Ps1FaceButton(
            name = "SQUARE",
            symbol = Ps1Symbol.SQUARE,
            accent = RetroPurple,
            size = btnSize,
            testTag = "pad_btn_square",
            modifier = Modifier.align(Alignment.CenterStart),
            onStateChange = { down -> onButtonChange("SQUARE", down) }
        )
    }
}

@Composable
private fun Ps1FaceButton(
    name: String,
    symbol: Ps1Symbol,
    accent: Color,
    size: Dp,
    testTag: String,
    modifier: Modifier = Modifier,
    onStateChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(if (pressed) 1.dp else 6.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    if (pressed) {
                        listOf(Color(0xFF424658), Color(0xFF1A1D26))
                    } else {
                        listOf(Color(0xFF565B70), Color(0xFF252834), Color(0xFF14161E))
                    }
                )
            )
            .border(
                width = if (pressed) 2.dp else 1.dp,
                color = if (pressed) accent else Color(0xFF404458),
                shape = CircleShape
            )
            .pointerInput(name) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onStateChange(true)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                        } while (ev.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        onStateChange(false)
                    }
                }
            }
            .testTag(testTag)
    ) {
        Canvas(modifier = Modifier.size(size * 0.46f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(
                width = w * 0.14f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            val tint = if (pressed) accent.copy(alpha = 1f) else accent.copy(alpha = 0.92f)
            when (symbol) {
                Ps1Symbol.TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(w * 0.5f, h * 0.1f)
                        lineTo(w * 0.9f, h * 0.85f)
                        lineTo(w * 0.1f, h * 0.85f)
                        close()
                    }
                    drawPath(path, color = tint, style = stroke)
                }
                Ps1Symbol.CIRCLE -> {
                    drawCircle(color = tint, radius = w * 0.39f, style = stroke)
                }
                Ps1Symbol.CROSS -> {
                    drawLine(tint, Offset(w * 0.15f, h * 0.15f), Offset(w * 0.85f, h * 0.85f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.85f, h * 0.15f), Offset(w * 0.15f, h * 0.85f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                }
                Ps1Symbol.SQUARE -> {
                    drawRect(
                        color = tint,
                        topLeft = Offset(w * 0.14f, h * 0.14f),
                        size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.72f),
                        style = stroke
                    )
                }
            }
        }
    }
}
