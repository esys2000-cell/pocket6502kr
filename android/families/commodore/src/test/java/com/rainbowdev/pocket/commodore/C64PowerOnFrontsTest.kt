package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.KeyFronts
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The C64's keys before it starts ([C64PowerOnFronts]): as a start shows them, read from the ROM folder. */
class C64PowerOnFrontsTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun theyAreTheRunningC64sAsItSwitchesOn() {
        assertEquals(
            "the fronts a start shows in its first character set",
            TestRoms.keyboardIn(C64CharacterSet.AT_POWER_ON).fronts,
            C64PowerOnFronts.read(C64Model.C64, TestRoms.folder.path)
        )
    }

    @Test
    fun everyModelStartsFromTheSameRoms() {
        val c64 = C64PowerOnFronts.read(C64Model.C64, TestRoms.folder.path)
        for (model in C64Model.entries) assertEquals("$model", c64, C64PowerOnFronts.read(model, TestRoms.folder.path))
    }

    @Test
    fun withoutTheRomsTheKeysArePlain() {
        assertEquals("no ROM folder", KeyFronts.NONE, C64PowerOnFronts.read(C64Model.C64, null))
        assertEquals("an empty ROM folder", KeyFronts.NONE, C64PowerOnFronts.read(C64Model.C64, temp.root.path))
    }

    @Test
    fun romsThatArentTheC64sLeaveTheKeysPlain() {
        temp.newFile(C64Roms.KERNAL.canonicalName).writeBytes(ByteArray(C64Roms.KERNAL.largestSize.toInt()) { 0xFF.toByte() })
        temp.newFile(C64Roms.CHARACTERS.canonicalName).writeBytes(ByteArray(C64Roms.CHARACTERS.largestSize.toInt()))
        assertEquals(KeyFronts.NONE, C64PowerOnFronts.read(C64Model.C64, temp.root.path))
    }
}
