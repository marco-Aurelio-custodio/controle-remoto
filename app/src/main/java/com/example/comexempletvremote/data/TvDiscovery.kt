package com.example.comexempletvremote.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL

interface TvDiscovery {
    suspend fun findTvIp(): String?
}

data class LocalIpv4Candidate(
    val interfaceName: String,
    val hostAddress: String,
)

object SsdpDiscoveryHelper {
    const val MULTICAST_HOST = "239.255.255.250"
    const val MULTICAST_PORT = 1900

    private val searchTargets = listOf(
        "urn:samsung.com:device:RemoteControlReceiver:1",
        "urn:schemas-upnp-org:device:MediaRenderer:1",
    )

    val mSearchPayloads: List<ByteArray> = searchTargets.map { target ->
        (
            "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: $MULTICAST_HOST:$MULTICAST_PORT\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 2\r\n" +
                "ST: $target\r\n\r\n"
            ).toByteArray()
    }

    fun isSamsungReply(reply: String): Boolean =
        reply.contains("samsung", ignoreCase = true) ||
            reply.contains("tizen", ignoreCase = true)

    fun extractSubnetPrefix(hostAddress: String?): String? {
        if (hostAddress.isNullOrBlank()) return null
        val lastDot = hostAddress.lastIndexOf('.')
        return if (lastDot > 0) hostAddress.substring(0, lastDot) else null
    }

    fun pickPreferredWifiAddress(candidates: List<LocalIpv4Candidate>): String? {
        if (candidates.isEmpty()) return null
        return candidates
            .sortedBy { candidate ->
                val name = candidate.interfaceName.lowercase()
                when {
                    name.startsWith("wlan") -> 0
                    name.startsWith("ap") || name.startsWith("swlan") -> 1
                    name.startsWith("eth") -> 2
                    name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("rmnet") -> 4
                    else -> 3
                }
            }
            .first()
            .hostAddress
    }
}

class NetworkTvDiscovery(context: Context) : TvDiscovery {
    private val appContext = context.applicationContext

    override suspend fun findTvIp(): String? = withContext(Dispatchers.IO) {
        val localIp = findWifiIpv4Address()
        coroutineScope {
            val found = CompletableDeferred<String?>()

            val ssdpJob = launch {
                val ip = discoverBySsdp(localIp)
                if (ip != null) {
                    found.complete(ip)
                }
            }

            val scanJob = launch {
                val ip = scanSubnet(localIp)
                if (ip != null) {
                    found.complete(ip)
                }
            }

            val watcher = launch {
                joinAll(ssdpJob, scanJob)
                found.complete(null)
            }

            val result = found.await()
            watcher.cancel()
            ssdpJob.cancel()
            scanJob.cancel()
            result
        }
    }

    // 1) Pergunta na rede quem é uma TV Samsung (protocolo SSDP)
    private suspend fun discoverBySsdp(localIp: String?): String? {
        val job = currentCoroutineContext()[Job]
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("tvremote")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        var socket: DatagramSocket? = null
        val cancellationHandle = job?.invokeOnCompletion { socket?.close() }
        try {
            val bindAddress = localIp?.let { runCatching { InetAddress.getByName(it) }.getOrNull() }
            socket = (if (bindAddress != null) DatagramSocket(0, bindAddress) else DatagramSocket()).apply {
                soTimeout = 700
                broadcast = true
            }
            val group = InetAddress.getByName(SsdpDiscoveryHelper.MULTICAST_HOST)
            repeat(2) {
                if (job?.isActive == false) return null
                SsdpDiscoveryHelper.mSearchPayloads.forEach { payload ->
                    socket.send(DatagramPacket(payload, payload.size, group, SsdpDiscoveryHelper.MULTICAST_PORT))
                }
            }
            val end = System.currentTimeMillis() + 3000
            val buf = ByteArray(2048)
            while (job?.isActive != false && System.currentTimeMillis() < end) {
                try {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                    val reply = String(packet.data, 0, packet.length)
                    val candidateIp = packet.address.hostAddress ?: continue
                    if (SsdpDiscoveryHelper.isSamsungReply(reply) || isSamsungTvHost(candidateIp)) {
                        return candidateIp
                    }
                } catch (_: SocketTimeoutException) {
                }
            }
        } catch (_: Exception) {
        } finally {
            cancellationHandle?.dispose()
            socket?.close()
            if (lock?.isHeld == true) {
                lock.release()
            }
        }
        return null
    }

    // 2) Plano B em paralelo: testa os endereços da sub-rede procurando a porta da TV (8002)
    private suspend fun scanSubnet(localIp: String?): String? = coroutineScope {
        val base = SsdpDiscoveryHelper.extractSubnetPrefix(localIp) ?: return@coroutineScope null
        val semaphore = Semaphore(64)
        val firstMatch = CompletableDeferred<String?>()

        val jobs = (1..254).map { hostSuffix ->
            launch(Dispatchers.IO) {
                if (firstMatch.isCompleted) return@launch
                val host = "$base.$hostSuffix"
                if (host == localIp) return@launch
                semaphore.withPermit {
                    if (firstMatch.isCompleted) return@withPermit
                    if (isSamsungTvHost(host)) {
                        firstMatch.complete(host)
                    }
                }
            }
        }

        val watcher = launch {
            jobs.joinAll()
            firstMatch.complete(null)
        }

        val result = firstMatch.await()
        watcher.cancel()
        jobs.forEach { it.cancel() }
        result
    }

    private fun isSamsungTvHost(host: String): Boolean {
        if (!isPortOpen(host, SamsungProtocol.REMOTE_PORT, timeoutMs = 450)) {
            return false
        }
        return verifyWebApiOrFallback(host)
    }

    private fun verifyWebApiOrFallback(host: String): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL("http://$host:${SamsungProtocol.WEB_API_PORT}/api/v2/").openConnection() as HttpURLConnection).apply {
                connectTimeout = 400
                readTimeout = 400
                requestMethod = "GET"
            }
            if (connection.responseCode in 200..299) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                body.contains("samsung", ignoreCase = true) ||
                    body.contains("SmartTV", ignoreCase = true)
            } else {
                // Alguns modelos antigos respondem na porta 8002 mesmo sem expor /api/v2/
                true
            }
        } catch (_: Exception) {
            true
        } finally {
            connection?.disconnect()
        }
    }

    private fun isPortOpen(host: String, port: Int, timeoutMs: Int): Boolean = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMs)
        }
        true
    } catch (_: Exception) {
        false
    }

    private fun findWifiIpv4Address(): String? {
        findConnectivityWifiIpv4()?.let { return it }
        return try {
            val candidates = NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress && it.isSiteLocalAddress }
                        .mapNotNull { addr ->
                            addr.hostAddress?.let { LocalIpv4Candidate(iface.name, it) }
                        }
                }
            SsdpDiscoveryHelper.pickPreferredWifiAddress(candidates)
        } catch (_: Exception) {
            null
        }
    }

    private fun findConnectivityWifiIpv4(): String? = try {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val wifiNetwork = cm.allNetworks.firstOrNull { network ->
            cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: cm.activeNetwork?.takeIf { network ->
            cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: return null

        cm.getLinkProperties(wifiNetwork)
            ?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (_: Exception) {
        null
    }
}
