package com.rainbowdev.pocket.media

import java.io.IOException

/**
 * Unpacks one `-lh5-`, `-lh6-` or `-lh7-` file ([LhaMethod]): LZSS over a
 * window of 2^[windowBits] bytes, its literals, lengths and distances coded
 * by three Huffman tables that each block of the stream sends first. The
 * tables' codes are canonical (shorter codes first, then by symbol), so each
 * is rebuilt from its lengths alone.
 */
internal class LhaDecoder(packed: ByteArray, windowBits: Int, private val size: Int) {
    private val bits = BitReader(packed)
    /** The distance table's symbols: one per possible top bit of a distance, and 0. */
    private val positions = windowBits + 1
    private val positionBits = if (windowBits <= 13) 4 else 5

    fun decode(): ByteArray {
        val out = ByteArray(size)
        var at = 0
        while (at < size) {
            var codes = bits.read(16)
            if (codes == 0) throw IOException("LHA block with no codes")
            val lengths = readTreeLengths(TREE_SYMBOLS, TREE_BITS, special = 3)
            val literals = readLiteralTable(lengths)
            val distances = readTreeLengths(positions, positionBits, special = -1)
            while (codes-- > 0 && at < size) {
                val symbol = literals.decode(bits)
                if (symbol < 256) {
                    out[at++] = symbol.toByte()
                } else {
                    val length = symbol - 256 + MIN_MATCH
                    val from = at - distance(distances) - 1
                    if (from < 0) throw IOException("LHA match before the file's start")
                    repeat(minOf(length, size - at)) { out[at] = out[from + it]; at++ }
                }
            }
        }
        return out
    }

    private fun distance(table: Huffman): Int {
        val top = table.decode(bits)
        return if (top == 0) 0 else (1 shl (top - 1)) + bits.read(top - 1)
    }

    /**
     * A table of [count] code lengths sent as 3 bits each, 7 and more as 7
     * then a 1 bit for each one more and a 0; after the [special]th, 2 bits
     * of zeros to skip. A count of 0 means one symbol, every code empty.
     */
    private fun readTreeLengths(count: Int, countBits: Int, special: Int): Huffman {
        val n = bits.read(countBits)
        if (n == 0) return Huffman.only(bits.read(countBits))
        val lengths = IntArray(count)
        var i = 0
        while (i < n) {
            var length = bits.read(3)
            if (length == 7) while (bits.read(1) == 1) length++
            lengths[i++] = length
            if (i == special) repeat(bits.read(2)) { lengths[i++] = 0 }
        }
        return Huffman(lengths)
    }

    /** The literal-and-length table's lengths, coded with [tree]: 0 to 2 are runs of zeros, the rest a length plus 2. */
    private fun readLiteralTable(tree: Huffman): Huffman {
        val n = bits.read(LITERAL_BITS)
        if (n == 0) return Huffman.only(bits.read(LITERAL_BITS))
        val lengths = IntArray(LITERALS)
        var i = 0
        while (i < n) {
            when (val c = tree.decode(bits)) {
                0 -> i += 1
                1 -> i += bits.read(4) + 3
                2 -> i += bits.read(LITERAL_BITS) + 20
                else -> lengths[i++] = c - 2
            }
        }
        return Huffman(lengths)
    }

    private companion object {
        const val MIN_MATCH = 3
        /** 256 bytes and the match lengths 3 to 256. */
        const val LITERALS = 510
        const val LITERAL_BITS = 9
        const val TREE_SYMBOLS = 19
        const val TREE_BITS = 5
    }
}

/** A canonical Huffman code from its lengths, decoded a bit at a time; or one symbol with no code at all. */
internal class Huffman private constructor(private val single: Int?, lengths: IntArray) {
    constructor(lengths: IntArray) : this(null, lengths)

    private val counts = IntArray(MAX_LENGTH + 1)
    private val symbols: IntArray

    init {
        lengths.forEach { if (it > MAX_LENGTH) throw IOException("LHA code longer than $MAX_LENGTH bits") }
        lengths.filter { it > 0 }.forEach { counts[it]++ }
        symbols = lengths.indices.filter { lengths[it] > 0 }.sortedWith(compareBy({ lengths[it] }, { it })).toIntArray()
    }

    fun decode(bits: BitReader): Int {
        single?.let { return it }
        var code = 0
        var first = 0
        var index = 0
        for (length in 1..MAX_LENGTH) {
            code = code or bits.read(1)
            val count = counts[length]
            if (code - first < count) return symbols[index + code - first]
            index += count
            first = (first + count) shl 1
            code = code shl 1
        }
        throw IOException("LHA code not in its table")
    }

    companion object {
        private const val MAX_LENGTH = 16

        fun only(symbol: Int) = Huffman(symbol, IntArray(0))
    }
}

/** The packed bytes' bits, high bit first; zeros past the end, as LHA's own reader gives. */
internal class BitReader(private val bytes: ByteArray) {
    private var bit = 0L

    fun read(count: Int): Int {
        var value = 0
        repeat(count) {
            val byte = (bit ushr 3).toInt()
            val b = if (byte < bytes.size) (bytes[byte].toInt() shr (7 - (bit and 7).toInt())) and 1 else 0
            value = (value shl 1) or b
            bit++
        }
        return value
    }
}
