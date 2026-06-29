package packetdebugger

class PacketCatalog(val defs: List<PacketDef>, private val sizes: () -> IntArray) {
    private val byOpcode = defs.associateBy { it.opcode }
    operator fun get(opcode: Int): PacketDef = byOpcode[opcode] ?: PacketDef(opcode, sizes().getOrElse(opcode) { -3 }, "unknown/$opcode", Category.UNKNOWN)
}

val ClientPackets = PacketCatalog(listOf(
    PacketDef(3, 2, "npc-action-2", Category.NPCS), PacketDef(9, 6, "if-action-10", Category.INTERFACES), PacketDef(10, 4, "if-action-cs", Category.INTERFACES), PacketDef(20, 4, "map-rebuild-started", Category.SCENE),
    PacketDef(21, 4, "camera-movement", Category.TRACKING), PacketDef(22, 1, "focus-change", Category.TRACKING), PacketDef(23, 4, "input-int-response", Category.INTERFACES), PacketDef(27, 16, "use-with-item", Category.ITEMS),
    PacketDef(30, 2, "npc-action-4", Category.NPCS), PacketDef(33, 6, "ground-item-action-2", Category.GROUND_ITEMS), PacketDef(34, 8, "add-ignore", Category.FRIENDS), PacketDef(39, -1, "minimap-walk", Category.WALKING),
    PacketDef(44, -1, "command", Category.CHAT), PacketDef(53, 6, "if-action-9", Category.INTERFACES), PacketDef(55, 8, "item-action-2", Category.ITEMS), PacketDef(57, 8, "remove-friend", Category.FRIENDS),
    PacketDef(64, 6, "if-action-8", Category.INTERFACES), PacketDef(65, -1, "input-long-string-response", Category.INTERFACES), PacketDef(66, 6, "ground-item-action-1", Category.GROUND_ITEMS), PacketDef(68, 2, "player-action-1", Category.PLAYERS),
    PacketDef(71, 2, "player-action-3", Category.PLAYERS), PacketDef(72, 2, "examine-npc", Category.NPCS), PacketDef(73, 12, "if-ground-item-action", Category.GROUND_ITEMS), PacketDef(75, 6, "mouse-clicked", Category.TRACKING),
    PacketDef(77, -1, "interact-walk", Category.WALKING), PacketDef(78, 2, "npc-action-1", Category.NPCS), PacketDef(79, 12, "slot-switch-multi", Category.INTERFACES), PacketDef(81, 8, "if-item-option-1", Category.ITEMS),
    PacketDef(84, 6, "scenery-action-3", Category.SCENERY), PacketDef(92, 2, "examine-item", Category.ITEMS), PacketDef(93, 0, "ping", Category.SYSTEM), PacketDef(94, 2, "examine-scenery", Category.SCENERY),
    PacketDef(98, 4, "player-prefs-update", Category.SYSTEM), PacketDef(99, 10, "report-abuse", Category.SYSTEM), PacketDef(101, 14, "use-with-ground-item", Category.GROUND_ITEMS), PacketDef(104, 8, "clan-join", Category.CLAN),
    PacketDef(110, 0, "map-rebuild-finished", Category.SCENE), PacketDef(111, 2, "ge-set-offer-item", Category.INTERFACES), PacketDef(114, 2, "player-action-7", Category.PLAYERS), PacketDef(115, 10, "use-with-npc", Category.NPCS),
    PacketDef(120, 8, "add-friend", Category.FRIENDS), PacketDef(124, 6, "if-action-3", Category.INTERFACES), PacketDef(132, 6, "continue-option", Category.INTERFACES), PacketDef(134, 14, "use-with-scenery", Category.SCENERY),
    PacketDef(135, 8, "item-action-5", Category.ITEMS), PacketDef(137, 4, "music-track-finished", Category.MEDIA), PacketDef(148, 2, "npc-action-3", Category.NPCS), PacketDef(153, 8, "item-action-3", Category.ITEMS),
    PacketDef(155, 6, "if-action-1", Category.INTERFACES), PacketDef(156, 8, "item-action-1", Category.ITEMS), PacketDef(157, 3, "chat-settings", Category.CHAT), PacketDef(161, 8, "item-action-4", Category.ITEMS),
    PacketDef(162, 8, "clan-kick", Category.CLAN), PacketDef(166, 6, "if-action-7", Category.INTERFACES), PacketDef(167, -1, "quick-chat", Category.CHAT), PacketDef(168, 6, "if-action-6", Category.INTERFACES),
    PacketDef(170, 6, "scenery-action-5", Category.SCENERY), PacketDef(175, 2, "player-action-8", Category.PLAYERS), PacketDef(177, 2, "packet-count-update", Category.SYSTEM), PacketDef(180, 2, "player-action-4", Category.PLAYERS),
    PacketDef(184, 0, "close-interface", Category.INTERFACES), PacketDef(188, 9, "clan-set-rank", Category.CLAN), PacketDef(194, 6, "scenery-action-2", Category.SCENERY), PacketDef(195, 8, "if-player-action", Category.PLAYERS),
    PacketDef(196, 6, "if-action-2", Category.INTERFACES), PacketDef(199, 6, "if-action-4", Category.INTERFACES), PacketDef(201, -1, "private-message", Category.CHAT), PacketDef(206, 8, "if-item-option-2", Category.ITEMS),
    PacketDef(213, 8, "remove-ignore", Category.FRIENDS), PacketDef(215, -1, "worldspace-walk", Category.WALKING), PacketDef(218, 2, "npc-action-5", Category.NPCS), PacketDef(231, 9, "slot-switch-single", Category.INTERFACES),
    PacketDef(233, 12, "if-scenery-action", Category.SCENERY), PacketDef(234, 6, "if-action-5", Category.INTERFACES), PacketDef(237, -1, "chat-message", Category.CHAT), PacketDef(239, 8, "if-npc-action", Category.NPCS),
    PacketDef(243, 6, "display-update", Category.TRACKING), PacketDef(244, 8, "input-short-string-response", Category.INTERFACES), PacketDef(245, 0, "afk-timeout", Category.TRACKING), PacketDef(247, 6, "scenery-action-4", Category.SCENERY),
    PacketDef(248, 10, "use-with-player", Category.PLAYERS), PacketDef(253, 14, "if-item-action", Category.ITEMS), PacketDef(254, 6, "scenery-action-1", Category.SCENERY)
), { clientPacketSizes })

