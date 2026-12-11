package com.example.survival.multiplayer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue

class LanMultiplayerTransport {

    interface HostListener {
        fun onClientConnected(clientId: String)
        fun onHostMessage(clientId: String, msg: JSONObject)
        fun onClientDisconnected(clientId: String)
        fun currentRoomBeaconSnapshot(): DiscoveredLanRoom?
    }

    interface ClientListener {
        fun onConnected()
        fun onClientMessage(msg: JSONObject)
        fun onDisconnected(reason: String, hostInitiated: Boolean)
    }

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var beaconJob: Job? = null
    private var acceptJob: Job? = null

    private var discoverySocket: DatagramSocket? = null
    private var discoveryJob: Job? = null
    private val discoveredMap = ConcurrentHashMap<String, DiscoveredLanRoom>()

    private class ConnectedPeer(
        val id: String,
        val socket: Socket,
        val outQueue: LinkedBlockingQueue<String> = LinkedBlockingQueue(256)
    ) {
        @Volatile
        var lastSeenMs: Long = System.currentTimeMillis()
        @Volatile
        var closed: Boolean = false
    }

    private val peers = ConcurrentHashMap<String, ConnectedPeer>()
    private var hostListener: HostListener? = null

    private var clientSocket: Socket? = null
    private val clientOutQueue = LinkedBlockingQueue<String>(256)
    private var clientJob: Job? = null
    private var clientListener: ClientListener? = null
    @Volatile
    private var clientExplicitDisconnect = false

    val activeHostPort: Int
        get() = serverSocket?.localPort ?: LanProtocol.DEFAULT_TCP_PORT

