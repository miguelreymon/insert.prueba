package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CoreManager
import com.example.data.RomManager
import com.example.data.UserProfileManager
import com.example.model.getGameInfo
import com.example.multiplayer.MatchRole
import com.example.multiplayer.OnlineTurnMatchManager
import com.example.multiplayer.Smb3StateParser
import com.example.sabotage.ActiveSabotageEvent
import com.example.sabotage.SabotageFinalResult
import com.example.sabotage.SabotageOverlay
import com.example.sabotage.SabotageScoring
import com.example.sabotage.SabotageStartManager
import com.example.sabotage.SabotageType
import com.example.speedrun.SpeedrunManager
import com.example.speedrun.SpeedrunOverlay
import com.example.ui.theme.BgDark
import com.example.ui.theme.LineBorder
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PressStart2PFontFamily
import com.example.ui.theme.RetroBlack
import com.example.ui.theme.RetroBlue
import com.example.ui.theme.RetroGreen
import com.example.ui.theme.RetroRed
import com.example.ui.theme.RetroWhite
import com.example.ui.theme.RetroYellow
import com.example.ui.theme.TextDim
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.random.Random

private const val TAG = "NativeEmulatorScreen"

private val SUPPORTED_GAMEPAD_KEYS = setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_BUTTON_C,
    KeyEvent.KEYCODE_BUTTON_X,
    KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_Z,
    KeyEvent.KEYCODE_BUTTON_L1,
    KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2,
    KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_THUMBL,
    KeyEvent.KEYCODE_BUTTON_THUMBR,
    KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_BUTTON_SELECT,
    KeyEvent.KEYCODE_BUTTON_MODE,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER
)

private fun mapGamepadKeyCode(keyCode: Int): Int {
    return when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
        KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
        KeyEvent.KEYCODE_BUTTON_X -> KeyEvent.KEYCODE_BUTTON_Y
        KeyEvent.KEYCODE_BUTTON_Y -> KeyEvent.KEYCODE_BUTTON_X
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> KeyEvent.KEYCODE_BUTTON_B
        else -> keyCode
    }
}

