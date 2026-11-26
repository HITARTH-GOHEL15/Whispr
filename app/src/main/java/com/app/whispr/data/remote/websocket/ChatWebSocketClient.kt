package com.app.whispr.data.remote.websocket

import android.net.Uri
import android.util.Log
import com.app.whispr.data.remote.dto.Attachment
import com.app.whispr.data.remote.dto.Message
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.math.min
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

@Singleton
class ChatWebSocketClient @Inject constructor(
    @Named("websocket_base_url")
    private val baseUrl: String,
    private val okHttpClient: OkHttpClient,
    private val gson: Gson
) {

    companion object {
        private const val TAG = "WHISPR_WS"
        private const val HEARTBEAT_INTERVAL = 25_000L
        private const val MAX_MESSAGE_LENGTH = 2000
    }

    private val scope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val lock = Any()

    private var webSocket: WebSocket? = null

    private var room = ""
    private var email = ""

    @Volatile
    private var shouldReconnect = false

    @Volatile
    private var isJoined = false

    private var reconnectAttempt = 0
    private var socketGeneration = 0L

    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null

    private var lastMessageId = 0L

    private val pendingMessages =
        linkedMapOf<String, JsonObject>()

    private val _connectionState =
        MutableStateFlow(ChatConnectionState.DISCONNECTED)

    val connectionState = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<ChatEvent>(
        extraBufferCapacity = 64
    )

    val events = _events.asSharedFlow()

    // --------------------------------------------------
    // CONNECT
    // --------------------------------------------------

    fun connect(
        room: String,
        email: String
    ) {
        if (room.isBlank() || email.isBlank()) {
            _events.tryEmit(
                ChatEvent.ParseError("Room and email are required.")
            )
            return
        }

        val shouldOpen = synchronized(lock) {

            val sameConnection =
                shouldReconnect &&
                        this.room == room &&
                        this.email.equals(email, ignoreCase = true)

            if (sameConnection) {
                false
            } else {
                shouldReconnect = false
                isJoined = false

                reconnectJob?.cancel()
                reconnectJob = null

                heartbeatJob?.cancel()
                heartbeatJob = null

                // Invalidate callbacks from the old socket.
                socketGeneration++

                webSocket?.cancel()
                webSocket = null

                this.room = room
                this.email = email

                reconnectAttempt = 0
                lastMessageId = 0L

                pendingMessages.clear()

                shouldReconnect = true
                true
            }
        }

        if (shouldOpen) {
            openSocket()
        }
    }

    private fun openSocket() {
        val generation = synchronized(lock) {
            if (!shouldReconnect) return

            socketGeneration++
            socketGeneration
        }

        val url = "${baseUrl.trimEnd('/')}/${room.trim('/')}/"

        Log.d(TAG, "Connecting to: $url")

        _connectionState.value =
            ChatConnectionState.CONNECTING

        val request = try {
            Request.Builder()
                .url(url)
                .build()
        } catch (e: Exception) {
            Log.e(TAG, "Invalid WebSocket URL", e)
            _events.tryEmit(
                ChatEvent.ParseError("Invalid WebSocket URL: ${e.message}")
            )
            scheduleReconnect(generation)
            return
        }

        val socket = okHttpClient.newWebSocket(
            request,
            createListener(generation)
        )

        synchronized(lock) {
            if (
                shouldReconnect &&
                socketGeneration == generation
            ) {
                webSocket = socket
            } else {
                socket.cancel()
            }
        }
    }

    // --------------------------------------------------
    // SOCKET LISTENER
    // --------------------------------------------------

    private fun createListener(
        generation: Long
    ) = object : WebSocketListener() {

        private fun isCurrentSocket(): Boolean {
            return synchronized(lock) {
                shouldReconnect &&
                        socketGeneration == generation
            }
        }

        override fun onOpen(
            webSocket: WebSocket,
            response: Response
        ) {
            synchronized(lock) {
                if (
                    !shouldReconnect ||
                    socketGeneration != generation
                ) {
                    webSocket.close(1000, "Old connection")
                    return
                }

                this@ChatWebSocketClient.webSocket = webSocket
            }

            Log.d(TAG, "Socket opened. HTTP: ${response.code}")

            _connectionState.value =
                ChatConnectionState.CONNECTED

            sendJoin()
            startHeartbeat(generation)
        }

        override fun onMessage(
            webSocket: WebSocket,
            text: String
        ) {
            if (!isCurrentSocket()) return

            Log.d(TAG, "Incoming: $text")
            handleIncomingMessage(text)
        }

        override fun onClosing(
            webSocket: WebSocket,
            code: Int,
            reason: String
        ) {
            Log.d(TAG, "Closing: $code, $reason")
            webSocket.close(code, reason)
        }

        override fun onClosed(
            webSocket: WebSocket,
            code: Int,
            reason: String
        ) {
            Log.d(TAG, "Closed: $code, $reason")

            if (!isCurrentSocket()) {
                Log.d(TAG, "Ignoring old socket close callback")
                return
            }

            stopHeartbeat()

            synchronized(lock) {
                if (socketGeneration == generation) {
                    this@ChatWebSocketClient.webSocket = null
                    isJoined = false

                    if (code == 4400) {
                        shouldReconnect = false
                    }
                }
            }

            if (shouldReconnect) {
                scheduleReconnect(generation)
            } else {
                _connectionState.value =
                    ChatConnectionState.DISCONNECTED
            }
        }

        override fun onFailure(
            webSocket: WebSocket,
            t: Throwable,
            response: Response?
        ) {
            Log.e(
                TAG,
                "Failure. HTTP: ${response?.code}, Error: ${t.message}",
                t
            )

            if (!isCurrentSocket()) {
                Log.d(TAG, "Ignoring old socket failure callback")
                return
            }

            stopHeartbeat()

            synchronized(lock) {
                if (socketGeneration == generation) {
                    this@ChatWebSocketClient.webSocket = null
                    isJoined = false
                }
            }

            _events.tryEmit(
                ChatEvent.ParseError(
                    "WebSocket failure: ${t.message ?: "Unknown error"}"
                )
            )

            if (shouldReconnect) {
                scheduleReconnect(generation)
            } else {
                _connectionState.value =
                    ChatConnectionState.DISCONNECTED
            }
        }
    }

    // --------------------------------------------------
    // JOIN
    // --------------------------------------------------

    private fun sendJoin() {
        val json = JsonObject().apply {
            addProperty("type", "join")
            addProperty("email", email)
            addProperty("last_message_id", lastMessageId)
        }

        if (!sendJson(json)) {
            Log.e(TAG, "Unable to send join event")
        }
    }

    // --------------------------------------------------
    // INCOMING EVENTS
    // --------------------------------------------------

    private fun handleIncomingMessage(text: String) {
        try {
            val json = JsonParser.parseString(text).asJsonObject

            val type = json.get("type")
                ?.takeUnless { it.isJsonNull }
                ?.asString ?: return

            when (type) {

                "connected" -> {
                    _events.tryEmit(ChatEvent.Connected(json))
                }

                "joined" -> {
                    isJoined = true
                    reconnectAttempt = 0

                    _connectionState.value =
                        ChatConnectionState.JOINED

                    updateLastMessageId(json)

                    Log.d(TAG, "Successfully joined room: $room")

                    _events.tryEmit(ChatEvent.Joined(json))

                    resendPendingMessages()
                }

                "message" -> {
                    val messageJson =
                        json.getAsJsonObject("message")

                    if (messageJson != null) {
                        val message = gson.fromJson(
                            messageJson,
                            Message::class.java
                        )

                        message.id?.let {
                            lastMessageId = maxOf(lastMessageId, it)
                        }

                        _events.tryEmit(
                            ChatEvent.MessageReceived(message)
                        )
                    }
                }

                "message_ack" -> {
                    val clientId = json.get("client_id")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString

                    if (clientId != null) {
                        synchronized(lock) {
                            pendingMessages.remove(clientId)
                        }
                    }

                    _events.tryEmit(ChatEvent.MessageAck(json))
                }

                "presence" -> {
                    _events.tryEmit(ChatEvent.Presence(json))
                }

                "typing" -> {
                    _events.tryEmit(ChatEvent.Typing(json))
                }

                "history" -> {
                    updateLastMessageId(json)
                    _events.tryEmit(ChatEvent.History(json))
                }

                "left" -> {
                    synchronized(lock) {
                        shouldReconnect = false
                        isJoined = false
                    }

                    stopHeartbeat()

                    reconnectJob?.cancel()
                    reconnectJob = null

                    _connectionState.value =
                        ChatConnectionState.DISCONNECTED

                    _events.tryEmit(ChatEvent.Left(json))
                }

                "error" -> {
                    _events.tryEmit(ChatEvent.ServerError(json))
                }

                "pong" -> {
                    Log.d(TAG, "Heartbeat pong received")
                }

                else -> {
                    _events.tryEmit(
                        ChatEvent.Unknown(type, json)
                    )
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Invalid server JSON", e)

            _events.tryEmit(
                ChatEvent.ParseError(
                    "Invalid server JSON: ${e.message}"
                )
            )
        }
    }

    private fun updateLastMessageId(json: JsonObject) {
        listOf("history", "messages").forEach { key ->

            val array = json.getAsJsonArray(key) ?: return@forEach

            array.forEach { element ->

                if (!element.isJsonObject) return@forEach

                val id = element.asJsonObject.get("id")
                    ?.takeUnless { it.isJsonNull }
                    ?.asLong

                if (id != null) {
                    lastMessageId = maxOf(lastMessageId, id)
                }
            }
        }
    }

    // --------------------------------------------------
    // SEND MESSAGE
    // --------------------------------------------------

    fun sendMessage(content: String): String? {
        val trimmed = content.trim()

        if (
            trimmed.isBlank() ||
            trimmed.length > MAX_MESSAGE_LENGTH ||
            !isJoined
        ) {
            return null
        }

        val clientId = UUID.randomUUID().toString()

        val json = JsonObject().apply {
            addProperty("type", "message")
            addProperty("content", trimmed)
            addProperty("client_id", clientId)
        }

        synchronized(lock) {
            pendingMessages[clientId] = json
        }

        if (!sendJson(json)) {
            Log.e(TAG, "Message send failed: $clientId")
        }

        return clientId
    }

    fun sendAttachment(
        attachmentId: String,
        caption: String = ""
    ): String? {

        if (!isJoined || attachmentId.isBlank()) {
            return null
        }

        val clientId = UUID.randomUUID().toString()

        val json = JsonObject().apply {
            addProperty("type", "message")
            addProperty("content", caption)
            addProperty("client_id", clientId)

            // Attachment field depends on your backend protocol.
            addProperty("attachment_id", attachmentId)
        }

        synchronized(lock) {
            pendingMessages[clientId] = json
        }

        if (!sendJson(json)) {
            Log.e(TAG, "Attachment send failed: $clientId")
        }

        return clientId
    }

    private fun resendPendingMessages() {
        val messages = synchronized(lock) {
            pendingMessages.values.toList()
        }

        messages.forEach { sendJson(it) }
    }

    fun sendTyping(isTyping: Boolean) {
        if (!isJoined) return

        val json = JsonObject().apply {
            addProperty("type", "typing")
            addProperty("is_typing", isTyping)
        }

        sendJson(json)
    }


    private fun startHeartbeat(generation: Long) {
        stopHeartbeat()

        heartbeatJob = scope.launch {
            while (
                isActive &&
                shouldReconnect &&
                socketGeneration == generation
            ) {
                delay(HEARTBEAT_INTERVAL)

                if (!isJoined) continue

                val json = JsonObject().apply {
                    addProperty("type", "ping")
                }

                if (!sendJson(json)) {
                    Log.w(TAG, "Heartbeat send failed")
                }
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }


    private fun sendJson(json: JsonObject): Boolean {
        val socket = synchronized(lock) {
            if (shouldReconnect) webSocket else null
        } ?: return false

        val sent = socket.send(gson.toJson(json))

        if (!sent) {
            Log.e(TAG, "WebSocket rejected outgoing message")
        }

        return sent
    }


    private fun scheduleReconnect(generation: Long) {
        synchronized(lock) {
            if (!shouldReconnect) return

            if (socketGeneration != generation) return

            if (reconnectJob?.isActive == true) return

            _connectionState.value =
                ChatConnectionState.RECONNECTING

            val attempt = reconnectAttempt++

            reconnectJob = scope.launch {

                val baseDelay = min(
                    1000L * (1L shl min(attempt, 4)),
                    15_000L
                )

                val jitter = Random.nextLong(0, 500)

                Log.d(
                    TAG,
                    "Reconnect attempt ${attempt + 1} in ${baseDelay + jitter}ms"
                )

                delay(baseDelay + jitter)

                synchronized(lock) {
                    if (
                        !shouldReconnect ||
                        socketGeneration != generation
                    ) {
                        return@launch
                    }
                }

                openSocket()
            }
        }
    }

    fun loadHistory(
        beforeId: Long,
        limit: Int = 50
    ) {
        if (!isJoined) return
        if (beforeId <= 0L || limit !in 1..100) return

        val json = JsonObject().apply {
            addProperty("type", "history")
            addProperty("before_id", beforeId)
            addProperty("limit", limit)
        }

        sendJson(json)
    }


    fun leaveRoom() {
        val socket = synchronized(lock) {
            shouldReconnect = false
            isJoined = false
            socketGeneration++

            reconnectJob?.cancel()
            reconnectJob = null

            heartbeatJob?.cancel()
            heartbeatJob = null

            webSocket
        }

        _connectionState.value =
            ChatConnectionState.LEAVING

        // Send leave before closing the socket.
        socket?.send(
            gson.toJson(
                JsonObject().apply {
                    addProperty("type", "leave")
                }
            )
        )

        socket?.close(1000, "Leaving room")

        synchronized(lock) {
            webSocket = null
            pendingMessages.clear()
        }

        _connectionState.value =
            ChatConnectionState.DISCONNECTED
    }

    fun disconnect() {
        val socket = synchronized(lock) {
            shouldReconnect = false
            isJoined = false
            socketGeneration++

            reconnectJob?.cancel()
            reconnectJob = null

            heartbeatJob?.cancel()
            heartbeatJob = null

            webSocket
        }

        socket?.close(1000, "Client disconnected")

        synchronized(lock) {
            webSocket = null
        }

        _connectionState.value =
            ChatConnectionState.DISCONNECTED
    }
}

