package packetdebugger

import java.io.BufferedInputStream

object ChatCodec {
    private data class Node(var char: Int = -1, var zero: Node? = null, var one: Node? = null)

    private val codes = intArrayOf(
        0, 1024, 2048, 3072, 4096, 5120, 6144, 8192, 9216, 12288, 10240, 11264, 16384, 18432, 17408, 20480,
        21504, 22528, 23552, 24576, 25600, 26624, 27648, 28672, 29696, 30720, 31744, 32768, 33792, 34816,
        35840, 36864, 536870912, 16777216, 37888, 65536, 38912, 131072, 196608, 33554432, 524288, 1048576,
        1572864, 262144, 67108864, 4194304, 134217728, 327680, 8388608, 2097152, 12582912, 13631488,
        14680064, 15728640, 100663296, 101187584, 101711872, 101974016, 102760448, 102236160, 40960, 393216,
        229376, 117440512, 104857600, 109051904, 201326592, 205520896, 209715200, 213909504, 106954752,
        218103808, 226492416, 234881024, 222298112, 224395264, 268435456, 272629760, 276824064, 285212672,
        289406976, 223346688, 293601280, 301989888, 318767104, 297795584, 298844160, 310378496, 102498304,
        335544320, 299892736, 300941312, 301006848, 300974080, 39936, 301465600, 49152, 1073741824, 369098752,
        402653184, 1342177280, 1610612736, 469762048, 1476395008, -2147483648, -1879048192, 352321536,
        1543503872, -2013265920, -1610612736, -1342177280, -1073741824, -1543503872, 356515840, -1476395008,
        -805306368, -536870912, -268435456, 1577058304, -134217728, 360710144, -67108864, 364904448, 51200,
        57344, 52224, 301203456, 53248, 54272, 55296, 56320, 301072384, 301073408, 301074432, 301075456,
        301076480, 301077504, 301078528, 301079552, 301080576, 301081600, 301082624, 301083648, 301084672,
        301085696, 301086720, 301087744, 301088768, 301089792, 301090816, 301091840, 301092864, 301093888,
        301094912, 301095936, 301096960, 301097984, 301099008, 301100032, 301101056, 301102080, 301103104,
        301104128, 301105152, 301106176, 301107200, 301108224, 301109248, 301110272, 301111296, 301112320,
        301113344, 301114368, 301115392, 301116416, 301117440, 301118464, 301119488, 301120512, 301121536,
        301122560, 301123584, 301124608, 301125632, 301126656, 301127680, 301128704, 301129728, 301130752,
        301131776, 301132800, 301133824, 301134848, 301135872, 301136896, 301137920, 301138944, 301139968,
        301140992, 301142016, 301143040, 301144064, 301145088, 301146112, 301147136, 301148160, 301149184,
        301150208, 301151232, 301152256, 301153280, 301154304, 301155328, 301156352, 301157376, 301158400,
        301159424, 301160448, 301161472, 301162496, 301163520, 301164544, 301165568, 301166592, 301167616,
        301168640, 301169664, 301170688, 301171712, 301172736, 301173760, 301174784, 301175808, 301176832,
        301177856, 301178880, 301179904, 301180928, 301181952, 301182976, 301184000, 301185024, 301186048,
        301187072, 301188096, 301189120, 301190144, 301191168, 301193216, 301195264, 301194240, 301197312,
        301198336, 301199360, 301201408, 301202432
    )

    private val bitLengths = byteArrayOf(
        22, 22, 22, 22, 22, 22, 21, 22, 22, 20, 22, 22, 22, 21, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22,
        22, 22, 22, 22, 22, 22, 22, 22, 3, 8, 22, 16, 22, 16, 17, 7, 13, 13, 13, 16, 7, 10, 6, 16, 10,
        11, 12, 12, 12, 12, 13, 13, 14, 14, 11, 14, 19, 15, 17, 8, 11, 9, 10, 10, 10, 10, 11, 10, 9, 7,
        12, 11, 10, 10, 9, 10, 10, 12, 10, 9, 8, 12, 12, 9, 14, 8, 12, 17, 16, 17, 22, 13, 21, 4, 7, 6,
        5, 3, 6, 6, 5, 4, 10, 7, 5, 6, 4, 4, 6, 10, 5, 4, 4, 5, 7, 6, 10, 6, 10, 22, 19, 22, 14, 22,
        22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22,
        22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22,
        22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22,
        22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22,
        22, 22, 22, 22, 22, 22, 22, 22, 21, 22, 21, 22, 22, 22, 21, 22, 22
    )

