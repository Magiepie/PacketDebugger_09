package packetdebugger

import javax.swing.SwingUtilities
import kotlin.system.exitProcess

object PacketDebugger {
    @JvmStatic
    fun main(args: Array<String>) {
        run(args)
    }
}

fun main(args: Array<String>) {
    run(args)
}

private fun run(args: Array<String>) {
    if (args.contains("--console")) {
        val proxy = PacketProxy(ProxyOptions.from(args.filterNot { it == "--console" }.toTypedArray()), ::println)
        proxy.packetSink = { println("${it.time} ${it.direction.text} ${it.name}/${it.opcode} size=${it.size}") }
        proxy.start()
        println("Packet Debugger running. Type quit to stop.")
        while (!readlnOrNull().equals("quit", ignoreCase = true)) Unit
        proxy.stop()
        exitProcess(0)
    }
    SwingUtilities.invokeLater { PacketDebuggerWindow().show() }
}
