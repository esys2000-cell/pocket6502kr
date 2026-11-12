package com.rainbowdev.pocket.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

class MachineJobsTest {
    private val rig = EngineRig()
    private val machine = rig.machine
    /** One thread, as the screen's main one: operations start in the order launched. */
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val jobs = MachineJobs(machine, scope)

    @After
    fun tearDown() {
        scope.cancel()
        main.close()
        rig.close()
    }

    /** Starts an operation that holds the machine until [CompletableDeferred.complete]. */
    private fun busy(): CompletableDeferred<Unit> {
        val done = CompletableDeferred<Unit>()
        jobs.launch { done.await() }
        return done
    }

    @Test
    fun operationsRunOneAtATimeInTheOrderStarted() = runBlocking {
        val busy = busy()
        val ran = mutableListOf<Int>()
        val later = (1..3).map { n -> jobs.launch { ran += n } }
        scope.launch {}.join()
        assertEquals("waiting their turn", emptyList<Int>(), ran)
        busy.complete(Unit)
        later.forEach { it.join() }
        assertEquals(listOf(1, 2, 3), ran)
    }

    @Test
    fun aHeldOperationPausesTheMachineFromTheCallUntilItEnds() = runBlocking {
        val busy = busy()
        val held = jobs.launchHeld {}
        assertTrue(machine.pauseWanted())
        busy.complete(Unit)
        held.join()
        assertFalse(machine.pauseWanted())
    }

    @Test
    fun aHeldOperationCancelledBeforeItsTurnLetsGoOfTheMachine() = runBlocking {
        val busy = busy()
        var ran = false
        val held = jobs.launchHeld { ran = true }
        held.cancel()
        held.join()
        busy.complete(Unit)
        assertFalse(ran)
        assertFalse(machine.pauseWanted())
    }
}
