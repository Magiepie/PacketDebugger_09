package packetdebugger

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

data class ProxyOptions(val listenHost: String, val listenPort: Int, val targetHost: String, val targetPort: Int, val auxListenPort: Int, val auxTargetPort: Int) {
    companion object {
        fun from(args: Array<String>): ProxyOptions {
            var listenHost = DEFAULT_LISTEN_HOST
            var listenPort = DEFAULT_LISTEN_PORT
            var targetHost = DEFAULT_TARGET_HOST
            var targetPort = DEFAULT_TARGET_PORT
            var auxListenPort = DEFAULT_AUX_LISTEN_PORT
            var auxTargetPort = DEFAULT_AUX_TARGET_PORT
            var i = 0
            while (i < args.size) {
                when (args[i]) {
                    "--listen-host" -> listenHost = args.value(++i, "--listen-host")
                    "--listen-port" -> listenPort = args.value(++i, "--listen-port").toInt()
                    "--target-host" -> targetHost = args.value(++i, "--target-host")
                    "--target-port" -> targetPort = args.value(++i, "--target-port").toInt()
                    "--aux-listen-port", "--js5-listen-port" -> auxListenPort = args.value(++i, args[i - 1]).toInt()
                    "--aux-target-port", "--js5-target-port" -> auxTargetPort = args.value(++i, args[i - 1]).toInt()
                    else -> error("Unknown argument: ${args[i]}")
                }
                i++
            }
            return ProxyOptions(listenHost, listenPort, targetHost, targetPort, auxListenPort, auxTargetPort)
        }
        private fun Array<String>.value(index: Int, name: String): String {
            require(index in indices) { "Missing value for $name" }
            return this[index]
        }
    }
}

class PacketProxy(private val options: ProxyOptions, private val eventSink: (String) -> Unit) {
    @Volatile var packetSink: (PacketRow) -> Unit = {}
    @Volatile private var running = false
    private var serverSocket: ServerSocket? = null
    private var auxServerSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var targetSocket: Socket? = null

    fun start() {
        running = true
        thread(name = "packet-debugger-game-listener", isDaemon = true) { listen() }
        thread(name = "packet-debugger-js5-listener", isDaemon = true) { listenAux() }
    }
    fun stop() {
        running = false
        runCatching { clientSocket?.close() }; runCatching { targetSocket?.close() }; runCatching { serverSocket?.close() }; runCatching { auxServerSocket?.close() }
        eventSink("Stopped")
    }

    private fun listen() {
        try {
            serverSocket = ServerSocket(options.listenPort, 1, InetAddress.getByName(options.listenHost))
            eventSink("Game listener ${options.listenHost}:${options.listenPort} -> ${options.targetHost}:${options.targetPort}")
            while (running) {
                val client = serverSocket!!.accept()
                clientSocket = client
                packetSink(controlRow(Direction.OUTBOUND, "game client connected", 0, ByteArray(0)))
                targetSocket = Socket(options.targetHost, options.targetPort)
                packetSink(controlRow(Direction.INBOUND, "game target connected", 0, ByteArray(0)))
                eventSink("Client connected")
                connect(client, targetSocket!!)
            }
        } catch (e: Exception) {
            if (running) eventSink("Proxy stopped: ${e.message}")
        }
    }


    private fun listenAux() {
        try {
            auxServerSocket = ServerSocket(options.auxListenPort, 8, InetAddress.getByName(options.listenHost))
            eventSink("JS5/WL tunnel ${options.listenHost}:${options.auxListenPort} -> ${options.targetHost}:${options.auxTargetPort}")
            while (running) {
                val client = auxServerSocket!!.accept()
                val target = Socket(options.targetHost, options.auxTargetPort)
                eventSink("JS5/WL connected")
                packetSink(auxRow(Direction.OUTBOUND, "js5/wl connect", 0, ByteArray(0)))
                tunnel(client, target)
            }
        } catch (e: Exception) {
            if (running) eventSink("JS5/WL tunnel stopped: ${e.message}")
        }
    }

