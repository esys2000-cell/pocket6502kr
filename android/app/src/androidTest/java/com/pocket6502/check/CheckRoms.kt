package com.pocket6502.check

import androidx.test.platform.app.InstrumentationRegistry
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleRoms
import com.pocket6502.roms.RomChoice
import com.pocket6502.roms.RomRepository
import org.junit.Assume.assumeTrue
import java.io.File

/** The ROMs on the phone: a check on a model without them is skipped, not failed. */
object CheckRoms {
    private val repository by lazy {
        RomRepository(InstrumentationRegistry.getInstrumentation().targetContext, AppleRoms.catalog)
    }

    val directory: File get() = repository.cacheDir

    /** The ROM choice [model] starts on when no game chose one (AUTO); null for a model with none. */
    fun romChoice(model: AppleModel): RomChoice? = AppleRoms.catalog.autoChoice(model.storedId, repository.statuses())

    fun assume(model: AppleModel) {
        val missing = repository.missingFor(model.storedId, hardDisk = false, choice = romChoice(model))
        assumeTrue("${model.label}: no ROM ${missing.joinToString { it.spec.canonicalName }}", missing.isEmpty())
    }
}