val ServerPackets = PacketCatalog(listOf(
    PacketDef(0, -1, "private-message-received", Category.CHAT), PacketDef(4, 2, "music-track", Category.MEDIA), PacketDef(17, 6, "positioned-graphic", Category.SCENE), PacketDef(21, 7, "interface-config", Category.INTERFACES), PacketDef(22, -2, "container-slot-update", Category.CONTAINERS),
    PacketDef(14, 7, "ground-item-amount", Category.GROUND_ITEMS), PacketDef(24, 2, "camera-reset", Category.SCENE), PacketDef(26, 2, "update-area-position", Category.SCENE), PacketDef(27, 8, "camera-shake", Category.SCENE), PacketDef(32, -2, "npc-update", Category.NPCS), PacketDef(33, 5, "ground-item-spawn", Category.GROUND_ITEMS), PacketDef(36, 8, "animate-interface", Category.INTERFACES), PacketDef(37, 3, "varbit-small", Category.CONFIGS),
    PacketDef(38, 6, "skill-level", Category.SYSTEM), PacketDef(44, -1, "interaction-option", Category.INTERFACES), PacketDef(50, 14, "display-item-model", Category.ITEMS), PacketDef(54, -1, "clan-message", Category.CHAT), PacketDef(55, -2, "update-clan-chat", Category.CLAN),
    PacketDef(60, 3, "config-small", Category.CONFIGS), PacketDef(62, -1, "friend-update", Category.FRIENDS), PacketDef(65, 5, "cs-config", Category.CONFIGS), PacketDef(66, 6, "display-player-model", Category.PLAYERS),
    PacketDef(69, 8, "varc-large", Category.CONFIGS), PacketDef(70, -1, "game-message", Category.CHAT), PacketDef(71, -1, "private-message-sent", Category.CHAT), PacketDef(73, 8, "display-npc-model", Category.NPCS),
    PacketDef(84, 6, "varbit-large", Category.CONFIGS), PacketDef(85, 2, "system-update", Category.SYSTEM), PacketDef(86, 0, "logout", Category.SYSTEM), PacketDef(88, 0, "logout-alt", Category.SYSTEM), PacketDef(97, 5, "area-sound", Category.MEDIA),
    PacketDef(105, -2, "container-update", Category.CONTAINERS), PacketDef(110, 3, "instanced-location-update", Category.SCENE), PacketDef(112, 2, "clear-region-chunk", Category.SCENE), PacketDef(115, -2, "run-script", Category.INTERFACES), PacketDef(116, 20, "grand-exchange", Category.INTERFACES), PacketDef(119, 10, "reposition-child", Category.INTERFACES),
    PacketDef(125, 8, "camera-rotation", Category.SCENE), PacketDef(126, -2, "ignore-list", Category.FRIENDS), PacketDef(130, 8, "display-model", Category.INTERFACES), PacketDef(132, 12, "interface-set-angle", Category.INTERFACES), PacketDef(144, 4, "container-clear", Category.CONTAINERS),
    PacketDef(145, 5, "windows-pane", Category.INTERFACES), PacketDef(149, 6, "close-interface", Category.INTERFACES), PacketDef(153, 0, "clear-minimap-flag", Category.SCENE), PacketDef(154, 8, "camera-position", Category.SCENE), PacketDef(155, 9, "open-interface", Category.INTERFACES),
    PacketDef(162, -2, "update-scene-graph", Category.SCENE), PacketDef(164, 4, "last-login-info", Category.SYSTEM), PacketDef(165, 14, "access-mask", Category.INTERFACES), PacketDef(171, -2, "set-string", Category.INTERFACES), PacketDef(172, 5, "sound-effect", Category.MEDIA),
    PacketDef(174, 2, "weight-update", Category.SYSTEM), PacketDef(187, 6, "camera-set", Category.SCENE), PacketDef(192, 1, "minimap-state", Category.SCENE), PacketDef(197, 1, "contact-state", Category.FRIENDS), PacketDef(208, 5, "music-track-secondary", Category.MEDIA),
    PacketDef(211, 28, "update-random-file", Category.SYSTEM), PacketDef(214, -2, "build-dynamic-scene", Category.SCENE), PacketDef(217, 9, "hint-icon", Category.SCENE), PacketDef(225, -2, "player-update", Category.PLAYERS),
    PacketDef(226, 6, "config-large", Category.CONFIGS), PacketDef(230, -2, "update-area-position-chunk", Category.SCENE), PacketDef(234, 1, "run-energy", Category.SYSTEM), PacketDef(240, 3, "ground-item-despawn", Category.GROUND_ITEMS)
), { serverPacketSizes })

