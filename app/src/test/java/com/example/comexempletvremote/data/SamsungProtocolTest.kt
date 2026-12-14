package com.example.comexempletvremote.data

import com.example.comexempletvremote.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SamsungProtocolTest {

    @Test
    fun `buildWebSocketUrl omits token when null or empty`() {
        val withoutToken = SamsungProtocol.buildWebSocketUrl("192.168.0.20", "TWV1Q29udHJvbGU=", null)
        assertEquals(
            "wss://192.168.0.20:8002/api/v2/channels/samsung.remote.control?name=TWV1Q29udHJvbGU=",
            withoutToken,
        )

        val emptyToken = SamsungProtocol.buildWebSocketUrl("192.168.0.20", "TWV1Q29udHJvbGU=", "")
        assertEquals(withoutToken, emptyToken)
    }

    @Test
    fun `buildWebSocketUrl appends token when present`() {
        val url = SamsungProtocol.buildWebSocketUrl("192.168.0.20", "TWV1Q29udHJvbGU=", "123456")
        assertEquals(
            "wss://192.168.0.20:8002/api/v2/channels/samsung.remote.control?name=TWV1Q29udHJvbGU=&token=123456",
            url,
        )
    }

    @Test
    fun `buildRemoteKeyPayload produces expected JSON`() {
        val payload = SamsungProtocol.buildRemoteKeyPayload("KEY_VOLUP")
        assertEquals(
            """{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"KEY_VOLUP","Option":"false","TypeOfRemote":"SendRemoteKey"}}""",
            payload,
        )
    }

    @Test
    fun `buildLaunchAppPayload produces expected JSON`() {
        val payload = SamsungProtocol.buildLaunchAppPayload("111299001912", "DEEP_LINK")
        assertEquals(
            """{"method":"ms.channel.emit","params":{"event":"ed.apps.launch","to":"host","data":{"appId":"111299001912","action_type":"DEEP_LINK"}}}""",
            payload,
        )
    }

    @Test
    fun `resolveApp prefers exact match then prefix match then fallback`() {
        val installed = mapOf(
            "youtube" to InstalledApp("yt-exact", 2),
            "netflix brazil" to InstalledApp("nf-prefix", 2),
        )

        val exact = SamsungProtocol.resolveApp("YouTube", "fallback-yt", installed)
        assertEquals("yt-exact", exact.appId)
        assertTrue(exact.fromTvList)

        val prefix = SamsungProtocol.resolveApp("Netflix", "fallback-nf", installed)
        assertEquals("nf-prefix", prefix.appId)
        assertTrue(prefix.fromTvList)

        val fallback = SamsungProtocol.resolveApp("Spotify", "fallback-sp", installed)
        assertEquals("fallback-sp", fallback.appId)
        assertFalse(fallback.fromTvList)
    }
}
