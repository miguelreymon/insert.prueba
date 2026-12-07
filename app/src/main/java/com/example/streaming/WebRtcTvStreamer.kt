package com.example.streaming

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Process
import android.util.Log
import android.view.SurfaceView
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpParameters
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.atomic.AtomicBoolean

enum class StreamLinkState {
    IDLE,
    NEGOTIATING,
    LIVE,
    RECONNECTING,
    ERROR
}

/**
 * Low-latency WebRTC HD video + 48kHz stereo internal game audio streamer from Android to Web TV.
 * Uses PixelCopy on GLRetroView for artifact-free 60fps video and AudioPlaybackCapture (API 29+)
 * injected into JavaAudioDeviceModule for zero-noise direct game audio.
 */
class WebRtcTvStreamer(
    private val appContext: Context,
    private val viewProvider: () -> SurfaceView?,
    private val onSendSignal: (JSONObject) -> Unit
) {
    companion object {
        private const val TAG = "WebRtcTvStreamer"
        private const val STREAM_ID = "ic_ps1_stream"
        private const val VIDEO_WIDTH = 768
        private const val VIDEO_HEIGHT = 576
        private const val VIDEO_FPS = 60
        private val webrtcInitialized = AtomicBoolean(false)
    }

    private val _linkState = MutableStateFlow(StreamLinkState.IDLE)
    val linkState: StateFlow<StreamLinkState> = _linkState.asStateFlow()

    private val _isAudioActive = MutableStateFlow(false)
    val isAudioActive: StateFlow<Boolean> = _isAudioActive.asStateFlow()

    private var eglBase: EglBase? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoCapturer: PixelCopyVideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var videoTrack: VideoTrack? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var activeProjection: MediaProjection? = null
    @Volatile
    private var projectionCallback: MediaProjection.Callback? = null
    @Volatile
    private var activeCid: String = ""
    @Volatile
    private var isStarted = false
    @Volatile
    private var remoteDescSet = false

    private val pendingIceCandidates = mutableListOf<IceCandidate>()

    private fun ensureFactoryInitialized() {
        if (webrtcInitialized.compareAndSet(false, true)) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ActivityCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun canCaptureInternalAudio(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            activeProjection != null &&
            hasRecordAudioPermission()
    }

    @Synchronized
    fun setMediaProjection(projection: MediaProjection?) {
        val old = activeProjection
        val oldCb = projectionCallback
        if (old != null && old !== projection && oldCb != null) {
            runCatching { old.unregisterCallback(oldCb) }
        }
        activeProjection = projection
        if (projection != null) {
            val cb = object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.w(TAG, "MediaProjection stopped by user/system")
                    activeProjection = null
                    _isAudioActive.value = false
                }
            }
            projectionCallback = cb
            runCatching { projection.registerCallback(cb, null) }
        } else {
            projectionCallback = null
        }

        // If stream is already running without audio track and projection just arrived, upgrade session with audio!
        if (isStarted && audioTrack == null && canCaptureInternalAudio()) {
            Log.d(TAG, "MediaProjection granted mid-session — restarting WebRTC offer with stereo game audio")
            val cid = activeCid
            startOrRestart(cid)
        }
    }

    @Synchronized
    fun startOrRestart(cid: String) {
        stopSessionInternal(keepProjection = true)
        activeCid = cid
        isStarted = true
        remoteDescSet = false
        pendingIceCandidates.clear()
        _linkState.value = StreamLinkState.NEGOTIATING

        try {
            ensureFactoryInitialized()
            val egl = EglBase.create().also { eglBase = it }

            val audioPossible = canCaptureInternalAudio()
            val adm = buildAudioDeviceModule().also { audioDeviceModule = it }

            val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)

            val pcf = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
                .also { factory = it }

            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
            )
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                audioJitterBufferMaxPackets = 12
                audioJitterBufferFastAccelerate = true
                enableDscp = true
            }

            val pc = pcf.createPeerConnection(rtcConfig, peerObserver)
                ?: throw IllegalStateException("No se pudo crear PeerConnection")
            peerConnection = pc

            // Video pipeline (PixelCopy on GLRetroView -> I420 -> VP8/H264 @ 60fps)
            val helper = SurfaceTextureHelper.create("IcWebRtcVideoThread", egl.eglBaseContext)
                .also { surfaceTextureHelper = it }
            val vSource = pcf.createVideoSource(false).also { videoSource = it }
            val capturer = PixelCopyVideoCapturer(viewProvider).also { videoCapturer = it }
            capturer.initialize(helper, appContext, vSource.capturerObserver)
            capturer.startCapture(VIDEO_WIDTH, VIDEO_HEIGHT, VIDEO_FPS)

            val vTrack = pcf.createVideoTrack("IC_PS1_VIDEO", vSource).apply { setEnabled(true) }
                .also { videoTrack = it }
            val vSender = pc.addTrack(vTrack, listOf(STREAM_ID))
            vSender?.let { sender ->
                val params = sender.parameters
                params.degradationPreference = RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE
                params.encodings.forEach { enc ->
                    enc.maxBitrateBps = 4_500_000
                    enc.minBitrateBps = 1_200_000
                    enc.maxFramerate = VIDEO_FPS
                }
                sender.parameters = params
            }

            // Prefer universally supported VP8 first (HW + libvpx SW fallback), then H264 & VP9
            runCatching {
                val videoCaps = pcf.getRtpSenderCapabilities(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO)
                val ordered = videoCaps.codecs.sortedBy { codec ->
                    when {
                        codec.name.equals("VP8", ignoreCase = true) -> 0
                        codec.name.equals("H264", ignoreCase = true) -> 1
                        codec.name.equals("VP9", ignoreCase = true) -> 2
                        else -> 3
                    }
                }
                pc.transceivers
                    .firstOrNull { it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO }
                    ?.setCodecPreferences(ordered)
            }

            // Audio pipeline (internal game audio capture via AudioPlaybackCapture when available)
            if (audioPossible) {
                val audioConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "false"))
                    mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "false"))
                    mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "false"))
                    mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "false"))
                    mandatory.add(MediaConstraints.KeyValuePair("googTypingNoiseDetection", "false"))
                }
                val aSource = pcf.createAudioSource(audioConstraints).also { audioSource = it }
                val aTrack = pcf.createAudioTrack("IC_PS1_AUDIO", aSource).apply { setEnabled(true) }
                    .also { audioTrack = it }
                val aSender = pc.addTrack(aTrack, listOf(STREAM_ID))
                aSender?.let { sender ->
                    val params = sender.parameters
                    params.encodings.forEach { enc ->
                        enc.maxBitrateBps = 128_000
                    }
                    sender.parameters = params
                }
            } else {
                _isAudioActive.value = false
            }

            val offerConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "false"))
            }

            pc.createOffer(object : SdpObserver {
                override fun onCreateSuccess(desc: SessionDescription?) {
                    val offer = desc ?: return
                    val tunedSdp = tuneOpusStereoSdp(offer.description)
                    val tunedOffer = SessionDescription(offer.type, tunedSdp)
                    pc.setLocalDescription(object : SdpObserver {
                        override fun onCreateSuccess(p0: SessionDescription?) = Unit
                        override fun onSetSuccess() {
                            onSendSignal(
                                JSONObject().apply {
                                    put("t", "rtc_offer")
                                    put("cid", activeCid)
                                    put("sdp", tunedOffer.description)
                                }
                            )
                            Log.d(TAG, "Sent WebRTC SDP offer (audio=$audioPossible)")
                        }
                        override fun onCreateFailure(err: String?) = Unit
                        override fun onSetFailure(err: String?) {
                            Log.e(TAG, "setLocalDescription failed: $err")
                            _linkState.value = StreamLinkState.ERROR
                        }
                    }, tunedOffer)
                }

                override fun onSetSuccess() = Unit
                override fun onCreateFailure(err: String?) {
                    Log.e(TAG, "createOffer failed: $err")
                    _linkState.value = StreamLinkState.ERROR
                }
                override fun onSetFailure(err: String?) = Unit
            }, offerConstraints)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed starting WebRTC streamer: ${t.message}", t)
            _linkState.value = StreamLinkState.ERROR
        }
    }

    private fun buildAudioDeviceModule(): JavaAudioDeviceModule {
        val admRef = arrayOfNulls<JavaAudioDeviceModule>(1)
        val recordStateCb = object : JavaAudioDeviceModule.AudioRecordStateCallback {
            override fun onWebRtcAudioRecordStart() {
                val proj = activeProjection
                val adm = admRef[0]
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && proj != null && adm != null) {
                    val audioInputObj = runCatching {
                        JavaAudioDeviceModule::class.java
                            .getDeclaredField("audioInput")
                            .apply { isAccessible = true }
                            .get(adm)
                    }.getOrNull()
                    val injected = if (audioInputObj != null) {
                        injectPlaybackCaptureIntoWebRtc(audioInputObj, proj)
                    } else false
                    _isAudioActive.value = injected
                } else {
                    _isAudioActive.value = false
                }
            }

            override fun onWebRtcAudioRecordStop() {
                _isAudioActive.value = false
            }
        }

        val module = JavaAudioDeviceModule.builder(appContext)
            .setInputSampleRate(48000)
            .setOutputSampleRate(48000)
            .setUseStereoInput(true)
            .setUseStereoOutput(true)
            .setUseHardwareAcousticEchoCanceler(false)
            .setUseHardwareNoiseSuppressor(false)
            .setAudioSource(MediaRecorder.AudioSource.DEFAULT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioRecordStateCallback(recordStateCb)
            .createAudioDeviceModule()

        admRef[0] = module
        // We don't play remote audio back through WebRTC
        module.setSpeakerMute(true)
        return module
    }

    /**
     * Replaces the mic AudioRecord created by WebRtcAudioRecord inside AudioRecordThread
     * with an Android 10+ AudioPlaybackCapture AudioRecord capturing only this app's game audio.
     */
    @SuppressLint("MissingPermission", "NewApi")
    private fun injectPlaybackCaptureIntoWebRtc(
        webRtcAudioRecord: Any,
        projection: MediaProjection
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        if (!hasRecordAudioPermission()) return false

        return try {
            val field = webRtcAudioRecord.javaClass.getDeclaredField("audioRecord").apply {
                isAccessible = true
            }
            val oldRecord = field.get(webRtcAudioRecord) as? AudioRecord ?: return false
            val sampleRate = oldRecord.sampleRate.takeIf { it > 0 } ?: 48000
            val channelMask = oldRecord.channelConfiguration.takeIf { it != 0 }
                ?: AudioFormat.CHANNEL_IN_STEREO
            val encoding = oldRecord.audioFormat.takeIf { it != 0 }
                ?: AudioFormat.ENCODING_PCM_16BIT

            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelMask, encoding)
                .coerceAtLeast(sampleRate / 100 * 4 * 4)

            val playbackCfg = AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .addMatchingUid(Process.myUid())
                .build()

            val playbackRecord = AudioRecord.Builder()
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setAudioPlaybackCaptureConfig(playbackCfg)
                .build()

            playbackRecord.startRecording()
            if (playbackRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                Log.w(TAG, "AudioPlaybackCapture failed to enter RECORDSTATE_RECORDING")
                runCatching { playbackRecord.release() }
                return false
            }

            // Swap the field BEFORE stopping oldRecord so AudioRecordThread reads valid playback audio cleanly
            field.set(webRtcAudioRecord, playbackRecord)
            runCatching { oldRecord.stop() }
            runCatching { oldRecord.release() }
            Log.d(TAG, "Injected AudioPlaybackCapture (${sampleRate}Hz, mask=$channelMask) into WebRTC audio")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Could not inject AudioPlaybackCapture: ${t.message}", t)
            false
        }
    }

    private fun tuneOpusStereoSdp(sdp: String): String {
        val lines = sdp.split("\r\n").toMutableList()
        val opusLine = lines.firstOrNull { it.startsWith("a=rtpmap:") && it.contains("opus/48000", ignoreCase = true) }
            ?: return sdp
        val pt = opusLine.substringAfter("a=rtpmap:").substringBefore(" ").trim()
        if (pt.isBlank()) return sdp

        val fmtpPrefix = "a=fmtp:$pt "
        val idx = lines.indexOfFirst { it.startsWith(fmtpPrefix) }
        if (idx >= 0) {
            var line = lines[idx]
            if (!line.contains("stereo=")) line += ";stereo=1"
            if (!line.contains("sprop-stereo=")) line += ";sprop-stereo=1"
            if (!line.contains("maxaveragebitrate=")) line += ";maxaveragebitrate=128000"
            if (!line.contains("cbr=")) line += ";cbr=0"
            lines[idx] = line
        }
        return lines.joinToString("\r\n")
    }

    @Synchronized
    fun onRemoteAnswer(sdp: String) {
        val pc = peerConnection ?: return
        val answer = SessionDescription(SessionDescription.Type.ANSWER, sdp)
        pc.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) = Unit
            override fun onSetSuccess() {
                remoteDescSet = true
                synchronized(pendingIceCandidates) {
                    pendingIceCandidates.forEach { cand ->
                        runCatching { pc.addIceCandidate(cand) }
                    }
                    pendingIceCandidates.clear()
                }
                Log.d(TAG, "Applied WebRTC remote answer from TV")
            }
            override fun onCreateFailure(err: String?) = Unit
            override fun onSetFailure(err: String?) {
                Log.e(TAG, "setRemoteDescription(answer) failed: $err")
            }
        }, answer)
    }

    @Synchronized
    fun onRemoteIceCandidate(candidateObj: JSONObject) {
        val sdp = candidateObj.optString("candidate")
        if (sdp.isBlank()) return
        val sdpMid = candidateObj.optString("sdpMid", "0")
        val sdpMLineIndex = candidateObj.optInt("sdpMLineIndex", 0)
        val cand = IceCandidate(sdpMid, sdpMLineIndex, sdp)
        val pc = peerConnection
        if (pc == null || !remoteDescSet) {
            synchronized(pendingIceCandidates) {
                pendingIceCandidates.add(cand)
            }
        } else {
            runCatching { pc.addIceCandidate(cand) }
        }
    }

    private val peerObserver = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
            Log.d(TAG, "ICE connection state: $state")
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> {
                    _linkState.value = StreamLinkState.LIVE
                }
                PeerConnection.IceConnectionState.DISCONNECTED -> {
                    _linkState.value = StreamLinkState.RECONNECTING
                }
                PeerConnection.IceConnectionState.FAILED -> {
                    _linkState.value = StreamLinkState.ERROR
                }
                else -> Unit
            }
        }

        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit

        override fun onIceCandidate(cand: IceCandidate?) {
            cand ?: return
            onSendSignal(
                JSONObject().apply {
                    put("t", "rtc_ice")
                    put("cid", activeCid)
                    put(
                        "candidate",
                        JSONObject().apply {
                            put("candidate", cand.sdp)
                            put("sdpMid", cand.sdpMid ?: "0")
                            put("sdpMLineIndex", cand.sdpMLineIndex)
                        }
                    )
                }
            )
        }

        override fun onIceCandidatesRemoved(cands: Array<out IceCandidate>?) = Unit
        override fun onAddStream(stream: org.webrtc.MediaStream?) = Unit
        override fun onRemoveStream(stream: org.webrtc.MediaStream?) = Unit
        override fun onDataChannel(dc: org.webrtc.DataChannel?) = Unit
        override fun onRenegotiationNeeded() = Unit
    }

    @Synchronized
    fun stop(releaseProjection: Boolean = false) {
        stopSessionInternal(keepProjection = !releaseProjection)
    }

    private fun stopSessionInternal(keepProjection: Boolean) {
        isStarted = false
        remoteDescSet = false
        synchronized(pendingIceCandidates) { pendingIceCandidates.clear() }
        _isAudioActive.value = false
        _linkState.value = StreamLinkState.IDLE

        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { videoTrack?.dispose() }
        videoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { audioTrack?.dispose() }
        audioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null

        runCatching { factory?.dispose() }
        factory = null

        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null

        runCatching { eglBase?.release() }
        eglBase = null

        if (!keepProjection) {
            val proj = activeProjection
            val cb = projectionCallback
            if (proj != null && cb != null) {
                runCatching { proj.unregisterCallback(cb) }
            }
            runCatching { proj?.stop() }
            activeProjection = null
            projectionCallback = null
        }
    }
}
