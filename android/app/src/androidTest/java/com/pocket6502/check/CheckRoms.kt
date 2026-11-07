package com.pocket6502.check

import androidx.test.platform.app.InstrumentationRegistry
import com.pocket6502.core.AppleModel
import com.pocket6502.roms.IigsRom
import com.pocket6502.roms.RomRepository
import org.junit.Assume.assumeTrue
import java.io.File

/** The ROMs on the phone: a check on a model without them is skipped, not failed. */
object CheckRoms {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    val directory: File get() = RomRepository.cacheDir(context)

    /** The IIgs ROM a IIgs starts on when no game chose one (AUTO); null on the Apple II. */
    fun iigsRom(model: AppleModel): IigsRom? =
        if (model == AppleModel.IIGS) IigsRom.auto(IigsRom.entries.filterTo(HashSet()) { File(directory, it.fileName).isFile }) else null

    fun assume(model: AppleModel) {
        val missing = RomRepository.missingFor(context, model.nativeId, hardDisk = false, iigsRom = iigsRom(model))
        assumeTrue("${model.label}: no ROM ${missing.joinToString { it.spec.canonicalName }}", missing.isEmpty())
    }
}
