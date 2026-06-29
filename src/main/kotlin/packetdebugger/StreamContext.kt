package packetdebugger

class StreamContext {
    private val interfacePlacements = linkedMapOf<Int, InterfacePlacement>()
    private val componentText = linkedMapOf<ComponentKey, String>()
    private val componentModels = linkedMapOf<ComponentKey, String>()
    private val componentVisibility = linkedMapOf<ComponentKey, Boolean>()

    fun describe(row: PacketRow): String {
        val base = PacketDecoders.describe(row)
        if (row.direction != Direction.INBOUND) return base
        val context = runCatching { describeInbound(row) }.getOrDefault("")
        return listOf(base, context).filter { it.isNotBlank() }.distinct().joinToString("\n")
    }

    private fun describeInbound(row: PacketRow): String {
        val c = Cursor(row.payload)
        return when (row.opcode) {
            21 -> interfaceConfig(c)
            36 -> animateInterface(c)
            50 -> displayItemModel(c)
            66 -> displayPlayerModel(c)
            73 -> displayNpcModel(c)
            130 -> displayInterfaceModel(c)
            149 -> closeInterface(c)
            155 -> openInterface(c)
            171 -> setInterfaceString(c)
            else -> ""
        }
    }

    private fun interfaceConfig(c: Cursor): String {
        val hidden = c.byteC() == 1
        c.short()
        val key = ComponentKey.fromHash(c.leInt())
        componentVisibility[key] = hidden
        return "ui state: ${key.label()} visibility=${if (hidden) "hidden" else "shown"}"
    }

    private fun animateInterface(c: Cursor): String {
        val key = ComponentKey.fromHash(c.intB())
        val animation = c.leShort()
        c.shortA()
        return "ui state: ${key.label()} animation=$animation${componentDetails(key)}"
    }

    private fun displayItemModel(c: Cursor): String {
        val value = c.int()
        val key = ComponentKey.fromHash(c.intB())
        val itemId = c.leShortA()
        c.leShort()
        val itemText = if (itemId == 65535) "none/clear (65535)" else itemId.toString()
        val text = "item=$itemText amountOrZoom=$value"
        componentModels[key] = text
        return "ui state: ${key.label()} model $text${componentDetails(key, includeModel = false)}"
    }

    private fun displayPlayerModel(c: Cursor): String {
        c.leShortA()
        val key = ComponentKey.fromHash(c.intA())
        componentModels[key] = "player model"
        return "ui state: ${key.label()} model player${componentDetails(key, includeModel = false)}"
    }

    private fun displayNpcModel(c: Cursor): String {
        val npcId = c.shortA()
        val key = ComponentKey.fromHash(c.leInt())
        c.leShort()
        componentModels[key] = "npc=$npcId"
        return "ui state: ${key.label()} model npc=$npcId${componentDetails(key, includeModel = false)}"
    }

    private fun displayInterfaceModel(c: Cursor): String {
        val key = ComponentKey.fromHash(c.leInt())
        c.leShortA()
        val modelId = c.shortA()
        componentModels[key] = "model=$modelId"
        return "ui state: ${key.label()} model=$modelId${componentDetails(key, includeModel = false)}"
    }

    private fun closeInterface(c: Cursor): String {
        c.short()
        val window = c.short()
        val child = if (c.remaining() >= 2) c.short() else -1
        val removed = interfacePlacements.remove((window shl 16) or (child and 0xffff))
        return if (removed == null) {
            "ui state: close parent=$window:$child"
        } else {
            "ui state: close interface id=${removed.interfaceId} from parent=$window:$child"
        }
    }

    private fun openInterface(c: Cursor): String {
        val walkable = c.uByte() == 1
        val parentHash = c.intB()
        c.shortA()
        val interfaceId = c.short()
        val parent = ComponentKey.fromHash(parentHash)
        interfacePlacements[parentHash] = InterfacePlacement(parent, interfaceId, walkable)
        return "ui state: open interface id=$interfaceId in parent=${parent.label()} walkable=$walkable"
    }

    private fun setInterfaceString(c: Cursor): String {
        val key = ComponentKey.fromHash(c.intB())
        val text = c.string()
        componentText[key] = text
        if (c.remaining() >= 2) c.shortA()
        return "ui state: ${key.label()} text=${text.ifBlank { "<blank>" }}${componentDetails(key, includeText = false)}"
    }

    private fun componentDetails(key: ComponentKey, includeText: Boolean = true, includeModel: Boolean = true): String {
        val details = mutableListOf<String>()
        if (includeText) componentText[key]?.let { details += "text=$it" }
        if (includeModel) componentModels[key]?.let { details += it }
        componentVisibility[key]?.let { details += "visibility=${if (it) "hidden" else "shown"}" }
        return if (details.isEmpty()) "" else " (${details.joinToString(", ")})"
    }
}

private data class InterfacePlacement(val parent: ComponentKey, val interfaceId: Int, val walkable: Boolean)
private data class ComponentKey(val interfaceId: Int, val childId: Int) {
    fun label(): String = "$interfaceId:$childId"

    companion object {
        fun fromHash(hash: Int): ComponentKey = ComponentKey(hash ushr 16, hash and 0xffff)
    }
}