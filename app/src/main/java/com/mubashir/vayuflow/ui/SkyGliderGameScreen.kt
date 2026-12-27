package com.mubashir.vayuflow.ui

import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.mubashir.vayuflow.PresageManager
import kotlinx.coroutines.delay
import kotlin.math.sin

data class WindObstacle(
    val id: Long,
    var x: Float,
    val y: Float,
    val size: Float,
    val speed: Float,
    var isDestroyed: Boolean = false,
)

@Composable
fun SkyGliderGameScreen(
    presageManager: PresageManager,
    onBackToHome: () -> Unit,
) {
    val vitalsState by presageManager.uiState.collectAsState()

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    // Baseline Vitals
    var baselineHrv by remember { mutableFloatStateOf(40f) }

    // Shield state
    var shieldActiveRemainingMs by remember { mutableLongStateOf(0L) }
    var lastProcessedBlinkCount by remember { mutableIntStateOf(0) }

    // Game Variables
    var gameScore by remember { mutableFloatStateOf(0f) }
    var calmMultiplier by remember { mutableFloatStateOf(1.0f) }
    var obstaclesDeflectedCount by remember { mutableIntStateOf(0) }

    val obstacles = remember { mutableStateListOf<WindObstacle>() }

    // Initialize Presage Manager with PreviewView
    DisposableEffect(Unit) {
        onDispose {
            presageManager.stop()
        }
    }

    // Process Blink Detection from Presage SDK
    LaunchedEffect(vitalsState.blinkCount) {
        if (vitalsState.blinkCount > lastProcessedBlinkCount) {
            lastProcessedBlinkCount = vitalsState.blinkCount
            shieldActiveRemainingMs = 1800L // Activate shield for 1.8 seconds
        }
    }

    // Shield Timer countdown
    LaunchedEffect(shieldActiveRemainingMs) {
        if (shieldActiveRemainingMs > 0) {
            delay(100)
            shieldActiveRemainingMs = (shieldActiveRemainingMs - 100).coerceAtLeast(0)
        }
    }

    // Dynamic Cadence Calculation & Calm Multiplier
    val currentBreathingRate = vitalsState.breathingRate ?: 8.0f
    val isSlowBreathing = currentBreathingRate in 6.0f..10.0f

    LaunchedEffect(isSlowBreathing) {
        while (true) {
            delay(1000)
            if (isSlowBreathing) {
                calmMultiplier = (calmMultiplier + 0.15f).coerceAtMost(3.5f)
                gameScore += 10f * calmMultiplier
            } else {
                calmMultiplier = (calmMultiplier - 0.05f).coerceAtLeast(1.0f)
                gameScore += 5f
            }
        }
    }

    // Sky Color Theme Shifting (Amber -> Azure -> Teal)
    val targetHrv = vitalsState.hrvRmssd ?: baselineHrv
    val hrvRatio = (targetHrv / baselineHrv).coerceIn(0.5f, 2.0f)

    val topSkyColor by animateColorAsState(
        targetValue = when {
            hrvRatio >= 1.2f && isSlowBreathing -> Color(0xFF042F2C) // Serene Teal
            isSlowBreathing -> Color(0xFF0B192C)                   // Neutral Azure
            else -> Color(0xFF3A1C00)                               // Restless Amber
        },
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "TopSkyColor",
    )

    val bottomSkyColor by animateColorAsState(
        targetValue = when {
            hrvRatio >= 1.2f && isSlowBreathing -> Color(0xFF0D9488) // Bright Cyan-Teal
            isSlowBreathing -> Color(0xFF1E3A8A)                   // Deep Blue
            else -> Color(0xFF9A3412)                               // Warm Amber
        },
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "BottomSkyColor",
    )

    val fogOpacity by animateFloatAsState(
        targetValue = if (isSlowBreathing) 0.08f else 0.40f,
        animationSpec = tween(1000),
        label = "FogOpacity",
    )

    // Main Game Loop for Canvas Obstacles & Glider
    var frameTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var obstacleIdCounter = 0L
        while (true) {
            delay(16) // ~60 FPS
            frameTime += 0.016f

            // Spawn obstacles
            if (frameTime > 2.0f) {
                frameTime = 0f
                if (obstacles.size < 5) {
                    obstacleIdCounter++
                    obstacles.add(
                        WindObstacle(
                            id = obstacleIdCounter,
                            x = 1000f,
                            y = (150..650).random().toFloat(),
                            size = (30..50).random().toFloat(),
                            speed = (40..80).random() / 10f,
                        )
                    )
                }
            }

            // Move obstacles
            val iterator = obstacles.iterator()
            while (iterator.hasNext()) {
                val obs = iterator.next()
                obs.x -= obs.speed
                if (obs.x < -100f) {
                    iterator.remove()
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Biofeedback Dynamic Sky Canvas Background
            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                val width = size.width
                val height = size.height

                // Sky Gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topSkyColor, bottomSkyColor)
                    ),
                    size = size,
                )

                // Fog Layer (Fades away with slow 6-10 BPM breathing)
                drawRect(
                    color = Color.White.copy(alpha = fogOpacity),
                    size = size,
                )

                // Calm Ring pulse around Glider position
                val chestWaveOffset = vitalsState.latestChestWave
                val gliderY = (height * 0.45f) + (sin(frameTime * 3f + chestWaveOffset) * 60f)
                val gliderX = width * 0.25f

                // HRV Calm Ring
                val calmRingRadius = 70f + (hrvRatio * 25f) + (sin(frameTime * 4f) * 8f)
                drawCircle(
                    color = Color(0xFF00E5FF).copy(alpha = (0.25f * calmMultiplier / 3.5f).coerceIn(0.1f, 0.6f)),
                    radius = calmRingRadius,
                    center = Offset(gliderX, gliderY),
                    style = Stroke(width = 4f),
                )

                // Shield Aura (if active via blink)
                if (shieldActiveRemainingMs > 0) {
                    drawCircle(
                        color = Color(0xFF69F0AE).copy(alpha = 0.5f),
                        radius = 110f,
                        center = Offset(gliderX, gliderY),
                    )
                    drawCircle(
                        color = Color(0xFF00E5FF),
                        radius = 110f,
                        center = Offset(gliderX, gliderY),
                        style = Stroke(width = 6f),
                    )
                }

                // Render Wind Obstacles & Shield Collisions
                for (obs in obstacles) {
                    if (!obs.isDestroyed) {
                        val obsOffset = Offset(obs.x, obs.y)
                        val dx = obs.x - gliderX
                        val dy = obs.y - gliderY
                        val distanceSq = dx * dx + dy * dy

                        // Collision with shield
                        if (shieldActiveRemainingMs > 0 && distanceSq < 130f * 130f) {
                            obs.isDestroyed = true
                            obstaclesDeflectedCount++
                            gameScore += 50f
                        } else {
                            // Draw Wind Obstacle Cloud / Gust
                            drawCircle(
                                color = Color.White.copy(alpha = 0.6f),
                                radius = obs.size,
                                center = obsOffset,
                            )
                            drawCircle(
                                color = Color(0xFFFFB74D).copy(alpha = 0.4f),
                                radius = obs.size * 0.7f,
                                center = obsOffset,
                            )
                        }
                    }
                }

                // Draw Sky-Glider
                val gliderPath = Path().apply {
                    moveTo(gliderX + 35f, gliderY)
                    lineTo(gliderX - 30f, gliderY - 20f)
                    lineTo(gliderX - 15f, gliderY)
                    lineTo(gliderX - 30f, gliderY + 20f)
                    close()
                }

                drawPath(
                    path = gliderPath,
                    color = Color(0xFF00E5FF),
                )
                drawPath(
                    path = gliderPath,
                    color = Color.White,
                    style = Stroke(width = 3f),
                )
            }

            // 2. Embedded CameraX PIP Window (Top Right)
            Box(
                modifier = Modifier
                    .padding(top = 16.dp, end = 16.dp)
                    .size(width = 110.dp, height = 145.dp)
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0D1B2A))
                    .border(2.dp, Color(0xFF00E5FF), RoundedCornerShape(16.dp))
                    .shadow(8.dp, RoundedCornerShape(16.dp)),
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { preview ->
                            previewViewRef = preview
                            presageManager.start(ctx, preview)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // PIP Camera Label
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.6f))
                        .align(Alignment.BottomCenter)
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Camera Feed",
                        fontSize = 10.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // 3. Top HUD Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 16.dp, end = 135.dp)
                    .align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBackToHome,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF1E293B).copy(alpha = 0.85f)),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0F172A).copy(alpha = 0.85f),
                    ),
                    border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Calm Multiplier: ",
                            fontSize = 11.sp,
                            color = Color(0xFFCBD5E1),
                        )
                        Text(
                            text = "%.1fx".format(calmMultiplier),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF),
                        )
                    }
                }
            }

            // 4. Live Vitals Biofeedback Card (Bottom)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0F172A).copy(alpha = 0.92f),
                    ),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "LIVE BIOFEEDBACK METRICS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8),
                                letterSpacing = 1.sp,
                            )

                            // Hands-Free Trigger Button / Blink Shield Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (shieldActiveRemainingMs > 0) Color(0xFF059669) else Color(
                                            0xFF0284C7
                                        )
                                    )
                                    .clickable {
                                        shieldActiveRemainingMs = 1800L
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (shieldActiveRemainingMs > 0) Icons.Default.Shield else Icons.Default.RemoveRedEye,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (shieldActiveRemainingMs > 0) "SHIELD ACTIVE" else "BLINK TO SHIELD",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Live Vitals Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Breathing Cadence
                            VitalBox(
                                icon = Icons.Default.Air,
                                label = "Breathing",
                                value = "%.1f BPM".format(currentBreathingRate),
                                statusText = if (isSlowBreathing) "Calm (6-10)" else "Adjust Pace",
                                isOptimal = isSlowBreathing,
                            )

                            // Pulse Rate
                            VitalBox(
                                icon = Icons.Default.Favorite,
                                label = "Pulse Rate",
                                value = if (vitalsState.pulseBpm != null) "%.0f BPM".format(
                                    vitalsState.pulseBpm
                                ) else "-- BPM",
                                statusText = "Live Heart Rate",
                                isOptimal = true,
                            )

                            // HRV
                            VitalBox(
                                icon = Icons.Default.Shield,
                                label = "HRV (RMSSD)",
                                value = if (vitalsState.hrvRmssd != null) "%.0f ms".format(
                                    vitalsState.hrvRmssd
                                ) else "-- ms",
                                statusText = "Autonomic Balance",
                                isOptimal = hrvRatio >= 1.0f,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Framing Hint Banner from SmartSpectra
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = vitalsState.validationHint,
                                fontSize = 11.sp,
                                color = Color(0xFFCBD5E1),
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Non-medical Disclaimer
                        Text(
                            text = "General focus & relaxation biofeedback — not medical advice.",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VitalBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    statusText: String,
    isOptimal: Boolean,
) {
    Column(
        modifier = Modifier
            .width(105.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1E293B))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isOptimal) Color(0xFF00E5FF) else Color(0xFFFFB74D),
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = Color(0xFF94A3B8),
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = statusText,
            fontSize = 10.sp,
            color = if (isOptimal) Color(0xFF69F0AE) else Color(0xFFFFB74D),
        )
    }
}
