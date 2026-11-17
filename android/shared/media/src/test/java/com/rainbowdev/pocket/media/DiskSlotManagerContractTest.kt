package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.MediaSlot

class DiskSlotManagerContractTest : DrivesContract() {
    private val files by lazy { FolderUserFiles(temp.newFolder("user")) }

    override val drives: Drives by lazy { DiskSlotManager(temp.newFolder("work"), files, SLOTS) }

    override fun userFile(name: String, bytes: ByteArray) = files.add(name, bytes)

    override fun tooLargeFor(slot: MediaSlot, name: String) = files.add(name, ByteArray(slot.maxBytes.toInt() + 1))

    override fun missing(name: String) = files.uriOf(name)
}
