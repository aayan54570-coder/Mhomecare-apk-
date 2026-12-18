package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import android.util.Log
import com.example.model.TechnicianLocationPacket
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class WsConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    FALLBACK_SYNC
}

class LocationWebSocketManager(private val appContext: Context) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
    private var webSocket: WebSocket? = null
    private var activeBookingId: String? = null

    private val _wsState = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val wsState: StateFlow<WsConnectionState> = _wsState.asStateFlow()

    private val _incomingLocation = MutableStateFlow<TechnicianLocationPacket?>(null)
    val incomingLocation: StateFlow<TechnicianLocationPacket?> = _incomingLocation.asStateFlow()

    fun connectForBooking(wsUrl: String, bookingId: String) {
        if (activeBookingId == bookingId && webSocket != null) return
        disconnect()
        activeBookingId = bookingId
        val targetUrl = wsUrl.trim().ifBlank { "wss://echo.websocket.events" }
        if (!targetUrl.startsWith("ws://") && !targetUrl.startsWith("wss://")) {
            _wsState.value = WsConnectionState.FALLBACK_SYNC
            return
        }
        _wsState.value = WsConnectionState.CONNECTING
        val request = Request.Builder().url(targetUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _wsState.value = WsConnectionState.CONNECTED
                val joinMsg = JSONObject().apply {
                    put("type", "subscribe")
                    put("bookingId", bookingId)
                    put("timestamp", System.currentTimeMillis())
                }.toString()
                webSocket.send(joinMsg)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    if (json.optString("type") == "tech_location" &&
                        json.optString("bookingId") == activeBookingId
                    ) {
                        _incomingLocation.value = TechnicianLocationPacket(
                            bookingId = json.getString("bookingId"),
                            techUid = json.optString("techUid", ""),
                            lat = json.getDouble("lat"),
                            lng = json.getDouble("lng"),
                            speedKmh = json.optDouble("speedKmh", 22.0),
                            bearing = json.optDouble("bearing", 0.0).toFloat(),
                            source = "WEBSOCKET",
                            timestampMs = json.optLong("timestamp", System.currentTimeMillis())
                        )
                    }
                } catch (_: Exception) {
                    // Ignore non-JSON echo greetings
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w("LocationWS", "WebSocket fallback to Firestore sync: ${t.message}")
                _wsState.value = WsConnectionState.FALLBACK_SYNC
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _wsState.value = WsConnectionState.DISCONNECTED
            }
        })
    }

    fun sendLocationFrame(packet: TechnicianLocationPacket) {
        val payload = JSONObject().apply {
            put("type", "tech_location")
            put("bookingId", packet.bookingId)
            put("techUid", packet.techUid)
            put("lat", packet.lat)
            put("lng", packet.lng)
            put("speedKmh", packet.speedKmh)
            put("bearing", packet.bearing.toDouble())
            put("timestamp", packet.timestampMs)
        }.toString()
        webSocket?.send(payload)
        _incomingLocation.value = packet
    }

    fun disconnect() {
        webSocket?.close(1000, "Tracking stopped")
        webSocket = null
        activeBookingId = null
        _wsState.value = WsConnectionState.DISCONNECTED
    }

    @SuppressLint("MissingPermission")
    fun observeDeviceGps(): Flow<Pair<Double, Double>> = callbackFlow {
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
            .setMinUpdateIntervalMillis(2500L)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    trySend(loc.latitude to loc.longitude)
                }
            }
        }

        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) trySend(loc.latitude to loc.longitude)
            }
            fusedClient.requestLocationUpdates(req, callback, Looper.getMainLooper())
        } catch (e: Exception) {
            Log.w("LocationWS", "GPS updates unavailable: ${e.message}")
        }

        awaitClose {
            try {
                fusedClient.removeLocationUpdates(callback)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            if (lat1 == 0.0 && lng1 == 0.0) return 0.0
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }

        fun estimateEtaMinutes(distanceKm: Double): Int {
            if (distanceKm <= 0.05) return 1
            return ((distanceKm / 26.0) * 60.0).toInt().coerceAtLeast(2)
        }
    }
}
