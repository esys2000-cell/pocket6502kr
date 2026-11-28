package com.rainbowdev.pocket.core

/**
 * The ROM side of a boot on an Orb, answering as told and noting what ROM
 * setup was asked to show. It knows the Orb's ROMs as a boot asks about
 * them: a Mark's hard disk needs firmware, and the Grand starts on either
 * [OrbRom], the first that's there unless one is chosen.
 */
class FakeBootRoms : BootRoms {
    var canBoot = true
    /** The ROM files that aren't there, whatever is asked. */
    var missing = emptyList<String>()
    /** The Grand's ROMs in the ROM folder. */
    var grandRoms: Set<OrbRom> = OrbRom.entries.toSet()
    /** Each [ensure] check's ROM choice (null: any). */
    val romsAsked = mutableListOf<RomChoice?>()
    /** Each [beforeBoot] check's ROM choice (null: any). */
    val choicesBeforeBoot = mutableListOf<RomChoice?>()
    /** The drives with media each ROM check was given. */
    val mediaChecked = mutableListOf<Set<SlotId>>()
    /** Where the engine reads the ROMs ([directoryFor]); null: built in. */
    var directory: String? = null
    /** What ROM setup opened with, each time: the reason, then the missing files. */
    val setups = mutableListOf<String>()

    /** Makes one ROM missing, and gives its file. */
    fun missingOne(): String = MISSING.also { missing = listOf(it) }

    override suspend fun beforeBoot(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?): RomCheck {
        choicesBeforeBoot += choice
        mediaChecked += withMedia
        return RomCheck(canBoot)
    }

    override fun ensure(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?, why: String): Boolean {
        romsAsked += choice
        mediaChecked += withMedia
        val chosenMissing = (choice as? OrbRom)?.takeIf { it !in grandRoms }?.file
        val all = missing + listOfNotNull(chosenMissing)
        if (all.isNotEmpty()) showSetup(why + all.joinToString())
        return all.isEmpty()
    }

    override fun needsFirmware(model: MachineModel, slot: SlotId) = slot == HD && model is OrbModel && model.group == OrbModel.MARK_GROUP
    override fun choicesFor(model: MachineModel): List<RomChoice> = if (model == OrbModel.GRAND) OrbRom.entries else emptyList()
    override fun autoChoice(model: MachineModel) = choicesFor(model).firstOrNull { it in grandRoms }
    override fun showSetup(message: String) { setups += message }
    override fun directoryFor(model: MachineModel): String? = directory

    private companion object {
        const val MISSING = "Mark1.rom"
    }
}
