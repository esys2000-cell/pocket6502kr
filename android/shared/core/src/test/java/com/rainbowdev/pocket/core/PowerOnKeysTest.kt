package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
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

    /** The screen as the app has it: the chosen model, the ROM list, and much else that changes. */
    private data class Screen(val model: MachineModel, val romList: List<String>, val other: Int = 0)

    @Test
    fun theFrontsFollowTheChosenModelAndTheRoms() = runBlocking {
        val screen = MutableStateFlow(Screen(OrbModel.GRAND, listOf("Grand_A.rom")))
        val scope = CoroutineScope(Dispatchers.Unconfined)
        keys.follow(scope, screen.map { it.model }, screen.map { it.romList }, queue = { read -> runBlocking { read() } })
        screen.update { it.copy(other = 1) }
        screen.update { it.copy(romList = listOf("Grand_A.rom", "Grand_B.rom")) }
        screen.update { it.copy(model = OrbModel.MARK_II) }
        scope.cancel()
        screen.update { it.copy(model = OrbModel.GRAND) }
        assertEquals(
            "read at once, again for the new ROMs and the new model; not when something else changed, nor once stopped",
            listOf(OrbModel.GRAND, OrbModel.GRAND, OrbModel.MARK_II),
            asked.map { it.first }
        )
        assertEquals(KeyFronts.NONE, shown.current)
    }
}