    private val root = Node().also { root ->
        for (i in 0 until minOf(codes.size, bitLengths.size)) {
            var node = root
            val length = bitLengths[i].toInt()
            for (bitIndex in 0 until length) {
                val bit = (codes[i] ushr (31 - bitIndex)) and 1
                node = if (bit == 0) {
                    node.zero ?: Node().also { node.zero = it }
                } else {
                    node.one ?: Node().also { node.one = it }
                }
            }
            node.char = i
        }
    }

    fun decompress(data: ByteArray, charCount: Int): String {
        if (charCount <= 0) return ""
        val output = ByteArray(charCount)
        var outputPos = 0
        var node = root
        for (byte in data) {
            val value = byte.toInt() and 0xFF
            for (bitIndex in 7 downTo 0) {
                node = if (((value shr bitIndex) and 1) == 0) {
                    node.zero ?: root
                } else {
                    node.one ?: root
                }
                if (node.char >= 0) {
                    output[outputPos++] = node.char.toByte()
                    if (outputPos == charCount) return output.toString(cp1252)
                    node = root
                }
            }
        }
        return output.copyOf(outputPos).toString(cp1252)
    }

    }

class Cursor(private val data: ByteArray) {
    private var pos = 0
    fun remaining(): Int = data.size - pos
    fun uByte(): Int = if (pos < data.size) data[pos++].toInt() and 0xff else 0
    fun byteRaw(): Int = if (pos < data.size) data[pos++].toInt() else 0
    fun byteA(): Int = uByte() - 128
    fun byteC(): Int = -byteRaw()
    fun byteS(): Int = 128 - uByte()
    fun short(): Int = (uByte() shl 8) or uByte()
    fun leShort(): Int = uByte() or (uByte() shl 8)
    fun shortA(): Int = (uByte() shl 8) or ((uByte() - 128) and 0xff)
    fun leShortA(): Int = ((uByte() - 128) and 0xff) or (uByte() shl 8)
    fun tri(): Int = (uByte() shl 16) or (uByte() shl 8) or uByte()
    fun int(): Int = (uByte() shl 24) or (uByte() shl 16) or (uByte() shl 8) or uByte()
    fun leInt(): Int = uByte() or (uByte() shl 8) or (uByte() shl 16) or (uByte() shl 24)
    fun intA(): Int = (uByte() shl 8) or uByte() or (uByte() shl 24) or (uByte() shl 16)
    fun intB(): Int = (uByte() shl 16) or (uByte() shl 24) or uByte() or (uByte() shl 8)
    fun long(): Long { var value = 0L; repeat(8) { value = (value shl 8) or uByte().toLong() }; return value }
    fun smart(): Int { val peek = data.getOrNull(pos)?.toInt()?.and(0xff) ?: return 0; return if (peek < 128) uByte() else short() - 32768 }
    fun remainingBytes(): ByteArray = data.copyOfRange(pos, data.size)
    fun printable(): String = printableText(data)
    fun string(): String {
        val start = pos
        while (pos < data.size && data[pos].toInt() != 0) pos++
        val value = data.copyOfRange(start, pos).toString(cp1252)
        if (pos < data.size) pos++
        return value
    }
}


class BitReader(private val data: ByteArray) {
    var bitPosition: Int = 0
        private set
    val remainingBits: Int get() = data.size * 8 - bitPosition
    val bytePosition: Int get() = (bitPosition + 7) / 8

    fun read(count: Int): Int {
        if (count <= 0 || remainingBits < count) return 0
        var value = 0
        repeat(count) {
            val byteIndex = bitPosition ushr 3
            val bitOffset = 7 - (bitPosition and 7)
            value = (value shl 1) or ((data[byteIndex].toInt() ushr bitOffset) and 1)
            bitPosition++
        }
        return value
    }
}

fun longToName(value: Long): String {
    if (value <= 0L) return ""
    var remaining = value
    val chars = CharArray(12)
    var count = 0
    val valid = "_abcdefghijklmnopqrstuvwxyz0123456789"
    while (remaining != 0L && count < chars.size) {
        val previous = remaining
        remaining /= 37L
        chars[chars.size - ++count] = valid[(previous - remaining * 37L).toInt()]
    }
    return String(chars, chars.size - count, count).replace('_', ' ')
}

fun BufferedInputStream.readRequired(size: Int): ByteArray {
    val data = ByteArray(size)
    var offset = 0
    while (offset < size) {
        val read = read(data, offset, size - offset)
        if (read < 0) error("Stream closed")
        offset += read
    }
    return data
}



