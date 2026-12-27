package com.mubashir.vayuflow.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CameraFramingReticleOverlay(
    validationCodeName: String,
    modifier: Modifier = Modifier,
) {
    val isOptimal = validationCodeName == "OK"
    val isWarning = validationCodeName in listOf("NO_FACE_FOUND", "MULTIPLE_FACES_FOUND")

    val strokeColor by animateColorAsState(
        targetValue = when {
            isOptimal -> Color(0xFF69F0AE) // Green
            isWarning -> Color(0xFFFF5252) // Red
            else -> Color(0xFFFFB74D)      // Amber
        },
        animationSpec = tween(500),
        label = "FramingStrokeColor",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // Face Oval Reticle Guide
        val faceOvalCenter = Offset(width * 0.5f, height * 0.38f)
        val faceOvalRadiusX = width * 0.32f
        val faceOvalRadiusY = height * 0.28f

        drawOval(
            color = strokeColor,
            topLeft = Offset(faceOvalCenter.x - faceOvalRadiusX, faceOvalCenter.y - faceOvalRadiusY),
            size = Size(faceOvalRadiusX * 2f, faceOvalRadiusY * 2f),
            style = Stroke(
                width = 5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f),
            ),
        )

        // Upper Chest Box Reticle Guide
        val chestBoxWidth = width * 0.65f
        val chestBoxHeight = height * 0.22f
        val chestBoxLeft = (width - chestBoxWidth) / 2f
        val chestBoxTop = height * 0.70f

        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(chestBoxLeft, chestBoxTop),
            size = Size(chestBoxWidth, chestBoxHeight),
            cornerRadius = CornerRadius(16f, 16f),
            style = Stroke(
                width = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            ),
        )
    }
}

@Composable
fun SmartPositioningGuideChip(
    validationHint: String,
    validationCodeName: String,
    modifier: Modifier = Modifier,
) {
    val (icon, tintColor, containerBg) = getFramingDiagnosticInfo(validationCodeName)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        border = androidx.compose.foundation.BorderStroke(1.dp, tintColor.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(tintColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = if (validationCodeName == "OK") "CAMERA POSITIONING OPTIMAL" else "POSITIONING GUIDE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = tintColor,
                    letterSpacing = 0.8.sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = validationHint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
    }
}

private fun getFramingDiagnosticInfo(codeName: String): Triple<ImageVector, Color, Color> {
    return when (codeName) {
        "OK" -> Triple(
            Icons.Default.CheckCircle,
            Color(0xFF69F0AE),
            Color(0xFF064E3B).copy(alpha = 0.85f)
        )

        "TOO_DARK", "TOO_BRIGHT" -> Triple(
            Icons.Default.Lightbulb,
            Color(0xFFFFB74D),
            Color(0xFF451A03).copy(alpha = 0.85f)
        )

        "CHEST_NOT_VISIBLE" -> Triple(
            Icons.Default.Air,
            Color(0xFFFFB74D),
            Color(0xFF1E293B).copy(alpha = 0.85f)
        )

        "NO_FACE_FOUND", "MULTIPLE_FACES_FOUND" -> Triple(
            Icons.Default.Warning,
            Color(0xFFFF5252),
            Color(0xFF450A0A).copy(alpha = 0.85f)
        )

        else -> Triple(
            Icons.Default.CenterFocusStrong,
            Color(0xFF00E5FF),
            Color(0xFF0F172A).copy(alpha = 0.85f)
        )
    }
}
