package packetdebugger

object PacketDecoders {
    fun describe(row: PacketRow): String = runCatching {
        when {
            row.name.startsWith("js5/wl") -> js5(row)
            row.direction == Direction.OUTBOUND -> describeOutbound(row)
            row.direction == Direction.INBOUND -> describeInbound(row)
            else -> ""
        }
    }.getOrDefault("")

    private fun describeOutbound(row: PacketRow): String {
        val c = Cursor(row.payload)
        return when (row.opcode) {
            44 -> "command=${c.string()}"
            93 -> "heartbeat ping"
            75 -> mouseClicked(c)
            155, 196, 124, 199, 234, 168, 166, 64, 53, 9 -> interfaceAction(row.opcode, c)
            132 -> continueOption(c)
            157 -> "chat settings public=${c.uByte()} private=${c.uByte()} trade=${c.uByte()}"
            237 -> {
                val color = c.uByte(); val effect = c.uByte(); val chars = c.smart()
                val text = ChatCodec.decompress(c.remainingBytes(), chars)
                "public chat color=$color effect=$effect text=$text"
            }
            201 -> {
                val to = longToName(c.long()); val chars = c.uByte()
                val text = ChatCodec.decompress(c.remainingBytes(), chars)
                "private message to=$to text=$text"
            }
            3 -> "npc action option=2 index=${c.leShortA()}"
            30 -> "npc action option=4 index=${c.short()}"
            78 -> "npc action option=1 index=${c.leShort()}"
            148 -> "npc action option=3 index=${c.shortA()}"
            218 -> "npc action option=5 index=${c.leShort()}"
            68 -> "player action option=1 index=${c.leShortA()}"
            71 -> "player action option=3 index=${c.leShortA()}"
            114 -> "player action option=7 index=${c.leShortA()}"
            175 -> "player action option=8 index=${c.shortA()}"
            180 -> "player action option=4 index=${c.leShortA()}"
            66 -> { val x = c.leShort(); val item = c.short(); val y = c.leShortA(); "ground item action option=1 item=$item x=$x y=$y" }
            33 -> { val item = c.short(); val x = c.short(); val y = c.leShort(); "ground item action option=2 item=$item x=$x y=$y" }
            84 -> { val id = c.leShortA(); val y = c.leShortA(); val x = c.leShort(); sceneryAction(3, id, x, y) }
            170 -> sceneryAction(5, c.leShortA(), c.leShortA(), c.leShortA())
            194 -> { val y = c.leShortA(); val x = c.leShort(); val id = c.short(); sceneryAction(2, id, x, y) }
            247 -> { val y = c.leShort(); val x = c.leShortA(); val id = c.short(); sceneryAction(4, id, x, y) }
            254 -> { val x = c.leShort(); val id = c.shortA(); val y = c.short(); sceneryAction(1, id, x, y) }
            27 -> useWithItem(c)
            101 -> useWithGroundItem(c)
            115 -> useWithNpc(c)
            134 -> useWithScenery(c)
            248 -> useWithPlayer(c)
            215 -> walkPacket(c, false, "worldspace")
            77 -> walkPacket(c, false, "interact")
            39 -> walkPacket(c, true, "minimap")
            else -> ""
        }
    }

    private fun walkPacket(c: Cursor, minimap: Boolean, kind: String): String {
        val running = c.byteA() == 1
        var x = c.short()
        var y = c.shortA()
        val stepBytes = c.remaining() - if (minimap) 14 else 0
        val steps = if (stepBytes > 0) stepBytes / 2 else 0
        val offsets = mutableListOf<String>()
        repeat(steps) { i ->
            val offsetX = c.byteA()
            val offsetY = c.byteS()
            offsets += "$offsetX,$offsetY"
            if (i == steps - 1) {
                x += offsetX
                y += offsetY
            }
        }
        val extra = if (minimap && c.remaining() >= 14) {
            val clickedX = c.byteRaw()
            val clickedY = c.byteRaw()
            val rotation = c.short()
            " clicked=$clickedX,$clickedY rotation=$rotation"
        } else ""
        val path = if (offsets.isEmpty()) "" else " steps=${offsets.joinToString(" -> ")}"
        return "$kind walk dest=$x,$y running=$running$path$extra"
    }

