package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.MediaSlot

class FakeDrivesContractTest : DrivesContract() {
    private val fake = FakeDrives(SLOTS)

    override val drives: Drives get() = fake

    override fun userFile(name: String, bytes: ByteArray): String {
        val uri = missing(name)
        fake.userFiles += uri
        fake.userHashes[uri] = DiskSlotManager.sha256(bytes.inputStream())
        return uri
    }

    override fun tooLargeFor(slot: MediaSlot, name: String) = missing(name).also { fake.tooLarge += it }

    override fun missing(name: String) = "content://games/$name"
}
