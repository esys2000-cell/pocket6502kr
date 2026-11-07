package com.pocket6502.core

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IigsSystemDiskStepTest {
    private val rig = MachineRig()
    private var prepared: IigsSystemDiskStarter.Prepared = IigsSystemDiskStarter.Prepared.Nothing
    private var prepares = 0
    private val step = IigsSystemDiskStep(object : IigsSystemDiskDrives {
        override suspend fun prepareStart() = prepared.also { prepares++ }
        override fun gameDrive() = AppleSlots.D2.id
    }, rig.ui, rig.display)

    @After
    fun tearDown() = rig.close()

    @Test
    fun anAppleIIStartIsNotItsBusiness() = runBlocking {
        assertEquals(emptyList<String>(), step.beforeStart(AppleModel.IIE_ENHANCED))
        assertEquals(0, prepares)
        assertNull(step.gameSlot(AppleModel.II_PLUS))
    }

    @Test
    fun onTheIigsItNamesTheGamesDrive() {
        assertEquals(AppleSlots.D2.id, step.gameSlot(AppleModel.IIGS))
    }

    @Test
    fun aMissingSystemDiskIsShownAndItsMessageReturned() = runBlocking {
        prepared = IigsSystemDiskStarter.Prepared.Missing("System.po", "Gate")
        val warnings = step.beforeStart(AppleModel.IIGS)
        assertEquals(listOfNotNull(prepared.message), warnings)
        assertTrue(rig.ui.current.iigsSystemDiskMissing)
    }
}
