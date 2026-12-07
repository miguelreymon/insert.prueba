package com.example.companion

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjection
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.ActivityCompat
import com.example.MainActivity
import com.example.data.CoreManager
import com.example.data.InputBridge
import com.example.data.RomManager
import com.example.data.SupabaseGamesRepository
import com.example.data.SupabaseRealtimeRelay
import com.example.model.GameInfo
import com.example.streaming.StreamLinkState
import com.example.streaming.TvStreamForegroundService
import com.example.streaming.WebRtcTvStreamer
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

enum class CompanionPhase {
    STANDBY,
    LOADING_ROM,
    BOOTING,
    STREAMING,
    ERROR
}

data class CompanionUiState(
    val roomCode: String = "",
    val clientId: String = "",
    val isSocketConnected: Boolean = false,
    val assignedPlayer: Int = 1,
    val phase: CompanionPhase = CompanionPhase.STANDBY,
    val activeLaunchId: String = "",
    val activeGame: GameInfo? = null,
    val romFile: File? = null,
    val corePath: String? = null,
    val downloadProgress: Float = 0f,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val streamLinkState: StreamLinkState = StreamLinkState.IDLE,
    val isAudioStreaming: Boolean = false,
    val needsAudioPermissionPrompt: Boolean = false
)

/**
 * Coordinates PIN 77777 Web TV Companion & PS1 Native Host mode:
 * - Connects to Supabase Realtime room `realtime:pad:<ROOM_CODE>` as `nativeHost: true`
 * - Receives `native_launch` from Web TV while keeping phone screen as PS1 DualShock controller
 * - Downloads/prepares ROM + BIOS + `pcsx_rearmed` core in background and emits ready state for GLRetroView
 * - Streams 60fps PixelCopy HD video + 48kHz stereo game audio via WebRtcTvStreamer back to Web TV
 */
object TvCompanionManager {
    private const val TAG = "TvCompanionManager"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clientId: String = "ic_native_" + UUID.randomUUID().toString().replace("-", "").take(10)

    private val _state = MutableStateFlow(CompanionUiState(clientId = clientId))
    val state: StateFlow<CompanionUiState> = _state.asStateFlow()

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var activeRetroView: GLRetroView? = null
    @Volatile
    private var hasProjection = false

    private var relay: SupabaseRealtimeRelay? = null
    private var streamer: WebRtcTvStreamer? = null
    private var socketObserverJob: Job? = null
    private var pingLoopJob: Job? = null
    private var streamerObserverJob: Job? = null
    private var launchJob: Job? = null

    private val remotePadSlots = mutableMapOf<String, Int>()
    private var lastReportedLaunchSig: String = ""

    @Synchronized
    fun connectToRoom(context: Context, roomCode: String) {
        val normalized = roomCode.trim().uppercase(Locale.ROOT)
        if (normalized.isBlank()) return
        val ctx = context.applicationContext
        appContext = ctx

        if (_state.value.roomCode == normalized && relay != null) {
            refreshAudioPromptFlag()
            return
        }

        cleanupInternal(sendLeave = false, releaseProjection = false)

        _state.value = CompanionUiState(
            roomCode = normalized,
            clientId = clientId,
            phase = CompanionPhase.STANDBY,
            statusMessage = "Conectando con sala $normalized…",
            needsAudioPermissionPrompt = computeNeedsAudioPrompt(ctx)
        )

        val newStreamer = WebRtcTvStreamer(
            appContext = ctx,
            viewProvider = { activeRetroView },
            onSendSignal = { payload -> relay?.sendBroadcast(payload) }
        )
        streamer = newStreamer

        val newRelay = SupabaseRealtimeRelay { payload ->
            handlePadEvent(payload)
        }
        relay = newRelay

        streamerObserverJob = scope.launch {
            launch {
                newStreamer.linkState.collect { link ->
                    _state.update { it.copy(streamLinkState = link) }
                }
            }
            launch {
                newStreamer.isAudioActive.collect { audioOn ->
                    _state.update {
                        it.copy(
                            isAudioStreaming = audioOn,
                            needsAudioPermissionPrompt = if (audioOn) false else computeNeedsAudioPrompt(ctx)
                        )
                    }
                }
            }
        }

        socketObserverJob = scope.launch {
            newRelay.isConnected.collect { connected ->
                _state.update { it.copy(isSocketConnected = connected) }
                if (connected) {
                    sendJoinAndPing(isJoin = true)
                    val cur = _state.value
                    if (cur.phase != CompanionPhase.STANDBY && cur.activeLaunchId.isNotBlank()) {
                        sendNativeStatus(
                            launchId = cur.activeLaunchId,
                            state = phaseToWireState(cur.phase),
                            progress = cur.downloadProgress,
                            message = cur.statusMessage
                        )
                    }
                }
            }
        }

        pingLoopJob = scope.launch {
            while (true) {
                delay(4500L)
                if (newRelay.isConnected.value) {
                    sendJoinAndPing(isJoin = false)
                }
            }
        }

        newRelay.connect(normalized)
    }

