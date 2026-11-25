package com.rainbowdev.pocket.library

/**
 * A file to recognise, held in memory: [bytes] are the disk's, [size] what
 * the listing said (the bytes' length by default; -1 for a packed file's).
 * It counts its [reads], so a test sees a file nobody needed to read was
 * never opened.
 */
class FakeMediaFile(
    override val name: String,
    private val bytes: ByteArray = ByteArray(0),
    override val size: Long = bytes.size.toLong(),
    override val disk: String = name
) : MediaFile {
    var reads = 0
        private set

    override fun read(offset: Long, length: Int): ByteArray? {
        reads++
        if (offset < 0 || offset + length > bytes.size) return null
        return bytes.copyOfRange(offset.toInt(), offset.toInt() + length)
    }
}