fun opcodeFilterItems(): Array<String> = (listOf("All") + (ClientPackets.defs + ServerPackets.defs)
    .distinctBy { it.opcode to it.name }
    .sortedWith(compareBy<PacketDef> { it.opcode }.thenBy { it.name })
    .map { "${it.opcode} ${it.name}" }).toTypedArray()

val clientPacketSizes = intArrayOf(
    -3,-3,-3,2,2,-3,8,-3,-3,6,4,-3,-3,-3,-3,-3,-3,0,-3,-3,4,4,1,4,-3,-3,-3,16,-3,-3,2,-3,-3,6,8,-3,-3,-3,-3,-1,
    -3,-3,-3,-3,-1,-3,-3,-3,6,-3,-3,-3,-3,6,-3,8,-3,8,-3,-3,-3,-3,-3,-3,6,-1,6,-3,2,-3,-3,2,2,12,-3,6,-3,-1,2,12,
    -3,8,12,-3,6,8,-3,-3,-3,-3,-3,-3,2,0,2,-3,-3,-3,4,10,-3,14,-3,-3,8,-3,2,-3,-3,6,0,2,-3,-3,2,10,-3,-1,-3,-3,
    8,-3,-3,-1,6,-3,-3,-3,-3,-3,-3,10,6,2,14,8,-3,4,-3,-3,-3,-3,-3,-3,-3,-3,-3,-3,2,-3,-3,-3,-3,8,8,6,8,3,-3,-3,
    -3,8,8,-3,-3,-3,6,-1,6,-3,6,-3,-3,-3,-3,2,-3,2,-1,4,2,-3,-3,-3,0,-3,-3,-3,9,-3,-3,-3,-3,-3,6,8,6,-3,-3,6,
    -3,-1,-3,-3,-3,-3,8,-3,-3,-3,-3,-3,-3,8,-3,-1,-3,-3,2,-3,-3,-3,-3,-3,-3,-3,-3,-3,6,-3,-3,9,-3,12,6,-3,-3,-1,-3,8,
    -3,-3,-3,6,8,0,-3,6,10,-3,-3,-3,-3,14,6,-3
)
val serverPacketSizes = IntArray(256) { -3 }.also { s ->
    listOf(0 to -1,4 to 2,14 to 7,17 to 6,21 to 7,22 to -2,24 to 2,26 to 2,27 to 8,32 to -2,33 to 5,36 to 8,37 to 3,38 to 6,44 to -1,50 to 14,54 to -1,55 to -2,60 to 3,62 to -1,65 to 5,66 to 6,69 to 8,70 to -1,71 to -1,73 to 8,84 to 6,85 to 2,86 to 0,88 to 0,97 to 5,105 to -2,110 to 3,112 to 2,115 to -2,116 to 20,119 to 10,125 to 8,126 to -2,130 to 8,132 to 12,144 to 4,145 to 5,149 to 6,153 to 0,154 to 8,155 to 9,162 to -2,164 to 4,165 to 14,171 to -2,172 to 5,174 to 2,187 to 6,192 to 1,197 to 1,208 to 5,211 to 28,214 to -2,217 to 9,225 to -2,226 to 6,230 to -2,234 to 1,240 to 3).forEach { (op, size) -> s[op] = size }
}



















