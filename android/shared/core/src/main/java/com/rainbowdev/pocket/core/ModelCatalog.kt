package com.rainbowdev.pocket.core

/**
 * The models a family runs (or the app's, every family's: [combined]), in
 * menu order (SYS → MODEL, the ROM screen), the one it starts on when
 * nothing chose one, their groups, and what a stored model id names.
 * [familyDefaults] are the models each family's games start on before one
 * was used ([defaultOf]): the most compatible, as the family declares it.
 * [profileFormat] is the format id its keyboards' profile files carry (see
 * [KeyboardCatalog.profileFormat]).
 */
class ModelCatalog(
    val all: List<MachineModel>,
    val default: MachineModel,
    profileFormat: String,
    private val familyDefaults: List<MachineModel> = listOf(default)
) {
    init {
        require(default in all) { "${default.label} isn't one of the models" }
        require(familyDefaults.all { it in all }) { "a family's default isn't one of the models" }
        require(familyDefaults.distinctBy { it.group.family }.size == familyDefaults.size) { "a family has two defaults" }
        require(all.distinctBy { it.storedId }.size == all.size) { "two models share a stored id" }
        all.forEach { model ->
            val booting = model.slots.filter { it.boots }
            require(model.bootOrder.size == booting.size && model.bootOrder.toSet() == booting.toSet()) {
                "${model.label}'s boot order lists each of its booting drives once"
            }
            val portMouse = model.controlPorts?.devices.orEmpty().any { it.input == PortInput.Mouse }
            require((model.mouse == MouseHardware.InControlPort) == portMouse) {
                "${model.label}'s mouse is in a control port exactly when a device for its ports takes the mouse"
            }
        }
        all.groupBy { it.keyboard.id }.values.forEach { models ->
            val keyboard = models.first().keyboard
            val taken = models.flatMap { it.deviceInputs }.toSet()
            require(keyboard.deviceControls?.inputs.orEmpty() == taken) {
                "${keyboard.title}'s profiles may place controls for exactly the inputs its models' devices take: $taken"
            }
        }
    }

    /** Their keyboards (see [KeyboardCatalog]). */
    val keyboards = KeyboardCatalog(all, profileFormat)

    /** Their groups, in menu order. */
    val groups: List<ModelGroup> = all.map { it.group }.distinct()

    /** Their groups' families, in menu order. */
    val families: List<ModelFamily> = groups.map { it.family }.distinct()

    /** The group of a game nothing says otherwise about: [default]'s. */
    val gamesGroup: ModelGroup get() = default.group

    /** The model [group] (one of [groups]) starts on when none was used: its family's default if it's in it, else its first. */
    fun defaultOf(group: ModelGroup): MachineModel =
        defaultOf(group.family).takeIf { it.group == group } ?: all.first { it.group == group }

    /** The model [family] (one of [families]) starts on when none was used: the one it declares, else its first. */
    fun defaultOf(family: ModelFamily): MachineModel =
        familyDefaults.firstOrNull { it.group.family == family } ?: all.first { it.group.family == family }

    /** [group]'s models (one of [groups]), in menu order: what a game of it can choose to start on. */
    fun modelsOf(group: ModelGroup): List<MachineModel> = all.filter { it.group == group }

    /**
     * The model a game catalog names [name] ([MachineModel.catalogName]), of
     * [like]'s family and, among those of that name, of [like]'s variant (SYS
     * → MODEL's TV standard); null when the family has none of that name.
     */
    fun catalogModel(name: String, like: MachineModel): MachineModel? {
        val named = all.filter { it.group.family == like.group.family && it.catalogName == name }
        return named.firstOrNull { it.variant == like.variant } ?: named.firstOrNull()
    }

    /** The model kept as [id] in settings and saves, or null if none is. */
    fun byStoredId(id: Int): MachineModel? = all.firstOrNull { it.storedId == id }

    /** The model kept as [id], or [default] when nothing is kept or none of these is. */
    fun byStoredIdOrDefault(id: Int?): MachineModel = id?.let(::byStoredId) ?: default

    companion object {
        /** Every family's [catalogs] as one, the first's default the app's, each keeping its own default. */
        fun combined(catalogs: List<ModelCatalog>, profileFormat: String): ModelCatalog = ModelCatalog(
            catalogs.flatMap { it.all },
            catalogs.first().default,
            profileFormat,
            familyDefaults = catalogs.map { it.default }
        )
    }
}
