package com.example.comexempletvremote.ui

import com.example.comexempletvremote.data.SamsungTvClient
import com.example.comexempletvremote.data.TvClientEvent
import com.example.comexempletvremote.data.TvDiscovery
import com.example.comexempletvremote.data.TvPreferences
import com.example.comexempletvremote.model.InstalledApp
import com.example.comexempletvremote.model.TvKeys
import com.example.comexempletvremote.model.TvStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvRemoteViewModelTest {

    private val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After
    fun tearDown() {
        testScope.cancel()
    }

    @Test
    fun `connects automatically on init when saved IP exists`() {
        val prefs = FakeTvPreferences(ip = "192.168.0.20", token = "saved-token")
        val client = FakeSamsungTvClient()
        val discovery = FakeTvDiscovery("192.168.0.99")

        val vm = TvRemoteViewModel(client, discovery, prefs, customScope = testScope)

        assertEquals("192.168.0.20", vm.uiState.value.ipInput)
        assertEquals(TvStatus.Connecting, vm.uiState.value.status)
        assertEquals(listOf("192.168.0.20" to "saved-token"), client.connectCalls)
        assertEquals(0, discovery.findCalls)
    }

    @Test
    fun `discovers and connects automatically when saved IP is empty`() {
        val prefs = FakeTvPreferences(ip = "")
        val client = FakeSamsungTvClient()
        val discovery = FakeTvDiscovery("192.168.0.55")

        val vm = TvRemoteViewModel(client, discovery, prefs, customScope = testScope)

        assertEquals(1, discovery.findCalls)
        assertEquals("192.168.0.55", vm.uiState.value.ipInput)
        assertEquals("192.168.0.55", prefs.getIp())
        assertEquals(listOf("192.168.0.55" to null), client.connectCalls)
    }

    @Test
    fun `sets NotFound status when discovery returns null`() {
        val prefs = FakeTvPreferences(ip = "")
        val client = FakeSamsungTvClient()
        val discovery = FakeTvDiscovery(null)

        val vm = TvRemoteViewModel(client, discovery, prefs, customScope = testScope)

        assertEquals(TvStatus.NotFound, vm.uiState.value.status)
        assertFalse(vm.uiState.value.isSearching)
    }

    @Test
    fun `saves token and requests installed apps on Connected event`() {
        val prefs = FakeTvPreferences(ip = "192.168.0.20")
        val client = FakeSamsungTvClient()
        val vm = TvRemoteViewModel(client, FakeTvDiscovery(null), prefs, customScope = testScope)

        client.emit(TvClientEvent.Connected(token = "new-token"))

        assertEquals("new-token", prefs.getToken())
        assertEquals(TvStatus.Connected, vm.uiState.value.status)
        assertTrue(vm.uiState.value.isConnected)
        assertEquals(1, client.requestedAppsCount)
    }

    @Test
    fun `sendKey reconnects when disconnected and sends key`() {
        val prefs = FakeTvPreferences(ip = "192.168.0.20")
        val client = FakeSamsungTvClient()
        val vm = TvRemoteViewModel(client, FakeTvDiscovery(null), prefs, customScope = testScope)
        client.connectCalls.clear()
        client.isConnected = false

        vm.sendKey(TvKeys.VOL_UP)

        assertEquals(1, client.connectCalls.size)
        assertEquals(listOf(TvKeys.VOL_UP), client.sentKeys)
    }

    @Test
    fun `launchApp resolves installed app ID and triggers REST API`() {
        val prefs = FakeTvPreferences(ip = "192.168.0.20")
        val client = FakeSamsungTvClient().apply {
            isConnected = true
            restResult = Result.success(200)
        }
        val vm = TvRemoteViewModel(client, FakeTvDiscovery(null), prefs, customScope = testScope)

        client.emit(
            TvClientEvent.InstalledAppsReceived(
                mapOf("youtube" to InstalledApp("tv-yt-id", 2)),
            ),
        )
        vm.launchApp("YouTube", "fallback-yt")

        assertEquals(listOf("tv-yt-id" to "DEEP_LINK"), client.emittedLaunches)
        assertEquals(listOf("192.168.0.20" to "tv-yt-id"), client.restLaunches)
        val status = vm.uiState.value.status
        assertTrue(status is TvStatus.WebApiResult)
        status as TvStatus.WebApiResult
        assertEquals(200, status.statusCode)
        assertEquals("tv-yt-id", status.info.appId)
        assertTrue(status.info.fromTvList)
    }

    @Test
    fun `connection failure triggers one rediscovery attempt`() {
        val prefs = FakeTvPreferences(ip = "192.168.0.20")
        val client = FakeSamsungTvClient()
        val discovery = FakeTvDiscovery(null)
        val vm = TvRemoteViewModel(client, discovery, prefs, customScope = testScope)

        client.emit(TvClientEvent.ConnectionFailed)
        assertEquals(1, discovery.findCalls)
        assertEquals(TvStatus.NotFound, vm.uiState.value.status)

        // When discovery itself fails, it does not loop on connection failure
        client.emit(TvClientEvent.ConnectionFailed)
        assertEquals(1, discovery.findCalls)
        assertEquals(TvStatus.ConnectionFailed, vm.uiState.value.status)

        // Resuming resets rediscovery allowance and retries
        vm.onResume()
        client.emit(TvClientEvent.ConnectionFailed)
        assertEquals(2, discovery.findCalls)
    }

    private class FakeTvPreferences(
        private var ip: String = "",
        private var token: String? = null,
    ) : TvPreferences {
        override fun getIp(): String = ip
        override fun saveIp(ip: String) {
            this.ip = ip
        }

        override fun getToken(): String? = token
        override fun saveToken(token: String) {
            this.token = token
        }
    }

    private class FakeTvDiscovery(private val resultIp: String?) : TvDiscovery {
        var findCalls = 0
        override suspend fun findTvIp(): String? {
            findCalls++
            return resultIp
        }
    }

    private class FakeSamsungTvClient : SamsungTvClient {
        private val _events = MutableSharedFlow<TvClientEvent>(extraBufferCapacity = 16)
        override val events: Flow<TvClientEvent> = _events.asSharedFlow()
        override var isConnected: Boolean = false

        val connectCalls = mutableListOf<Pair<String, String?>>()
        val sentKeys = mutableListOf<String>()
        val emittedLaunches = mutableListOf<Pair<String, String>>()
        val restLaunches = mutableListOf<Pair<String, String>>()
        var requestedAppsCount = 0
        var disconnectCount = 0
        var restResult: Result<Int> = Result.success(200)

        fun emit(event: TvClientEvent) {
            _events.tryEmit(event)
        }

        override fun connect(ip: String, token: String?) {
            connectCalls.add(ip to token)
        }

        override fun disconnect() {
            disconnectCount++
            isConnected = false
        }

        override fun sendKey(key: String): Boolean {
            sentKeys.add(key)
            return true
        }

        override fun requestInstalledApps(): Boolean {
            requestedAppsCount++
            return true
        }

        override fun emitAppLaunch(appId: String, actionType: String): Boolean {
            emittedLaunches.add(appId to actionType)
            return true
        }

        override suspend fun launchAppViaRest(ip: String, appId: String): Result<Int> {
            restLaunches.add(ip to appId)
            return restResult
        }
    }
}
