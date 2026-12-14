package com.example.comexempletvremote.data

import com.example.comexempletvremote.model.InstalledApp
import com.example.comexempletvremote.model.ResolvedApp
import org.json.JSONObject

sealed interface SamsungTvMessage {
    data class Connected(val token: String?) : SamsungTvMessage
    data class InstalledApps(val apps: Map<String, InstalledApp>) : SamsungTvMessage
    data class Other(val rawText: String) : SamsungTvMessage
}

object SamsungProtocol {
    const val REMOTE_PORT = 8002
    const val WEB_API_PORT = 8001
    const val ACTION_DEEP_LINK = "DEEP_LINK"
    const val ACTION_NATIVE_LAUNCH = "NATIVE_LAUNCH"

    fun buildWebSocketUrl(ip: String, encodedClientName: String, token: String?): String {
        val base = "wss://$ip:$REMOTE_PORT/api/v2/channels/samsung.remote.control?name=$encodedClientName"
        return if (!token.isNullOrEmpty()) "$base&token=$token" else base
    }

    fun buildWebApiLaunchUrl(ip: String, appId: String): String =
        "http://$ip:$WEB_API_PORT/api/v2/applications/$appId"

    fun buildRemoteKeyPayload(key: String): String =
        """{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"${escapeJson(key)}","Option":"false","TypeOfRemote":"SendRemoteKey"}}"""

    fun buildGetInstalledAppsPayload(): String =
        """{"method":"ms.channel.emit","params":{"event":"ed.installedApp.get","to":"host"}}"""

    fun buildLaunchAppPayload(appId: String, actionType: String): String =
        """{"method":"ms.channel.emit","params":{"event":"ed.apps.launch","to":"host","data":{"appId":"${escapeJson(appId)}","action_type":"${escapeJson(actionType)}"}}}"""

    fun resolveApp(
        name: String,
        fallbackId: String,
        installed: Map<String, InstalledApp>,
    ): ResolvedApp {
        val key = name.lowercase()
        val found = installed[key]
            ?: installed.entries.firstOrNull { it.key.startsWith(key) }?.value
        return ResolvedApp(
            name = name,
            appId = found?.appId ?: fallbackId,
            fromTvList = found != null,
        )
    }

    fun parseMessage(text: String): SamsungTvMessage? {
        return try {
            val json = JSONObject(text)
            when (json.optString("event")) {
                "ms.channel.connect" -> {
                    val token = json.optJSONObject("data")?.optString("token")
                        ?.takeIf { it.isNotEmpty() }
                    SamsungTvMessage.Connected(token)
                }

                "ed.installedApp.get" -> {
                    val arr = json.optJSONObject("data")?.optJSONArray("data")
                    val apps = buildMap {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                val name = obj.optString("name").lowercase()
                                val appId = obj.optString("appId")
                                if (name.isNotEmpty() && appId.isNotEmpty()) {
                                    put(name, InstalledApp(appId, obj.optInt("app_type", 2)))
                                }
                            }
                        }
                    }
                    SamsungTvMessage.InstalledApps(apps)
                }

                else -> SamsungTvMessage.Other(text)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }
}
