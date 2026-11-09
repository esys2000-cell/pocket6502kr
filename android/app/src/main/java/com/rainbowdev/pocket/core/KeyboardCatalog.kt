package com.rainbowdev.pocket.core

/**
 * The keyboards of [models], in model order (a keyboard comes with its first
 * model): the PROFILES tabs, and what a stored keyboard id names.
 *
 * [profileFormat] is the "format" id every profile file for these keyboards
 * carries, the family's built-in ones and the player's exports alike: a file
 * with another id is for another family's keyboards. It never changes once
 * files carry it.
 */
class KeyboardCatalog(private val models: List<MachineModel>, val profileFormat: String) {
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