    private fun tunnel(client: Socket, target: Socket) {
        fun closeBoth() { runCatching { client.close() }; runCatching { target.close() } }
        fun pump(from: Socket, to: Socket, direction: Direction) {
            val parser = OpportunisticGameParser(direction)
            runCatching {
                val input = BufferedInputStream(from.getInputStream())
                val output = BufferedOutputStream(to.getOutputStream())
                val buffer = ByteArray(8192)
                while (running) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    val payload = buffer.copyOf(read)
                    output.write(payload)
                    output.flush()
                    val parsed = parser.accept(payload)
                    if (parsed.isEmpty()) {
                        packetSink(auxRow(direction, "js5/wl bytes", read, payload))
                    } else {
                        parsed.forEach(packetSink)
                    }
                }
            }
            packetSink(auxRow(direction, "js5/wl closed", 0, ByteArray(0)))
            closeBoth()
        }
        thread(name = "js5-client-to-target", isDaemon = true) { pump(client, target, Direction.OUTBOUND) }
        thread(name = "js5-target-to-client", isDaemon = true) { pump(target, client, Direction.INBOUND) }
    }
    private fun connect(client: Socket, target: Socket) {
        val clientIn = BufferedInputStream(client.getInputStream())
        val clientOut = BufferedOutputStream(client.getOutputStream())
        val targetIn = BufferedInputStream(target.getInputStream())
        val targetOut = BufferedOutputStream(target.getOutputStream())
        val state = ProxyState()
        thread(name = "client-to-server", isDaemon = true) {
            runCatching { clientToServer(clientIn, targetOut, state) }.onFailure { if (running) eventSink("Client stream closed: ${it.message}") }
            stop()
        }
        thread(name = "server-to-client", isDaemon = true) {
            runCatching { serverToClient(targetIn, clientOut, state) }.onFailure { if (running) eventSink("Server stream closed: ${it.message}") }
            stop()
        }
    }

    private fun clientToServer(input: BufferedInputStream, output: BufferedOutputStream, state: ProxyState) {
        while (running) {
            if (!state.loginComplete) { forwardClientLogin(input, output, state); continue }
            val frame = readFrame(input, clientPacketSizes, state.clientInputCipher, state.clientCipherMode)
            state.clientCipherMode = frameMode(state.clientCipherMode, frame)
            writeFrame(output, frame, clientPacketSizes)
            val def = ClientPackets[frame.opcode]
            val row = PacketRow(now(), Direction.OUTBOUND, frame.opcode, frame.size, def.name, def.category, frame.payload)
            packetSink(row.copy(decodedOverride = state.streamContext.describe(row).ifBlank { null }))
        }
    }

    private fun serverToClient(input: BufferedInputStream, output: BufferedOutputStream, state: ProxyState) {
        while (running) {
            if (!state.handshakeDone) {
                val response = input.readRequired(9); output.write(response); output.flush(); state.handshakeDone = true; packetSink(controlRow(Direction.INBOUND, "game handshake response", response.size, response)); continue
            }
            if (!state.loginComplete) {
                val response = input.read(); if (response < 0) error("Server closed during login")
                output.write(response)
                packetSink(controlRow(Direction.INBOUND, "game login response $response", 1, byteArrayOf(response.toByte())))
                if (response == 2) { val world = input.readRequired(11); output.write(world); state.loginComplete = true; packetSink(controlRow(Direction.INBOUND, "game login complete", world.size, world)); eventSink("Login complete; reading packets") }
                output.flush(); continue
            }
            val frame = readFrame(input, serverPacketSizes, state.serverOutputCipher, state.serverCipherMode)
            state.serverCipherMode = frameMode(state.serverCipherMode, frame)
            writeFrame(output, frame, serverPacketSizes)
            val def = ServerPackets[frame.opcode]
            val row = PacketRow(now(), Direction.INBOUND, frame.opcode, frame.size, def.name, def.category, frame.payload)
            packetSink(row.copy(decodedOverride = state.streamContext.describe(row).ifBlank { null }))
        }
    }

    private fun forwardClientLogin(input: BufferedInputStream, output: BufferedOutputStream, state: ProxyState) {
        if (!state.handshakeSent) {
            val handshake = input.readRequired(2); output.write(handshake); output.flush(); state.handshakeSent = true; packetSink(controlRow(Direction.OUTBOUND, "game handshake request", handshake.size, handshake)); return
        }
        val opcode = input.read(); if (opcode < 0) error("Client closed during login")
        val sizeBytes = input.readRequired(2)
        val size = ((sizeBytes[0].toInt() and 0xff) shl 8) or (sizeBytes[1].toInt() and 0xff)
        val payload = input.readRequired(size)
        packetSink(controlRow(Direction.OUTBOUND, "game login request opcode=$opcode size=$size", payload.size, payload))
        extractIsaacPairFromLoginPayload(payload)?.let { pair ->
            state.clientInputCipher = pair.input
            state.serverOutputCipher = pair.output
            eventSink("ISAAC seeds captured from login; auto-detecting opcode cipher")
            packetSink(controlRow(Direction.INBOUND, "isaac seeds captured", 0, ByteArray(0)))
        } ?: eventSink("Could not capture ISAAC seeds from login payload")
        output.write(opcode); output.write(sizeBytes); output.write(payload); output.flush()
    }

    private fun readFrame(input: BufferedInputStream, sizes: IntArray, cipher: IsaacCipher?, mode: CipherMode): Frame {
        val rawOpcode = input.read(); if (rawOpcode < 0) error("Stream closed")
        val opcode = decodeOpcode(rawOpcode, sizes, cipher, mode)
        val header = sizes.getOrElse(opcode) { -3 }
        require(header != -3) { "Unknown packet opcode raw=$rawOpcode decoded=$opcode; cannot determine packet length" }
        val size = when (header) {
            -1 -> input.read().also { if (it < 0) error("Closed while reading byte length") }
            -2 -> { val b = input.readRequired(2); ((b[0].toInt() and 0xff) shl 8) or (b[1].toInt() and 0xff) }
            else -> header
        }
        return Frame(rawOpcode, opcode, size, input.readRequired(size))
    }


    private fun decodeOpcode(rawOpcode: Int, sizes: IntArray, cipher: IsaacCipher?, mode: CipherMode): Int {
        if (cipher == null || mode == CipherMode.DISABLED) return rawOpcode
        if (mode == CipherMode.ENABLED) return (rawOpcode - cipher.nextValue()) and 0xff
        val rawKnown = sizes.getOrElse(rawOpcode) { -3 } != -3
        val trial = cipher.copy()
        val decoded = (rawOpcode - trial.nextValue()) and 0xff
        val decodedKnown = sizes.getOrElse(decoded) { -3 } != -3
        return if (!rawKnown && decodedKnown) {
            cipher.nextValue()
            decoded
        } else {
            rawOpcode
        }
    }

    private fun frameMode(current: CipherMode, frame: Frame): CipherMode = when {
        current != CipherMode.UNKNOWN -> current
        frame.rawOpcode != frame.opcode -> CipherMode.ENABLED
        else -> current
    }
    private fun writeFrame(output: BufferedOutputStream, frame: Frame, sizes: IntArray) {
        output.write(frame.rawOpcode)
        when (sizes[frame.opcode]) { -1 -> output.write(frame.size); -2 -> { output.write(frame.size ushr 8); output.write(frame.size) } }
        output.write(frame.payload); output.flush()
    }
}