@Composable
fun EmulatorScreen(
    gameTitle: String,
    initialGameInfo: com.example.model.GameInfo? = null,
    isSpeedrunMode: Boolean = false,
    isSabotageMode: Boolean = false,
    cameraEnabled: Boolean = false,
    onSabotageResultVisibleChanged: (Boolean) -> Unit = {},
    onOpenConnectPads: () -> Unit = {},
    onExitEmulator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val gameInfo = remember(gameTitle, initialGameInfo) {
        initialGameInfo ?: getGameInfo(gameTitle, "")
    }
    val focusRequester = remember { FocusRequester() }
    val padServer = com.example.MainActivity.padServerInstance
    val cameraFrames by padServer?.cameraFrames?.collectAsStateWithLifecycle(emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val localMemes by padServer?.activeMemes?.collectAsStateWithLifecycle(emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val connectedPlayers by padServer?.connectedPlayers?.collectAsStateWithLifecycle(emptySet())
        ?: remember { mutableStateOf(emptySet()) }
    val onlineMatchState by OnlineTurnMatchManager.state.collectAsStateWithLifecycle()
    val currentProfile by UserProfileManager.currentProfile.collectAsStateWithLifecycle()
    val isSabotageAdmin = currentProfile.pin == "12344"
    val isOnlineTurnMatch = onlineMatchState.isInMatch
    val isMyOnlineTurn = onlineMatchState.isMyTurn
    val activeOnlinePort = if (isOnlineTurnMatch) onlineMatchState.mySlot else 0

    var currentRomFile by remember(gameInfo) { mutableStateOf(RomManager.getRomFile(context, gameInfo)) }
    var isRomReady by remember { mutableStateOf(RomManager.isRomDownloaded(context, gameInfo)) }
    var downloadProgress by remember { mutableStateOf(if (isRomReady) 100f else 0f) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    var corePath by remember { mutableStateOf<String?>(null) }
    var isCoreReady by remember { mutableStateOf(false) }
    var coreError by remember { mutableStateOf<String?>(null) }

    val isTvDevice = remember(context) {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
        val isTelevisionMode = uiModeManager?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        val hasLeanback = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        val hasTouchScreen = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN)
        isTelevisionMode || hasLeanback || !hasTouchScreen
    }

    var isEmulatorLoading by remember { mutableStateOf(true) }
    var retroViewInstance by remember { mutableStateOf<GLRetroView?>(null) }
    var showTouchControls by remember { mutableStateOf(false) }
    var retryCount by remember { mutableStateOf(0) }
    var activeCoreName by remember(gameInfo.system) {
        mutableStateOf(CoreManager.getCoreNameForSystem(gameInfo.system, context))
    }
    val coreName = activeCoreName

    // Scoped lifecycle for GLRetroView so RenderLifecycleObserver never leaks on Activity lifecycle
    // and AudioTrack / Oboe is cleanly stopped via ON_PAUSE before LibretroDroid.destroy() runs.
    val retroHolder = remember {
        object {
            var registry: LifecycleRegistry? = null
            var parentObserver: LifecycleEventObserver? = null
            var destroyed = AtomicBoolean(false)
        }
    }

    fun cleanupRetroView(view: GLRetroView?) {
        val targetView = view ?: retroViewInstance
        if (!retroHolder.destroyed.compareAndSet(false, true)) return

        if (targetView != null && com.example.MainActivity.activeRetroView === targetView) {
            com.example.MainActivity.activeRetroView = null
        }
        if (retroViewInstance === targetView) {
            retroViewInstance = null
        }

        try {
            retroHolder.parentObserver?.let { observer ->
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
            retroHolder.parentObserver = null
        } catch (e: Exception) {
            Log.w(TAG, "Error removing parent lifecycle observer", e)
        }

        try {
            targetView?.audioEnabled = false
        } catch (e: Exception) {
            Log.w(TAG, "Error muting audio before teardown", e)
        }

        var destroyedOnGlThread = false
        if (targetView != null) {
            val isResumed = retroHolder.registry?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true
            val hasValidSurface = try {
                targetView.isAttachedToWindow && targetView.holder?.surface?.isValid == true
            } catch (_: Exception) {
                false
            }
            if (isResumed && hasValidSurface) {
                try {
                    targetView.renderMode = android.opengl.GLSurfaceView.RENDERMODE_WHEN_DIRTY
                    val latch = java.util.concurrent.CountDownLatch(1)
                    val completed = AtomicBoolean(false)
                    targetView.queueEvent {
                        try {
                            runCatching {
                                GLRetroView::class.java
                                    .getDeclaredField("isEmulationReady")
                                    .apply { isAccessible = true }
                                    .setBoolean(targetView, false)
                            }
                            targetView.onDestroy()
                            completed.set(true)
                        } catch (e: Exception) {
                            Log.w(TAG, "Error destroying retro view on GLThread", e)
                        } finally {
                            latch.countDown()
                        }
                    }
                    latch.await(1000, java.util.concurrent.TimeUnit.MILLISECONDS)
                    destroyedOnGlThread = completed.get()
                } catch (e: Exception) {
                    Log.w(TAG, "Error dispatching destroy to GLThread", e)
                }
            }
        }

        if (destroyedOnGlThread) {
            try {
                targetView?.onPause()
            } catch (e: Exception) {
                Log.w(TAG, "Error pausing GLSurfaceView after GLThread destroy", e)
            }
            retroHolder.registry = null
        } else {
            try {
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
                retroHolder.registry = null
            } catch (e: Exception) {
                Log.w(TAG, "Error stepping scoped retro lifecycle down", e)
            }

            try {
                targetView?.onDestroy()
            } catch (e: Exception) {
                Log.w(TAG, "Error destroying retro view", e)
            }
        }
    }

    BackHandler {
        onExitEmulator()
    }

    // Auto-focus container for gamepad and TV remote navigation
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    // Sync mobile gamepad skin (nes / snes / ps1) with the active game's emulator
    LaunchedEffect(gameInfo.system) {
        val resolvedSys = com.example.data.InputBridge.resolveSystemId(gameInfo.system)
        com.example.MainActivity.padServerInstance?.setSystem(resolvedSys)
    }


    // Step 1: Ensure ROM is downloaded
    LaunchedEffect(gameInfo, retryCount) {
        if (!isRomReady) {
            downloadError = null
            val result = RomManager.downloadRom(context, gameInfo) { p ->
                downloadProgress = p
            }
            if (result.isSuccess) {
                currentRomFile = result.getOrNull() ?: RomManager.getRomFile(context, gameInfo)
                isRomReady = true
            } else {
                downloadError = result.exceptionOrNull()?.message ?: "Error al descargar la ROM"
            }
        } else {
            currentRomFile = RomManager.getRomFile(context, gameInfo)
        }
    }

    // Step 2: Ensure BIOS (for Arcade NeoGeo/PGM etc.) and locate/extract native Libretro core (.so)
    LaunchedEffect(isRomReady, gameInfo.system, activeCoreName) {
        if (isRomReady) {
            isCoreReady = false
            RomManager.ensureBiosIfNeeded(context, gameInfo)
            val path = CoreManager.ensureCore(context, gameInfo.system, overrideCoreName = activeCoreName)
            if (path != null && File(path).exists()) {
                corePath = path
                isCoreReady = true
                Log.d(TAG, "Native core ready at: $path for ${gameInfo.system} (core=$activeCoreName)")
            } else {
                val fallback = CoreManager.getFallbackCoreName(gameInfo.system, activeCoreName)
                if (fallback != null) {
                    Log.w(TAG, "Core $activeCoreName unavailable, switching to fallback $fallback")
                    activeCoreName = fallback
                } else {
                    coreError = "No se encontró el core nativo ($activeCoreName) para esta arquitectura de dispositivo."
                    Log.e(TAG, "Core path not found for ${gameInfo.system}")
                }
            }
        }
    }

    DisposableEffect(Unit) {
        OnlineTurnMatchManager.notifyLocalInGame(true)
        onDispose {
            OnlineTurnMatchManager.onApplyRemoteTurnState = null
            OnlineTurnMatchManager.notifyLocalInGame(false)
            cleanupRetroView(retroViewInstance)
        }
    }

    fun sendNativeInput(keyCode: Int, isDown: Boolean) {
        val retroView = retroViewInstance ?: return
        val match = OnlineTurnMatchManager.state.value
        if (match.isInMatch && !match.isMyTurn && isDown) return
        val targetPort = if (match.isInMatch) match.mySlot else 0
        val action = if (isDown) 0 else 1 // 0 = DOWN, 1 = UP in LibretroDroid
        val padKey = mapGamepadKeyCode(keyCode)
        retroView.sendKeyEvent(action, padKey, targetPort)
    }

    var isApplyingHandoff by remember { mutableStateOf(false) }
    var hasEnteredSmb3Gameplay by remember { mutableStateOf(false) }
    var manualPassTrigger by remember { mutableIntStateOf(0) }

    // =========================================================================
    // Sabotage Challenge Mode State ("Modo Sabotajes" - SMB3 Crowd Control)
    // =========================================================================
    var sabotageRunId by remember(isSabotageMode) { mutableIntStateOf(0) }
    var activeSabotage by remember(isSabotageMode, sabotageRunId) { mutableStateOf<ActiveSabotageEvent?>(null) }
    var nextSabotageWarningSec by remember(isSabotageMode, sabotageRunId) { mutableStateOf<Int?>(null) }
    var sabotageElapsedMs by remember(isSabotageMode, sabotageRunId) { mutableLongStateOf(0L) }
    var sabotagesSurvived by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(0) }
    var sabotageLives by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(4) }
    var sabotageMaxLives by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(4) }
    var sabotageLivesLost by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(0) }
    var sabotageWorld by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(1) }
    var sabotageGameScoreDelta by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(0) }
    var sabotageHasStartedGameplay by remember(isSabotageMode, sabotageRunId) { mutableStateOf(false) }
    var sabotageResult by remember(isSabotageMode, sabotageRunId) { mutableStateOf<SabotageFinalResult?>(null) }
    var sabotageMirrorBitmap by remember(isSabotageMode, sabotageRunId) { mutableStateOf<ImageBitmap?>(null) }
    var manualTriggerSabotage by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(0) }
    var manualFinishSabotage by remember(isSabotageMode, sabotageRunId) { mutableIntStateOf(0) }
    var sabotageEventSeq by remember { mutableLongStateOf(1L) }
    var hasSabotageStartPoint by remember(gameInfo) {
        mutableStateOf(SabotageStartManager.hasSavedStartState(context, gameInfo))
    }
    var isRestoringSabotageStart by remember(isSabotageMode, sabotageRunId) {
        mutableStateOf(isSabotageMode)
    }
    var sabotageStartToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sabotageStartToast) {
        if (sabotageStartToast != null) {
            delay(2800)
            sabotageStartToast = null
        }
    }

    LaunchedEffect(sabotageResult != null) {
        onSabotageResultVisibleChanged(sabotageResult != null)
    }

    DisposableEffect(Unit) {
        onDispose {
            onSabotageResultVisibleChanged(false)
        }
    }

    fun completeSabotageChallenge(isVictory: Boolean) {
        if (sabotageResult != null) return
        activeSabotage = null
        nextSabotageWarningSec = null
        sabotageMirrorBitmap = null
        sabotageResult = SabotageScoring.calculateAndSaveResult(
            context = context,
            elapsedMs = sabotageElapsedMs,
            sabotagesSurvived = sabotagesSurvived,
            livesLost = sabotageLivesLost,
            gameScoreGained = sabotageGameScoreDelta,
            world = sabotageWorld,
            isVictory = isVictory
        )
    }

    fun applyRemoteTurnStateBytes(stateBytes: ByteArray) {
        val retro = retroViewInstance ?: return
        coroutineScope.launch(Dispatchers.Default) {
            isApplyingHandoff = true
            val ok = runCatching { retro.unserializeState(stateBytes) }
                .onFailure { Log.e(TAG, "Error unserializing incoming turn state", it) }
                .getOrDefault(false)
            Log.d(TAG, "Applied incoming SMB3 turn state ok=$ok (${stateBytes.size}B)")
            delay(200)
            withContext(Dispatchers.Main) {
                hasEnteredSmb3Gameplay = true
                runCatching {
                    retro.frameSpeed = 1
                    retro.audioEnabled = true
                }
                isApplyingHandoff = false
            }
        }
    }

    // Bind incoming save-state handoff listener & flush any buffered handoff once RetroView is ready
    LaunchedEffect(retroViewInstance, isRomReady, isCoreReady, isEmulatorLoading, isOnlineTurnMatch) {
        if (!isOnlineTurnMatch) {
            OnlineTurnMatchManager.onApplyRemoteTurnState = null
            return@LaunchedEffect
        }
        val retro = retroViewInstance
        if (retro != null && isRomReady && isCoreReady && !isEmulatorLoading) {
            OnlineTurnMatchManager.onApplyRemoteTurnState = { bytes, _, _ ->
                applyRemoteTurnStateBytes(bytes)
            }
            val buffered = OnlineTurnMatchManager.pendingIncomingTurnState
            if (buffered != null) {
                OnlineTurnMatchManager.pendingIncomingTurnState = null
                applyRemoteTurnStateBytes(buffered.first)
            }
        }
    }

    // Pause & mute waiting house emulator while spectating active house, or while Sabotage results show
    LaunchedEffect(retroViewInstance, isEmulatorLoading, isOnlineTurnMatch, isMyOnlineTurn, isApplyingHandoff, isSabotageMode, sabotageResult) {
        val retro = retroViewInstance ?: return@LaunchedEffect
        if (isEmulatorLoading) return@LaunchedEffect
        if (isOnlineTurnMatch) {
            val shouldRun = isMyOnlineTurn && !isApplyingHandoff
            runCatching {
                retro.frameSpeed = if (shouldRun) 1 else 0
                retro.audioEnabled = shouldRun
            }
        } else if (isSabotageMode && sabotageResult != null) {
            runCatching {
                retro.frameSpeed = 0
                retro.audioEnabled = false
            }
        } else {
            runCatching {
                retro.frameSpeed = 1
                retro.audioEnabled = true
            }
        }
    }

    // Restore global Sabotage starting moment (configured by account 12344) for ALL users
    LaunchedEffect(isSabotageMode, sabotageRunId, isRomReady, isCoreReady, isEmulatorLoading, retroViewInstance) {
        if (!isSabotageMode) {
            isRestoringSabotageStart = false
            return@LaunchedEffect
        }
        if (isEmulatorLoading || !isRomReady || !isCoreReady) return@LaunchedEffect
        val retro = retroViewInstance ?: return@LaunchedEffect

        isRestoringSabotageStart = true
        delay(if (sabotageRunId == 0) 380L else 80L)
        if (sabotageRunId == 0) {
            runCatching { SabotageStartManager.syncFromCloudIfAvailable(context, gameInfo) }
        }
        val restored = SabotageStartManager.loadStartStateIntoRetroView(context, gameInfo, retro)
        if (restored) {
            hasSabotageStartPoint = true
            sabotageElapsedMs = 0L
            sabotagesSurvived = 0
            sabotageLivesLost = 0
            sabotageGameScoreDelta = 0
            sabotageHasStartedGameplay = false
        }
        isRestoringSabotageStart = false
    }

    // Sabotage clock ticker
    LaunchedEffect(isSabotageMode, sabotageRunId, isEmulatorLoading, isRestoringSabotageStart, sabotageResult == null) {
        if (!isSabotageMode || isEmulatorLoading || isRestoringSabotageStart || sabotageResult != null) return@LaunchedEffect
        val startWallMs = System.currentTimeMillis()
        while (sabotageResult == null) {
            sabotageElapsedMs = System.currentTimeMillis() - startWallMs
            delay(250)
        }
    }

    // Sabotage SMB3 RAM telemetry + Goal Card / Game Over auto-detector
    LaunchedEffect(isSabotageMode, sabotageRunId, isEmulatorLoading, isRestoringSabotageStart, retroViewInstance, sabotageResult == null) {
        if (!isSabotageMode || isEmulatorLoading || isRestoringSabotageStart || sabotageResult != null) return@LaunchedEffect
        val retro = retroViewInstance ?: return@LaunchedEffect
        delay(800)

        var startScore: Int? = null
        var prevLives: Int? = null
        var sawActiveTimer = false
        var timerZeroTicks = 0
        var gameOverTicks = 0

        while (sabotageResult == null) {
            val bytes = withContext(Dispatchers.Default) {
                runCatching { retro.serializeState() }.getOrNull()
            }
            if (bytes != null && bytes.isNotEmpty()) {
                val snap = Smb3StateParser.parseSmb3Snapshot(bytes)
                if (snap != null) {
                    sabotageWorld = snap.world
                    if (!sabotageHasStartedGameplay && (snap.marioLives > 0 || snap.levelTimer > 0)) {
                        sabotageHasStartedGameplay = true
                        prevLives = snap.marioLives
                        sabotageMaxLives = snap.marioLives.coerceIn(3, 4)
                        startScore = snap.score
                    }
                    if (sabotageHasStartedGameplay) {
                        sabotageLives = snap.marioLives
                        if (snap.marioLives > sabotageMaxLives) {
                            sabotageMaxLives = snap.marioLives.coerceIn(3, 4)
                        }
                        if (prevLives != null && snap.marioLives < prevLives!!) {
                            sabotageLivesLost += (prevLives!! - snap.marioLives)
                        }
                        prevLives = snap.marioLives

                        if (startScore == null) startScore = snap.score
                        val scoreDelta = (snap.score - (startScore ?: 0)).coerceAtLeast(0)
                        sabotageGameScoreDelta = scoreDelta

                        if (snap.levelTimer >= 40) {
                            sawActiveTimer = true
                            timerZeroTicks = 0
                        } else if (sawActiveTimer && snap.levelTimer == 0 && snap.marioLives > 0 && scoreDelta > 0) {
                            timerZeroTicks++
                            if (timerZeroTicks >= 2) {
                                completeSabotageChallenge(isVictory = true)
                                break
                            }
                        }

                        if (snap.marioLives == 0) {
                            gameOverTicks++
                            if (gameOverTicks >= 2) {
                                completeSabotageChallenge(isVictory = false)
                                break
                            }
                        } else {
                            gameOverTicks = 0
                        }
                    }
                }
            }
            delay(450)
        }
    }

    // Random Sabotage Director Loop (triggers random chaos every 8.5s - 12s during level)
    LaunchedEffect(isSabotageMode, sabotageRunId, isEmulatorLoading, isRestoringSabotageStart, retroViewInstance, sabotageResult == null) {
        if (!isSabotageMode || isEmulatorLoading || isRestoringSabotageStart || retroViewInstance == null || sabotageResult != null) return@LaunchedEffect
        delay(5500)
        var lastType: SabotageType? = null
        val allTypes = SabotageType.entries

        while (sabotageResult == null) {
            // Wait if a manual sabotage is currently active
            while (activeSabotage != null && sabotageResult == null) {
                delay(250)
            }
            if (sabotageResult != null) break

            val picked = allTypes.filter { it != lastType }.ifEmpty { allTypes }.random()
            lastType = picked

            // 2-second visual warning before chaos strikes
            nextSabotageWarningSec = 2
            delay(1000)
            if (sabotageResult != null) break
            if (activeSabotage == null) {
                nextSabotageWarningSec = 1
                delay(1000)
            }
            nextSabotageWarningSec = null
            if (sabotageResult != null) break

            // If user already triggered one manually during countdown, skip this auto turn
            if (activeSabotage == null) {
                sabotageEventSeq++
                val evId = sabotageEventSeq
                val ev = ActiveSabotageEvent(
                    id = evId,
                    type = picked,
                    startedAtMs = System.currentTimeMillis()
                )
                activeSabotage = ev
                if (picked == SabotageType.EARTHQUAKE) {
                    padServer?.sendRumbleToAll(durationMs = 450, strong = true)
                } else {
                    padServer?.sendRumbleToAll(durationMs = 150, strong = false)
                }

                val steps = 10
                val stepMs = (ev.durationMs / steps).coerceAtLeast(100L)
                for (i in 0 until steps) {
                    delay(stepMs)
                    if (sabotageResult != null || activeSabotage?.id != evId) break
                    if (picked == SabotageType.EARTHQUAKE && i % 3 == 2) {
                        padServer?.sendRumbleToAll(durationMs = 300, strong = true)
                    }
                }

                if (sabotageResult == null && activeSabotage?.id == evId) {
                    activeSabotage = null
                    sabotageMirrorBitmap = null
                    sabotagesSurvived++
                }
            }

            val restMs = Random.nextLong(6500L, 10000L)
            delay(restMs)
        }
    }

    // Manual "SABOTEAR YA" HUD Trigger
    LaunchedEffect(manualTriggerSabotage) {
        if (manualTriggerSabotage <= 0 || !isSabotageMode || sabotageResult != null || isEmulatorLoading) return@LaunchedEffect
        val curType = activeSabotage?.type
        val allTypes = SabotageType.entries
        val picked = allTypes.filter { it != curType }.ifEmpty { allTypes }.random()
        nextSabotageWarningSec = null
        sabotageEventSeq++
        val evId = sabotageEventSeq
        val ev = ActiveSabotageEvent(
            id = evId,
            type = picked,
            startedAtMs = System.currentTimeMillis()
        )
        activeSabotage = ev
        if (picked == SabotageType.EARTHQUAKE) {
            padServer?.sendRumbleToAll(durationMs = 450, strong = true)
        } else {
            padServer?.sendRumbleToAll(durationMs = 160, strong = false)
        }
        delay(ev.durationMs)
        if (sabotageResult == null && activeSabotage?.id == evId) {
            activeSabotage = null
            sabotageMirrorBitmap = null
            sabotagesSurvived++
        }
    }

    // Manual "META (L1/R1)" Completion Trigger
    LaunchedEffect(manualFinishSabotage) {
        if (manualFinishSabotage > 0 && isSabotageMode && sabotageResult == null) {
            completeSabotageChallenge(isVictory = true)
        }
    }

    // Dual-buffered PixelCopy Mirror (~28fps) ONLY when an active sabotage needs full-screen SurfaceView transforms
    // Matches exact retro.width / retro.height aspect ratio so the game viewport never shrinks!
    val activeNeedsMirror = isSabotageMode && sabotageResult == null && (activeSabotage?.type?.needsPixelMirror == true)
    LaunchedEffect(activeNeedsMirror, activeSabotage?.id, retroViewInstance) {
        if (!activeNeedsMirror) {
            sabotageMirrorBitmap = null
            return@LaunchedEffect
        }
        val retro = retroViewInstance ?: return@LaunchedEffect
        val mainHandler = Handler(Looper.getMainLooper())
        var curW = retro.width
        var curH = retro.height
        while ((curW <= 0 || curH <= 0) && sabotageResult == null && activeSabotage?.type?.needsPixelMirror == true) {
            delay(40)
            curW = retro.width
            curH = retro.height
        }
        if (curW <= 0 || curH <= 0) return@LaunchedEffect

        val downScale = minOf(1f, 1280f / curW.toFloat(), 720f / curH.toFloat())
        val capW = (curW * downScale).roundToInt().coerceAtLeast(2)
        val capH = (curH * downScale).roundToInt().coerceAtLeast(2)
        val bmpA = Bitmap.createBitmap(capW, capH, Bitmap.Config.ARGB_8888)
        val bmpB = Bitmap.createBitmap(capW, capH, Bitmap.Config.ARGB_8888)
        var useA = true
        try {
            while (sabotageResult == null && activeSabotage?.type?.needsPixelMirror == true) {
                val target = if (useA) bmpA else bmpB
                val copyOk = if (retro.isAttachedToWindow && retro.width > 0 && retro.height > 0 && retro.holder?.surface?.isValid == true) {
                    suspendCancellableCoroutine { cont ->
                        val handled = AtomicBoolean(false)
                        runCatching {
                            PixelCopy.request(
                                retro,
                                target,
                                { result ->
                                    if (handled.compareAndSet(false, true) && cont.isActive) {
                                        cont.resume(result == PixelCopy.SUCCESS)
                                    }
                                },
                                mainHandler
                            )
                        }.onFailure {
                            if (handled.compareAndSet(false, true) && cont.isActive) {
                                cont.resume(false)
                            }
                        }
                    }
                } else {
                    false
                }
                if (copyOk) {
                    sabotageMirrorBitmap = target.asImageBitmap()
                    useA = !useA
                }
                delay(34)
            }
        } finally {
            withContext(NonCancellable) {
                sabotageMirrorBitmap = null
                delay(80)
                runCatching { bmpA.recycle() }
                runCatching { bmpB.recycle() }
            }
        }
    }

    // Manual "PASAR TURNO" handoff
    LaunchedEffect(manualPassTrigger) {
        if (manualPassTrigger <= 0) return@LaunchedEffect
        val retro = retroViewInstance ?: return@LaunchedEffect
        val curMatch = OnlineTurnMatchManager.state.value
        if (!curMatch.isInMatch || !curMatch.isMyTurn || isEmulatorLoading) return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val bytes = runCatching { retro.serializeState() }.getOrNull() ?: return@withContext
            val snap = Smb3StateParser.parseSmb3Snapshot(bytes)
            val nextTurn = if (curMatch.mySlot == 0) 1 else 0
            OnlineTurnMatchManager.sendTurnHandoff(bytes, nextTurn, snap)
        }
    }

    // Active-turn SMB3 NES RAM polling ($0726 currentPlayer, $0727 world, $0736/$0737 lives)
    LaunchedEffect(isOnlineTurnMatch, isMyOnlineTurn, onlineMatchState.turnNumber, isEmulatorLoading, retroViewInstance, isApplyingHandoff) {
        if (!isOnlineTurnMatch || !isMyOnlineTurn || isEmulatorLoading || isApplyingHandoff) return@LaunchedEffect
        val retro = retroViewInstance ?: return@LaunchedEffect
        delay(650)
        var consecutiveSwitchPolls = 0
        while (true) {
            val cur = OnlineTurnMatchManager.state.value
            if (!cur.isInMatch || !cur.isMyTurn) break

            val bytes = withContext(Dispatchers.Default) {
                runCatching { retro.serializeState() }.getOrNull()
            }
            if (bytes != null && bytes.isNotEmpty()) {
                val snap = Smb3StateParser.parseSmb3Snapshot(bytes)
                if (snap != null) {
                    OnlineTurnMatchManager.publishHud(snap)
                    if (!hasEnteredSmb3Gameplay && (snap.marioLives > 0 || snap.luigiLives > 0 || snap.world > 1 || snap.currentPlayer == 1)) {
                        hasEnteredSmb3Gameplay = true
                    }
                    if (hasEnteredSmb3Gameplay && snap.currentPlayer != cur.mySlot) {
                        consecutiveSwitchPolls++
                        if (consecutiveSwitchPolls >= 2) {
                            OnlineTurnMatchManager.sendTurnHandoff(bytes, snap.currentPlayer, snap)
                            break
                        }
                    } else {
                        consecutiveSwitchPolls = 0
                    }
                }
            }
            delay(480)
        }
    }

    // Active-turn PixelCopy TV screen broadcast (~10 fps 320x240 JPEG) to waiting spectator TV
    LaunchedEffect(isOnlineTurnMatch, isMyOnlineTurn, onlineMatchState.peerConnected, isEmulatorLoading, retroViewInstance, isApplyingHandoff) {
        if (!isOnlineTurnMatch || !isMyOnlineTurn || !onlineMatchState.peerConnected || isEmulatorLoading || isApplyingHandoff) {
            return@LaunchedEffect
        }
        val retro = retroViewInstance ?: return@LaunchedEffect
        val mainHandler = Handler(Looper.getMainLooper())
        val captureBmp = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        val outStream = ByteArrayOutputStream(16_384)
        try {
            while (true) {
                val cur = OnlineTurnMatchManager.state.value
                if (!cur.isInMatch || !cur.isMyTurn || !cur.peerConnected) break

                val copyOk = if (retro.isAttachedToWindow && retro.width > 0 && retro.height > 0 && retro.holder?.surface?.isValid == true) {
                    suspendCancellableCoroutine { cont ->
                        val handled = AtomicBoolean(false)
                        runCatching {
                            PixelCopy.request(
                                retro,
                                captureBmp,
                                { result ->
                                    if (handled.compareAndSet(false, true) && cont.isActive) {
                                        cont.resume(result == PixelCopy.SUCCESS)
                                    }
                                },
                                mainHandler
                            )
                        }.onFailure {
                            if (handled.compareAndSet(false, true) && cont.isActive) {
                                cont.resume(false)
                            }
                        }
                    }
                } else {
                    false
                }

                if (copyOk) {
                    val b64 = withContext(Dispatchers.Default) {
                        outStream.reset()
                        captureBmp.compress(Bitmap.CompressFormat.JPEG, 42, outStream)
                        Base64.encodeToString(outStream.toByteArray(), Base64.NO_WRAP)
                    }
                    OnlineTurnMatchManager.pushActiveTvFrame(b64)
                }
                delay(100)
            }
        } finally {
            runCatching { captureBmp.recycle() }
        }
    }

    // Speedrunner direct-to-level logic: auto restore saved state or enter 1-1 immediately
    LaunchedEffect(isSpeedrunMode, isRomReady, isCoreReady, isEmulatorLoading) {
        if (isSpeedrunMode && isRomReady && isCoreReady && !isEmulatorLoading) {
            val retro = retroViewInstance ?: return@LaunchedEffect
            delay(400)
            val restored = SpeedrunManager.loadStateIntoRetroView(context, retro)
            if (!restored) {
                // Auto enter World 1-1 by pressing START so Mario enters directly without waiting
                delay(800)
                sendNativeInput(KeyEvent.KEYCODE_BUTTON_START, true)
                delay(120)
                sendNativeInput(KeyEvent.KEYCODE_BUTTON_START, false)
            }
        }
    }

    fun handleKeyEvent(nativeEvent: KeyEvent): Boolean {
        val isDown = nativeEvent.action == KeyEvent.ACTION_DOWN
        val keyCode = nativeEvent.keyCode

        // Back button navigation handled separately
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (isDown) onExitEmulator()
            return true
        }

        // Let Sabotage Result Overlay handle D-pad / A / Enter navigation cleanly
        if (isSabotageMode && sabotageResult != null) {
            return false
        }

        // L1 / R1 shortcut finishes the Sabotage level challenge immediately
        if (isSabotageMode && isDown && nativeEvent.repeatCount == 0 &&
            (keyCode == KeyEvent.KEYCODE_BUTTON_R1 || keyCode == KeyEvent.KEYCODE_BUTTON_L1)
        ) {
            manualFinishSabotage++
            return true
        }

        val curMatch = OnlineTurnMatchManager.state.value
        if (curMatch.isInMatch && !curMatch.isMyTurn && isDown) {
            return true
        }

        if (SUPPORTED_GAMEPAD_KEYS.contains(keyCode)) {
            sendNativeInput(keyCode, isDown)
            return true
        }

        val retroView = retroViewInstance ?: return false
        return if (isDown) retroView.onKeyDown(keyCode, nativeEvent) else retroView.onKeyUp(keyCode, nativeEvent)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                handleKeyEvent(event.nativeKeyEvent)
            }
            .testTag("native_retro_emulator_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // =================================================================
            // Top Retro Arcade OSD Bar (Visible in standard play mode)
            // =================================================================
            if (!isSpeedrunMode && !isSabotageMode) {
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelDark)
                    .border(width = 2.dp, color = RetroYellow, shape = RectangleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Game Title & Native Core Info
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "▶ ${gameInfo.title.uppercase()}",
                        style = TextStyle(
                            fontFamily = PressStart2PFontFamily,
                            fontSize = 11.sp,
                            color = RetroYellow
                        )
                    )
                    Box(
                        modifier = Modifier
                            .background(RetroGreen.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp))
                            .border(1.dp, RetroGreen, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "⚡ NATIVO C++: ${coreName.uppercase()}",
                            style = TextStyle(
                                fontFamily = PressStart2PFontFamily,
                                fontSize = 7.sp,
                                color = RetroGreen
                            )
                        )
                    }
                }

                // Action Buttons: MANDOS QR, CONTROLES, REINICIAR, SALIR
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Mobile QR Gamepad Dialog button
                    Box(
                        modifier = Modifier
                            .background(RetroGreen.copy(alpha = 0.25f))
                            .border(1.dp, RetroGreen, RoundedCornerShape(4.dp))
                            .clickable { onOpenConnectPads() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("btn_osd_connect_pads")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsEsports,
                                contentDescription = "Conectar Mandos Móviles",
                                tint = RetroGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "📱 MANDOS",
                                style = TextStyle(
                                    fontFamily = PressStart2PFontFamily,
                                    fontSize = 8.sp,
                                    color = RetroGreen
                                )
                            )
                        }
                    }

                    // Toggle touch controls overlay (hidden on TV)
                    if (!isTvDevice) {
                        Box(
                            modifier = Modifier
                                .background(if (showTouchControls) RetroBlue.copy(alpha = 0.25f) else BgDark)
                                .border(1.dp, if (showTouchControls) RetroBlue else LineBorder, RoundedCornerShape(4.dp))
                                .clickable { showTouchControls = !showTouchControls }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("btn_toggle_touch_controls")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SportsEsports,
                                    contentDescription = "Controles Táctiles",
                                    tint = if (showTouchControls) RetroBlue else TextDim,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (showTouchControls) "MANDO ON" else "MANDO OFF",
                                    style = TextStyle(
                                        fontFamily = PressStart2PFontFamily,
                                        fontSize = 8.sp,
                                        color = if (showTouchControls) RetroBlue else TextDim
                                    )
                                )
                            }
                        }
                    }

                    // Reset Core button
                    Box(
                        modifier = Modifier
                            .background(BgDark)
                            .border(1.dp, LineBorder, RoundedCornerShape(4.dp))
                            .clickable {
                                retroViewInstance?.reset()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("btn_reset_native_core")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reiniciar",
                                tint = RetroYellow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "REINICIAR",
                                style = TextStyle(
                                    fontFamily = PressStart2PFontFamily,
                                    fontSize = 8.sp,
                                    color = RetroYellow
                                )
                            )
                        }
                    }

                    // Exit Emulator button
                    Box(
                        modifier = Modifier
                            .background(RetroRed.copy(alpha = 0.2f))
                            .border(1.dp, RetroRed, RoundedCornerShape(4.dp))
                            .clickable { onExitEmulator() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("btn_exit_native_emulator")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Salir",
                                tint = RetroRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "SALIR",
                                style = TextStyle(
                                    fontFamily = PressStart2PFontFamily,
                                    fontSize = 8.sp,
                                    color = RetroRed
                                )
                            )
                        }
                    }
                }
            }
            }

            // =================================================================
            // Native C++ Libretro OpenGL Screen (GLRetroView)
            // =================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (isRomReady && isCoreReady && corePath != null) {
                    androidx.compose.runtime.key(corePath, currentRomFile.absolutePath, retryCount) {
                    AndroidView(
                        factory = { ctx ->
                            val systemDir = File(ctx.filesDir, "system").apply { if (!exists()) mkdirs() }
                            val savesDir = File(ctx.filesDir, "saves").apply { if (!exists()) mkdirs() }

                            val viewData = GLRetroViewData(ctx).apply {
                                coreFilePath = corePath
                                gameFilePath = currentRomFile.absolutePath
                                systemDirectory = systemDir.absolutePath
                                savesDirectory = savesDir.absolutePath
                                shader = ShaderConfig.Sharp
                                // Disable aggressive Oboe LowLatency AAudio mode to prevent AudioTrack
                                // crashes and buffer underruns on Android emulators and TV boxes.
                                preferLowLatencyAudio = false
                                when {
                                    coreName == "pcsx_rearmed" -> {
                                        variables = arrayOf(
                                            com.swordfish.libretrodroid.Variable("pcsx_rearmed_vibration", "enabled", "")
                                        )
                                    }
                                    coreName == "ppsspp" -> {
                                        variables = arrayOf(
                                            com.swordfish.libretrodroid.Variable("ppsspp_backend", "OpenGL", ""),
                                            com.swordfish.libretrodroid.Variable("ppsspp_cpu_core", "JIT", ""),
                                            com.swordfish.libretrodroid.Variable("ppsspp_fast_memory", "enabled", ""),
                                            com.swordfish.libretrodroid.Variable("ppsspp_threaded_rendering", "disabled", ""),
                                            com.swordfish.libretrodroid.Variable("ppsspp_auto_frameskip", "disabled", "")
                                        )
                                    }
                                    coreName == "flycast" -> {
                                        variables = arrayOf(
                                            com.swordfish.libretrodroid.Variable("reicast_threaded_rendering", "disabled", ""),
                                            com.swordfish.libretrodroid.Variable("reicast_hle_bios", "enabled", ""),
                                            com.swordfish.libretrodroid.Variable("reicast_digital_triggers", "enabled", "")
                                        )
                                    }
                                    coreName.startsWith("mupen64plus") -> {
                                        variables = arrayOf(
                                            com.swordfish.libretrodroid.Variable("mupen64plus-cpucore", "dynamic_recompiler", ""),
                                            com.swordfish.libretrodroid.Variable("mupen64plus-rdp-plugin", "gliden64", ""),
                                            com.swordfish.libretrodroid.Variable("mupen64plus-rsp-plugin", "hle", ""),
                                            com.swordfish.libretrodroid.Variable("mupen64plus-ThreadedRenderer", "False", ""),
                                            com.swordfish.libretrodroid.Variable("mupen64plus-43screensize", "640x480", ""),
                                            com.swordfish.libretrodroid.Variable("mupen64plus-pak1", "memory", "")
                                        )
                                    }
                                }
                            }

                            retroHolder.destroyed = AtomicBoolean(false)
                            lateinit var registry: LifecycleRegistry
                            val scopedOwner = object : LifecycleOwner {
                                override val lifecycle: Lifecycle
                                    get() = registry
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
                                isFocusable = true
                                isFocusableInTouchMode = true
                                onCreate(scopedOwner)
                                retroViewInstance = this
                                com.example.MainActivity.activeRetroView = this

                                // Sync scoped lifecycle state to parent Activity lifecycle
                                val parentState = lifecycleOwner.lifecycle.currentState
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
                                            Lifecycle.Event.ON_STOP -> {
                                                try {
                                                    registry.handleLifecycleEvent(event)
                                                } catch (_: Exception) {}
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                                retroHolder.parentObserver = forwarder
                                lifecycleOwner.lifecycle.addObserver(forwarder)

                                // Listen to render events to dismiss loading indicator and configure PS1 DualShock
                                var dualShockConfigured = false
                                coroutineScope.launch {
                                    getGLRetroEvents()
                                        .catch { e -> Log.w(TAG, "Event flow exception", e) }
                                        .collect {
                                            isEmulatorLoading = false
                                            if (coreName == "pcsx_rearmed" && !dualShockConfigured) {
                                                dualShockConfigured = true
                                                try {
                                                    val controllers = getControllers()
                                                    controllers.forEachIndexed { port, portControllers ->
                                                        if (port < 4 && portControllers.isNotEmpty()) {
                                                            val dualShock = portControllers.firstOrNull {
                                                                it.description?.contains("dualshock", ignoreCase = true) == true
                                                            } ?: portControllers.firstOrNull {
                                                                it.description?.contains("analog", ignoreCase = true) == true
                                                            }
                                                            if (dualShock != null) {
                                                                setControllerType(port, dualShock.id)
                                                                Log.d(TAG, "PS1 port $port configured to ${dualShock.description} (id=${dualShock.id})")
                                                            }
                                                        }
                                                    }
                                                } catch (e: Exception) {
                                                    Log.w(TAG, "Failed configuring PS1 DualShock controller type", e)
                                                }
                                            }
                                        }
                                }

                                // Listen to core rumble events (death, impacts, explosions) and send to mobile gamepad
                                coroutineScope.launch {
                                    getRumbleEvents()
                                        .catch { e -> Log.w(TAG, "Rumble flow exception", e) }
                                        .collect { rEvent: com.swordfish.libretrodroid.RumbleEvent ->
                                            val peak = maxOf(rEvent.strengthStrong, rEvent.strengthWeak)
                                            if (peak < 0.05f) {
                                                com.example.MainActivity.padServerInstance?.sendRumble(
                                                    player = rEvent.port,
                                                    durationMs = 0,
                                                    strong = false
                                                )
                                            } else {
                                                val isStrong = rEvent.strengthStrong > 0.35f
                                                val ms = (70 + (peak.coerceIn(0f, 1f) * 280f)).toInt()
                                                com.example.MainActivity.padServerInstance?.sendRumble(
                                                    player = rEvent.port,
                                                    durationMs = ms,
                                                    strong = isStrong
                                                )
                                            }
                                        }
                                }

                                // Listen for errors and auto-fallback for N64 / Arcade if another core is available
                                coroutineScope.launch {
                                    getGLRetroErrors()
                                        .catch { e -> Log.e(TAG, "Error flow exception", e) }
                                        .collect { errCode ->
                                            Log.e(TAG, "Libretro core error ($coreName): $errCode (${currentRomFile.name}, ${currentRomFile.length()} bytes)")
                                            val fallback = CoreManager.getFallbackCoreName(gameInfo.system, coreName)
                                            if (fallback != null) {
                                                Log.w(TAG, "Falling back from $coreName to $fallback after error #$errCode")
                                                cleanupRetroView(this@apply)
                                                isEmulatorLoading = true
                                                activeCoreName = fallback
                                            } else {
                                                coreError = "Error nativo Libretro #$errCode ($coreName) al cargar ${currentRomFile.name} (${currentRomFile.length() / 1024} KB)"
                                                isEmulatorLoading = false
                                            }
                                        }
                                }

                                // Auto dismiss loading after 1.5s fallback
                                coroutineScope.launch {
                                    delay(1500)
                                    isEmulatorLoading = false
                                }
                            }
                        },
                        onRelease = { view ->
                            cleanupRetroView(view)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    }
                }

                // Error overlay if ROM or Core failed
                if (downloadError != null || coreError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.95f))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "⚠ ERROR AL INICIAR",
                                style = TextStyle(
                                    fontFamily = PressStart2PFontFamily,
                                    fontSize = 13.sp,
                                    color = RetroRed
                                )
                            )
                            Text(
                                text = downloadError ?: coreError ?: "Error desconocido",
                                style = TextStyle(
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 14.sp,
                                    color = RetroWhite,
                                    textAlign = TextAlign.Center
                                )
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .border(1.dp, RetroYellow, RoundedCornerShape(4.dp))
                                        .background(PanelDark)
                                        .clickable {
                                            RomManager.deleteRom(context, gameInfo)
                                            downloadError = null
                                            coreError = null
                                            activeCoreName = CoreManager.getCoreNameForSystem(gameInfo.system, context)
                                            isRomReady = false
                                            isCoreReady = false
                                            isEmulatorLoading = true
                                            retryCount++
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("btn_repair_rom")
                                ) {
                                    Text(
                                        text = "REPARAR ROM ↺",
                                        style = TextStyle(
                                            fontFamily = PressStart2PFontFamily,
                                            fontSize = 9.sp,
                                            color = RetroYellow
                                        )
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .border(1.dp, RetroRed, RoundedCornerShape(4.dp))
                                        .clickable { onExitEmulator() }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("btn_return_from_error")
                                ) {
                                    Text(
                                        text = "VOLVER ✕",
                                        style = TextStyle(
                                            fontFamily = PressStart2PFontFamily,
                                            fontSize = 9.sp,
                                            color = RetroRed
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Loading overlay while downloading ROM or initializing native Libretro core
                if ((!isRomReady && downloadError == null) || (isEmulatorLoading && coreError == null && downloadError == null)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(color = RetroYellow)
                            Text(
                                text = if (!isRomReady) "DESCARGANDO ROM REAL..." else if (!isCoreReady) "PREPARANDO MOTOR NATIVO..." else "INICIANDO MOTOR NATIVO C++...",
                                style = TextStyle(
                                    fontFamily = PressStart2PFontFamily,
                                    fontSize = 11.sp,
                                    color = RetroYellow
                                )
                            )
                            Text(
                                text = if (!isRomReady)
                                    "Descargando ${gameInfo.romFileName} (${downloadProgress.toInt()}%)"
                                else
                                    "Cargando ${gameInfo.romFileName} en ${coreName.uppercase()}",
                                style = TextStyle(
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 13.sp,
                                    color = TextDim
                                )
                            )
                        }
                    }
                }

                // =============================================================
                // On-Screen Touch Gamepad Overlay (Hidden on TV)
                // =============================================================
                if (!isTvDevice && showTouchControls && !isEmulatorLoading && isRomReady && isCoreReady) {
                    val isMultiButton = coreName != "fceumm" && coreName != "mednafen_ngp"
                    val isN64 = coreName.startsWith("mupen64plus") || coreName == "parallel_n64"
                    val hasAnalogDpad = isN64 || coreName == "ppsspp" || coreName == "flycast"
                    val hasTriggers = coreName == "pcsx_rearmed" || coreName == "flycast"
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        if (isMultiButton) {
                            Row(
                                modifier = Modifier.align(Alignment.TopStart),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PillButton(
                                    label = "L",
                                    onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_L1, true) },
                                    onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_L1, false) }
                                )
                                if (hasTriggers) {
                                    PillButton(
                                        label = "L2",
                                        onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_L2, true) },
                                        onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_L2, false) }
                                    )
                                }
                                if (isN64) {
                                    PillButton(
                                        label = "Z",
                                        onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_L2, true) },
                                        onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_L2, false) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.align(Alignment.TopEnd),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hasTriggers) {
                                    PillButton(
                                        label = "R2",
                                        onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_R2, true) },
                                        onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_R2, false) }
                                    )
                                }
                                PillButton(
                                    label = "R",
                                    onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_R1, true) },
                                    onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_R1, false) }
                                )
                            }
                        }

                        // Left: Virtual D-Pad
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .size(150.dp)
                        ) {
                            // UP
                            TouchButton(
                                text = "▲",
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .size(46.dp),
                                onDown = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_UP, true)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 0f, -1f, activeOnlinePort)
                                },
                                onUp = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_UP, false)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, activeOnlinePort)
                                }
                            )
                            // DOWN
                            TouchButton(
                                text = "▼",
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .size(46.dp),
                                onDown = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_DOWN, true)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 0f, 1f, activeOnlinePort)
                                },
                                onUp = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_DOWN, false)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, activeOnlinePort)
                                }
                            )
                            // LEFT
                            TouchButton(
                                text = "◀",
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .size(46.dp),
                                onDown = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_LEFT, true)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, -1f, 0f, activeOnlinePort)
                                },
                                onUp = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_LEFT, false)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, activeOnlinePort)
                                }
                            )
                            // RIGHT
                            TouchButton(
                                text = "▶",
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(46.dp),
                                onDown = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_RIGHT, true)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 1f, 0f, activeOnlinePort)
                                },
                                onUp = {
                                    sendNativeInput(KeyEvent.KEYCODE_DPAD_RIGHT, false)
                                    if (hasAnalogDpad) retroViewInstance?.sendMotionEvent(com.swordfish.libretrodroid.LibretroDroid.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f, activeOnlinePort)
                                }
                            )
                        }

                        // Center: SELECT & START
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            PillButton(
                                label = if (coreName == "fbneo" || coreName == "mame2003_plus") "COIN" else "SELECT",
                                onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_SELECT, true) },
                                onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_SELECT, false) }
                            )
                            PillButton(
                                label = "START",
                                onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_START, true) },
                                onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_START, false) }
                            )
                        }

                        // Right: Action Buttons (A, B, X, Y)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(150.dp)
                        ) {
                            // A button (East)
                            TouchButton(
                                text = "A",
                                color = RetroRed,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(48.dp),
                                onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_A, true) },
                                onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_A, false) }
                            )

                            // B button (South)
                            TouchButton(
                                text = "B",
                                color = RetroYellow,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .size(48.dp),
                                onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_B, true) },
                                onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_B, false) }
                            )

                            // X button (North) - For SNES / PS1 / Arcade / N64
                            if (isMultiButton) {
                                TouchButton(
                                    text = "X",
                                    color = RetroBlue,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .size(48.dp),
                                    onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_X, true) },
                                    onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_X, false) }
                                )
                            }

                            // Y button (West) - For SNES / PS1 / Arcade / N64
                            if (isMultiButton) {
                                TouchButton(
                                    text = "Y",
                                    color = RetroGreen,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .size(48.dp),
                                    onDown = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_Y, true) },
                                    onUp = { sendNativeInput(KeyEvent.KEYCODE_BUTTON_Y, false) }
                                )
                            }
                        }
                    }
                }

                // =============================================================
                // Two-House Online Spectator Video Layer & Turn Status Strip
                // =============================================================
                if (isOnlineTurnMatch && !isMyOnlineTurn) {
                    val specFrame = onlineMatchState.spectatorFrame
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .testTag("online_spectator_viewport")
                    ) {
                        if (specFrame != null) {
                            Image(
                                bitmap = specFrame,
                                contentDescription = "Retransmisión de partida en directo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xD90B101B))
                                    .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 24.dp, vertical = 18.dp)
                            ) {
                                CircularProgressIndicator(color = Color(0xFF38BDF8))
                                Text(
                                    text = "VIENDO EN DIRECTO A ${if (onlineMatchState.activeTurn == 0) "MARIO (CASA 1)" else "LUIGI (CASA 2)"}",
                                    style = TextStyle(
                                        fontFamily = PressStart2PFontFamily,
                                        fontSize = 11.sp,
                                        color = RetroWhite
                                    )
                                )
                                Text(
                                    text = "Tu consola recibirá el Save State exacto en cuanto cambie el turno.",
                                    style = TextStyle(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = TextDim
                                    )
                                )
                            }
                        }
                    }
                }

                if (isOnlineTurnMatch) {
                    val activeCharName = if (onlineMatchState.activeTurn == 0) "MARIO" else "LUIGI"
                    val myTurnBg = if (isMyOnlineTurn) Color(0xE614532D) else Color(0xE61E293B)
                    val myTurnBorder = if (isMyOnlineTurn) Color(0xFF4ADE80) else Color(0xFF38BDF8)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(myTurnBg)
                            .border(1.5.dp, myTurnBorder, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("online_turn_hud_bar")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (onlineMatchState.peerConnected) Color(0xFF4ADE80) else Color(0xFFFACC15))
                        )
                        Text(
                            text = if (isMyOnlineTurn) "TU TURNO ($activeCharName)" else "VIENDO A $activeCharName",
                            style = TextStyle(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        )
                        Text(
                            text = "· SALA ${onlineMatchState.matchCode}",
                            style = TextStyle(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFCBD5E1)
                            )
                        )
                        Text(
                            text = "· M${onlineMatchState.world} · M:${onlineMatchState.marioLives}♥ L:${onlineMatchState.luigiLives}♥",
                            style = TextStyle(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFFFACC15)
                            )
                        )
                        if (isMyOnlineTurn) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                    .clickable { manualPassTrigger++ }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                                    .testTag("btn_pass_online_turn")
                            ) {
                                Text(
                                    text = "PASAR TURNO",
                                    style = TextStyle(
                                        fontFamily = NunitoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        color = Color.White
                                    )
                                )
                            }
                        }
                    }
                }

                // =============================================================
                // Lateral Circular Live Camera Bubbles (Does not obscure gameplay)
                // =============================================================
                val mergedCameraFrames: Map<Int, ImageBitmap> = if (isOnlineTurnMatch) {
                    buildMap {
                        cameraFrames[1]?.let { localCam ->
                            val myCamSlot = if (onlineMatchState.role == MatchRole.HOST_MARIO) 1 else 2
                            put(myCamSlot, localCam)
                        }
                        onlineMatchState.remoteCameraFrames.forEach { (slot, bmp) ->
                            put(slot, bmp)
                        }
                    }
                } else {
                    cameraFrames
                }
                val mergedMemes: Map<Int, Pair<String, Long>> = if (isOnlineTurnMatch) {
                    onlineMatchState.activeMemes.mapValues { it.value.memeId to it.value.timestampMs }
                } else {
                    localMemes.mapValues { it.value.memeId to it.value.timestampMs }
                }
                val showCameraLayer = if (isOnlineTurnMatch) {
                    (cameraEnabled || mergedCameraFrames.isNotEmpty() || mergedMemes.isNotEmpty())
                } else {
                    (cameraEnabled || mergedMemes.isNotEmpty()) && isRomReady && isCoreReady && !isEmulatorLoading
                }

                if (showCameraLayer) {
                    val activeCameraPlayers = (mergedCameraFrames.keys + mergedMemes.keys).distinct().sorted()
                    if (activeCameraPlayers.isNotEmpty()) {
                        val rightPlayers = activeCameraPlayers.take(2)
                        val leftPlayers = activeCameraPlayers.drop(2).take(2)

                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 16.dp)
                                .testTag("live_camera_overlay_right")
                        ) {
                            rightPlayers.forEach { playerNum ->
                                val frameBmp = mergedCameraFrames[playerNum]
                                val memePair = mergedMemes[playerNum]
                                LivePlayerCameraBubble(
                                    playerNum = playerNum,
                                    bitmap = frameBmp,
                                    bubbleSizeDp = if (activeCameraPlayers.size == 1) 112 else 88,
                                    labelOverride = if (isOnlineTurnMatch) {
                                        if (playerNum == 1) "MARIO · C1" else "LUIGI · C2"
                                    } else null,
                                    activeMemeId = memePair?.first,
                                    activeMemeTimestamp = memePair?.second ?: 0L,
                                    memeOnLeft = true
                                )
                            }
                        }

                        if (leftPlayers.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = Alignment.Start,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 16.dp)
                                    .testTag("live_camera_overlay_left")
                            ) {
                                leftPlayers.forEach { playerNum ->
                                    val frameBmp = mergedCameraFrames[playerNum]
                                    val memePair = mergedMemes[playerNum]
                                    LivePlayerCameraBubble(
                                        playerNum = playerNum,
                                        bitmap = frameBmp,
                                        bubbleSizeDp = 88,
                                        labelOverride = if (isOnlineTurnMatch) {
                                            if (playerNum == 1) "MARIO · C1" else "LUIGI · C2"
                                        } else null,
                                        activeMemeId = memePair?.first,
                                        activeMemeTimestamp = memePair?.second ?: 0L,
                                        memeOnLeft = false
                                    )
                                }
                            }
                        }
                    } else if (cameraEnabled && connectedPlayers.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(Color(0xBB0B101B))
                                .border(1.dp, Color(0x663FE06A), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("live_camera_waiting_pill")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = "Esperando cámara",
                                tint = RetroYellow,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "CAM P${connectedPlayers.min()} EN ESPERA",
                                style = TextStyle(
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    color = RetroWhite
                                )
                            )
                        }
                    }
                }
            }
        }

        // Speedrunner Overlay HUD (matches user screenshot & specs)
        if (isSpeedrunMode) {
            SpeedrunOverlay(
                initialAttempt = remember { SpeedrunManager.getAttempts(context) },
                hasSavedState = remember { SpeedrunManager.hasSavedState(context) },
                onSaveCurrentState = {
                    val retro = retroViewInstance
                    if (retro != null) {
                        SpeedrunManager.saveStateFromRetroView(context, retro)
                    } else false
                },
                onRestartRun = {
                    coroutineScope.launch {
                        val retro = retroViewInstance ?: return@launch
                        val restored = SpeedrunManager.loadStateIntoRetroView(context, retro)
                        if (!restored) {
                            retro.reset()
                            delay(500)
                            sendNativeInput(KeyEvent.KEYCODE_BUTTON_START, true)
                            delay(100)
                            sendNativeInput(KeyEvent.KEYCODE_BUTTON_START, false)
                        }
                    }
                },
                onAbandon = {
                    onExitEmulator()
                }
            )
        }

        // Sabotage Challenge Mode Overlay ("Modo Sabotajes")
        if (isSabotageMode && !isEmulatorLoading && isRomReady && isCoreReady && downloadError == null && coreError == null) {
            SabotageOverlay(
                activeSabotage = activeSabotage,
                mirrorBitmap = sabotageMirrorBitmap,
                nextWarningSeconds = nextSabotageWarningSec,
                elapsedMs = sabotageElapsedMs,
                sabotagesSurvived = sabotagesSurvived,
                lives = sabotageLives,
                maxLives = sabotageMaxLives,
                world = sabotageWorld,
                gameScoreGained = sabotageGameScoreDelta,
                finalResult = sabotageResult,
                canConfigureStartPoint = isSabotageAdmin,
                hasSavedStartPoint = hasSabotageStartPoint,
                startPointToast = sabotageStartToast,
                onSaveStartPoint = {
                    val retro = retroViewInstance
                    if (retro == null || isRestoringSabotageStart) {
                        sabotageStartToast = "Esperando carga del juego..."
                    } else {
                        coroutineScope.launch {
                            val ok = SabotageStartManager.saveStartStateFromRetroView(context, gameInfo, retro)
                            if (ok) {
                                hasSabotageStartPoint = true
                                sabotageStartToast = "✓ ¡MOMENTO DE INICIO GUARDADO!\nTodos los usuarios empezarán desde aquí."
                            } else {
                                sabotageStartToast = "No se pudo guardar el estado actual."
                            }
                        }
                    }
                },
                onTriggerManualSabotage = { manualTriggerSabotage++ },
                onRetryRun = {
                    coroutineScope.launch {
                        if (!SabotageStartManager.hasSavedStartState(context, gameInfo)) {
                            retroViewInstance?.reset()
                        }
                        sabotageRunId++
                        runCatching { focusRequester.requestFocus() }
                    }
                },
                onExitToChallenges = {
                    onExitEmulator()
                }
            )
        }
    }
}