    private fun mouseClicked(c: Cursor): String {
        val data = c.leShortA()
        val pos = c.intB()
        val rightClick = ((data ushr 15) and 1) == 1
        val delay = data and 0x7ff
        val x = pos ushr 16
        val y = pos and 0xffff
        val button = if (rightClick) "right" else "left"
        return "mouse clicked x=$x y=$y button=$button delay=$delay"
    }

    private fun interfaceAction(opcode: Int, c: Cursor): String {
        val option = mapOf(155 to 1, 196 to 2, 124 to 3, 199 to 4, 234 to 5, 168 to 6, 166 to 7, 64 to 8, 53 to 9, 9 to 10)[opcode] ?: 0
        val hash = c.int()
        val slot = c.short()
        return "interface action option=$option interface=${hash ushr 16} child=${hash and 0xffff} slot=$slot"
    }

    private fun continueOption(c: Cursor): String {
        val hash = c.intA()
        val slot = c.leShort()
        return "continue option interface=${hash ushr 16} child=${hash and 0xffff} slot=$slot"
    }

    private fun sceneryAction(option: Int, id: Int, x: Int, y: Int): String = "scenery action option=$option object=$id x=$x y=$y"

    private fun useWithNpc(c: Cursor): String {
        val hash = c.intB(); val slot = c.leShort(); val npc = c.leShort(); val item = c.leShortA()
        return "use item with npc item=$item slot=$slot interface=${hash ushr 16} npcIndex=$npc"
    }

    private fun useWithPlayer(c: Cursor): String {
        val player = c.leShortA(); val item = c.short(); val slot = c.short(); val hash = c.intB()
        return "use item with player item=$item slot=$slot interface=${hash ushr 16} playerIndex=$player"
    }

    private fun useWithItem(c: Cursor): String {
        val usedSlot = c.short(); val usedHash = c.leInt(); val withSlot = c.leShort(); val withHash = c.leInt(); val usedId = c.leShortA(); val withId = c.leShortA()
        return "use item with item used=$usedId slot=$usedSlot interface=${usedHash ushr 16}:${usedHash and 0xffff} target=$withId targetSlot=$withSlot targetInterface=${withHash ushr 16}:${withHash and 0xffff}"
    }

    private fun useWithScenery(c: Cursor): String {
        val x = c.shortA(); val item = c.short(); val y = c.leShort(); val slot = c.short(); c.leShort(); c.short(); val objectId = c.shortA()
        return "use item with scenery item=$item slot=$slot object=$objectId x=$x y=$y"
    }

    private fun useWithGroundItem(c: Cursor): String {
        val x = c.leShortA(); val slot = c.leShort(); val usedId = c.leShort(); val groundItemId = c.leShort(); val y = c.leShortA(); val hash = c.intB()
        return "use item with ground item item=$usedId slot=$slot interface=${hash ushr 16}:${hash and 0xffff} groundItem=$groundItemId x=$x y=$y"
    }

    private fun describeInbound(row: PacketRow): String {
        val c = Cursor(row.payload)
        return when (row.opcode) {
            37 -> varbitSmall(c)
            60 -> configSmall(c)
            65 -> csOrVarcSmall(c)
            69 -> varcLarge(c)
            84 -> varbitLarge(c)
            226 -> configLarge(c)
            21 -> interfaceConfig(c)
            36 -> animateInterface(c)
            149 -> closeInterface(c)
            155 -> openInterface(c)
            171 -> setInterfaceString(c)
            50 -> displayItemModel(c)
            66 -> displayPlayerModel(c)
            73 -> displayNpcModel(c)
            130 -> displayInterfaceModel(c)
            70 -> "game message=${c.string()}"
            14 -> groundItemAmount(c)
            33 -> groundItemSpawn(c)
            86, 88 -> "logout"
            145 -> "window pane bytes=${row.size}"
            55 -> "clan roster/update bytes=${row.size}"
            0 -> receivedPrivateMessage(c)
            54 -> clanMessage(c)
            71 -> sentPrivateMessage(c)
            225 -> playerUpdate(row.payload)
            240 -> groundItemDespawn(c)
            32 -> "npc update bytes=${row.size}"
            162 -> "scene graph bytes=${row.size}"
            230 -> chunkUpdate(c)
            234 -> runEnergy(c)
            214 -> "dynamic scene bytes=${row.size}"
            else -> ""
        }
    }




