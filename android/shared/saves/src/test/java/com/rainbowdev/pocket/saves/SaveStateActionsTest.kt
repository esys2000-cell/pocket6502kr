package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.MachineJobs
import com.rainbowdev.pocket.core.ModelUse
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.media.DiskFolderAccess
import com.rainbowdev.pocket.media.DiskSnapshots
import com.rainbowdev.pocket.media.FakeDiskFolder
import com.rainbowdev.pocket.roms.OrbRoms
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SaveStateActionsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val rig = MachineRig()
    private val machine = rig.machine
    private val session = rig.session
    private val list = MemorySaveList()

    /** ▶ LOAD's list in memory. */
    private val shelf = object : SaveShelf {
        val stored = mutableListOf<GameBookmark>()
        override val saves = MutableStateFlow<List<GameBookmark>?>(null)
        override val session = MutableStateFlow<GameBookmark?>(null)
        override fun refreshSaves() { saves.value = stored.toList() }
        override fun deleteMany(ids: Set<String>) { stored.removeAll { it.id in ids }; refreshSaves() }
    }

    /** One thread, as the screen's main one: operations start in the order launched. */
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val jobs = MachineJobs(machine, scope)

    private val actions by lazy {
        val files = FakeSaveFiles(tmp.root)
        val saves = GameSaves(
            machine, rig.boot, rig.disks, rig.machineUi, session, rig.ui, rig.display, MemoryShader(), list,
            SaveStateCapture(rig.drives, files), SaveStateDisks(rig.drives, files),
            models = OrbModel.CATALOG, roms = OrbRoms.catalog, useModel = { model -> rig.useModel(model, ModelUse.GROUPS_FROM_NOW_ON) },
            sessionSetting = object : SessionSetting { override var mode = SessionOnStart.CONTINUE },
            io = Dispatchers.Unconfined
        )
        val exporter = SaveStateDiskExporter({ DiskFolderAccess.Ready(FakeDiskFolder()) }, DiskSnapshots { File(tmp.root, it) })
        SaveStateActions(saves, shelf, exporter, machine, jobs, scope, io = Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        scope.cancel()
        main.close()
        rig.close()
    }

    private fun runGame() = runBlocking {
        rig.drives.insert(D1, "Karateka.dsk", "Games/Karateka.dsk")
        rig.display.disksChanged()
        rig.boot.bootFromDrives()
    }

    /** Holds the machine with an operation until [CompletableDeferred.complete], so others queue behind it. */
    private fun busy(): CompletableDeferred<Unit> {
        val done = CompletableDeferred<Unit>()
        jobs.launch { done.await() }
        return done
    }

    /** Waits for every operation queued so far. */
    private suspend fun settle() = jobs.launch {}.join()

    @Test
    fun theSessionSavedOnLeavingHoldsTheMachineFromTheCallUntilSaved() = runBlocking {
        runGame()
        actions.setSessionControls(SavedControls("p1", "TOUCHSCREEN", 1f))
        val busy = busy()
        actions.saveSessionForBackground()
        assertTrue(machine.pauseWanted())
        busy.complete(Unit)
        settle()
        assertFalse(machine.pauseWanted())
        assertEquals("p1", list.session?.profileId)
    }

    @Test
    fun noSessionIsSavedOrHeldForWhenAutosaveDoesntSave() = runBlocking {
        runGame()
        session.update { it.copy(onStart = SessionOnStart.OFF) }
        actions.saveSessionForBackground()
        assertFalse(machine.pauseWanted())
        settle()
        assertNull(list.session)
    }

    @Test
    fun poweringOffOffersTheSessionItKept() = runBlocking {
        runGame()
        actions.powerOff()
        settle()
        assertFalse(machine.alive)
        assertEquals(list.session, session.current.offer?.session)
    }

    @Test
    fun aMachineThatStoppedByItselfIsStoppedSaidSoAndItsSessionOffered() = runBlocking {
        runGame()
        actions.saveSessionForBackground()
        settle()
        rig.engine.stoppedByItself = true
        actions.stoppedByItself()
        settle()
        assertFalse("nothing runs any more, so a save says why", machine.alive)
        assertFalse(rig.machineUi.current.emuRunning)
        assertEquals(GameSaves.STOPPED_BY_ITSELF, rig.dialog.current)
        assertEquals("the session kept on leaving the app is offered", list.session, session.current.offer?.session)
        assertFalse("offered, never resumed: a crash could come again", session.current.offer!!.atOnce)
    }

    @Test
    fun theListIsReadAndDeletedFrom() {
        shelf.stored += listOf(GameBookmark(id = "a"), GameBookmark(id = "b"))
        actions.refresh()
        actions.delete(setOf("a"))
        assertEquals(listOf("b"), actions.savedGames.value?.map { it.id })
    }
}
