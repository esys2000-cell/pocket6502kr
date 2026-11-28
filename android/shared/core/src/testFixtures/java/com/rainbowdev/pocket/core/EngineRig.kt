package com.rainbowdev.pocket.core

import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/**
 * The machine as the ViewModel wires it in core, on fakes: a [FakeEngine]
 * on its own control thread, the machine's screen state from [machineUi]
 * (an Orb's unless given), and the error dialog. Media's and saves' rigs
 * add their parts to it. [close] it after each test.
 */
open class EngineRig(machineUi: MachineUi = orbMachineUi()) : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "EmulatorControl") }

    val engine = FakeEngine()
    val machine = MachineController(engine, executor.asCoroutineDispatcher())
    val machineUi = ScreenPart.of(machineUi.copy(speedPresets = listOf(100, 200)))
    /** The error dialog's text ([UiFeedback.report]). */
    val dialog = ScreenPart.of("")
    val ui = UiFeedback(dialog)

    /** Starts the machine on [model], as a boot would. */
    suspend fun start(model: MachineModel = machineUi.current.model) = machine.start(engineStart(model))

    /** Waits until everything queued on the control thread so far has run. */
    fun awaitControlThread() {
        executor.submit {}.get()
    }

    override fun close() {
        executor.shutdown()
    }
}
