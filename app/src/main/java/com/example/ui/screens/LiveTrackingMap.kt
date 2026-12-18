package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.LocationWebSocketManager
import com.example.data.WsConnectionState
import com.example.localization.AppStrings
import com.example.model.ServiceBooking
import com.example.model.TechnicianLocationPacket
import com.example.ui.components.dialPhone
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.util.Locale
import kotlin.math.abs

@Composable
fun LiveTrackingDialog(
    booking: ServiceBooking,
    wsState: WsConnectionState,
    wsPacket: TechnicianLocationPacket?,
    strings: AppStrings,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onOpenChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    DisposableEffect(booking.id) {
        onStartTracking()
        onDispose { onStopTracking() }
    }

    val livePacket = if (wsPacket != null && wsPacket.bookingId == booking.id) wsPacket else null
    val techLat = livePacket?.lat ?: if (booking.technicianLat != 0.0) booking.technicianLat else booking.customerLat + 0.015
    val techLng = livePacket?.lng ?: if (booking.technicianLng != 0.0) booking.technicianLng else booking.customerLng + 0.015
    val custLat = booking.customerLat
    val custLng = booking.customerLng

    val distanceKm = LocationWebSocketManager.haversineKm(techLat, techLng, custLat, custLng)
    val etaMin = LocationWebSocketManager.estimateEtaMinutes(distanceKm)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.t("Technician On the Way", "टेक्नीशियन रास्ते में हैं"),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "${booking.technicianName.ifBlank { "Technician" }} • ${booking.serviceName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_tracking_button")) {
                        Icon(Icons.Default.Close, contentDescription = strings.t("Close map", "मैप बंद करें"))
                    }
                }

                Spacer(Modifier.height(10.dp))

                // WebSocket + Distance Telemetry Pill Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val wsColor = when (wsState) {
                        WsConnectionState.CONNECTED -> StatusSuccess
                        WsConnectionState.CONNECTING -> StatusWarning
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val wsText = when (wsState) {
                        WsConnectionState.CONNECTED -> strings.t("WebSocket Live", "WebSocket लाइव")
                        WsConnectionState.CONNECTING -> strings.t("Connecting WS...", "कनेक्ट हो रहा...")
                        WsConnectionState.FALLBACK_SYNC -> strings.t("Realtime Cloud Sync", "रियलटाइम सिंक")
                        WsConnectionState.DISCONNECTED -> strings.t("Live Sync Ready", "लाइव सिंक")
                    }
                    Surface(
                        color = wsColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(wsColor))
                            Spacer(Modifier.width(6.dp))
                            Text(wsText, color = wsColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f km • ~%d min", distanceKm, etaMin),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Interactive Vector Street & Telemetry Map Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    LiveTrackingMapCanvas(
                        techLat = techLat,
                        techLng = techLng,
                        custLat = custLat,
                        custLng = custLng
                    )

                    // Legend Overlay
                    Card(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TwoWheeler, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${booking.technicianName}: ${String.format(Locale.US, "%.4f, %.4f", techLat, techLng)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${strings.t("Your Home", "आपका घर")}: ${String.format(Locale.US, "%.4f, %.4f", custLat, custLng)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Address + Quick Actions
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.GpsFixed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.t("Service Destination", "सेवा पता"), style = MaterialTheme.typography.labelMedium)
                            Text(booking.serviceAddress, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { dialPhone(context, booking.technicianPhone) },
                        modifier = Modifier.weight(1f).testTag("tracking_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.callTech)
                    }
                    Button(
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f).testTag("tracking_chat_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.chat)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTrackingMapCanvas(
    techLat: Double,
    techLng: Double,
    custLat: Double,
    custLng: Double
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val roadColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)

    // Normalize coordinates cleanly into [0.2 .. 0.8] canvas space
    val dLat = (techLat - custLat)
    val dLng = (techLng - custLng)
    val maxSpan = maxOf(abs(dLat), abs(dLng), 0.01) * 1.8

    val rawTechX = (0.5f + (dLng / maxSpan).toFloat() * 0.35f).coerceIn(0.15f, 0.85f)
    val rawTechY = (0.5f - (dLat / maxSpan).toFloat() * 0.35f).coerceIn(0.15f, 0.85f)
    val custXNorm = (0.5f - (dLng / maxSpan).toFloat() * 0.25f).coerceIn(0.2f, 0.8f)
    val custYNorm = (0.5f + (dLat / maxSpan).toFloat() * 0.25f).coerceIn(0.2f, 0.8f)

    val animTechX by animateFloatAsState(targetValue = rawTechX, animationSpec = tween(700), label = "techX")
    val animTechY by animateFloatAsState(targetValue = rawTechY, animationSpec = tween(700), label = "techY")

    val infinite = rememberInfiniteTransition(label = "radar")
    val pulse by infinite.animateFloat(
        initialValue = 16f,
        targetValue = 42f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Draw city block grid
        val cols = 8
        val rows = 10
        for (i in 1 until cols) {
            val x = w * i / cols
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 2f)
        }
        for (j in 1 until rows) {
            val y = h * j / rows
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 2f)
        }
        // Main arterial roads
        drawLine(roadColor, Offset(0f, h * 0.35f), Offset(w, h * 0.65f), strokeWidth = 14f)
        drawLine(roadColor, Offset(w * 0.25f, 0f), Offset(w * 0.72f, h), strokeWidth = 12f)

        val custPos = Offset(w * custXNorm, h * custYNorm)
        val techPos = Offset(w * animTechX, h * animTechY)

        // Route polyline
        drawLine(
            color = primaryColor,
            start = techPos,
            end = custPos,
            strokeWidth = 7f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
        )

        // Customer Destination Pin
        drawCircle(color = primaryColor.copy(alpha = 0.20f), radius = 34f, center = custPos)
        drawCircle(color = primaryColor, radius = 15f, center = custPos)
        drawCircle(color = Color.White, radius = 6f, center = custPos)

        // Technician Live Beacon
        drawCircle(
            color = secondaryColor.copy(alpha = (1f - (pulse - 16f) / 26f).coerceIn(0f, 0.5f)),
            radius = pulse,
            center = techPos,
            style = Stroke(width = 4f)
        )
        drawCircle(color = secondaryColor, radius = 18f, center = techPos)
        drawCircle(color = Color.White, radius = 7f, center = techPos)
    }
}