    private fun interfaceConfig(c: Cursor): String {
        val hidden = c.byteC() == 1
        val packetCount = c.short()
        val hash = c.leInt()
        return "interface config interface=${hash ushr 16} child=${hash and 0xffff} hidden=$hidden packetCount=$packetCount"
    }

    private fun animateInterface(c: Cursor): String {
        val hash = c.intB()
        val animation = c.leShort()
        val packetCount = c.shortA()
        return "animate interface animation=$animation interface=${hash ushr 16} child=${hash and 0xffff} packetCount=$packetCount"
    }

    private fun openInterface(c: Cursor): String {
        val walkable = c.uByte() == 1
        val parentHash = c.intB()
        val packetCount = c.shortA()
        val interfaceId = c.short()
        return "open interface id=$interfaceId parent=${parentHash ushr 16} child=${parentHash and 0xffff} walkable=$walkable packetCount=$packetCount"
    }

    private fun closeInterface(c: Cursor): String {
        val packetCount = c.short()
        val window = c.short()
        val child = if (c.remaining() >= 2) c.short() else -1
        return "close interface window=$window child=$child packetCount=$packetCount"
    }

    private fun setInterfaceString(c: Cursor): String {
        val hash = c.intB()
        val text = c.string()
        val packetCount = if (c.remaining() >= 2) c.shortA() else -1
        return "set interface string interface=${hash ushr 16} child=${hash and 0xffff} text=$text packetCount=$packetCount"
    }

    private fun displayItemModel(c: Cursor): String {
        val value = c.int()
        val hash = c.intB()
        val itemId = c.leShortA()
        val packetCount = c.leShort()
        val itemText = if (itemId == 65535) "none/clear (65535)" else itemId.toString()
        return "display item model item=$itemText amountOrZoom=$value interface=${hash ushr 16} child=${hash and 0xffff} packetCount=$packetCount"
    }

    private fun displayPlayerModel(c: Cursor): String {
        val packetCount = c.leShortA()
        val hash = c.intA()
        return "display player model interface=${hash ushr 16} child=${hash and 0xffff} packetCount=$packetCount"
    }

    private fun displayNpcModel(c: Cursor): String {
        val npcId = c.shortA()
        val hash = c.leInt()
        val packetCount = c.leShort()
        return "display npc model npc=$npcId interface=${hash ushr 16} child=${hash and 0xffff} packetCount=$packetCount"
    }

    private fun displayInterfaceModel(c: Cursor): String {
        val hash = c.leInt()
        val packetCount = c.leShortA()
        val modelId = c.shortA()
        return "display interface model model=$modelId interface=${hash ushr 16} child=${hash and 0xffff} packetCount=$packetCount"
    }

    private fun configSmall(c: Cursor): String {
        val id = c.shortA()
        val value = c.byteC()
        return "config small id=$id value=$value"
    }

    private fun configLarge(c: Cursor): String {
        val value = c.int()
        val id = c.shortA()
        return "config large id=$id value=$value"
    }

    private fun varbitSmall(c: Cursor): String {
        val encoded = c.uByte()
        val id = c.leShort()
        return "varbit small id=$id encoded=$encoded valueGuess=${encoded and 0x7f}"
    }

    private fun varbitLarge(c: Cursor): String {
        val encoded = c.leInt()
        val id = c.leShort()
        return "varbit large id=$id encoded=$encoded valueGuess=${encoded and 0x7fffffff}"
    }

    private fun csOrVarcSmall(c: Cursor): String {
        val packetCount = c.leShort()
        val value = c.byteC()
        val id = c.leShortA()
        return "cs/varc small packetCount=$packetCount id=$id value=$value"
    }

    private fun varcLarge(c: Cursor): String {
        val packetCount = c.leShortA()
        val value = c.int()
        val id = c.shortA()
        return "varc large packetCount=$packetCount id=$id value=$value"
    }

    private fun groundItemSpawn(c: Cursor): String {
        val itemId = c.leShort()
        val offset = c.uByte()
        val amount = c.shortA()
        return "ground item spawn item=$itemId amount=$amount local=${offset ushr 4},${offset and 0x7}"
    }

