package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.InputBridge

/**
 * Renders the exact same HTML/CSS/SVG gamepads designed for the web browser
 * (`assets/pad/pad-*.html`) inside an Android WebView wired directly to
 * `AndroidNativePad` JavascriptInterface (zero WebSocket latency).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeWebGamepadView(
    systemId: String,
    modifier: Modifier = Modifier,
    isOverlayMode: Boolean = false,
    vibrationEnabled: Boolean = true,
    statusText: String = "P1 CONECTADO",
    statusClass: String = "",
    testTag: String = "native_web_gamepad",
    onButton: (button: String, down: Boolean) -> Unit,
    onAxis: (stick: String, x: Float, y: Float) -> Unit = { _, _, _ -> },
    onMenu: () -> Unit = {},
    onSkinSelected: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val latestOnButton by rememberUpdatedState(onButton)
    val latestOnAxis by rememberUpdatedState(onAxis)
    val latestOnMenu by rememberUpdatedState(onMenu)
    val latestOnSkinSelected by rememberUpdatedState(onSkinSelected)
    val latestVibration by rememberUpdatedState(vibrationEnabled)
    val latestStatusText by rememberUpdatedState(statusText)
    val latestStatusClass by rememberUpdatedState(statusClass)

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

    val bridge = remember(vibrator, mainHandler) {
        object {
            @JavascriptInterface
            fun onButton(button: String?, down: Boolean) {
                if (button.isNullOrBlank()) return
                latestOnButton(button, down)
            }

            @JavascriptInterface
            fun onAxis(stick: String?, x: Float, y: Float) {
                if (stick.isNullOrBlank()) return
                latestOnAxis(stick, x, y)
            }

            @JavascriptInterface
            fun onMenu() {
                mainHandler.post { latestOnMenu() }
            }

            @JavascriptInterface
            fun onChangeSkin(skin: String?) {
                val resolved = InputBridge.resolveSystemId(skin)
                mainHandler.post { latestOnSkinSelected(resolved) }
            }

            @JavascriptInterface
            fun vibrate(ms: Int) {
                if (!latestVibration || vibrator == null || !vibrator.hasVibrator()) return
                val duration = ms.coerceIn(10, 600).toLong()
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(duration, 100))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(duration)
                    }
                }
            }
        }
    }

    val resolvedSystem = remember(systemId) { InputBridge.resolveSystemId(systemId) }
    val assetPath = remember(resolvedSystem) { InputBridge.getPadAssetPath(resolvedSystem) }
    val targetUrl = remember(assetPath, isOverlayMode) {
        "file:///android_asset/$assetPath?embedded=1&overlay=${if (isOverlayMode) 1 else 0}&vib=${if (vibrationEnabled) 1 else 0}"
    }
    var pageLoaded by remember { mutableStateOf(false) }
    val pushedState = remember {
        object {
            var vib: Boolean? = null
            var statusKey: Pair<String, String>? = null
        }
    }

    fun pushJsStatus(webView: WebView, text: String, cls: String) {
        val safeText = text
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", " ")
        val safeCls = cls
            .replace("\\", "\\\\")
            .replace("'", "\\'")
        webView.evaluateJavascript(
            "window.__setNativeStatus && window.__setNativeStatus('$safeText', '$safeCls');",
            null
        )
    }

    fun pushJsVib(webView: WebView, vibOn: Boolean) {
        webView.evaluateJavascript(
            "window.__setNativeVib && window.__setNativeVib(${if (vibOn) "true" else "false"});",
            null
        )
    }

    AndroidView(
        modifier = modifier.testTag(testTag),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                isFocusable = false
                isFocusableInTouchMode = false
                isHapticFeedbackEnabled = false
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER

                if (isOverlayMode) {
                    setBackgroundColor(Color.TRANSPARENT)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                } else {
                    setBackgroundColor(0xFF0B0B10.toInt())
                }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(false)
                    builtInZoomControls = false
                    displayZoomControls = false
                    allowFileAccess = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                }

                addJavascriptInterface(bridge, "AndroidNativePad")

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString().orEmpty()
                        return !url.startsWith("file:///android_asset/")
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        pageLoaded = true
                        if (view != null) {
                            pushedState.vib = latestVibration
                            pushedState.statusKey = latestStatusText to latestStatusClass
                            pushJsVib(view, latestVibration)
                            pushJsStatus(view, latestStatusText, latestStatusClass)
                        }
                    }
                }

                val baseLoadUrl = "file:///android_asset/$assetPath?embedded=1&overlay=${if (isOverlayMode) 1 else 0}&vib=${if (latestVibration) 1 else 0}"
                tag = assetPath to isOverlayMode
                pageLoaded = false
                pushedState.vib = null
                pushedState.statusKey = null
                loadUrl(baseLoadUrl)
            }
        },
        update = { webView ->
            val currentKey = webView.tag as? Pair<*, *>
            val desiredKey = assetPath to isOverlayMode
            if (currentKey != desiredKey) {
                webView.tag = desiredKey
                pageLoaded = false
                pushedState.vib = null
                pushedState.statusKey = null
                webView.loadUrl(targetUrl)
            } else if (pageLoaded) {
                if (pushedState.vib != vibrationEnabled) {
                    pushedState.vib = vibrationEnabled
                    pushJsVib(webView, vibrationEnabled)
                }
                val desiredStatus = statusText to statusClass
                if (pushedState.statusKey != desiredStatus) {
                    pushedState.statusKey = desiredStatus
                    pushJsStatus(webView, statusText, statusClass)
                }
            }
        },
        onRelease = { webView ->
            runCatching {
                webView.removeJavascriptInterface("AndroidNativePad")
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.clearHistory()
                webView.destroy()
            }
        }
    )
}
