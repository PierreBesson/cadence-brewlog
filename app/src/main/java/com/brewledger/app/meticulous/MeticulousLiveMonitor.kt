package com.brewledger.app.meticulous

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Monitors a Meticulous Espresso machine over local Wi-Fi:
 * 1. Connects to Engine.IO v4 / Socket.IO v4 WebSocket (`/socket.io/?EIO=4&transport=websocket`)
 *    for real-time `status` sensor events (pressure, flow, weight, temperature, extracting state).
 * 2. Automatically falls back to lightweight REST polling (`/api/v1/history/current` & `/api/v1/history/last`)
 *    if WebSocket is unavailable, and emits [shotCompletedEvents] whenever an extraction completes.
 */
class MeticulousLiveMonitor(
    private val apiClient: MeticulousApiClient,
    private val wsClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val _liveState = MutableStateFlow(MeticulousLiveState())
    val liveState: StateFlow<MeticulousLiveState> = _liveState.asStateFlow()

    private val _shotCompletedEvents = MutableSharedFlow<String?>(extraBufferCapacity = 4)
    val shotCompletedEvents: SharedFlow<String?> = _shotCompletedEvents.asSharedFlow()

    private var monitorJob: Job? = null
    private var activeWebSocket: WebSocket? = null
    private var wasExtracting: Boolean = false
    private var lastObservedShotId: String? = null
    private var lastWsAttemptMillis: Long = 0L

    fun start(scope: CoroutineScope, baseUrl: String) {
        stop()
        val validBase = apiClient.normalizeAndValidateBaseUrl(baseUrl).getOrElse { err ->
            _liveState.value = MeticulousLiveState(
                status = MeticulousConnectionStatus.ERROR,
                errorMessage = err.message
            )
            return
        }

        _liveState.value = MeticulousLiveState(status = MeticulousConnectionStatus.CONNECTING)

        monitorJob = scope.launch(Dispatchers.IO) {
            // Initial device handshake & baseline last-shot ID
            val deviceInfo = apiClient.getDeviceInfo(validBase).getOrNull()
            if (deviceInfo != null) {
                _liveState.value = _liveState.value.copy(
                    status = MeticulousConnectionStatus.CONNECTED,
                    machineName = deviceInfo.name.ifBlank { deviceInfo.hostname },
                    firmware = deviceInfo.softwareVersion ?: deviceInfo.firmware.orEmpty(),
                    errorMessage = null
                )
            }
            lastObservedShotId = apiClient.getLastShot(validBase).getOrNull()?.id

            lastWsAttemptMillis = System.currentTimeMillis()
            openSocketIo(validBase)

            // Companion polling loop: keeps connection fresh, serves as fallback if WS drops,
            // and automatically re-attempts WebSocket every 15s when the machine wakes back up.
            while (isActive) {
                delay(2_500L)
                if (activeWebSocket == null) {
                    val current = apiClient.getCurrentShot(validBase)
                    if (current.isSuccess) {
                        val now = System.currentTimeMillis()
                        if (now - lastWsAttemptMillis >= WS_RECONNECT_INTERVAL_MILLIS) {
                            lastWsAttemptMillis = now
                            openSocketIo(validBase)
                        }
                        val entry = current.getOrNull()
                        if (entry != null) {
                            val latest = entry.data?.lastOrNull()
                            wasExtracting = true
                            _liveState.value = _liveState.value.copy(
                                status = MeticulousConnectionStatus.EXTRACTING,
                                activeProfileName = entry.profile?.name ?: entry.name,
                                pressureBar = latest?.shot?.pressure ?: 0.0,
                                flowMlPerSec = latest?.shot?.gravimetricFlow ?: latest?.shot?.flow ?: 0.0,
                                weightGrams = latest?.shot?.weight ?: 0.0,
                                temperatureC = latest?.shot?.temperature ?: entry.profile?.temperature ?: 0.0,
                                elapsedSeconds = (latest?.time ?: 0L) / 1000.0,
                                errorMessage = null
                            )
                        } else {
                            val lastShot = apiClient.getLastShot(validBase).getOrNull()
                            val newId = lastShot?.id
                            if (wasExtracting || (newId != null && lastObservedShotId != null && newId != lastObservedShotId)) {
                                wasExtracting = false
                                lastObservedShotId = newId
                                _shotCompletedEvents.tryEmit(newId)
                            } else if (lastObservedShotId == null && newId != null) {
                                lastObservedShotId = newId
                            }
                            _liveState.value = _liveState.value.copy(
                                status = MeticulousConnectionStatus.CONNECTED,
                                errorMessage = null
                            )
                        }
                    } else {
                        _liveState.value = _liveState.value.copy(
                            status = MeticulousConnectionStatus.DISCONNECTED,
                            errorMessage = current.exceptionOrNull()?.message
                        )
                    }
                }
            }
        }
    }

    fun stop(disabled: Boolean = false) {
        monitorJob?.cancel()
        monitorJob = null
        activeWebSocket?.close(1000, "Stopped")
        activeWebSocket = null
        wasExtracting = false
        _liveState.value = MeticulousLiveState(
            status = if (disabled) MeticulousConnectionStatus.DISABLED else MeticulousConnectionStatus.DISCONNECTED
        )
    }

    private fun openSocketIo(validBase: String) {
        val wsUrl = validBase
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/socket.io/?EIO=4&transport=websocket"

        val request = Request.Builder().url(wsUrl).build()
        activeWebSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // Engine.IO server sends "0{...}" on open; we respond with "40" to join default namespace.
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                when {
                    text.startsWith("0") -> {
                        // Engine.IO OPEN -> send Socket.IO CONNECT to default namespace
                        webSocket.send("40")
                    }
                    text == "2" -> {
                        // Engine.IO PING -> PONG
                        webSocket.send("3")
                    }
                    text.startsWith("40") -> {
                        _liveState.value = _liveState.value.copy(
                            status = MeticulousConnectionStatus.CONNECTED,
                            errorMessage = null
                        )
                    }
                    text.startsWith("42") -> {
                        handleSocketIoEvent(text.substring(2))
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeWebSocket === webSocket) {
                    activeWebSocket = null
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeWebSocket === webSocket) {
                    activeWebSocket = null
                }
            }
        })
    }

    private fun handleSocketIoEvent(payloadJson: String) {
        try {
            val array = json.parseToJsonElement(payloadJson) as? JsonArray ?: return
            if (array.size < 2) return
            val eventName = array[0].jsonPrimitive.content
            if (eventName != "status") return

            val statusData = json.decodeFromJsonElement(MeticulousLiveStatus.serializer(), array[1])
            val nowExtracting = statusData.extracting
            val prevExtracting = wasExtracting
            wasExtracting = nowExtracting

            _liveState.value = _liveState.value.copy(
                status = if (nowExtracting) MeticulousConnectionStatus.EXTRACTING else MeticulousConnectionStatus.CONNECTED,
                activeProfileName = statusData.profile.ifBlank { statusData.loadedProfile.orEmpty() },
                machineState = statusData.state.ifBlank { if (nowExtracting) "brewing" else "idle" },
                stageName = statusData.name,
                pressureBar = statusData.sensors.p,
                flowMlPerSec = if (statusData.sensors.g > 0.0) statusData.sensors.g else statusData.sensors.f,
                weightGrams = statusData.sensors.w,
                temperatureC = statusData.sensors.t,
                elapsedSeconds = (if (statusData.profileTime > 0L) statusData.profileTime else statusData.time) / 1000.0,
                errorMessage = null
            )

            if (prevExtracting && !nowExtracting) {
                _shotCompletedEvents.tryEmit(statusData.id)
            }
        } catch (_: Exception) {
            // Ignore malformed or unrecognized event payloads
        }
    }

    companion object {
        private const val WS_RECONNECT_INTERVAL_MILLIS = 15_000L
    }
}
