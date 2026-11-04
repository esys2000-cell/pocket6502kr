package com.pocket6502.disk

/**
 * A `.2mg` / `.2img` header: where the disk's data starts, how long it is,
 * and its order. Shared by everything that reads inside disk images.
 */
class TwoImgHeader private constructor(val format: Int, val offset: Int, val length: Int) {

    val prodosOrder get() = format == PRODOS_ORDER
    val nibbles get() = format == NIBBLES

    companion object {
        const val SIZE = 64
        const val DOS_ORDER = 0
        const val PRODOS_ORDER = 1
        const val NIBBLES = 2

        /** The header at the start of [bytes] (at least [SIZE] of them), or null when it isn't one. */
        fun parse(bytes: ByteArray): TwoImgHeader? {
            if (bytes.size < SIZE || String(bytes, 0, 4, Charsets.US_ASCII) != "2IMG") return null
            val format = le32(bytes, 12)
            val offset = le32(bytes, 24)
            // Some images leave the length 0 and give the block count instead.
            val length = le32(bytes, 28).let { if (it == 0 && format == PRODOS_ORDER) le32(bytes, 20) * 512 else it }
            if (offset <= 0 || length <= 0) return null
            return TwoImgHeader(format, offset, length)
        }

        private fun le32(b: ByteArray, o: Int) =
            ProdosVolume.le16(b, o) or (ProdosVolume.le16(b, o + 2) shl 16)
    }
}
