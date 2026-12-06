package com.example.sabotage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DosisFontFamily
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PressStart2PFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SabotageOverlay(
    activeSabotage: ActiveSabotageEvent?,
    mirrorBitmap: ImageBitmap?,
    nextWarningSeconds: Int?,
    elapsedMs: Long,
    sabotagesSurvived: Int,
    lives: Int,
    maxLives: Int,
    world: Int,
    gameScoreGained: Int,
    finalResult: SabotageFinalResult?,
    canConfigureStartPoint: Boolean = false,
    hasSavedStartPoint: Boolean = false,
    startPointToast: String? = null,
    onSaveStartPoint: () -> Unit = {},
    onTriggerManualSabotage: () -> Unit,
    onRetryRun: () -> Unit,
    onExitToChallenges: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeType = activeSabotage?.type

    Box(modifier = modifier.fillMaxSize()) {
        // 1. PixelCopy Mirror Distortion Layer (keeps exact 1:1 game viewport size & aspect ratio)
        if (finalResult == null && activeSabotage != null && activeType != null && activeType.needsPixelMirror) {
            PixelCopySabotageLayer(
                type = activeType,
                mirrorBitmap = mirrorBitmap
            )
        }

        // 2. Native Compose Overlay Effects (Flashlight blackout & Confetti/Emojis)
        if (finalResult == null && activeSabotage != null) {
            when (activeType) {
                SabotageType.FLASHLIGHT -> FlashlightBlackoutLayer(eventId = activeSabotage.id)
                SabotageType.CONFETTI_EMOJIS -> ConfettiAndEmojiStormLayer(eventId = activeSabotage.id)
                SabotageType.EARTHQUAKE -> EarthquakeWarningBorderLayer()
                else -> Unit
            }
        }

        // 3. Cartoon Arcade Top HUD (Sabotajes + Reloj Dorado + Vidas) & Bottom "Hacer Sabotaje" button
        if (finalResult == null) {
            SabotageCartoonHud(
                activeSabotage = activeSabotage,
                nextWarningSeconds = nextWarningSeconds,
                elapsedMs = elapsedMs,
                sabotagesSurvived = sabotagesSurvived,
                lives = lives,
                maxLives = maxLives,
                canConfigureStartPoint = canConfigureStartPoint,
                hasSavedStartPoint = hasSavedStartPoint,
                startPointToast = startPointToast,
                onSaveStartPoint = onSaveStartPoint,
                onTriggerManualSabotage = onTriggerManualSabotage
            )
        }

        // 4. End-of-Level Score & Rank Overlay
        AnimatedVisibility(
            visible = finalResult != null,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.92f, animationSpec = tween(260)),
            exit = fadeOut(tween(180))
        ) {
            finalResult?.let { result ->
                SabotageResultOverlay(
                    result = result,
                    onRetry = onRetryRun,
                    onExit = onExitToChallenges
                )
            }
        }
    }
}

@Composable
private fun PixelCopySabotageLayer(
    type: SabotageType,
    mirrorBitmap: ImageBitmap?
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sabotage_mirror_fx")
    val shakePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 190, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "quake_phase"
    )

    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (mirrorBitmap != null) {
            // ContentScale.FillBounds over exact proportional capture keeps the game frame 100% identical in size
            Image(
                bitmap = mirrorBitmap,
                contentDescription = type.title,
                contentScale = ContentScale.FillBounds,
                colorFilter = if (type == SabotageType.GRAYSCALE_CRT) grayscaleFilter else null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        when (type) {
                            SabotageType.UPSIDE_DOWN -> {
                                rotationZ = 180f
                            }
                            SabotageType.MIRROR_WORLD -> {
                                scaleX = -1f
                            }
                            SabotageType.EARTHQUAKE -> {
                                translationX = sin(shakePhase * 3f) * 22f
                                translationY = cos(shakePhase * 5f) * 16f
                                rotationZ = sin(shakePhase * 2f) * 2.2f
                                scaleX = 1.03f
                                scaleY = 1.03f
                            }
                            SabotageType.GRAYSCALE_CRT -> {
                                scaleX = 1.0f
                            }
                            else -> Unit
                        }
                    }
            )
        }

        if (type == SabotageType.GRAYSCALE_CRT) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                var y = 0f
                while (y < size.height) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.28f),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, 2.5f)
                    )
                    y += 7f
                }
            }
        }
    }
}

