package com.rainbowdev.pocket.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The keys' fronts while nothing runs ([PowerOnKeys]): the chosen model's, from the ROMs its next start reads. */
class PowerOnKeysTest {
    private val roms = FakeBootRoms().apply { directory = "roms" }
    private val shown = ScreenPart.of(KeyFronts.NONE)
    private val asked = mutableListOf<Pair<MachineModel, String?>>()
    private val grandFronts = KeyFronts(mapOf("ORB_A" to KeyFront(listOf(FrontMark(MarkLook.Word("GRAND"), setOf("LSHIFT"))))))
    private val keys = PowerOnKeys(
        shown,
        fronts = { model, directory ->
            asked += model to directory
            if (model == OrbModel.GRAND) grandFronts else KeyFronts.NONE
        },
        roms,
        io = Dispatchers.Unconfined
    )

    @Test
    fun theChosenModelsFrontsShowFromTheRomsItsStartReads() = runBlocking {
        keys.read(OrbModel.GRAND)
        assertSame(grandFronts, shown.current)
        assertEquals("read from the ROM folder a start of it reads", listOf(OrbModel.GRAND to "roms"), asked)
    }

    @Test
    fun anotherModelsReplaceThem() = runBlocking {
        keys.read(OrbModel.GRAND)
        keys.read(OrbModel.MARK_II)
        assertEquals("a model whose keys have nothing on their fronts clears the last one's", KeyFronts.NONE, shown.current)
    }

    @Test
    fun builtInRomsAreAskedForWithNoFolder() = runBlocking {
        roms.directory = null
        keys.read(OrbModel.GRAND)
        assertEquals(listOf(OrbModel.GRAND to null), asked)
    }
}