    private fun groundItemDespawn(c: Cursor): String {
        val offset = c.byteS()
        val itemId = c.short()
        return "ground item despawn item=$itemId local=${offset ushr 4},${offset and 0x7}"
    }

    private fun groundItemAmount(c: Cursor): String {
        val offset = c.uByte()
        val itemId = c.short()
        val oldAmount = c.short()
        val newAmount = c.short()
        return "ground item amount item=$itemId local=${offset ushr 4},${offset and 0x7} old=$oldAmount new=$newAmount"
    }

    private fun receivedPrivateMessage(c: Cursor): String {
        if (c.remaining() == 0) return "empty opcode-0 packet; no private-message payload present"
        if (c.remaining() < 14) return "opcode-0 payload too small for private message; printable=${c.printable()}"
        val from = longToName(c.long())
        c.short(); c.tri()
        val icon = c.uByte()
        val chars = c.uByte()
        if (from.isBlank() || chars <= 0 || chars > 255 || chars > c.remaining() * 8) {
            return "private message payload did not match expected PM layout; printable=${c.printable()}"
        }
        val text = ChatCodec.decompress(c.remainingBytes(), chars)
        return "private message from=$from icon=$icon text=$text"
    }
    private fun sentPrivateMessage(c: Cursor): String {
        val to = longToName(c.long())
        val chars = c.uByte()
        if (to.isBlank() || chars <= 0 || chars > 255 || chars > c.remaining() * 8) {
            return "private message payload did not match expected sent-PM layout; printable=${c.printable()}"
        }
        val text = ChatCodec.decompress(c.remainingBytes(), chars)
        return "private message to=$to text=$text"
    }
    private fun clanMessage(c: Cursor): String {
        val from = longToName(c.long())
        c.uByte()
        val clan = longToName(c.long())
        c.short(); c.tri()
        val icon = c.uByte()
        val chars = c.uByte()
        val text = ChatCodec.decompress(c.remainingBytes(), chars)
        return "clan message clan=$clan from=$from icon=$icon text=$text"
    }

    private fun chunkUpdate(c: Cursor): String {
        val sceneY = c.byteA()
        val sceneX = c.byteS()
        val records = mutableListOf<String>()
        val counts = linkedMapOf<String, Int>()
        while (c.remaining() > 0) {
            val opcode = c.uByte()
            val record = when (opcode) {
                179 -> {
                    val typeRot = c.byteA()
                    val offset = c.uByte()
                    val id = c.shortA()
                    val text = "construct scenery object=$id type=${typeRot ushr 2} rot=${typeRot and 3} local=${offset ushr 4},${offset and 0x7}"
                    counts["construct scenery"] = (counts["construct scenery"] ?: 0) + 1
                    text
                }
                195 -> {
                    val typeRot = c.byteC()
                    val offset = c.uByte()
                    val text = "clear scenery type=${typeRot ushr 2} rot=${typeRot and 3} local=${offset ushr 4},${offset and 0x7}"
                    counts["clear scenery"] = (counts["clear scenery"] ?: 0) + 1
                    text
                }
                33 -> {
                    val itemId = c.leShort()
                    val offset = c.uByte()
                    val amount = c.shortA()
                    val text = "ground item spawn item=$itemId amount=$amount local=${offset ushr 4},${offset and 0x7}"
                    counts["ground item spawn"] = (counts["ground item spawn"] ?: 0) + 1
                    text
                }
                240 -> {
                    val offset = c.byteS()
                    val itemId = c.short()
                    val text = "ground item despawn item=$itemId local=${offset ushr 4},${offset and 0x7}"
                    counts["ground item despawn"] = (counts["ground item despawn"] ?: 0) + 1
                    text
                }
                14 -> {
                    val offset = c.uByte()
                    val itemId = c.short()
                    val oldAmount = c.short()
                    val newAmount = c.short()
                    val text = "ground item amount item=$itemId local=${offset ushr 4},${offset and 0x7} old=$oldAmount new=$newAmount"
                    counts["ground item amount"] = (counts["ground item amount"] ?: 0) + 1
                    text
                }
                else -> {
                    counts["unknown $opcode"] = (counts["unknown $opcode"] ?: 0) + 1
                    "unknown embedded opcode=$opcode remaining=${c.remaining()}"
                }
            }
            records += record
            if (record.startsWith("unknown embedded")) break
        }
        val summary = counts.entries.joinToString(", ") { "${it.key}=${it.value}" }
        val lines = records.mapIndexed { index, record -> "${index + 1}. $record" }
        return "chunk update scene=$sceneX,$sceneY records=${records.size} $summary\n" + lines.joinToString("\n")
    }


