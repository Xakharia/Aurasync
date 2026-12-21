package com.example.network

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.example.model.CheckHealth
import com.example.model.DiscoveredHost
import com.example.model.SpeakerEndpoint
import com.example.model.SpeakerTransport
import com.example.model.ToneFrequencyMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Wi-Fi Host + Receiver multi-speaker sync transport:
 * - TCP control server (48720) for HELLO, PING/PONG RTT, VOL, MUTE, DELAY, DUCK, PING_TONE
 * - UDP PCM audio stream (48721) broadcasting 16-bit mono chunks to all connected receivers
 * - UDP LAN discovery beacon (48722) so receiver phones find Hosts automatically
 */
class WifiSyncEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onReceiverAudioPacket: (ShortArray, Int) -> Unit,
    private val onReceiverControlCommand: (volume: Int?, muted: Boolean?, delayMs: Int?, ducking: Boolean?, pingMode: ToneFrequencyMode?) -> Unit
) {
    private val _localIp = MutableStateFlow(resolveLocalIpv4())
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _serverRunning = MutableStateFlow(false)
    val serverRunning: StateFlow<Boolean> = _serverRunning.asStateFlow()

    private val _connectedReceivers = MutableStateFlow<List<SpeakerEndpoint>>(emptyList())
    val connectedReceivers: StateFlow<List<SpeakerEndpoint>> = _connectedReceivers.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val discoveredHosts: StateFlow<List<DiscoveredHost>> = _discoveredHosts.asStateFlow()

    private val _connectedHost = MutableStateFlow<DiscoveredHost?>(null)
    val connectedHost: StateFlow<DiscoveredHost?> = _connectedHost.asStateFlow()

    private val _statusMessage = MutableStateFlow("Idle — start Host or join a Host")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private data class RemoteClient(
        val id: String,
        val ip: String,
        val socket: Socket,
        val writer: PrintWriter,
        var endpoint: SpeakerEndpoint
    )

    private val clients = ConcurrentHashMap<String, RemoteClient>()
    private var serverSocket: ServerSocket? = null
    private var udpSendSocket: DatagramSocket? = null
    private var hostAcceptJob: Job? = null
    private var beaconJob: Job? = null
    private var rttJob: Job? = null
    private var discoveryListenJob: Job? = null
    private var receiverJob: Job? = null
    private var receiverAudioJob: Job? = null
    private var audioSeq = 0

    fun refreshLocalIp() {
        _localIp.value = resolveLocalIpv4()
    }

    fun startHostServer() {
        if (_serverRunning.value) return
        stopReceiver()
        refreshLocalIp()
        _serverRunning.value = true
        _statusMessage.value = "Host live on ${_localIp.value}:$TCP_PORT — waiting for receivers"

        hostAcceptJob = scope.launch(Dispatchers.IO) {
            try {
                udpSendSocket = DatagramSocket()
                val ss = ServerSocket(TCP_PORT)
                serverSocket = ss
                while (isActive) {
                    val socket = ss.accept()
                    handleIncomingReceiver(socket)
                }
            } catch (_: CancellationException) {
                // Normal shutdown
            } catch (e: Exception) {
                _statusMessage.value = "Host error: ${e.message ?: "port unavailable"}"
            } finally {
                _serverRunning.value = false
            }
        }

        // Broadcast discovery beacon every 2.2s
        beaconJob = scope.launch(Dispatchers.IO) {
            val hostName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
            val beaconSocket = runCatching { DatagramSocket().apply { broadcast = true } }.getOrNull()
                ?: return@launch
            try {
                while (isActive) {
                    val payload = "AURASYNC_HOST|$hostName|${_localIp.value}|$TCP_PORT".toByteArray()
                    runCatching {
                        val pkg = DatagramPacket(
                            payload,
                            payload.size,
                            InetAddress.getByName("255.255.255.255"),
                            DISCOVERY_PORT
                        )
                        beaconSocket.send(pkg)
                    }
                    delay(2200L)
                }
            } finally {
                runCatching { beaconSocket.close() }
            }
        }

        // Periodic RTT clock check every 5s
        rttJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val now = System.currentTimeMillis()
                clients.values.forEach { client ->
                    runCatching { client.writer.println("PING|$now") }
                }
                delay(5000L)
            }
        }
    }

    fun stopHostServer() {
        hostAcceptJob?.cancel()
        beaconJob?.cancel()
        rttJob?.cancel()
        hostAcceptJob = null
        beaconJob = null
        rttJob = null
        clients.values.forEach { runCatching { it.socket.close() } }
        clients.clear()
        runCatching { serverSocket?.close() }
        runCatching { udpSendSocket?.close() }
        serverSocket = null
        udpSendSocket = null
        _serverRunning.value = false
        _connectedReceivers.value = emptyList()
        _statusMessage.value = "Host stopped"
    }

    fun broadcastAudioChunk(samples: ShortArray, count: Int) {
        if (!_serverRunning.value || clients.isEmpty()) return
        val sock = udpSendSocket ?: return
        val safeCount = count.coerceAtMost(512) // keep UDP packet well below MTU
        var offset = 0
        while (offset < count) {
            val slice = (count - offset).coerceAtMost(safeCount)
            val byteBuf = ByteBuffer.allocate(16 + slice * 2).order(ByteOrder.LITTLE_ENDIAN)
            byteBuf.putInt(MAGIC_PCM)
            byteBuf.putInt(audioSeq++)
            byteBuf.putLong(System.currentTimeMillis())
            for (i in 0 until slice) {
                byteBuf.putShort(samples[offset + i])
            }
            val data = byteBuf.array()
            clients.values.forEach { client ->
                runCatching {
                    val addr = InetAddress.getByName(client.ip)
                    sock.send(DatagramPacket(data, data.size, addr, AUDIO_UDP_PORT))
                }
            }
            offset += slice
        }
    }

    fun sendCommandToSpeaker(speakerId: String, command: String) {
        val client = clients[speakerId] ?: return
        scope.launch(Dispatchers.IO) {
            runCatching { client.writer.println(command) }
        }
    }

    fun sendVolume(speakerId: String, volume: Int) = sendCommandToSpeaker(speakerId, "VOL|$volume")
    fun sendMute(speakerId: String, muted: Boolean) = sendCommandToSpeaker(speakerId, "MUTE|$muted")
    fun sendDelay(speakerId: String, delayMs: Int) = sendCommandToSpeaker(speakerId, "DELAY|$delayMs")
    fun sendDuck(speakerId: String, ducking: Boolean, duckVol: Int) =
        sendCommandToSpeaker(speakerId, if (ducking) "DUCK|$duckVol" else "UNDUCK")

    fun sendPingTone(speakerId: String, mode: ToneFrequencyMode) =
        sendCommandToSpeaker(speakerId, "PING_TONE|${mode.name}")

    fun startDiscoveryListener() {
        if (discoveryListenJob?.isActive == true) return
        discoveryListenJob = scope.launch(Dispatchers.IO) {
            val sock = runCatching { DatagramSocket(DISCOVERY_PORT) }.getOrNull() ?: return@launch
            val buf = ByteArray(512)
            try {
                while (isActive) {
                    val packet = DatagramPacket(buf, buf.size)
                    sock.receive(packet)
                    val msg = String(packet.data, 0, packet.length)
                    if (msg.startsWith("AURASYNC_HOST|")) {
                        val parts = msg.split("|")
                        if (parts.size >= 4) {
                            val host = DiscoveredHost(
                                name = parts[1],
                                ipAddress = parts[2],
                                port = parts[3].toIntOrNull() ?: TCP_PORT,
                                lastSeenMs = System.currentTimeMillis()
                            )
                            val updated = (_discoveredHosts.value
                                .filterNot { it.ipAddress == host.ipAddress } + host)
                                .filter { System.currentTimeMillis() - it.lastSeenMs < 15_000L }
                            _discoveredHosts.value = updated
                        }
                    }
                }
            } catch (_: Exception) {
                // Socket closed cleanly
            } finally {
                runCatching { sock.close() }
            }
        }
    }

    fun stopDiscoveryListener() {
        discoveryListenJob?.cancel()
        discoveryListenJob = null
    }

    fun connectAsReceiver(hostIp: String, port: Int = TCP_PORT) {
        stopHostServer()
        stopReceiver()
        val trimmed = hostIp.trim()
        if (trimmed.isEmpty()) return

        _statusMessage.value = "Connecting to $trimmed:$port..."
        receiverJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket(trimmed, port)
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
                val battery = readLocalBattery()
                writer.println("HELLO|$deviceName|$battery")

                val host = DiscoveredHost(
                    name = "Host ($trimmed)",
                    ipAddress = trimmed,
                    port = port,
                    lastSeenMs = System.currentTimeMillis()
                )
                _connectedHost.value = host
                _statusMessage.value = "Connected as Receiver to $trimmed"

                startReceiverAudioLoop()

                while (isActive) {
                    val line = reader.readLine() ?: break
                    val parts = line.split("|")
                    when (parts.firstOrNull()) {
                        "PING" -> {
                            val ts = parts.getOrNull(1) ?: "0"
                            writer.println("PONG|$ts|${readLocalBattery()}")
                        }
                        "VOL" -> onReceiverControlCommand(parts.getOrNull(1)?.toIntOrNull(), null, null, null, null)
                        "MUTE" -> onReceiverControlCommand(null, parts.getOrNull(1)?.toBooleanStrictOrNull(), null, null, null)
                        "DELAY" -> onReceiverControlCommand(null, null, parts.getOrNull(1)?.toIntOrNull(), null, null)
                        "DUCK" -> onReceiverControlCommand(parts.getOrNull(1)?.toIntOrNull(), null, null, true, null)
                        "UNDUCK" -> onReceiverControlCommand(null, null, null, false, null)
                        "PING_TONE" -> {
                            val mode = runCatching {
                                ToneFrequencyMode.valueOf(parts.getOrNull(1) ?: "")
                            }.getOrDefault(ToneFrequencyMode.NEAR_ULTRASONIC)
                            onReceiverControlCommand(null, null, null, null, mode)
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Normal disconnect
            } catch (e: Exception) {
                _statusMessage.value = "Connection failed: ${e.message ?: "unreachable"}"
            } finally {
                _connectedHost.value = null
                receiverAudioJob?.cancel()
            }
        }
    }

    fun stopReceiver() {
        receiverJob?.cancel()
        receiverAudioJob?.cancel()
        receiverJob = null
        receiverAudioJob = null
        _connectedHost.value = null
        if (!_serverRunning.value) {
            _statusMessage.value = "Disconnected"
        }
    }

    fun release() {
        stopHostServer()
        stopReceiver()
        stopDiscoveryListener()
    }

    private fun startReceiverAudioLoop() {
        receiverAudioJob?.cancel()
        receiverAudioJob = scope.launch(Dispatchers.IO) {
            val sock = runCatching { DatagramSocket(AUDIO_UDP_PORT) }.getOrNull() ?: return@launch
            val buf = ByteArray(1500)
            val pcm = ShortArray(600)
            try {
                while (isActive) {
                    val packet = DatagramPacket(buf, buf.size)
                    sock.receive(packet)
                    if (packet.length < 18) continue
                    val bb = ByteBuffer.wrap(packet.data, 0, packet.length).order(ByteOrder.LITTLE_ENDIAN)
                    val magic = bb.int
                    if (magic != MAGIC_PCM) continue
                    bb.int // seq
                    bb.long // host timestamp
                    val sampleCount = ((packet.length - 16) / 2).coerceAtMost(pcm.size)
                    for (i in 0 until sampleCount) {
                        pcm[i] = bb.short
                    }
                    onReceiverAudioPacket(pcm, sampleCount)
                }
            } catch (_: Exception) {
                // Clean exit
            } finally {
                runCatching { sock.close() }
            }
        }
    }

    private fun handleIncomingReceiver(socket: Socket) {
        scope.launch(Dispatchers.IO) {
            val ip = socket.inetAddress?.hostAddress ?: "unknown"
            val id = "wifi_$ip"
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = PrintWriter(socket.getOutputStream(), true)
                val endpoint = SpeakerEndpoint(
                    id = id,
                    name = "Receiver ($ip)",
                    address = ip,
                    transport = SpeakerTransport.WIFI_RECEIVER,
                    isConnected = true,
                    volume = 80,
                    lastCheckHealth = CheckHealth.UNMEASURED,
                    lastCheckNote = "Connected over Wi-Fi"
                )
                val client = RemoteClient(id, ip, socket, writer, endpoint)
                clients[id] = client
                publishReceivers()

                while (isActive) {
                    val line = reader.readLine() ?: break
                    val parts = line.split("|")
                    when (parts.firstOrNull()) {
                        "HELLO" -> {
                            val name = parts.getOrNull(1)?.ifBlank { null } ?: "Receiver ($ip)"
                            val bat = parts.getOrNull(2)?.toIntOrNull()
                            client.endpoint = client.endpoint.copy(name = name, batteryLevel = bat)
                            publishReceivers()
                        }
                        "PONG" -> {
                            val sentAt = parts.getOrNull(1)?.toLongOrNull() ?: continue
                            val rtt = (System.currentTimeMillis() - sentAt).toInt().coerceIn(0, 999)
                            val bat = parts.getOrNull(2)?.toIntOrNull()
                            client.endpoint = client.endpoint.copy(
                                networkRttMs = rtt,
                                batteryLevel = bat ?: client.endpoint.batteryLevel
                            )
                            publishReceivers()
                        }
                    }
                }
            } catch (_: Exception) {
                // Disconnected
            } finally {
                clients.remove(id)
                runCatching { socket.close() }
                publishReceivers()
            }
        }
    }

    private fun publishReceivers() {
        _connectedReceivers.value = clients.values.map { it.endpoint }
        val count = clients.size
        if (_serverRunning.value) {
            _statusMessage.value = if (count == 0) {
                "Host live on ${_localIp.value}:$TCP_PORT — waiting for receivers"
            } else {
                "Streaming to $count receiver${if (count == 1) "" else "s"} on Wi-Fi"
            }
        }
    }

    private fun readLocalBattery(): Int {
        return runCatching {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
        }.getOrDefault(-1)
    }

    private fun resolveLocalIpv4(): String = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
            ?.hostAddress ?: "No Wi-Fi IP"
    }.getOrDefault("No Wi-Fi IP")

    companion object {
        const val TCP_PORT = 48720
        const val AUDIO_UDP_PORT = 48721
        const val DISCOVERY_PORT = 48722
        private const val MAGIC_PCM = 0x4153594E // "ASYN"
    }
}