    fun getLocalWifiIpAddress(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            var fallback: String? = null
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (nif.name.startsWith("wlan") || nif.name.startsWith("ap")) {
                            return@runCatching ip
                        }
                        if (fallback == null) fallback = ip
                    }
                }
            }
            fallback ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    private fun collectBroadcastAddresses(): List<InetAddress> {
        val list = ArrayList<InetAddress>(4)
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (ia in nif.interfaceAddresses) {
                    ia.broadcast?.let { list.add(it) }
                }
            }
        }
        runCatching { list.add(InetAddress.getByName("255.255.255.255")) }
        return list.distinct()
    }

    private fun ensureScope(): CoroutineScope {
        if (!scope.isActive) {
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        }
        return scope
    }

    fun startHost(
        preferredPort: Int = LanProtocol.DEFAULT_TCP_PORT,
        enableBeacon: Boolean = true,
        listener: HostListener
    ): Result<Int> {
        stopAll(sendHostClosing = false)
        hostListener = listener
        val activeScope = ensureScope()

        val ss = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(preferredPort))
            }
        }.getOrElse {
            runCatching { ServerSocket(0) }.getOrElse { err ->
                return Result.failure(err)
            }
        }
        serverSocket = ss
        val boundPort = ss.localPort

        acceptJob = activeScope.launch {
            while (isActive && !ss.isClosed) {
                val sock = runCatching { ss.accept() }.getOrNull() ?: break
                runCatching {
                    sock.tcpNoDelay = true
                    sock.soTimeout = 0
                }
                if (peers.size >= LanProtocol.MAX_PLAYERS - 1) {
                    runCatching {
                        val w = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                        w.write(JSONObject().put("type", "ROOM_FULL").toString())
                        w.newLine()
                        w.flush()
                        sock.close()
                    }
                    continue
                }
                val peerId = "peer_${System.nanoTime()}"
                val peer = ConnectedPeer(peerId, sock)
                peers[peerId] = peer
                listener.onClientConnected(peerId)
                launchPeerLoops(activeScope, peer, listener)
            }
        }

        if (enableBeacon) {
            beaconJob = activeScope.launch {
                val udp = runCatching { DatagramSocket().apply { broadcast = true } }.getOrNull() ?: return@launch
                try {
                    while (isActive && serverSocket != null && !serverSocket!!.isClosed) {
                        val info = listener.currentRoomBeaconSnapshot()
                        if (info != null) {
                            val payload = JSONObject().apply {
                                put("magic", "SW_LAN_V1")
                                put("roomId", info.roomId)
                                put("hostName", info.hostName)
                                put("port", boundPort)
                                put("players", info.playerCount)
                                put("max", info.maxPlayers)
                                put("seed", info.seed)
                            }.toString().toByteArray(Charsets.UTF_8)

                            for (bcast in collectBroadcastAddresses()) {
                                runCatching {
                                    udp.send(DatagramPacket(payload, payload.size, bcast, LanProtocol.DISCOVERY_UDP_PORT))
                                }
                            }
                        }
                        delay(1100L)
                    }
                } finally {
                    runCatching { udp.close() }
                }
            }
        }
        return Result.success(boundPort)
    }

    private fun launchPeerLoops(
        activeScope: CoroutineScope,
        peer: ConnectedPeer,
        listener: HostListener
    ) {
        // Writer coroutine
        activeScope.launch {
            runCatching {
                val writer = BufferedWriter(OutputStreamWriter(peer.socket.getOutputStream(), Charsets.UTF_8))
                while (isActive && !peer.closed && !peer.socket.isClosed) {
                    val line = peer.outQueue.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS)
                    if (line != null) {
                        writer.write(line)
                        writer.newLine()
                        if (peer.outQueue.isEmpty()) writer.flush()
                    } else if (System.currentTimeMillis() - peer.lastSeenMs > LanProtocol.CLIENT_TIMEOUT_MS) {
                        break
                    }
                }
            }
            disconnectPeer(peer, listener)
        }

        // Reader coroutine
        activeScope.launch {
            runCatching {
                val reader = BufferedReader(InputStreamReader(peer.socket.getInputStream(), Charsets.UTF_8))
                while (isActive && !peer.closed && !peer.socket.isClosed) {
                    val line = reader.readLine() ?: break
                    peer.lastSeenMs = System.currentTimeMillis()
                    val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue
                    if (obj.optString("type") == "PING") {
                        sendToClient(peer.id, JSONObject().put("type", "PONG"))
                    } else {
                        listener.onHostMessage(peer.id, obj)
                    }
                }
            }
            disconnectPeer(peer, listener)
        }
    }

    private fun disconnectPeer(peer: ConnectedPeer, listener: HostListener) {
        if (peer.closed) return
        peer.closed = true
        peers.remove(peer.id)
        runCatching { peer.socket.close() }
        listener.onClientDisconnected(peer.id)
    }

    fun sendToClient(clientId: String, msg: JSONObject) {
        val p = peers[clientId] ?: return
        if (!p.closed) {
            if (!p.outQueue.offer(msg.toString())) {
                // Drop oldest stale position update if queue saturated
                p.outQueue.poll()
                p.outQueue.offer(msg.toString())
            }
        }
    }

    fun broadcastFromHost(msg: JSONObject, excludeClientId: String? = null) {
        val raw = msg.toString()
        for ((id, p) in peers) {
            if (id != excludeClientId && !p.closed) {
                if (!p.outQueue.offer(raw)) {
                    p.outQueue.poll()
                    p.outQueue.offer(raw)
                }
            }
        }
    }

    fun startDiscovery(onRoomsUpdated: (List<DiscoveredLanRoom>) -> Unit) {
        stopDiscovery()
        discoveredMap.clear()
        val activeScope = ensureScope()
        discoveryJob = activeScope.launch {
            val sock = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 1000
                    bind(InetSocketAddress(LanProtocol.DISCOVERY_UDP_PORT))
                }
            }.getOrNull()
            discoverySocket = sock
            val buf = ByteArray(1024)
            try {
                while (isActive && sock != null && !sock.isClosed) {
                    val pkt = DatagramPacket(buf, buf.size)
                    val gotPacket = runCatching {
                        sock.receive(pkt)
                        true
                    }.getOrDefault(false)

                    val now = System.currentTimeMillis()
                    if (gotPacket && pkt.length > 0) {
                        val txt = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val obj = runCatching { JSONObject(txt) }.getOrNull()
                        if (obj != null && obj.optString("magic") == "SW_LAN_V1") {
                            val roomId = obj.optString("roomId")
                            val hostIp = pkt.address?.hostAddress ?: continue
                            if (roomId.isNotEmpty()) {
                                discoveredMap[roomId] = DiscoveredLanRoom(
                                    roomId = roomId,
                                    hostName = obj.optString("hostName", "Хост"),
                                    hostIp = hostIp,
                                    tcpPort = obj.optInt("port", LanProtocol.DEFAULT_TCP_PORT),
                                    playerCount = obj.optInt("players", 1),
                                    maxPlayers = obj.optInt("max", LanProtocol.MAX_PLAYERS),
                                    seed = obj.optLong("seed", 0L),
                                    lastSeenMs = now
                                )
                            }
                        }
                    }
                    // Prune expired beacons
                    discoveredMap.entries.removeAll { now - it.value.lastSeenMs > 5500L }
                    onRoomsUpdated(discoveredMap.values.sortedBy { it.hostName })
                }
            } finally {
                runCatching { sock?.close() }
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        runCatching { discoverySocket?.close() }
        discoverySocket = null
    }

    fun connectToHost(
        hostIp: String,
        port: Int,
        listener: ClientListener
    ) {
        stopClient(explicit = true)
        clientExplicitDisconnect = false
        clientListener = listener
        clientOutQueue.clear()
        val activeScope = ensureScope()

        clientJob = activeScope.launch {
            var hostInitiatedClose = false
            var disconnectReason = "Соединение с хостом потеряно"
            val sock = Socket()
            try {
                sock.connect(InetSocketAddress(hostIp, port), 4500)
                sock.tcpNoDelay = true
                clientSocket = sock
                listener.onConnected()

                val writerJob = launch {
                    val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                    while (isActive && !sock.isClosed) {
                        val line = clientOutQueue.poll(400, java.util.concurrent.TimeUnit.MILLISECONDS)
                        if (line != null) {
                            writer.write(line)
                            writer.newLine()
                            if (clientOutQueue.isEmpty()) writer.flush()
                        }
                    }
                }

                val pingJob = launch {
                    while (isActive && !sock.isClosed) {
                        delay(LanProtocol.HEARTBEAT_INTERVAL_MS)
                        sendFromClient(JSONObject().put("type", "PING"))
                    }
                }

                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue
                    when (obj.optString("type")) {
                        "PONG" -> Unit
                        "ROOM_FULL" -> {
                            hostInitiatedClose = true
                            disconnectReason = "Комната заполнена (максимум 4 игрока)"
                            break
                        }
                        "HOST_CLOSING" -> {
                            hostInitiatedClose = true
                            disconnectReason = "Хост завершил игровую сессию"
                            break
                        }
                        else -> listener.onClientMessage(obj)
                    }
                }
                writerJob.cancel()
                pingJob.cancel()
            } catch (e: Exception) {
                disconnectReason = e.message ?: "Не удалось подключиться к $hostIp:$port"
            } finally {
                runCatching { sock.close() }
                if (clientSocket === sock) clientSocket = null
                if (!clientExplicitDisconnect) {
                    listener.onDisconnected(disconnectReason, hostInitiatedClose)
                }
            }
        }
    }

    fun sendFromClient(msg: JSONObject) {
        if (clientSocket == null || clientSocket!!.isClosed) return
        val raw = msg.toString()
        if (!clientOutQueue.offer(raw)) {
            clientOutQueue.poll()
            clientOutQueue.offer(raw)
        }
    }

    fun stopClient(explicit: Boolean = true) {
        clientExplicitDisconnect = explicit
        clientJob?.cancel()
        clientJob = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientOutQueue.clear()
    }

    fun stopHost(sendHostClosing: Boolean = true) {
        if (sendHostClosing) {
            val bye = JSONObject().put("type", "HOST_CLOSING").toString()
            for (peer in peers.values) {
                runCatching {
                    val w = BufferedWriter(OutputStreamWriter(peer.socket.getOutputStream(), Charsets.UTF_8))
                    w.write(bye)
                    w.newLine()
                    w.flush()
                }
            }
        }
        beaconJob?.cancel()
        beaconJob = null
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        peers.values.forEach {
            it.closed = true
            runCatching { it.socket.close() }
        }
        peers.clear()
        hostListener = null
    }

    fun stopAll(sendHostClosing: Boolean = true) {
        stopDiscovery()
        stopClient(explicit = true)
        stopHost(sendHostClosing = sendHostClosing)
    }

    fun release() {
        stopAll(sendHostClosing = true)
        scope.cancel()
    }
}