    private fun computeNeedsAudioPrompt(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val hasAudioPerm = ActivityCompat.checkSelfPermission(
            ctx,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        return !hasAudioPerm || !hasProjection
    }

    fun refreshAudioPromptFlag() {
        val ctx = appContext ?: return
        _state.update { it.copy(needsAudioPermissionPrompt = computeNeedsAudioPrompt(ctx)) }
    }

    suspend fun attachMediaProjection(context: Context, projection: MediaProjection) {
        appContext = context.applicationContext
        hasProjection = true
        runCatching {
            TvStreamForegroundService.start(context.applicationContext)
            withTimeoutOrNull(2500L) {
                TvStreamForegroundService.isForegroundReady.first { it }
            }
        }
        streamer?.setMediaProjection(projection)
        _state.update { it.copy(needsAudioPermissionPrompt = computeNeedsAudioPrompt(context.applicationContext)) }
    }

    fun attachRetroView(view: GLRetroView?) {
        activeRetroView = view
        MainActivity.activeRetroView = view
    }

    fun onFirstRetroFrameRendered(view: GLRetroView) {
        activeRetroView = view
        MainActivity.activeRetroView = view
        val cur = _state.value
        _state.update {
            it.copy(
                phase = CompanionPhase.STREAMING,
                downloadProgress = 100f,
                statusMessage = "Emitiendo PS1 HD 60fps en TV"
            )
        }
        sendNativeStatus(
            launchId = cur.activeLaunchId,
            state = "streaming",
            progress = 100f,
            message = "Emitiendo en directo en la TV"
        )
        streamer?.startOrRestart(clientId)
    }

    fun onRetroError(message: String) {
        val cur = _state.value
        _state.update {
            it.copy(
                phase = CompanionPhase.ERROR,
                errorMessage = message,
                statusMessage = message
            )
        }
        sendNativeStatus(
            launchId = cur.activeLaunchId,
            state = "error",
            progress = 0f,
            message = message
        )
    }

    fun sendButtonInput(btn: String, down: Boolean) {
        val retro = activeRetroView
        if (retro != null) {
            InputBridge.sendPad(retro, 0, btn, down, "ps1")
        } else {
            relay?.sendBroadcast(
                JSONObject().apply {
                    put("t", "btn")
                    put("cid", clientId)
                    put("b", btn)
                    put("d", down)
                    put("p", _state.value.assignedPlayer)
                }
            )
        }
    }

    fun sendAxisInput(stick: String, x: Float, y: Float) {
        val retro = activeRetroView
        if (retro != null) {
            InputBridge.sendAxis(retro, 0, stick, x, y)
        } else {
            relay?.sendBroadcast(
                JSONObject().apply {
                    put("t", "axis")
                    put("cid", clientId)
                    put("s", stick)
                    put("x", x.toDouble())
                    put("y", y.toDouble())
                    put("p", _state.value.assignedPlayer)
                }
            )
        }
    }

    fun sendMenuHomeToTv() {
        relay?.sendBroadcast(
            JSONObject().apply {
                put("t", "menu")
                put("cid", clientId)
            }
        )
    }

    fun retryWebRtcOffer() {
        if (activeRetroView != null) {
            streamer?.startOrRestart(clientId)
        }
    }

    fun disconnect(sendExitSignal: Boolean = true) {
        if (sendExitSignal) {
            runCatching {
                if (_state.value.activeGame != null) {
                    relay?.sendBroadcast(
                        JSONObject().apply {
                            put("t", "native_exit")
                            put("cid", clientId)
                        }
                    )
                }
                relay?.sendBroadcast(
                    JSONObject().apply {
                        put("t", "leave")
                        put("cid", clientId)
                    }
                )
            }
        }
        cleanupInternal(sendLeave = false, releaseProjection = true)
        appContext?.let { TvStreamForegroundService.stop(it) }
        _state.value = CompanionUiState(clientId = clientId)
    }

    private fun cleanupInternal(sendLeave: Boolean, releaseProjection: Boolean) {
        launchJob?.cancel()
        launchJob = null
        pingLoopJob?.cancel()
        pingLoopJob = null
        socketObserverJob?.cancel()
        socketObserverJob = null
        streamerObserverJob?.cancel()
        streamerObserverJob = null
        lastReportedLaunchSig = ""
        remotePadSlots.clear()

        if (sendLeave) {
            runCatching {
                relay?.sendBroadcast(
                    JSONObject().apply {
                        put("t", "leave")
                        put("cid", clientId)
                    }
                )
            }
        }

        if (activeRetroView === MainActivity.activeRetroView) {
            MainActivity.activeRetroView = null
        }
        activeRetroView = null

        streamer?.stop(releaseProjection = releaseProjection)
        if (releaseProjection) {
            hasProjection = false
        }
        streamer = null

        relay?.stop()
        relay = null
    }

    private fun sendJoinAndPing(isJoin: Boolean) {
        relay?.sendBroadcast(
            JSONObject().apply {
                put("t", if (isJoin) "join" else "ping")
                put("cid", clientId)
                put("sys", "ps1")
                put("manual", true)
                put("nativeHost", true)
            }
        )
    }

    private fun sendNativeStatus(launchId: String, state: String, progress: Float, message: String) {
        relay?.sendBroadcast(
            JSONObject().apply {
                put("t", "native_status")
                put("cid", clientId)
                put("launchId", launchId)
                put("state", state)
                put("progress", progress.toDouble())
                put("message", message)
            }
        )
    }

    private fun phaseToWireState(phase: CompanionPhase): String = when (phase) {
        CompanionPhase.STANDBY -> "standby"
        CompanionPhase.LOADING_ROM -> "loading"
        CompanionPhase.BOOTING -> "booting"
        CompanionPhase.STREAMING -> "streaming"
        CompanionPhase.ERROR -> "error"
    }

    private fun handlePadEvent(m: JSONObject) {
        val type = m.optString("t")
        if (type.isBlank()) return
        val senderCid = m.optString("cid")

        when (type) {
            "hello" -> {
                if (senderCid == clientId || senderCid.isBlank()) {
                    val pl = m.optInt("player", 1).coerceIn(1, 4)
                    _state.update { it.copy(assignedPlayer = pl) }
                }
            }

            "tv_ping" -> {
                sendJoinAndPing(isJoin = false)
            }

            "native_launch" -> {
                val room = m.optString("room")
                if (room.isNotBlank() && !room.equals(_state.value.roomCode, ignoreCase = true)) return
                val gameObj = m.optJSONObject("game") ?: return
                val launchId = m.optString("launchId").ifBlank {
                    "nl_${gameObj.optString("id")}_${gameObj.optString("romUrl").hashCode()}"
                }
                handleNativeLaunch(launchId, gameObj)
            }

            "rtc_answer" -> {
                val targetCid = m.optString("cid")
                if (targetCid.isNotBlank() && targetCid != clientId) return
                val sdp = m.optString("sdp")
                if (sdp.isNotBlank()) {
                    streamer?.onRemoteAnswer(sdp)
                }
            }

            "rtc_ice" -> {
                val targetCid = m.optString("cid")
                if (targetCid.isNotBlank() && targetCid != clientId) return
                val cand = m.optJSONObject("candidate") ?: return
                streamer?.onRemoteIceCandidate(cand)
            }

            "rtc_request" -> {
                val room = m.optString("room")
                if (room.isNotBlank() && !room.equals(_state.value.roomCode, ignoreCase = true)) return
                if (activeRetroView != null && _state.value.phase == CompanionPhase.STREAMING) {
                    Log.d(TAG, "TV requested fresh WebRTC offer (rtc_request)")
                    streamer?.startOrRestart(clientId)
                }
            }

            "native_stop" -> {
                stopActiveGameKeepRoom()
            }

            "btn" -> {
                // Allow extra remote web/QR players (P2+) to control PS1 running on this host phone
                val retro = activeRetroView ?: return
                if (senderCid == clientId || senderCid.isBlank()) return
                val btn = m.optString("b")
                val down = m.optBoolean("d", false)
                val slot = resolveExtraRemoteSlot(senderCid)
                if (btn.isNotBlank() && slot in 1..3) {
                    InputBridge.sendPad(retro, slot, btn, down, "ps1")
                }
            }

            "axis" -> {
                val retro = activeRetroView ?: return
                if (senderCid == clientId || senderCid.isBlank()) return
                val stick = m.optString("s")
                val x = m.optDouble("x", 0.0).toFloat()
                val y = m.optDouble("y", 0.0).toFloat()
                val slot = resolveExtraRemoteSlot(senderCid)
                if (stick.isNotBlank() && slot in 1..3) {
                    InputBridge.sendAxis(retro, slot, stick, x, y)
                }
            }
        }
    }

    private fun resolveExtraRemoteSlot(cid: String): Int {
        remotePadSlots[cid]?.let { return it }
        val next = (remotePadSlots.size + 1).coerceAtMost(3)
        remotePadSlots[cid] = next
        return next
    }

    private fun stopActiveGameKeepRoom() {
        launchJob?.cancel()
        launchJob = null
        lastReportedLaunchSig = ""
        streamer?.stop(releaseProjection = false)
        if (activeRetroView === MainActivity.activeRetroView) {
            MainActivity.activeRetroView = null
        }
        activeRetroView = null
        _state.update {
            it.copy(
                phase = CompanionPhase.STANDBY,
                activeLaunchId = "",
                activeGame = null,
                romFile = null,
                corePath = null,
                downloadProgress = 0f,
                statusMessage = "Conectado a TV · Esperando juego PS1",
                errorMessage = null
            )
        }
    }

    private fun handleNativeLaunch(launchId: String, gameObj: JSONObject) {
        val ctx = appContext ?: return
        val gameInfo = buildGameInfoFromPayload(gameObj)
        val launchSig = "${gameInfo.id}|${gameInfo.romUrl}|${gameInfo.title}"
        val cur = _state.value

        if ((cur.activeLaunchId == launchId || launchSig == lastReportedLaunchSig) &&
            cur.phase != CompanionPhase.ERROR &&
            cur.phase != CompanionPhase.STANDBY
        ) {
            val isNewReceiverPage = cur.activeLaunchId != launchId
            if (isNewReceiverPage) {
                _state.update { it.copy(activeLaunchId = launchId) }
            }
            sendNativeStatus(
                launchId = launchId,
                state = phaseToWireState(cur.phase),
                progress = cur.downloadProgress,
                message = cur.statusMessage
            )
            if (cur.phase == CompanionPhase.STREAMING &&
                (isNewReceiverPage || streamer?.linkState?.value != StreamLinkState.LIVE)
            ) {
                Log.d(TAG, "Re-sending WebRTC offer to active TV receiver (newPage=$isNewReceiverPage)")
                streamer?.startOrRestart(clientId)
            }
            return
        }

        lastReportedLaunchSig = launchSig
        launchJob?.cancel()
        streamer?.stop(releaseProjection = false)
        if (activeRetroView === MainActivity.activeRetroView) {
            MainActivity.activeRetroView = null
        }
        activeRetroView = null

        _state.update {
            it.copy(
                phase = CompanionPhase.LOADING_ROM,
                activeLaunchId = launchId,
                activeGame = gameInfo,
                romFile = null,
                corePath = null,
                downloadProgress = 0f,
                statusMessage = "Descargando ${gameInfo.title} en segundo plano…",
                errorMessage = null
            )
        }
        sendNativeStatus(
            launchId = launchId,
            state = "loading",
            progress = 0f,
            message = "Descargando ${gameInfo.title} en tu móvil…"
        )

        launchJob = scope.launch {
            try {
                // Start foreground service early if projection was granted
                if (hasProjection) {
                    TvStreamForegroundService.start(ctx)
                }

                val corePath = CoreManager.ensureCore(ctx, "PlayStation 1", "pcsx_rearmed")
                if (corePath.isNullOrBlank()) {
                    throw IllegalStateException("No se pudo preparar el núcleo PS1 (pcsx_rearmed)")
                }

                RomManager.ensureBiosIfNeeded(ctx, gameInfo)

                var lastSentPct = -10f
                var lastSentAt = 0L
                val romResult = RomManager.downloadRom(ctx, gameInfo) { pct ->
                    val clamped = pct.coerceIn(0f, 100f)
                    _state.update {
                        it.copy(
                            downloadProgress = clamped,
                            statusMessage = "Descargando ${gameInfo.title} (${clamped.toInt()}%)"
                        )
                    }
                    val now = SystemClock.elapsedRealtime()
                    if (clamped - lastSentPct >= 6f || now - lastSentAt >= 500L || clamped >= 99f) {
                        lastSentPct = clamped
                        lastSentAt = now
                        sendNativeStatus(
                            launchId = launchId,
                            state = "loading",
                            progress = clamped,
                            message = "Descargando ${gameInfo.title} (${clamped.toInt()}%) · Mando PS1 listo"
                        )
                    }
                }

                val romFile = romResult.getOrThrow()
                if (!romFile.exists() || romFile.length() == 0L) {
                    throw IllegalStateException("El archivo ROM de ${gameInfo.title} está vacío")
                }

                _state.update {
                    it.copy(
                        phase = CompanionPhase.BOOTING,
                        romFile = romFile,
                        corePath = corePath,
                        downloadProgress = 100f,
                        statusMessage = "Arrancando ${gameInfo.title} y preparando streaming TV…"
                    )
                }
                sendNativeStatus(
                    launchId = launchId,
                    state = "booting",
                    progress = 100f,
                    message = "Arrancando PlayStation 1 y transmisión HD 60fps…"
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Companion PS1 launch failed: ${t.message}", t)
                val msg = t.message ?: "Error cargando ${gameInfo.title}"
                onRetroError(msg)
            }
        }
    }

    private fun buildGameInfoFromPayload(obj: JSONObject): GameInfo {
        val id = obj.optString("id", "").trim()
        val title = obj.optString("title", "").trim().ifBlank { "PlayStation 1" }
        val romUrl = obj.optString("romUrl", "").trim().takeIf { it.isNotBlank() }
        val biosUrl = obj.optString("biosUrl", "").trim().takeIf { it.isNotBlank() }
        val coverUrl = obj.optString("coverUrl", "").trim().takeIf { it.isNotBlank() }
        val year = obj.optString("year", "").trim()

        val candidatesArr = obj.optJSONArray("romCandidates")
        val extraUrls = buildList {
            if (candidatesArr != null) {
                for (i in 0 until candidatesArr.length()) {
                    val u = candidatesArr.optString(i, "").trim()
                    if (u.isNotBlank() && u != romUrl) add(u)
                }
            }
        }

        // Match cached catalog entry if available so local ROM cache + BIOS URL align perfectly
        val catalog = SupabaseGamesRepository.gamesList.value
        val matched = catalog.firstOrNull { g ->
            (id.isNotBlank() && g.id == id) || g.title.equals(title, ignoreCase = true)
        }
        if (matched != null) {
            return matched.copy(
                romUrl = matched.romUrl ?: romUrl,
                extraRomUrls = (matched.extraRomUrls + extraUrls).distinct(),
                biosUrl = matched.biosUrl ?: biosUrl,
                coverUrl = matched.coverUrl ?: coverUrl
            )
        }

        val urlExt = (romUrl ?: "")
            .substringBefore('?')
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
            .takeIf { it in setOf("pbp", "chd", "iso", "cue", "bin", "zip", "7z", "gz") }
            ?: "PBP"
        val slug = id.ifBlank {
            title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "ps1_game" }
        }.replace(Regex("[^A-Za-z0-9._-]"), "_")

        return GameInfo(
            id = id.ifBlank { slug },
            title = title,
            system = obj.optString("system", "PlayStation 1").ifBlank { "PlayStation 1" },
            year = year,
            genre = "PlayStation 1",
            fileSize = "",
            description = "",
            romFileName = "$slug.$urlExt",
            webGameUrl = "",
            coverUrl = coverUrl,
            romUrl = romUrl,
            extraRomUrls = extraUrls,
            biosUrl = biosUrl
        )
    }
}
