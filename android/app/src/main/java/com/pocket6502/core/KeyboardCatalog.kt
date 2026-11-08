package com.pocket6502.core

import com.pocket6502.input.KeyboardLayout

/**
 * The keyboards of [models], in model order (a keyboard comes with its first
 * model): the PROFILES tabs, and what a stored keyboard id names.
 */
class KeyboardCatalog(private val models: List<MachineModel>) {
    val all: List<KeyboardLayout> = models.map { it.keyboard }.distinctBy { it.id }

    /** The keyboard kept as [id] in profile files and settings, or null if none of these is. */
    fun byId(id: String): KeyboardLayout? = all.firstOrNull { it.id == id }

    /** "Works with IIe Original and IIe Enhanced": the models that have [keyboard]. */
    fun worksWith(keyboard: KeyboardLayout): String {
        val labels = models.filter { it.keyboard.id == keyboard.id }.map { it.label }
        val names = if (labels.size <= 2) {
            labels.joinToString(" and ")
        } else {
            labels.dropLast(1).joinToString(", ") + " and " + labels.last()
        }
        return "Works with $names"
    }
}