class ProxyState {
    var handshakeSent = false
    var handshakeDone = false
    var loginComplete = false
    var clientInputCipher: IsaacCipher? = null
    var serverOutputCipher: IsaacCipher? = null
    var clientCipherMode = CipherMode.UNKNOWN
    var serverCipherMode = CipherMode.UNKNOWN
    val streamContext = StreamContext()
}

class OpportunisticGameParser(private val direction: Direction) {
    private var pending = ByteArray(0)
    private var misses = 0

    fun accept(bytes: ByteArray): List<PacketRow> {
        pending += bytes
        val parsed = mutableListOf<PacketRow>()
        var offset = 0
        val sizes = if (direction == Direction.INBOUND) serverPacketSizes else clientPacketSizes
        val catalog = if (direction == Direction.INBOUND) ServerPackets else ClientPackets

        while (offset < pending.size) {
            val opcode = pending[offset].toInt() and 0xff
            val header = sizes.getOrElse(opcode) { -3 }
            if (header == -3) {
                misses++
                if (misses > 3) {
                    pending = ByteArray(0)
                    return emptyList()
                }
                break
            }
            var cursor = offset + 1
            val size = when (header) {
                -1 -> {
                    if (cursor >= pending.size) break
                    pending[cursor++].toInt() and 0xff
                }
                -2 -> {
                    if (cursor + 1 >= pending.size) break
                    ((pending[cursor++].toInt() and 0xff) shl 8) or (pending[cursor++].toInt() and 0xff)
                }
                else -> header
            }
            if (size < 0 || cursor + size > pending.size) break
            val payload = pending.copyOfRange(cursor, cursor + size)
            val def = catalog[opcode]
            parsed += PacketRow(now(), direction, opcode, size, def.name, def.category, payload)
            offset = cursor + size
            misses = 0
        }
        if (offset > 0) pending = pending.copyOfRange(offset, pending.size)
        return parsed
    }
}


