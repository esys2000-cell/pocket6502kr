package com.pocket6502.core

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.saves.MachineRig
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
    private val dialog = rig.dialog
    private val machineUi = rig.machineUi
    private val store = object : SystemDiskStore {
        override var chosen: IigsSystemDisk.Ref? = null
        val kinds = mutableMapOf<String, IigsSystemDisk.Kind>()
        override fun kindOf(uri: String, name: String) = kinds[uri]
        override fun canOpen(uri: String) = uri in kinds
    }
    private val starter = IigsSystemDiskStarter(rig.drives, store, AppLog.NONE, Dispatchers.Unconfined)
    private val screen = SystemDiskScreen(ui, { machineUi.current.model }, starter, rig.machine) { rig.boot.bootFromDrives() }
    private val system = "content://games/System.po"

    @After
    fun tearDown() = rig.close()

    @Test
    fun aGsosDiskIsChosenAndShown() = runBlocking {
        store.kinds[system] = IigsSystemDisk.Kind.SYSTEM_DISK
        screen.choose(system, "System.po", "GS/System.po")
        assertEquals(IigsSystemDisk.Ref(system, "System.po", "GS/System.po"), screen.state.value.disk)
        assertEquals("nothing running: nothing restarts", 0, rig.starts)
    }

    @Test
    fun aDiskThatIsntGsosIsRefused() = runBlocking {
        store.kinds[system] = IigsSystemDisk.Kind.OTHER
        screen.choose(system, "Karateka.dsk", null)
        assertNull(screen.state.value.disk)
        assertTrue(dialog.current.startsWith("Karateka.dsk doesn't start GS/OS"))
    }

    @Test
    fun aIigsGameWaitingForGsosStartsAgainWithIt() = runBlocking {
        machineUi.update { it.copy(model = AppleModel.IIGS) }
        rig.drives.insert(D1, "Gate.po")
        rig.drives.workingCopies[D1] =
            File(tmp.root, "Gate.po").apply { writeBytes(ProdosTestImages.needsSystemDisk()) }
        rig.boot.bootFromDrives()
        assertEquals(1, rig.starts)
        store.kinds[system] = IigsSystemDisk.Kind.SYSTEM_DISK
        screen.choose(system, "System.po", null)
        assertEquals(2, rig.starts)
    }

    @Test
    fun aSystemDiskGoneFromTheFolderIsShownAndEjectClearsIt() = runBlocking {
        store.chosen = IigsSystemDisk.Ref(system, "System.po", null)
        screen.checkStillThere()
        assertTrue(screen.state.value.missing)
        screen.clear()
        assertNull(store.chosen)
        assertNull(screen.state.value.disk)
        assertFalse(screen.state.value.missing)
    }

    @Test
    fun theQuestionGoesWhenAnswered() {
        screen.started(IigsSystemDiskStarter.Prepared.NoneChosen("Gate.po"))
        screen.dismissQuestion()
        assertNull(screen.state.value.question)
    }
}
