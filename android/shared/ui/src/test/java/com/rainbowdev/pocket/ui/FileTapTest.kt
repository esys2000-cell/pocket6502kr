package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertEquals
import org.junit.Test

/** A tap on a file in the list, with an Orb chosen in SYS → MODEL (FileTap). */
class FileTapTest {
    private val model = OrbModel.entries.first()
    private val cant = "The ${model.fullName} can't use this file."

    private fun tap(fileName: String, makers: List<String> = emptyList()) =
        FileTap.of(fileName, model, highlighted = OrbSlots.D2) { makers }

    @Test
    fun aFileTheModelTakesGoesInTheHighlightedDriveElseTheOneThatTakesIt() {
        assertEquals(FileTap.Insert(OrbSlots.D2), tap("Lode.dsk"))
        assertEquals("D2 takes no tape", FileTap.Insert(OrbSlots.TAPE), tap("Hop.tap"))
    }

    @Test
    fun anotherMachinesFileSaysWhoseItIs() {
        assertEquals(
            FileTap.NotForThisModel("$cant It's for KIT machines: choose one in SYS → MODEL."),
            tap("Blocks.kit", listOf("KIT"))
        )
    }

    @Test
    fun aFileSeveralMakersTakeNamesThemAll() {
        assertEquals(FileTap.NotForThisModel("$cant It's for KIT or PLY machines: choose one in SYS → MODEL."), tap("x.kit", listOf("KIT", "PLY")))
        assertEquals(
            FileTap.NotForThisModel("$cant It's for KIT, PLY or ZED machines: choose one in SYS → MODEL."),
            tap("x.kit", listOf("KIT", "PLY", "ZED"))
        )
    }

    /** The list shows it muted: no machine in the app plays it, and the notice says so, not that it's another model's. */
    @Test
    fun aFileNoMachineTakesSaysNoMachineHerePlaysIt() {
        val refused = tap("notes.txt")
        assertEquals(FileTap.NotPlayable("No machine in this app plays .txt files."), refused)
        assertEquals(FileTap.NOT_PLAYABLE, (refused as FileTap.Refused).title)
        assertEquals("No machine in this app plays this file.", FileTap.notPlayable("README").message)
    }
}
