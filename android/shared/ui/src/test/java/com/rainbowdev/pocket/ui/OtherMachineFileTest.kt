package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Test

/** What a tap on another machine's file in the list says (OtherMachineFile). */
class OtherMachineFileTest {
    private val model = OrbModel.entries.first()
    private val cant = "The ${model.fullName} chosen in SYS → MODEL can't use this file."

    @Test
    fun itSaysTheModelCantUseItAndWhoseItIs() {
        assertEquals(
            "$cant It's for KIT machines. To use it, choose one of the KIT models in SYS → MODEL.",
            OtherMachineFile.message(model, listOf("KIT"))
        )
    }

    @Test
    fun aFileSeveralMakersTakeNamesThemAll() {
        assertEquals(
            "$cant It's for KIT, ORB or PLY machines. To use it, choose one of their models in SYS → MODEL.",
            OtherMachineFile.message(model, listOf("KIT", "ORB", "PLY"))
        )
        assertEquals(
            "two read as 'A or B'",
            "$cant It's for KIT or PLY machines. To use it, choose one of their models in SYS → MODEL.",
            OtherMachineFile.message(model, listOf("KIT", "PLY"))
        )
    }

    @Test
    fun aFileNoMachineTakesOnlySaysTheModelCantUseIt() {
        assertEquals(cant, OtherMachineFile.message(model, emptyList()))
    }
}
