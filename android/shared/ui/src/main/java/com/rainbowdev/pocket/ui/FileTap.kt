package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.core.slotFor

/**
 * What a tap on a file in the list does, with the model chosen in SYS →
 * MODEL. The list shows every file the folder holds, so some are another
 * machine's, and some no machine's at all (a readme, a picture).
 */
sealed interface FileTap {
    /** The model takes it: it goes into [slot], the highlighted drive if that takes it, else the one that does. */
    data class Insert(val slot: MediaSlot) : FileTap

    /** Nothing goes in a drive: [title] and [message] say why. */
    sealed interface Refused : FileTap {
        val title: String
        val message: String
    }

    /** Another machine takes it, not the model: [message] says whose file it is. */
    data class NotForThisModel(override val message: String) : Refused {
        override val title: String get() = NOT_FOR_THIS_MODEL
    }

    /** No machine in the app takes it: the list shows it greyed. */
    data class NotPlayable(override val message: String) : Refused {
        override val title: String get() = NOT_PLAYABLE
    }

    companion object {
        const val NOT_FOR_THIS_MODEL = "NOT FOR THIS MODEL"
        const val NOT_PLAYABLE = "CAN'T PLAY THIS FILE"

        /**
         * A tap on [fileName], with [highlighted] the highlighted drive of
         * [model]; [makersTaking] names the makers whose machines take a
         * file, as SYS → MODEL heads them ([AppMachines.makersTaking]).
         */
        fun of(fileName: String, model: MachineModel, highlighted: MediaSlot, makersTaking: (String) -> List<String>): FileTap {
            model.slots.slotFor(fileName, highlighted)?.let { return Insert(it) }
            val makers = makersTaking(fileName)
            return if (makers.isEmpty()) notPlayable(fileName) else NotForThisModel(notForThisModel(model, makers))
        }

        /** [fileName], which no machine in the app takes. */
        fun notPlayable(fileName: String): NotPlayable {
            val extension = fileExtension(fileName)
            val what = if (extension.isEmpty()) "this file" else ".$extension files"
            return NotPlayable("No machine in this app plays $what.")
        }

        private fun notForThisModel(model: MachineModel, makers: List<String>): String {
            val cant = "The ${model.fullName} can't use this file."
            val whose = if (makers.size == 1) makers.single() else makers.dropLast(1).joinToString(", ") + " or " + makers.last()
            return "$cant It's for $whose machines: choose one in SYS → MODEL."
        }
    }
}
