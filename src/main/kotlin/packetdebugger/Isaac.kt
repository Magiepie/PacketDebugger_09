package packetdebugger

import java.math.BigInteger
import java.nio.ByteBuffer

private val rsaExponent = BigInteger("52317200263721308660411803146360972546561037484450290559823448967617618536819222494429186211525706853703641369936136465589036631055945454547936148730495933263344792588795811788941129493188907621550836988152620502378278134421731002382361670176785306598134280732756356458964850508114958769985438054979422820241")
private val rsaModulus = BigInteger("96982303379631821170939875058071478695026608406924780574168393250855797534862289546229721580153879336741968220328805101128831071152160922518190059946555203865621183480223212969502122536662721687753974815205744569357388338433981424032996046420057284324856368815997832596174397728134370577184183004453899764051")

data class IsaacPair(val input: IsaacCipher, val output: IsaacCipher)

enum class CipherMode { UNKNOWN, ENABLED, DISABLED }

class IsaacCipher(seed: IntArray) {
    companion object {
        private const val RATIO = -0x61c88647
        private const val SIZE_LOG = 8
        private const val SIZE = 1 shl SIZE_LOG
        private const val MASK = (SIZE - 1) shl 2
    }

    private var count = 0
    private var results = IntArray(SIZE)
    private var memory = IntArray(SIZE)
    private var a = 0
    private var b = 0
    private var c = 0

    init {
        for (i in seed.indices) results[i] = seed[i]
        init(true)
    }

    private constructor(other: IsaacCipher) : this(IntArray(0)) {
        count = other.count
        results = other.results.copyOf()
        memory = other.memory.copyOf()
        a = other.a
        b = other.b
        c = other.c
    }

    fun copy(): IsaacCipher = IsaacCipher(this)

    fun nextValue(): Int {
        if (count-- == 0) {
            isaac()
            count = SIZE - 1
        }
        return results[count]
    }

    private fun isaac() {
        b += ++c
        var i = 0
        var j = SIZE / 2
        while (i < SIZE / 2) {
            var x = memory[i]
            a = a xor (a shl 13); a += memory[j++]
            var y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
            x = memory[i]
            a = a xor (a ushr 6); a += memory[j++]
            y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
            x = memory[i]
            a = a xor (a shl 2); a += memory[j++]
            y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
            x = memory[i]
            a = a xor (a ushr 16); a += memory[j++]
            y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
        }
        j = 0
        while (j < SIZE / 2) {
            var x = memory[i]
            a = a xor (a shl 13); a += memory[j++]
            var y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
            x = memory[i]
            a = a xor (a ushr 6); a += memory[j++]
            y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
            x = memory[i]
            a = a xor (a shl 2); a += memory[j++]
            y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
            x = memory[i]
            a = a xor (a ushr 16); a += memory[j++]
            y = memory[(x and MASK) shr 2] + a + b
            memory[i] = y; b = memory[((y shr SIZE_LOG) and MASK) shr 2] + x; results[i++] = b
        }
    }

    private fun init(flag: Boolean) {
        var aa = RATIO; var bb = aa; var cc = bb; var dd = cc; var ee = dd; var ff = ee; var gg = ff; var hh = gg
        repeat(4) {
            aa = aa xor (bb shl 11); dd += aa; bb += cc
            bb = bb xor (cc ushr 2); ee += bb; cc += dd
            cc = cc xor (dd shl 8); ff += cc; dd += ee
            dd = dd xor (ee ushr 16); gg += dd; ee += ff
            ee = ee xor (ff shl 10); hh += ee; ff += gg
            ff = ff xor (gg ushr 4); aa += ff; gg += hh
            gg = gg xor (hh shl 8); bb += gg; hh += aa
            hh = hh xor (aa ushr 9); cc += hh; aa += bb
        }
        var i = 0
        while (i < SIZE) {
            if (flag) {
                aa += results[i]; bb += results[i + 1]; cc += results[i + 2]; dd += results[i + 3]
                ee += results[i + 4]; ff += results[i + 5]; gg += results[i + 6]; hh += results[i + 7]
            }
            aa = aa xor (bb shl 11); dd += aa; bb += cc
            bb = bb xor (cc ushr 2); ee += bb; cc += dd
            cc = cc xor (dd shl 8); ff += cc; dd += ee
            dd = dd xor (ee ushr 16); gg += dd; ee += ff
            ee = ee xor (ff shl 10); hh += ee; ff += gg
            ff = ff xor (gg ushr 4); aa += ff; gg += hh
            gg = gg xor (hh shl 8); bb += gg; hh += aa
            hh = hh xor (aa ushr 9); cc += hh; aa += bb
            memory[i] = aa; memory[i + 1] = bb; memory[i + 2] = cc; memory[i + 3] = dd
            memory[i + 4] = ee; memory[i + 5] = ff; memory[i + 6] = gg; memory[i + 7] = hh
            i += 8
        }
        if (flag) {
            i = 0
            while (i < SIZE) {
                aa += memory[i]; bb += memory[i + 1]; cc += memory[i + 2]; dd += memory[i + 3]
                ee += memory[i + 4]; ff += memory[i + 5]; gg += memory[i + 6]; hh += memory[i + 7]
                aa = aa xor (bb shl 11); dd += aa; bb += cc
                bb = bb xor (cc ushr 2); ee += bb; cc += dd
                cc = cc xor (dd shl 8); ff += cc; dd += ee
                dd = dd xor (ee ushr 16); gg += dd; ee += ff
                ee = ee xor (ff shl 10); hh += ee; ff += gg
                ff = ff xor (gg ushr 4); aa += ff; gg += hh
                gg = gg xor (hh shl 8); bb += gg; hh += aa
                hh = hh xor (aa ushr 9); cc += hh; aa += bb
                memory[i] = aa; memory[i + 1] = bb; memory[i + 2] = cc; memory[i + 3] = dd
                memory[i + 4] = ee; memory[i + 5] = ff; memory[i + 6] = gg; memory[i + 7] = hh
                i += 8
            }
        }
        isaac()
        count = SIZE
    }
}

fun extractIsaacPairFromLoginPayload(payload: ByteArray): IsaacPair? = runCatching {
    val buffer = ByteBuffer.wrap(payload)
    buffer.int // revision
    buffer.get()
    buffer.get()
    buffer.get()
    buffer.short
    buffer.short
    buffer.get()
    buffer.position(buffer.position() + 24)
    readCString(buffer)
    buffer.int
    buffer.int
    buffer.short
    repeat(29) { buffer.int }
    val rsaLength = buffer.get().toInt() and 0xff
    val encrypted = ByteArray(rsaLength)
    buffer.get(encrypted)
    val decrypted = BigInteger(encrypted).modPow(rsaExponent, rsaModulus).toByteArray()
    val rsa = ByteBuffer.wrap(decrypted)
    if ((rsa.get().toInt() and 0xff) != 10) return@runCatching null
    val seed = IntArray(4) { rsa.int }
    val outputSeed = seed.map { it + 50 }.toIntArray()
    IsaacPair(IsaacCipher(seed), IsaacCipher(outputSeed))
}.getOrNull()

private fun readCString(buffer: ByteBuffer): String {
    val bytes = mutableListOf<Byte>()
    while (buffer.hasRemaining()) {
        val b = buffer.get()
        if (b.toInt() == 0) break
        bytes += b
    }
    return bytes.toByteArray().toString(cp1252)
}
