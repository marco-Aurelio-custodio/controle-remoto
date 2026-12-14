package com.example.comexempletvremote.data

import android.util.Base64
import com.example.comexempletvremote.model.InstalledApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import kotlin.coroutines.resume

sealed interface TvClientEvent {
    data class Connected(val token: String?) : TvClientEvent
    data class InstalledAppsReceived(val apps: Map<String, InstalledApp>) : TvClientEvent
    data class MessageReceived(val rawText: String) : TvClientEvent
    data object ConnectionFailed : TvClientEvent
    data object Disconnected : TvClientEvent
}

interface SamsungTvClient {
    val events: Flow<TvClientEvent>
    val isConnected: Boolean

    fun connect(ip: String, token: String?)
    fun disconnect()
    fun sendKey(key: String): Boolean
    fun requestInstalledApps(): Boolean
    fun emitAppLaunch(appId: String, actionType: String): Boolean
    suspend fun launchAppViaRest(ip: String, appId: String): Result<Int>
}

class OkHttpSamsungTvClient(
    private val client: OkHttpClient,
    private val clientName: String = "MeuControle",
) : SamsungTvClient {

    private val _events = MutableSharedFlow<TvClientEvent>(extraBufferCapacity = 32)
    override val events: Flow<TvClientEvent> = _events.asSharedFlow()

    @Volatile
    private var activeSocket: WebSocket? = null

    override val isConnected: Boolean
        get() = activeSocket != null

    override fun connect(ip: String, token: String?) {
        val previous = activeSocket
        activeSocket = null
        previous?.close(1000, null)

        val encodedName = Base64.encodeToString(clientName.toByteArray(), Base64.NO_WRAP)
        val url = SamsungProtocol.buildWebSocketUrl(ip, encodedName, token)
        val request = Request.Builder().url(url).build()

        lateinit var newSocket: WebSocket
        newSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== activeSocket) return
                when (val parsed = SamsungProtocol.parseMessage(text)) {
                    is SamsungTvMessage.Connected -> _events.tryEmit(TvClientEvent.Connected(parsed.token))
                    is SamsungTvMessage.InstalledApps -> _events.tryEmit(TvClientEvent.InstalledAppsReceived(parsed.apps))
                    is SamsungTvMessage.Other -> _events.tryEmit(TvClientEvent.MessageReceived(parsed.rawText))
                    null -> Unit
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== activeSocket) return
                activeSocket = null
                _events.tryEmit(TvClientEvent.ConnectionFailed)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== activeSocket) return
                activeSocket = null
                _events.tryEmit(TvClientEvent.Disconnected)
            }
        })
        activeSocket = newSocket
    }

    override fun disconnect() {
        val socket = activeSocket
        activeSocket = null
        socket?.close(1000, null)
    }

    override fun sendKey(key: String): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(SamsungProtocol.buildRemoteKeyPayload(key))
    }

    override fun requestInstalledApps(): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(SamsungProtocol.buildGetInstalledAppsPayload())
    }

    override fun emitAppLaunch(appId: String, actionType: String): Boolean {
        val socket = activeSocket ?: return false
        return socket.send(SamsungProtocol.buildLaunchAppPayload(appId, actionType))
    }

    override suspend fun launchAppViaRest(ip: String, appId: String): Result<Int> =
        suspendCancellableCoroutine { continuation ->
            val request = Request.Builder()
                .url(SamsungProtocol.buildWebApiLaunchUrl(ip, appId))
                .post(ByteArray(0).toRequestBody(null))
                .build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(e))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (continuation.isActive) {
                            continuation.resume(Result.success(res.code))
                        }
                    }
                }
            })
        }
}