@Composable
private fun FlashlightBlackoutLayer(eventId: Long) {
    var timeSec by remember(eventId) { mutableFloatStateOf(0f) }
    LaunchedEffect(eventId) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { frameNs ->
                timeSec = ((frameNs - startNs) / 1_000_000_000f)
            }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        drawRect(color = Color(0xFA030509))

        val cx = size.width * (0.5f + 0.34f * sin(timeSec * 1.45f) + 0.08f * cos(timeSec * 3.1f))
        val cy = size.height * (0.52f + 0.28f * cos(timeSec * 1.15f + 0.8f))
        val baseRadius = minOf(size.width, size.height) * 0.23f
        val pulseRadius = baseRadius * (1f + 0.06f * sin(timeSec * 7.5f))

        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.Black,
                0.72f to Color.Black,
                1.0f to Color.Transparent,
                center = Offset(cx, cy),
                radius = pulseRadius * 1.25f
            ),
            radius = pulseRadius * 1.25f,
            center = Offset(cx, cy),
            blendMode = BlendMode.DstOut
        )

        drawCircle(
            brush = Brush.radialGradient(
                0.65f to Color.Transparent,
                0.86f to Color(0x55FDE047),
                1.0f to Color.Transparent,
                center = Offset(cx, cy),
                radius = pulseRadius * 1.32f
            ),
            radius = pulseRadius * 1.32f,
            center = Offset(cx, cy)
        )
    }
}

private data class ConfettiPiece(
    val xFraction: Float,
    val startY: Float,
    val speed: Float,
    val driftFreq: Float,
    val driftAmp: Float,
    val widthPx: Float,
    val heightPx: Float,
    val spinSpeed: Float,
    val color: Color
)

private data class FloatingEmoji(
    val emoji: String,
    val xFraction: Float,
    val startY: Float,
    val speed: Float,
    val swayAmp: Float,
    val scale: Float,
    val rotSpeed: Float
)

