package com.pocket6502.core

/**
 * The models a family runs, in menu order (SYS → MODEL, the ROM screen), the
 * one it starts on when nothing chose one, and what a stored model id names.
 */
class ModelCatalog(val all: List<MachineModel>, val default: MachineModel) {
    init {
        require(default in all) { "${default.label} isn't one of the models" }
        require(all.distinctBy { it.storedId }.size == all.size) { "two models share a stored id" }
    }

    /** Their keyboards (see [KeyboardCatalog]). */
    val keyboards = KeyboardCatalog(all)

    /** The model kept as [id] in settings and saves, or null if none is. */
    fun byStoredId(id: Int): MachineModel? = all.firstOrNull { it.storedId == id }

    /** The model kept as [id], or [default] when nothing is kept or none of these is. */
    fun byStoredIdOrDefault(id: Int?): MachineModel = id?.let(::byStoredId) ?: default
}
