package com.rainbowdev.pocket.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineUiTest {

    private fun on(model: MachineModel) = MachineUi(
        model = model,
        lastModels = LastModels.of(OrbModel.CATALOG, kept = { null }, current = model.storedId),
        videoMode = OrbVideoMode.SHARP
    )

    @Test
    fun aBuiltInMouseIsAlwaysIn() {
        assertTrue(on(OrbModel.GRAND).mouseIn)
    }

    @Test
    fun aModelWithoutAMouseHasNoneIn() {
        assertFalse(on(OrbModel.MARK_III).mouseIn)
    }
}
