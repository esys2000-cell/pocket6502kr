package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.MachineModel

/**
 * A file in the list that the model chosen in SYS → MODEL can't use: the
 * list shows every machine's files, as the folder holds them, and a tap on
 * one of another machine's says why nothing happens, instead of nothing.
 */
object OtherMachineFile {
    const val TITLE = "NOT FOR THIS MODEL"

    /**
     * Why [model] can't use the file, and what would: [makers] are the
     * makers whose machines take it ([AppMachines.makersTaking]).
     */
    fun message(model: MachineModel, makers: List<String>): String {
        val cant = "The ${model.fullName} chosen in SYS → MODEL can't use this file."
        return when (makers.size) {
            0 -> cant
            1 -> "$cant It's for ${makers.single()} machines. To use it, choose one of the ${makers.single()} models in SYS → MODEL."
            else -> "$cant It's for ${makers.dropLast(1).joinToString(", ")} or ${makers.last()} machines. " +
                "To use it, choose one of their models in SYS → MODEL."
        }
    }
}
