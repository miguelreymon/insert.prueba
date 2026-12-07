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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.NativeWebGamepadView
import com.example.ui.theme.BgDark
import com.example.ui.theme.LineBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.RetroBlue
import com.example.ui.theme.RetroGreen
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
import kotlin.math.roundToInt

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
    var activePadSkin by remember { mutableStateOf("ps1") }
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
        // 2. FOREGROUND Z-LAYER: Designed Browser Gamepad Shell (PS1 by default)
        // =========================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0B10))
                .safeDrawingPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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

                val padStatusText = when {
                    !uiState.isSocketConnected -> "RECONECTANDO…"
                    uiState.phase == CompanionPhase.STREAMING -> "P1 · TV EN VIVO"
                    uiState.phase == CompanionPhase.LOADING_ROM || uiState.phase == CompanionPhase.BOOTING ->
                        "CARGANDO ${uiState.activeGame?.title ?: "PS1"}…"
                    else -> "SALA ${uiState.roomCode.ifBlank { roomCode }}"
                }
                val padStatusClass = when {
                    !uiState.isSocketConnected -> "off"
                    uiState.phase == CompanionPhase.STREAMING -> ""
                    else -> "warn"
                }

                NativeWebGamepadView(
                    systemId = activePadSkin,
                    isOverlayMode = false,
                    vibrationEnabled = vibrationEnabled,
                    statusText = padStatusText,
                    statusClass = padStatusClass,
                    testTag = "native_web_gamepad_companion",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    onButton = { btn, down ->
                        TvCompanionManager.sendButtonInput(btn, down)
                    },
                    onAxis = { stick, x, y ->
                        TvCompanionManager.sendAxisInput(stick, x, y)
                    },
                    onMenu = {
                        if (uiState.activeGame == null) {
                            TvCompanionManager.sendMenuHomeToTv()
                        } else {
                            TvCompanionManager.disconnect(sendExitSignal = true)
                            onExit()
                        }
                    },
                    onSkinSelected = { skin ->
                        activePadSkin = skin
                    }
                )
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


