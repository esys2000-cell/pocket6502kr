package com.pocket6502.check

import androidx.test.platform.app.InstrumentationRegistry
import com.pocket6502.apple.core.AppleRoms
import com.rainbowdev.pocket.commodore.C64Roms
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.roms.RomRepository
import com.rainbowdev.pocket.roms.RomSpec
import com.rainbowdev.pocket.roms.RomValidationState
import org.junit.Assume.assumeTrue
import java.io.File

/** The ROMs on the phone: a check on a model without them is skipped, not failed. */
object CheckRoms {
    /** Every family's ROMs, as the app puts them together. */
    private val catalog = RomCatalog(AppleRoms.catalog.specs + C64Roms.catalog.specs)

    private val repository by lazy {
        RomRepository(InstrumentationRegistry.getInstrumentation().targetContext, catalog)
    }

    val directory: File get() = repository.cacheDir

    /** The ROM choice [model] starts on when no game chose one (AUTO); null for a model with none. */
    fun romChoice(model: MachineModel): RomChoice? = catalog.autoChoice(model, repository.statuses())

    /** The ROMs [model] starts on with no game's choice. */
    fun required(model: MachineModel): List<RomSpec> =
        catalog.requiredFor(model, withMedia = emptySet(), choice = romChoice(model))

    fun assume(model: MachineModel) {
        val missing = repository.missingFor(model, withMedia = emptySet(), choice = romChoice(model))
        assumeTrue("${model.label}: no ROM ${missing.joinToString { it.spec.canonicalName }}", missing.isEmpty())
    }

    /** Skips unless every ROM [model] can choose from is there: with one, AUTO and a choice can't be told apart. */
    fun assumeEveryChoice(model: MachineModel) {
        val valid = repository.statuses().filter { it.state == RomValidationState.VALID }.map { it.spec.canonicalName }
        val missing = catalog.choicesFor(model).map { catalog.specOf(it).canonicalName }.filter { it !in valid }
        assumeTrue("${model.label}: no ROM ${missing.joinToString()}", missing.isEmpty())
    }
}
