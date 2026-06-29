package packetdebugger

import java.nio.charset.Charset
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val DEFAULT_LISTEN_HOST = "0.0.0.0"
const val DEFAULT_LISTEN_PORT = 43594
const val DEFAULT_TARGET_HOST = "test.2009scape.org"
const val DEFAULT_TARGET_PORT = 43594
const val DEFAULT_AUX_LISTEN_PORT = 43595
const val DEFAULT_AUX_TARGET_PORT = 43595
const val MAX_PREVIEW_BYTES = 512
val cp1252: Charset = Charset.forName("windows-1252")
val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

enum class Direction(val text: String) { INBOUND("server -> client"), OUTBOUND("client -> server") }
enum class Category { CHAT, GROUND_ITEMS, ITEMS, NPCS, PLAYERS, SCENERY, INTERFACES, WALKING, CLAN, FRIENDS, TRACKING, SYSTEM, SCENE, CONTAINERS, CONFIGS, MEDIA, UNKNOWN }
data class PacketDef(val opcode: Int, val size: Int, val name: String, val category: Category)
data class Frame(val rawOpcode: Int, val opcode: Int, val size: Int, val payload: ByteArray)
data class PacketRow(val time: String, val direction: Direction, val opcode: Int, val size: Int, val name: String, val category: Category, val payload: ByteArray, val decodedOverride: String? = null) {
    fun hex(): String = payload.take(MAX_PREVIEW_BYTES).joinToString(" ") { (it.toInt() and 0xff).toString(16).padStart(2, '0') } + if (payload.size > MAX_PREVIEW_BYTES) " ..." else ""
    fun text(): String = printableText(payload).take(240)
    fun decoded(): String = decodedOverride ?: PacketDecoders.describe(this)
    fun preview(): String = decoded().lineSequence().firstOrNull { it.isNotBlank() }?.take(220) ?: text().ifBlank { hex().take(180) }
    fun isPing(): Boolean = direction == Direction.OUTBOUND && opcode == 93
    fun categories(): Set<Category> {
        val categories = linkedSetOf(category)
        val decodedText = decoded().lowercase(Locale.ROOT)
        if (decodedText.contains("ground item")) categories += Category.GROUND_ITEMS
        if (decodedText.contains("construct scenery") || decodedText.contains("clear scenery") || decodedText.contains("scenery action")) categories += Category.SCENERY
        if (decodedText.contains("public chat") || decodedText.contains("private message") || decodedText.contains("clan message") || decodedText.contains("game message") || decodedText.contains("dialogue/resource text")) categories += Category.CHAT
        return categories
    }
    fun categoryText(): String = categories().joinToString(" / ") { categoryLabel(it) }
}

fun now(): String = LocalTime.now().format(timeFormat)
fun categoryLabel(category: Category): String = category.name.lowercase(Locale.ROOT).split('_').joinToString(" ") { it.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } }
fun printableText(data: ByteArray): String {
    val runs = mutableListOf<String>()
    val current = StringBuilder()
    fun flush() {
        if (current.length >= 4) runs += current.toString()
        current.clear()
    }
    for (byte in data) {
        val value = byte.toInt() and 0xff
        if (value in 32..126) current.append(value.toChar()) else flush()
    }
    flush()
    return runs.joinToString(" | ")
}
fun systemRow(message: String) = PacketRow(now(), Direction.INBOUND, -1, 0, message, Category.SYSTEM, ByteArray(0))
fun auxRow(direction: Direction, name: String, size: Int, payload: ByteArray) = PacketRow(now(), direction, -1, size, name, Category.SYSTEM, payload)
fun controlRow(direction: Direction, name: String, size: Int, payload: ByteArray) = PacketRow(now(), direction, -1, size, name, Category.SYSTEM, payload)








