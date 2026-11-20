package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitRom
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.RomChoices

/** ROM choices of a test's own: [byGroup]'s, each choice one file named for its label ("03.rom") on every model. */
class FakeRomChoices(private val byGroup: Map<ModelGroup, List<RomChoice>>) : RomChoices {
    override fun choicesFor(group: ModelGroup) = byGroup[group].orEmpty()
    override fun filesOf(choice: RomChoice, model: MachineModel) = listOf("${choice.label}.rom")
}

/** The Orb's Grand's ROMs and the Kit's, as the app's ROMs would give them. */
val TEST_ROM_CHOICES = FakeRomChoices(mapOf(OrbModel.GRAND_GROUP to OrbRom.entries, KitModel.GROUP to listOf(KitRom)))
