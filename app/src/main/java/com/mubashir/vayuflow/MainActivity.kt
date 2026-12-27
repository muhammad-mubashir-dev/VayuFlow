package com.mubashir.vayuflow

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.mubashir.vayuflow.ui.ConsentGateScreen
import com.mubashir.vayuflow.ui.SessionRecapData
import com.mubashir.vayuflow.ui.SessionRecapScreen
import com.mubashir.vayuflow.ui.SkyGliderGameScreen
import com.mubashir.vayuflow.ui.theme.VayuFlowTheme

private const val PREFS_NAME = "vayu_flow_prefs"
private const val KEY_CONSENT_GIVEN = "key_consent_given"

enum class AppScreen {
    Consent,
    CameraPermission,
    Dashboard,
    Game,
    Recap
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VayuFlowTheme {
                VayuFlowMainApp()
            }
        }
    }
}

@Composable
fun VayuFlowMainApp() {
    val context = LocalContext.current
    val presageManager = remember { PresageManager() }

    var hasUserConsented by remember {
        mutableStateOf(getStoredConsent(context))
    }

    var isCameraPermissionGranted by remember {
        mutableStateOf(checkCameraPermission(context))
    }

    var lastRecapData by remember {
        mutableStateOf(SessionRecapData())
    }

    var currentScreen by remember {
        mutableStateOf(
            when {
                !hasUserConsented -> AppScreen.Consent
                !isCameraPermissionGranted -> AppScreen.CameraPermission
                else -> AppScreen.Dashboard
            }
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        isCameraPermissionGranted = isGranted
        if (isGranted && hasUserConsented) {
            currentScreen = AppScreen.Dashboard
        }
    }

    when (currentScreen) {
        AppScreen.Consent -> {
            ConsentGateScreen(
                onAgreeAndEnableCamera = {
                    setStoredConsent(context, true)
                    hasUserConsented = true
                    if (!isCameraPermissionGranted) {
                        currentScreen = AppScreen.CameraPermission
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    } else {
                        currentScreen = AppScreen.Dashboard
                    }
                }
            )
        }

        AppScreen.CameraPermission -> {
            CameraPermissionRequiredScreen(
                onRequestPermission = {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onRevokeConsent = {
                    setStoredConsent(context, false)
                    hasUserConsented = false
                    currentScreen = AppScreen.Consent
                }
            )
        }

        AppScreen.Dashboard -> {
            VayuFlowActiveDashboard(
                onStartSession = {
                    currentScreen = AppScreen.Game
                },
                onResetPrivacyConsent = {
                    setStoredConsent(context, false)
                    hasUserConsented = false
                    currentScreen = AppScreen.Consent
                }
            )
        }

        AppScreen.Game -> {
            // Feature 2 & 3 & 4: Biofeedback Sky-Glider Game + Framing Guide + Session Stop
            SkyGliderGameScreen(
                presageManager = presageManager,
                onBackToHome = {
                    currentScreen = AppScreen.Dashboard
                },
                onSessionEnded = { recap ->
                    lastRecapData = recap
                    currentScreen = AppScreen.Recap
                }
            )
        }

        AppScreen.Recap -> {
            // Feature 4: 60-Second In-Memory Session Recap
            SessionRecapScreen(
                recapData = lastRecapData,
                onStartNewSession = {
                    currentScreen = AppScreen.Game
                },
                onReturnToHome = {
                    currentScreen = AppScreen.Dashboard
                }
            )
        }
    }
}

@Composable
fun CameraPermissionRequiredScreen(
    onRequestPermission: () -> Unit,
    onRevokeConsent: () -> Unit,
) {
    val darkBgGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0D1B2A),
            Color(0xFF1B263B),
            Color(0xFF0D1B2A)
        )
    )

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(darkBgGradient)
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5FF).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Camera Permission Needed",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Camera access allows VayuFlow to track your breathing rhythm and vital signals using the front camera.",
                    fontSize = 14.sp,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E5FF)
                    )
                ) {
                    Text(
                        text = "Grant Camera Permission",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0D1B2A)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onRevokeConsent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Review Privacy Consent Again",
                        fontSize = 14.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
fun VayuFlowActiveDashboard(
    onStartSession: () -> Unit,
    onResetPrivacyConsent: () -> Unit,
) {
    val darkBgGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0D1B2A),
            Color(0xFF1B263B),
            Color(0xFF0D1B2A)
        )
    )

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(darkBgGradient)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header with privacy reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_vayuflow_logo),
                            contentDescription = "Logo",
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "VayuFlow",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    IconButton(onClick = onResetPrivacyConsent) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Privacy Settings",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // On-Device Privacy Active Banner
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF69F0AE).copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF064E3B).copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFF69F0AE),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "ON-DEVICE PRIVACY ACTIVE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF69F0AE),
                                letterSpacing = 0.8.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Camera frames stay in memory and are never saved • Analytics disabled",
                                fontSize = 12.sp,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // How VayuFlow Works Guide Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF1E293B).copy(alpha = 0.85f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "HOW VAYUFLOW WORKS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF),
                            letterSpacing = 1.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        DashboardGuideRow(
                            icon = Icons.Default.Air,
                            title = "1. Breathe & Flow",
                            subtitle = "Position your face and upper chest in view. Slow, steady breathing (6–10 breaths/min) guides your glider through the sky."
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        DashboardGuideRow(
                            icon = Icons.Default.Favorite,
                            title = "2. Calming Biofeedback",
                            subtitle = "Watch the sky shift from restless amber to serene teal as your heart rate variability (HRV) stabilizes."
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        DashboardGuideRow(
                            icon = Icons.Default.RemoveRedEye,
                            title = "3. Hands-Free Controls",
                            subtitle = "Blink to activate your protective shield and clear wind obstacles without touching the screen."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Production-Ready Launch Button
                Button(
                    onClick = onStartSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E5FF)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF0D1B2A),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "START BREATHING SESSION",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0D1B2A)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun DashboardGuideRow(icon: ImageVector, title: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF00E5FF).copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF00E5FF),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = Color(0xFFCBD5E1),
                lineHeight = 17.sp
            )
        }
    }
}

private fun getStoredConsent(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getBoolean(KEY_CONSENT_GIVEN, false)
}

private fun setStoredConsent(context: Context, value: Boolean) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit {
        putBoolean(KEY_CONSENT_GIVEN, value)
    }
}

private fun checkCameraPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}

@Preview(showBackground = true)
@Composable
fun ConsentGateScreenPreviewInMain() {
    VayuFlowTheme {
        ConsentGateScreen(onAgreeAndEnableCamera = {})
    }
}