    private fun runEnergy(c: Cursor): String {
        val energy = c.uByte()
        return "run energy=$energy%"
    }

    private fun playerUpdate(payload: ByteArray): String {
        val bits = BitReader(payload)
        val events = mutableListOf<String>()
        var maskExpected = false

        fun localMovement(label: String, canTeleportDetails: Boolean): String {
            if (bits.remainingBits < 1) return "$label truncated"
            if (bits.read(1) == 0) return "$label no movement/update"
            if (bits.remainingBits < 2) return "$label update truncated"
            return when (val mode = bits.read(2)) {
                0 -> {
                    maskExpected = true
                    "$label mask update"
                }
                1 -> {
                    val walkDir = bits.read(3)
                    val hasMask = bits.read(1) == 1
                    if (hasMask) maskExpected = true
                    "$label walk dir=$walkDir mask=$hasMask"
                }
                2 -> {
                    val runMarker = bits.read(1)
                    val walkDir = bits.read(3)
                    val runDir = bits.read(3)
                    val hasMask = bits.read(1) == 1
                    if (hasMask) maskExpected = true
                    "$label run marker=$runMarker walkDir=$walkDir runDir=$runDir mask=$hasMask"
                }
                3 -> if (canTeleportDetails && bits.remainingBits >= 18) {
                    val sceneY = bits.read(7)
                    val teleport = bits.read(1) == 1
                    val plane = bits.read(2)
                    val hasMask = bits.read(1) == 1
                    val sceneX = bits.read(7)
                    if (hasMask) maskExpected = true
                    "$label scene/teleport x=$sceneX y=$sceneY plane=$plane teleport=$teleport mask=$hasMask"
                } else {
                    "$label removed from local list"
                }
                else -> "$label unknown movement mode=$mode"
            }
        }

        events += localMovement("self", true)
        val localCount = if (bits.remainingBits >= 8) bits.read(8) else -1
        if (localCount < 0) return "player update bytes=${payload.size} truncated after self update\n" + events.joinToString("\n")

        var unchanged = 0
        var moved = 0
        var removed = 0
        repeat(localCount) { index ->
            if (bits.remainingBits < 1) return@repeat
            val before = bits.bitPosition
            val text = localMovement("local[$index]", false)
            when {
                text.contains("no movement") -> unchanged++
                text.contains("removed") -> removed++
                else -> moved++
            }
            if (events.size < 16 && bits.bitPosition > before && !text.contains("no movement")) events += text
        }

        var added = 0
        while (bits.remainingBits >= 11) {
            val index = bits.read(11)
            if (index == 2047) {
                break
            }
            if (bits.remainingBits < 15) break
            val hasUpdate = bits.read(1) == 1
            val offsetX = bits.read(5)
            val direction = bits.read(3)
            val teleport = bits.read(1) == 1
            val offsetY = bits.read(5)
            if (hasUpdate) maskExpected = true
            added++
            if (events.size < 16) events += "add player index=$index local=$offsetX,$offsetY direction=$direction teleport=$teleport mask=$hasUpdate"
        }

        val maskBytes = (payload.size - bits.bytePosition).coerceAtLeast(0)
        val summary = "player update bytes=${payload.size} self/local bitBytes=${bits.bytePosition} localPlayers=$localCount unchanged=$unchanged moved=$moved removed=$removed added=$added maskBlockBytes=$maskBytes maskExpected=$maskExpected"
        return if (events.isEmpty()) summary else summary + "\n" + events.joinToString("\n")
    }

    private fun js5(row: PacketRow): String {
        val first = row.payload.firstOrNull()?.toInt()?.and(0xff)
        val header = if (first == null) row.name else "${row.name} bytes=${row.size} firstByte=$first"
        val text = row.text()
        if (text.isBlank()) return header
        val kind = if (text.contains(" | ")) "js5/wl dialogue/resource text" else "js5/wl resource text"
        return "$header\n$kind=$text"
    }
}








