package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.slotFor

/**
 * What a tap on a file in the list does, with the model chosen in SYS →
 * MODEL. The list shows every machine's files, as the folder holds them,
 * so some are another machine's.
 */
sealed interface FileTap {
    /** The model takes it: it goes into [slot], the highlighted drive if that takes it, else the one that does. */
    data class Insert(val slot: MediaSlot) : FileTap

    /** The model can't take it: [message] says so, and whose file it is. Nothing goes in a drive. */
    data class NotForThisModel(val message: String) : FileTap

    companion object {
        const val NOT_FOR_THIS_MODEL = "NOT FOR THIS MODEL"

        /**
         * A tap on [fileName], with [highlighted] the highlighted drive of
         * [model]; [makersTaking] names the makers whose machines take a
         * file, as SYS → MODEL heads them ([AppMachines.makersTaking]).
         */
        fun of(fileName: String, model: MachineModel, highlighted: MediaSlot, makersTaking: (String) -> List<String>): FileTap =
            model.slots.slotFor(fileName, highlighted)?.let(::Insert)
                ?: NotForThisModel(notForThisModel(model, makersTaking(fileName)))

        private fun notForThisModel(model: MachineModel, makers: List<String>): String {
            val cant = "The ${model.fullName} can't use this file."
            val whose = when (makers.size) {
                0 -> return cant
                1 -> makers.single()
                else -> makers.dropLast(1).joinToString(", ") + " or " + makers.last()
            }
            return "$cant It's for $whose machines: choose one in SYS → MODEL."
        }
    }
}
