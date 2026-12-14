package com.example.comexempletvremote.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.comexempletvremote.data.NetworkClientFactory
import com.example.comexempletvremote.data.NetworkTvDiscovery
import com.example.comexempletvremote.data.OkHttpSamsungTvClient
import com.example.comexempletvremote.data.SamsungProtocol
import com.example.comexempletvremote.data.SamsungTvClient
import com.example.comexempletvremote.data.SharedPreferencesTvPreferences
import com.example.comexempletvremote.data.TvClientEvent
import com.example.comexempletvremote.data.TvDiscovery
import com.example.comexempletvremote.data.TvPreferences
import com.example.comexempletvremote.model.AppLaunchInfo
import com.example.comexempletvremote.model.InstalledApp
import com.example.comexempletvremote.model.TvStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RemoteUiState(
    val ipInput: String = "",
    val status: TvStatus = TvStatus.Disconnected,
    val isConnected: Boolean = false,
    val isSearching: Boolean = false,
)

class TvRemoteViewModel(
    private val tvClient: SamsungTvClient,
    private val tvDiscovery: TvDiscovery,
    private val prefs: TvPreferences,
    private val currentTimeMs: () -> Long = { System.currentTimeMillis() },
    customScope: CoroutineScope? = null,
) : ViewModel() {

    private val scope = customScope ?: viewModelScope
    private val _uiState = MutableStateFlow(RemoteUiState(ipInput = prefs.getIp()))
    val uiState: StateFlow<RemoteUiState> = _uiState.asStateFlow()

    private val installedApps = mutableMapOf<String, InstalledApp>()
    private var triedRediscovery = false
    private var lastLaunchAtMs = 0L
    private var lastLaunchInfo: AppLaunchInfo? = null
    private var discoveryJob: Job? = null
    private var launchJob: Job? = null

    init {
        scope.launch {
            tvClient.events.collect(::handleClientEvent)
        }
        if (_uiState.value.ipInput.isNotBlank()) {
            connect()
        } else {
            findTv()
        }
    }

    fun onIpChanged(newIp: String) {
        _uiState.update { it.copy(ipInput = newIp) }
    }

    fun onResume() {
        if (tvClient.isConnected || discoveryJob?.isActive == true) return
        if (_uiState.value.ipInput.isNotBlank()) {
            connect(allowRediscoveryOnFailure = true)
        } else {
            findTv()
        }
    }

    fun connect(allowRediscoveryOnFailure: Boolean = true) {
        val ip = _uiState.value.ipInput.trim()
        if (ip.isEmpty()) return

        triedRediscovery = !allowRediscoveryOnFailure
        prefs.saveIp(ip)
        launchJob?.cancel()
        _uiState.update { it.copy(status = TvStatus.Connecting, isConnected = false) }
        tvClient.connect(ip, prefs.getToken())
    }

    fun findTv() {
        if (discoveryJob?.isActive == true) return
        discoveryJob = scope.launch {
            _uiState.update { it.copy(status = TvStatus.Searching, isSearching = true) }
            val discoveredIp = tvDiscovery.findTvIp()
            _uiState.update { it.copy(isSearching = false) }

            if (discoveredIp != null) {
                _uiState.update { it.copy(ipInput = discoveredIp) }
                connect(allowRediscoveryOnFailure = false)
            } else {
                _uiState.update { it.copy(status = TvStatus.NotFound) }
            }
        }
    }

    fun sendKey(key: String) {
        if (!tvClient.isConnected) {
            connect()
        }
        tvClient.sendKey(key)
    }

    fun launchApp(name: String, fallbackId: String) {
        if (!tvClient.isConnected) {
            connect()
        }

        val resolved = SamsungProtocol.resolveApp(name, fallbackId, installedApps)
        val info = AppLaunchInfo(
            appName = resolved.name,
            appId = resolved.appId,
            fromTvList = resolved.fromTvList,
        )
        lastLaunchInfo = info
        lastLaunchAtMs = currentTimeMs()

        launchJob?.cancel()
        launchJob = scope.launch {
            _uiState.update { it.copy(status = TvStatus.LaunchingApp(info)) }

            // 1) Pelo canal do controle (dois tipos de abertura)
            tvClient.emitAppLaunch(resolved.appId, SamsungProtocol.ACTION_DEEP_LINK)
            launch {
                delay(NATIVE_LAUNCH_DELAY_MS)
                tvClient.emitAppLaunch(resolved.appId, SamsungProtocol.ACTION_NATIVE_LAUNCH)
            }

            // 2) Pela API web da própria TV
            val ip = _uiState.value.ipInput.trim()
            if (ip.isNotEmpty()) {
                launch {
                    tvClient.launchAppViaRest(ip, resolved.appId)
                        .onSuccess { code ->
                            _uiState.update { it.copy(status = TvStatus.WebApiResult(code, info)) }
                        }
                        .onFailure { error ->
                            _uiState.update {
                                it.copy(
                                    status = TvStatus.WebApiFailed(
                                        errorName = error.javaClass.simpleName,
                                        info = info,
                                    ),
                                )
                            }
                        }
                }
            }

            delay(STATUS_RESET_DELAY_MS)
            if (tvClient.isConnected) {
                _uiState.update { it.copy(status = TvStatus.Connected, isConnected = true) }
            }
        }
    }

    private fun handleClientEvent(event: TvClientEvent) {
        when (event) {
            is TvClientEvent.Connected -> {
                event.token?.takeIf { it.isNotEmpty() }?.let(prefs::saveToken)
                triedRediscovery = false
                _uiState.update { it.copy(status = TvStatus.Connected, isConnected = true) }
                tvClient.requestInstalledApps()
            }

            is TvClientEvent.InstalledAppsReceived -> {
                installedApps.putAll(event.apps)
            }

            is TvClientEvent.MessageReceived -> {
                val info = lastLaunchInfo
                if (info != null && currentTimeMs() - lastLaunchAtMs < LAUNCH_FEEDBACK_WINDOW_MS) {
                    _uiState.update {
                        it.copy(
                            status = TvStatus.TvFeedback(
                                snippet = event.rawText.take(90),
                                info = info,
                            ),
                        )
                    }
                }
            }

            TvClientEvent.ConnectionFailed -> {
                _uiState.update { it.copy(status = TvStatus.ConnectionFailed, isConnected = false) }
                if (!triedRediscovery) {
                    triedRediscovery = true
                    findTv()
                }
            }

            TvClientEvent.Disconnected -> {
                _uiState.update { it.copy(status = TvStatus.Disconnected, isConnected = false) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tvClient.disconnect()
    }

    companion object {
        private const val NATIVE_LAUNCH_DELAY_MS = 800L
        private const val LAUNCH_FEEDBACK_WINDOW_MS = 4000L
        private const val STATUS_RESET_DELAY_MS = 6000L

        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val client = OkHttpSamsungTvClient(NetworkClientFactory.createTrustAllLocalClient())
                    val discovery = NetworkTvDiscovery(appContext)
                    val prefs = SharedPreferencesTvPreferences(appContext)
                    return TvRemoteViewModel(client, discovery, prefs) as T
                }
            }
    }
}