@Composable
private fun ConfettiAndEmojiStormLayer(eventId: Long) {
    val confettiColors = remember {
        listOf(
            Color(0xFFEF4444),
            Color(0xFFFACC15),
            Color(0xFF22C55E),
            Color(0xFF38BDF8),
            Color(0xFFEC4899),
            Color(0xFFA855F7)
        )
    }
    val emojisPalette = remember {
        listOf("🍄", "⭐", "🎉", "🔥", "🐢", "🤪", "🪙", "💥", "🎈", "👾")
    }

    val pieces = remember(eventId) {
        val rng = Random(eventId)
        List(52) {
            ConfettiPiece(
                xFraction = rng.nextFloat(),
                startY = rng.nextFloat() * -1.1f,
                speed = 0.28f + rng.nextFloat() * 0.44f,
                driftFreq = 2f + rng.nextFloat() * 3.5f,
                driftAmp = 14f + rng.nextFloat() * 28f,
                widthPx = 10f + rng.nextFloat() * 14f,
                heightPx = 18f + rng.nextFloat() * 20f,
                spinSpeed = 140f + rng.nextFloat() * 260f,
                color = confettiColors[it % confettiColors.size]
            )
        }
    }

    val emojis = remember(eventId) {
        val rng = Random(eventId + 77L)
        List(18) {
            FloatingEmoji(
                emoji = emojisPalette[it % emojisPalette.size],
                xFraction = 0.06f + rng.nextFloat() * 0.88f,
                startY = rng.nextFloat() * -0.9f,
                speed = 0.22f + rng.nextFloat() * 0.30f,
                swayAmp = 18f + rng.nextFloat() * 36f,
                scale = 1.0f + rng.nextFloat() * 0.6f,
                rotSpeed = (rng.nextFloat() - 0.5f) * 180f
            )
        }
    }

    var t by remember(eventId) { mutableFloatStateOf(0f) }
    LaunchedEffect(eventId) {
        val startNs = System.nanoTime()
        while (true) {
            withFrameNanos { frameNs ->
                t = ((frameNs - startNs) / 1_000_000_000f)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            pieces.forEach { p ->
                val progress = ((p.startY + t * p.speed) % 1.25f + 1.25f) % 1.25f - 0.12f
                val px = p.xFraction * wPx + sin(t * p.driftFreq + p.xFraction * 10f) * p.driftAmp
                val py = progress * hPx
                val angle = t * p.spinSpeed
                rotate(degrees = angle, pivot = Offset(px, py)) {
                    drawRect(
                        color = p.color,
                        topLeft = Offset(px - p.widthPx / 2f, py - p.heightPx / 2f),
                        size = Size(p.widthPx, p.heightPx)
                    )
                }
            }
        }

        emojis.forEachIndexed { idx, item ->
            val progress = ((item.startY + t * item.speed) % 1.25f + 1.25f) % 1.25f - 0.12f
            val px = (item.xFraction * wPx + cos(t * 2.1f + idx) * item.swayAmp).roundToInt()
            val py = (progress * hPx).roundToInt()
            Text(
                text = item.emoji,
                fontSize = (30f * item.scale).sp,
                modifier = Modifier
                    .offset { IntOffset(px, py) }
                    .graphicsLayer { rotationZ = t * item.rotSpeed }
            )
        }
    }
}

@Composable
private fun EarthquakeWarningBorderLayer() {
    val inf = rememberInfiniteTransition(label = "quake_border")
    val alpha by inf.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(150), RepeatMode.Reverse),
        label = "quake_alpha"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(6.dp, Color(0xFFF97316).copy(alpha = alpha))
    )
}