@Composable
private fun TouchButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = RetroWhite,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            .border(1.5.dp, color.copy(alpha = 0.85f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onDown()
                        tryAwaitRelease()
                        onUp()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = PressStart2PFontFamily,
                fontSize = 12.sp,
                color = color
            )
        )
    }
}

@Composable
private fun PillButton(
    label: String,
    modifier: Modifier = Modifier,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .border(1.5.dp, TextDim, RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onDown()
                        tryAwaitRelease()
                        onUp()
                    }
                )
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = PressStart2PFontFamily,
                fontSize = 8.sp,
                color = RetroWhite
            )
        )
    }
}

@Composable
private fun LivePlayerCameraBubble(
    playerNum: Int,
    bitmap: ImageBitmap?,
    bubbleSizeDp: Int = 108,
    labelOverride: String? = null,
    activeMemeId: String? = null,
    activeMemeTimestamp: Long = 0L,
    memeOnLeft: Boolean = true
) {
    val ringColors = when (playerNum) {
        1 -> listOf(Color(0xFF22D3EE), Color(0xFF2563EB))
        2 -> listOf(Color(0xFFFB7185), Color(0xFFEF4444))
        3 -> listOf(Color(0xFF4ADE80), Color(0xFF16A34A))
        else -> listOf(Color(0xFFFACC15), Color(0xFFEA580C))
    }

    val avatarComposable: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(bubbleSizeDp.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(ringColors))
                    .padding(3.5.dp)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Cámara en directo P$playerNum",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF0B0F1A))
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF111827))
                    ) {
                        Text(
                            text = if (labelOverride?.startsWith("LUIGI") == true) "L"
                            else if (labelOverride?.startsWith("MARIO") == true) "M"
                            else "P$playerNum",
                            style = TextStyle(
                                fontFamily = PressStart2PFontFamily,
                                fontSize = (bubbleSizeDp / 4).sp,
                                color = ringColors.first()
                            )
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xE60B101B))
                    .border(1.5.dp, ringColors.first(), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                )
                Text(
                    text = labelOverride ?: "P$playerNum",
                    style = TextStyle(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                )
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (activeMemeId != null && memeOnLeft) {
            GifMemeAssetCard(
                memeFileName = "${activeMemeId}.gif",
                restartKey = activeMemeTimestamp,
                borderColor = ringColors.first(),
                sizeDp = bubbleSizeDp + 10
            )
        }
        avatarComposable()
        if (activeMemeId != null && !memeOnLeft) {
            GifMemeAssetCard(
                memeFileName = "${activeMemeId}.gif",
                restartKey = activeMemeTimestamp,
                borderColor = ringColors.first(),
                sizeDp = bubbleSizeDp + 10
            )
        }
    }
}

