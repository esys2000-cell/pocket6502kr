package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.WriteProtect
import com.rainbowdev.pocket.core.WriteProtectResult

/** Why the IIgs keeps a disk write-protected ([KegsBridge]'s codes), apart from the native library so it's testable. */
object KegsWriteProtect {
    // One line break: MessageDialog shows each line as its own paragraph.

    /** [WriteProtect.set]'s result for the bridge's [code]. */
    fun result(code: Int): WriteProtectResult = when (code) {
        0 -> WriteProtectResult.Set
        else -> staysOnReason(code)?.let(WriteProtectResult::StaysOn) ?: WriteProtectResult.Failed(code)
    }

    /** Why a disk stays protected, as the user is told; null when it's no such [code]. */
    private fun staysOnReason(code: Int): String? = when (code) {
        // A .zip/.gz runs from an unpacked copy: writes would never reach the user's file.
        KegsBridge.PACKED_DISK ->
            "This disk is zipped. The IIgs emulator runs it using a temporary unzipped copy. " +
                "Any writes do not go back to the zip archive thus write-protection stays ON.\n" +
                "To save games on it, unzip it and put the unzipped disk in the drive."
        KegsBridge.NIB_READ_ONLY ->
            "The IIgs emulator can only read .nib disks, thus write-protection stays ON.\n" +
                "To save games on it, play it on a II, II Plus or IIe, or use a .dsk or .woz copy of it."
        KegsBridge.READ_ONLY_FILE ->
            "The IIgs emulator can't write to this disk's file, thus write-protection stays ON."
        else -> null
    }
}
