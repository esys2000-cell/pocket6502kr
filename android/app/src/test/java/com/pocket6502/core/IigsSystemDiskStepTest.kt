package com.pocket6502.core

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.media.D2
import com.rainbowdev.pocket.saves.MachineRig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The IIgs's start step over the real [IigsSystemDiskStarter]: what the screen hears. */
class IigsSystemDiskStepTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val rig = MachineRig()
    private val store = object : SystemDiskStore {
        override var chosen: IigsSystemDisk.Ref? = null
        override fun kindOf(uri: String, name: String): IigsSystemDisk.Kind? = null
        override fun canOpen(uri: String) = false
    }
    private val starter = IigsSystemDiskStarter(rig.drives, store, AppLog.NONE, Dispatchers.Unconfined)
    private val screen = SystemDiskScreen(rig.ui, { rig.machineUi.current.model }, starter, rig.machine) { rig.boot.bootFromDrives() }
    private val step = IigsSystemDiskStep(starter, screen, rig.ui, rig.display)
    private val system = IigsSystemDisk.Ref("content://games/System.po", "System.po", "GS/System.po")

    @After
    fun tearDown() = rig.close()

    /** Gate in D1: a game that needs the System disk. */
    private fun gateInD1() {
        rig.drives.insert(D1, "Gate.po")
        rig.drives.workingCopies[D1] = File(tmp.root, "Gate.po").apply { writeBytes(ProdosTestImages.needsSystemDisk()) }
    }

    @Test
    fun itIsTheIigssAloneAndDecidesItsGameSlot() {
        assertTrue(step.appliesTo(AppleModel.IIGS))
        assertFalse(step.appliesTo(AppleModel.IIE_ENHANCED))
        assertEquals(D1, step.gameSlot(AppleModel.IIGS))
    }

    @Test
    fun theFamilysStartPassesThrough() = runBlocking {
        val program = AppleStart.Requested(AutoStart.Target("HELLO", 'A', "Hello"))
        assertSame(program, step.beforeStart(AppleModel.IIGS, program).familyStart)
    }

    @Test
    fun withNoSystemDiskChosenTheUserIsAsked() = runBlocking {
        gateInD1()
        step.beforeStart(AppleModel.IIGS, null)
        assertTrue(screen.state.value.question!!.startsWith("Gate.po needs GS/OS"))
    }

    @Test
    fun aMissingSystemDiskIsNotedAndAsked() = runBlocking {
        gateInD1()
        store.chosen = system
        step.beforeStart(AppleModel.IIGS, null)
        assertTrue(screen.state.value.missing)
        assertTrue(screen.state.value.question!!.contains("isn't in the folder any more"))
    }

    @Test
    fun theSystemDiskGoesInAndTheGameIsInD2() = runBlocking {
        gateInD1()
        store.chosen = system
        rig.drives.userFiles += system.uri
        assertEquals(emptyList<String>(), step.beforeStart(AppleModel.IIGS, null).warnings)
        assertFalse(screen.state.value.missing)
        assertEquals(D2, step.gameSlot(AppleModel.IIGS))
    }
}
