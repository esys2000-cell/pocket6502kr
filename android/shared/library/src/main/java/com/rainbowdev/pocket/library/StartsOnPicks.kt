package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.RomChoices

/** A change to what a card keeps ([CardChoices]). */
internal typealias CardChange = (CardChoices) -> CardChoices

/**
 * What a card keeps when a row of BOOT STARTS IT ON changes
 * (BOOT_STARTS_ON_DESIGN.md section 7): its change, or null when the
 * choice isn't one this card can make. The edits keep their format.
 */
internal object StartsOnPicks {

    /**
     * MODEL: a model whose drives take [game]'s disks ([LibraryGame.bootGroups]:
     * an Apple II 5.25" game's IIgs too), or AUTO. Only the model is kept: the
     * card's machine stays what its files (or its FAMILY) say.
     */
    fun model(game: LibraryGame, model: GameChoice<MachineModel>): CardChange? {
        val groups = game.bootGroups.ifEmpty { return null }
        val picked = when (model) {
            is GameChoice.Own -> model.value.takeIf { it.group in groups } ?: return null
            GameChoice.Default -> null
        }
        return { it.copy(model = picked?.storedId) }
    }

    /**
     * FAMILY, for files more than one family's machines take: that family,
     * on AUTO's model and ROM; or AUTO, from its files (BOOT asks when they
     * can't tell).
     */
    fun family(game: LibraryGame, family: GameChoice<ModelFamily>): CardChange? {
        if (game.machine.families.size < 2) return null
        val group = when (family) {
            is GameChoice.Own -> game.machine.candidates.firstOrNull { it.family == family.value } ?: return null
            GameChoice.Default -> null
        }
        return { it.copy(machine = group?.id, model = null, rom = null) }
    }

    /** ROM: one of the ROMs of the models [game] can start on ([roms]'), or AUTO. */
    fun rom(game: LibraryGame, rom: GameChoice<RomChoice>, roms: RomChoices): CardChange? {
        val choices = game.bootGroups.flatMap(roms::choicesFor)
        if (choices.isEmpty() || (rom is GameChoice.Own && rom.value !in choices)) return null
        return { it.copy(rom = (rom as? GameChoice.Own)?.value?.label) }
    }
}
