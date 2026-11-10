package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import java.io.File

/**
 * What a family says about its libretro machines, for [LibretroEngine]
 * (SHARED_MODULES_DESIGN.md 9.10). Everything a core needs that's the
 * machine's own (its core, how a start becomes the core's game, its
 * keyboard's typing) comes from here; the engine knows no machine.
 */
interface LibretroMachine {
    /** The core library's file name, packed in the family's app. */
    val coreLibrary: String
    /** How each of the keyboard's bytes ([com.rainbowdev.pocket.core.PasteEncoder]) is typed. */
    val typing: TypingTable
    /** The machine's joystick ports. */
    val joystickPorts: Int

    /** As [com.rainbowdev.pocket.core.Engine.speedLimits]. */
    fun speedLimits(model: MachineModel): IntRange
    /** As [com.rainbowdev.pocket.core.Engine.frameSize]. */
    fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize

    /**
     * The game [start] makes, any files it needs written in [folder] (empty,
     * and the engine's own); or why it can't start (a ROM that isn't there).
     */
    fun game(start: EngineStart, folder: File): GamePlan
}

/** What [LibretroMachine.game] made of a start. */
sealed interface GamePlan {
    data class Ready(val game: LibretroGame) : GamePlan
    data class CantStart(val problem: StartProblem) : GamePlan
}

/** A game as the core takes it. */
data class LibretroGame(
    /** The file the core loads. */
    val content: String,
    /** The core options it starts with. */
    val options: Map<String, String>,
    /** The ROMs and data the core reads. */
    val systemFolder: String,
    /** The slot whose media the core can change during play; null when none can. */
    val swapSlot: SlotId?
)
