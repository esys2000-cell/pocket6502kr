package com.rainbowdev.pocket.amiga

import java.nio.ByteBuffer

/**
 * A blank double-density floppy that boots [program]: Kickstart reads its
 * boot block and jumps to its offset 12 (A6 ExecBase, A1 trackdisk's
 * request). The test disks' common part ([WritingDisk], [StandardScreenDisk]).
 */
internal object BootDisk {
    /** Where a boot block's code starts. */
    const val CODE_AT = 12

    private const val DISK_BYTES = 901_120
    private const val BOOT_BYTES = 1024
    private const val ROOT_BLOCK = 880

    /** The disk, as an `.adf`: [program] (code and its data, up to 1012 bytes) in a checksummed boot block. */
    fun adf(program: ByteArray): ByteArray {
        require(program.size <= BOOT_BYTES - CODE_AT) { "a boot block holds ${BOOT_BYTES - CODE_AT} bytes of program" }
        val boot = ByteBuffer.allocate(BOOT_BYTES).put("DOS\u0000".toByteArray(Charsets.US_ASCII)).putInt(0).putInt(ROOT_BLOCK)
            .put(program).array()
        ByteBuffer.wrap(boot).putInt(4, checksum(boot))
        return boot.copyOf(DISK_BYTES)
    }

    /** 68000 code written as hex, a part per instruction. */
    fun hex(vararg parts: String): ByteArray =
        parts.joinToString("").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    /** A boot block's checksum: the longs added with end-around carry, inverted. */
    private fun checksum(boot: ByteArray): Int {
        val longs = ByteBuffer.wrap(boot)
        var sum = 0L
        repeat(BOOT_BYTES / 4) {
            sum += longs.int.toLong() and 0xFFFFFFFFL
            if (sum > 0xFFFFFFFFL) sum = (sum and 0xFFFFFFFFL) + 1
        }
        return sum.inv().toInt()
    }
}
