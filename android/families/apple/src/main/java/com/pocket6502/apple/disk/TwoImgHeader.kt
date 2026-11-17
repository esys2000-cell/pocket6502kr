package com.pocket6502.apple.disk

import com.pocket6502.apple.core.AppleFormats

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
            if (bytes.size < SIZE || magic(bytes) != MAGIC) return null
            val format = le32(bytes, 12)
            val offset = le32(bytes, 24)
            // Some images leave the length 0 and give the block count instead.
            val length = le32(bytes, 28).let { if (it == 0 && format == PRODOS_ORDER) le32(bytes, 20) * 512 else it }
            if (offset <= 0 || length <= 0) return null
            return TwoImgHeader(format, offset, length)
        }

        private fun le32(b: ByteArray, o: Int) =
            ProdosVolume.le16(b, o) or (ProdosVolume.le16(b, o + 2) shl 16)

        /** The bytes a header starts with ([MAGIC]); [isBackwards] needs only these. */
        const val MAGIC_SIZE = 4
        private const val MAGIC = "2IMG"
        private const val MAGIC_BACKWARDS = "GMI2"

        private fun magic(bytes: ByteArray): String? =
            if (bytes.size < MAGIC_SIZE) null else String(bytes, 0, MAGIC_SIZE, Charsets.US_ASCII)

        /**
         * The disk named [fileName] is a `.2mg` whose header is written
         * backwards, from the file's first [MAGIC_SIZE] bytes ([start]):
         * "GMI2" where "2IMG" should be, as on two Asimov IIgs disks (DOTW,
         * GSInvaders; 2026-11). No emulator here starts it: KEGS takes a file
         * without "2IMG" for a disk with no header, so every block is 64
         * bytes off, and AppleWin and the app's own readers ([parse]) find
         * no header. Only a `.2mg` has one: another disk may start with anything.
         */
        fun isBackwards(fileName: String, start: ByteArray): Boolean =
            AppleFormats.isTwoImg(fileName) && magic(start) == MAGIC_BACKWARDS
    }
}
