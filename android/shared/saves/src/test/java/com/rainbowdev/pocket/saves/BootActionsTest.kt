package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.MachineJobs
import com.rainbowdev.pocket.core.MachineSettings
import com.rainbowdev.pocket.core.MachineSettingsUi
import com.rainbowdev.pocket.core.MemoryMachineSettingsStore
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.ResetAction
import com.rainbowdev.pocket.core.switchedTo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

class BootActionsTest {
    private val rig = MachineRig()
    private val engine = rig.engine
    private val machineUi = rig.machineUi

    /** One thread, as the screen's main one: operations start in the order launched. */
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val jobs = MachineJobs(rig.machine, scope)
    private val store = MemoryMachineSettingsStore()
    private val settings = MachineSettingsUi(machineUi, rig.ui, rig.machine, MachineSettings(rig.machine, store), store, AppLog.NONE)
    private val actions = BootActions(rig.boot, settings, rig.ui, jobs, scope, powerOff = { rig.boot.stop() })

    @After
    fun tearDown() {
        scope.cancel()
        main.close()
        rig.close()
    }

    /** Holds the machine with an operation until [CompletableDeferred.complete], so taps queue behind it. */
    private fun busy(): CompletableDeferred<Unit> {
        val done = CompletableDeferred<Unit>()
        jobs.launch { done.await() }
        return done
    }

    /** Waits for every operation queued so far. */
    private suspend fun settle() = jobs.launch {}.join()

    @Test
    fun aDoubleTapOnResetRestartsOnce() = runBlocking {
        actions.resetOrBoot()
        settle()
        rig.drives.insert(HD, "Total Replay.hdv")
        assertEquals("a hard disk put in while running needs a restart", ResetAction.RESTART, rig.boot.resetAction())
        val busy = busy()
        actions.resetOrBoot()
        actions.resetOrBoot()
        busy.complete(Unit)
        settle()
        assertEquals(2, rig.starts)
    }

    @Test
    fun onlyTheLatestModelPickedIsApplied() = runBlocking {
        val mark = OrbModel.entries.first { it.group == OrbModel.MARK_GROUP && it != machineUi.current.model }
        val busy = busy()
        actions.selectModel(OrbModel.GRAND)
        actions.selectModel(mark)
        busy.complete(Unit)
        settle()
        assertEquals(listOf(mark), rig.models)
    }

    @Test
    fun switchingTheSoundCardRestartsTheMachineToTakeIt() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        actions.resetOrBoot()
        settle()
        engine.soundCardIn = 0
        settings.readSoundCard()
        actions.switchSoundCard(true)
        settle()
        assertTrue("set soundCard true" in engine.calls)
        assertEquals(2, rig.starts)
    }
}