@Composable
private fun GifMemeAssetCard(
    memeFileName: String,
    restartKey: Long,
    borderColor: Color,
    sizeDp: Int
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .shadow(12.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0B0F1A))
            .border(2.5.dp, borderColor, RoundedCornerShape(16.dp))
            .testTag("rival_meme_gif_card")
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                },
                update = { view ->
                    val tagKey = "$memeFileName#$restartKey"
                    if (view.tag != tagKey) {
                        view.tag = tagKey
                        runCatching {
                            val src = ImageDecoder.createSource(view.context.assets, "memes/$memeFileName")
                            val drawable = ImageDecoder.decodeDrawable(src)
                            view.setImageDrawable(drawable)
                            (drawable as? AnimatedImageDrawable)?.start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                factory = { ctx -> LegacyGifView(ctx) },
                update = { view -> view.setAssetGif("memes/$memeFileName", restartKey) },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Suppress("DEPRECATION")
private class LegacyGifView(context: Context) : View(context) {
    private var movie: Movie? = null
    private var startMs: Long = 0L
    private var loadedKey: String = ""

    fun setAssetGif(assetPath: String, restartKey: Long) {
        val nextKey = "$assetPath#$restartKey"
        if (loadedKey == nextKey) return
        loadedKey = nextKey
        movie = runCatching {
            context.assets.open(assetPath).use { Movie.decodeStream(it) }
        }.getOrNull()
        startMs = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val m = movie ?: return
        val dur = m.duration().let { if (it <= 0) 1000 else it }
        val relTime = ((SystemClock.uptimeMillis() - startMs) % dur).toInt()
        m.setTime(relTime)
        val mw = m.width().coerceAtLeast(1).toFloat()
        val mh = m.height().coerceAtLeast(1).toFloat()
        val scale = maxOf(width.toFloat() / mw, height.toFloat() / mh)
        val dx = (width - mw * scale) / 2f
        val dy = (height - mh * scale) / 2f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        m.draw(canvas, 0f, 0f)
        canvas.restore()
        postInvalidateOnAnimation()
    }
}