@Composable
private fun SabotageCartoonHud(
    activeSabotage: ActiveSabotageEvent?,
    nextWarningSeconds: Int?,
    elapsedMs: Long,
    sabotagesSurvived: Int,
    lives: Int,
    maxLives: Int,
    canConfigureStartPoint: Boolean,
    hasSavedStartPoint: Boolean,
    startPointToast: String?,
    onSaveStartPoint: () -> Unit,
    onTriggerManualSabotage: () -> Unit
) {
    var remainingMs by remember(activeSabotage?.id) {
        mutableLongStateOf(activeSabotage?.durationMs ?: 0L)
    }

    LaunchedEffect(activeSabotage?.id) {
        val ev = activeSabotage ?: return@LaunchedEffect
        while (true) {
            val left = (ev.durationMs - (System.currentTimeMillis() - ev.startedAtMs)).coerceAtLeast(0L)
            remainingMs = left
            if (left <= 0L) break
            delay(50)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        val isCompact = maxWidth < 680.dp
        val widgetScale = if (isCompact) 0.72f else 1.0f

        // Top Row: Sabotajes Card (Left) + Golden Stopwatch (Center) + Vidas Card (Right)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Left: Sabotajes Counter Panel (679x383 aspect 1.773)
                BoxWithConstraints(
                    modifier = Modifier
                        .height((84f * widgetScale).dp)
                        .aspectRatio(679f / 383f)
                        .testTag("sabotage_hud_telemetry")
                ) {
                    val panelW = maxWidth
                    val panelH = maxHeight
                    Image(
                        painter = painterResource(id = R.drawable.hud_sabotage_panel_bg),
                        contentDescription = "Contador de sabotajes",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    val counterText = if (sabotagesSurvived <= 3) "$sabotagesSurvived / 3" else "$sabotagesSurvived"
                    val fontSizeSp = (if (isCompact) 17f else 23f).sp

                    // Dynamic counter positioned inside the red glossy pill (center x=0.688, y=0.715)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(
                                x = panelW * 0.485f,
                                y = panelH * 0.575f
                            )
                            .size(width = panelW * 0.406f, height = panelH * 0.285f)
                    ) {
                        OutlinedCartoonText(
                            text = counterText,
                            fontSize = fontSizeSp,
                            fillColor = Color.White,
                            strokeColor = Color(0xFF4A1803),
                            strokeWidthPx = if (isCompact) 4.5f else 6.5f
                        )
                    }
                }

                // 2. Center: Golden Stopwatch Timer (691x401 aspect 1.723)
                BoxWithConstraints(
                    modifier = Modifier
                        .height((92f * widgetScale).dp)
                        .aspectRatio(691f / 401f)
                        .testTag("sabotage_hud_timer")
                ) {
                    val watchW = maxWidth
                    val watchH = maxHeight
                    Image(
                        painter = painterResource(id = R.drawable.hud_timer_watch),
                        contentDescription = "Cronómetro de partida",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(
                                x = watchW * 0.23f,
                                y = watchH * 0.398f
                            )
                            .size(width = watchW * 0.54f, height = watchH * 0.34f)
                    ) {
                        Text(
                            text = SabotageScoring.formatDuration(elapsedMs),
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = DosisFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = (if (isCompact) 21f else 28f).sp,
                                color = Color(0xFF4A2005),
                                textAlign = TextAlign.Center
                            )
                        )
                    }
                }

                // 3. Right: Vidas Panel with live Red & Grey Hearts (642x326 aspect 1.969)
                BoxWithConstraints(
                    modifier = Modifier
                        .height((76f * widgetScale).dp)
                        .aspectRatio(642f / 326f)
                        .testTag("sabotage_hud_lives")
                ) {
                    val vW = maxWidth
                    val vH = maxHeight
                    Image(
                        painter = painterResource(id = R.drawable.hud_vidas_panel_bg),
                        contentDescription = "Vidas restantes",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    val displaySlots = maxLives.coerceIn(3, 4)
                    val filledHearts = lives.coerceIn(0, displaySlots)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (displaySlots == 4) 2.dp else 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .offset(
                                x = vW * 0.398f,
                                y = vH * 0.495f
                            )
                            .size(width = vW * 0.525f, height = vH * 0.35f)
                    ) {
                        for (i in 0 until displaySlots) {
                            val isAlive = i < filledHearts
                            Image(
                                painter = painterResource(
                                    id = if (isAlive) R.drawable.hud_heart_red else R.drawable.hud_heart_grey
                                ),
                                contentDescription = if (isAlive) "Vida activa" else "Vida perdida",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }

            // Active Sabotage Banner OR Warning Pill directly under stopwatch
            if (activeSabotage != null) {
                val pct = (remainingMs.toFloat() / activeSabotage.durationMs.toFloat()).coerceIn(0f, 1f)
                val secText = String.format("%.1fs", remainingMs / 1000f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .widthIn(min = 250.dp, max = 380.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE60B0F1A))
                        .border(2.dp, activeSabotage.type.badgeColor, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("sabotage_active_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = activeSabotage.type.emoji, fontSize = 18.sp)
                        Text(
                            text = activeSabotage.type.title,
                            style = TextStyle(
                                fontFamily = PressStart2PFontFamily,
                                fontSize = 10.sp,
                                color = Color.White
                            )
                        )
                        Text(
                            text = secText,
                            style = TextStyle(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = activeSabotage.type.badgeColor
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pct)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(activeSabotage.type.badgeColor)
                        )
                    }
                }
            } else if (nextWarningSeconds != null && nextWarningSeconds > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xE67F1D1D))
                        .border(1.5.dp, Color(0xFFFCA5A5), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                        .testTag("sabotage_warning_pill")
                ) {
                    Text(
                        text = "⚠️ ¡SABOTAJE EN ${nextWarningSeconds}s!",
                        style = TextStyle(
                            fontFamily = PressStart2PFontFamily,
                            fontSize = 9.sp,
                            color = Color(0xFFFEF08A)
                        )
                    )
                }
            }
        }

        // Transient confirmation toast when account 12344 saves the global start point
        AnimatedVisibility(
            visible = startPointToast != null,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(200)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEB0B1224))
                    .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("sabotage_start_point_toast")
            ) {
                Text(
                    text = startPointToast.orEmpty(),
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = PressStart2PFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFBAE6FD)
                    )
                )
            }
        }

        // Bottom Center: Cartoon "Hacer Sabotaje" button + Account 12344 "Fijar Inicio" button
        var isPressed by remember { mutableStateOf(false) }
        val btnScale by animateFloatAsState(
            targetValue = if (isPressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
            label = "btn_sab_scale"
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .height((56f * widgetScale).dp)
                    .aspectRatio(933f / 241f)
                    .graphicsLayer {
                        scaleX = btnScale
                        scaleY = btnScale
                    }
                    .focusProperties { canFocus = false }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isPressed = true
                                tryAwaitRelease()
                                isPressed = false
                            },
                            onTap = {
                                onTriggerManualSabotage()
                            }
                        )
                    }
                    .testTag("btn_hud_trigger_sabotage")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hud_btn_hacer_sabotaje),
                    contentDescription = "Hacer Sabotaje",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (canConfigureStartPoint) {
                var isStartPressed by remember { mutableStateOf(false) }
                val startBtnScale by animateFloatAsState(
                    targetValue = if (isStartPressed) 0.93f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
                    label = "btn_sab_start_scale"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .height((48f * widgetScale).coerceAtLeast(48f).dp)
                        .graphicsLayer {
                            scaleX = startBtnScale
                            scaleY = startBtnScale
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                if (hasSavedStartPoint) {
                                    listOf(Color(0xFF0EA5E9), Color(0xFF0369A1))
                                } else {
                                    listOf(Color(0xFFF59E0B), Color(0xFFB45309))
                                }
                            )
                        )
                        .border(
                            width = 2.dp,
                            color = if (hasSavedStartPoint) Color(0xFFBAE6FD) else Color(0xFFFEF08A),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .focusProperties { canFocus = false }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isStartPressed = true
                                    tryAwaitRelease()
                                    isStartPressed = false
                                },
                                onTap = {
                                    onSaveStartPoint()
                                }
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("btn_sabotage_save_start_point")
                ) {
                    Text(
                        text = if (hasSavedStartPoint) "💾 ACTUALIZAR INICIO" else "💾 FIJAR INICIO",
                        maxLines = 1,
                        style = TextStyle(
                            fontFamily = PressStart2PFontFamily,
                            fontSize = (9f * widgetScale).coerceAtLeast(8f).sp,
                            color = Color.White
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun OutlinedCartoonText(
    text: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fillColor: Color,
    strokeColor: Color,
    strokeWidthPx: Float
) {
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = text,
            maxLines = 1,
            style = TextStyle(
                fontFamily = DosisFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize,
                color = strokeColor,
                drawStyle = Stroke(
                    width = strokeWidthPx,
                    join = StrokeJoin.Round
                )
            )
        )
        Text(
            text = text,
            maxLines = 1,
            style = TextStyle(
                fontFamily = DosisFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize,
                color = fillColor
            )
        )
    }
}

@Composable
private fun SabotageResultOverlay(
    result: SabotageFinalResult,
    onRetry: () -> Unit,
    onExit: () -> Unit
) {
    val retryFocusRequester = remember { FocusRequester() }
    val backFocusRequester = remember { FocusRequester() }
    var retryFocused by remember { mutableStateOf(false) }
    var backFocused by remember { mutableStateOf(false) }

    LaunchedEffect(result) {
        delay(120)
        runCatching { retryFocusRequester.requestFocus() }
    }

    val rankColor = when (result.rank) {
        "S+" -> Color(0xFFFACC15)
        "S" -> Color(0xFFFB923C)
        "A" -> Color(0xFF4ADE80)
        "B" -> Color(0xFF38BDF8)
        else -> Color(0xFFF87171)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE005070E))
            .padding(24.dp)
            .testTag("sabotage_result_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF171E31), Color(0xFF0B101B))
                    )
                )
                .border(2.dp, rankColor.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
                .padding(horizontal = 28.dp, vertical = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (result.isVictory) Color(0x3322C55E) else Color(0x33EF4444)
                        )
                        .border(
                            1.dp,
                            if (result.isVictory) Color(0xFF4ADE80) else Color(0xFFF87171),
                            CircleShape
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (result.isVictory) "🏁 ¡NIVEL COMPLETADO!" else "💀 GAME OVER · CAOS TOTAL",
                        style = TextStyle(
                            fontFamily = PressStart2PFontFamily,
                            fontSize = 10.sp,
                            color = if (result.isVictory) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                        )
                    )
                }

                if (result.isNewRecord) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x33FACC15))
                            .border(1.dp, Color(0xFFFACC15), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "🏆 ¡NUEVO RÉCORD!",
                            style = TextStyle(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                color = Color(0xFFFDE047)
                            )
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x80070B14))
                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(rankColor.copy(alpha = 0.35f), Color(0xFF0E1422))
                            )
                        )
                        .border(3.dp, rankColor, CircleShape)
                ) {
                    Text(
                        text = result.rank,
                        style = TextStyle(
                            fontFamily = DosisFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 40.sp,
                            color = rankColor
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = result.rankTitle,
                        style = TextStyle(
                            fontFamily = PressStart2PFontFamily,
                            fontSize = 12.sp,
                            color = rankColor
                        )
                    )
                    Text(
                        text = "${result.totalScore} PTS INSERT COINS",
                        style = TextStyle(
                            fontFamily = DosisFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 30.sp,
                            color = Color.White
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Mejor marca",
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tu mejor marca: ${result.bestRecord} pts",
                            style = TextStyle(
                                fontFamily = NunitoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFFCBD5E1)
                            )
                        )
                    }
                }
            }

            Text(
                text = result.verdict,
                style = TextStyle(
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color(0xFFE2E8F0),
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ResultMetricTile(
                    label = "Tiempo",
                    value = SabotageScoring.formatDuration(result.elapsedMs),
                    accent = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f)
                )
                ResultMetricTile(
                    label = "Sabotajes",
                    value = "${result.sabotagesSurvived}",
                    accent = Color(0xFFFB7185),
                    modifier = Modifier.weight(1f)
                )
                ResultMetricTile(
                    label = "Vidas perdidas",
                    value = "${result.livesLost}",
                    accent = Color(0xFFFACC15),
                    modifier = Modifier.weight(1f)
                )
                ResultMetricTile(
                    label = "Pts cartucho",
                    value = "+${result.gameScoreGained}",
                    accent = Color(0xFF4ADE80),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF22C55E))
                        .then(
                            if (retryFocused) Modifier.border(3.dp, Color.White, RoundedCornerShape(16.dp))
                            else Modifier.border(1.5.dp, Color(0xFF86EFAC), RoundedCornerShape(16.dp))
                        )
                        .focusRequester(retryFocusRequester)
                        .focusProperties { right = backFocusRequester }
                        .onFocusChanged { retryFocused = it.isFocused }
                        .focusable()
                        .clickable { onRetry() }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .testTag("btn_sabotage_retry")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reintentar reto",
                            tint = Color(0xFF052E16),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "REINTENTAR RETO",
                            style = TextStyle(
                                fontFamily = PressStart2PFontFamily,
                                fontSize = 10.sp,
                                color = Color(0xFF052E16)
                            )
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1E293B))
                        .then(
                            if (backFocused) Modifier.border(3.dp, Color.White, RoundedCornerShape(16.dp))
                            else Modifier.border(1.5.dp, Color(0xFF64748B), RoundedCornerShape(16.dp))
                        )
                        .focusRequester(backFocusRequester)
                        .focusProperties { left = retryFocusRequester }
                        .onFocusChanged { backFocused = it.isFocused }
                        .focusable()
                        .clickable { onExit() }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .testTag("btn_sabotage_back")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a Retos",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "VOLVER A RETOS",
                            style = TextStyle(
                                fontFamily = PressStart2PFontFamily,
                                fontSize = 10.sp,
                                color = Color.White
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x660F172A))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp)
    ) {
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = DosisFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = accent
            )
        )
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        )
    }
}
