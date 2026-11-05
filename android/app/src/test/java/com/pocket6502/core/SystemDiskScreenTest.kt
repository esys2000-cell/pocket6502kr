package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SystemDiskScreenTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val rig = MachineRig()
    private val ui = rig.ui
    private val store = object : SystemDiskStore {
        override var chosen: IigsSystemDisk.Ref? = null
        val kinds = mutableMapOf<String, IigsSystemDisk.Kind>()
        override fun kindOf(uri: String, name: String) = kinds[uri]
        override fun canOpen(uri: String) = uri in kinds
    }
    private val starter = IigsSystemDiskStarter(rig.drives, store, AppLog.NONE, Dispatchers.Unconfined)
    private val screen = SystemDiskScreen(ui, starter, rig.machine, rig.boot)
    private val system = "content://games/System.po"

    @After
    fun tearDown() = rig.close()

    @Test
    fun aGsosDiskIsChosenAndShown() = runBlocking {
        store.kinds[system] = IigsSystemDisk.Kind.SYSTEM_DISK
        screen.choose(system, "System.po", "GS/System.po")
        assertEquals(IigsSystemDisk.Ref(system, "System.po", "GS/System.po"), ui.current.iigsSystemDisk)
        assertEquals("nothing running: nothing restarts", 0, rig.starts)
    }

    @Test
    fun aDiskThatIsntGsosIsRefused() = runBlocking {
        store.kinds[system] = IigsSystemDisk.Kind.OTHER
        screen.choose(system, "Karateka.dsk", null)
        assertNull(ui.current.iigsSystemDisk)
        assertTrue(ui.current.errorMsg.startsWith("Karateka.dsk doesn't start GS/OS"))
    }

    @Test
    fun aIigsGameWaitingForGsosStartsAgainWithIt() = runBlocking {
        ui.update { it.copy(appleModel = AppleModel.IIGS) }
        rig.drives.insert(DRIVE_1, "Gate.po")
        rig.drives.workingCopies[DRIVE_1] =
            File(tmp.root, "Gate.po").apply { writeBytes(ProdosTestImages.needsSystemDisk()) }
        rig.boot.bootDrives(rig.boot.gameFromDrives())
        assertEquals(1, rig.starts)
        store.kinds[system] = IigsSystemDisk.Kind.SYSTEM_DISK
        screen.choose(system, "System.po", null)
        assertEquals(2, rig.starts)
    }

    @Test
    fun aSystemDiskGoneFromTheFolderIsShownAndEjectClearsIt() = runBlocking {
        store.chosen = IigsSystemDisk.Ref(system, "System.po", null)
        ui.update { it.copy(iigsSystemDisk = store.chosen) }
        screen.checkStillThere()
        assertTrue(ui.current.iigsSystemDiskMissing)
        screen.clear()
        assertNull(store.chosen)
        assertNull(ui.current.iigsSystemDisk)
        assertFalse(ui.current.iigsSystemDiskMissing)
    }

    @Test
    fun theQuestionGoesWhenAnswered() {
        ui.update { it.copy(iigsSystemDiskQuestion = "needs GS/OS") }
        screen.dismissQuestion()
        assertNull(ui.current.iigsSystemDiskQuestion)
    }
}
