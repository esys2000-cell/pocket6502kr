package com.rainbowdev.pocket.core

/**
 * The models a family runs, in menu order (SYS → MODEL, the ROM screen), the
 * one it starts on when nothing chose one, their groups, and what a stored
 * model id names. [profileFormat] is the format id its keyboards' profile
 * files carry (see [KeyboardCatalog.profileFormat]). [defaultVideoMode] is
 * VIEW → VIDEO's mode before one is chosen: one of [videoModes], or null
 * when no model has any.
 */
class ModelCatalog(
    val all: List<MachineModel>,
    val default: MachineModel,
    profileFormat: String,
    val defaultVideoMode: VideoModeChoice?
) {
    init {
        require(default in all) { "${default.label} isn't one of the models" }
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

    /** The group of a game nothing says otherwise about: [default]'s. */
    val gamesGroup: ModelGroup get() = default.group

    /** The model [group] (one of [groups]) starts on when none was used: [default] if it's in it, else its first. */
    fun defaultOf(group: ModelGroup): MachineModel =
        default.takeIf { it.group == group } ?: all.first { it.group == group }

    /** Every model's VIEW → VIDEO modes, once each: the ones a kept mode index can name. */
    val videoModes: List<VideoModeChoice> = all.flatMap { it.videoModes }.distinct()

    init {
        require(if (videoModes.isEmpty()) defaultVideoMode == null else defaultVideoMode in videoModes) {
            "the default video mode is one of the models' modes, and there's one only if they have any"
        }
    }

    /** The mode kept as [index] in settings, or null if none of these is. */
    fun videoModeOf(index: Int): VideoModeChoice? = videoModes.firstOrNull { it.index == index }

    /** The model kept as [id] in settings and saves, or null if none is. */
    fun byStoredId(id: Int): MachineModel? = all.firstOrNull { it.storedId == id }

    /** The model kept as [id], or [default] when nothing is kept or none of these is. */
    fun byStoredIdOrDefault(id: Int?): MachineModel = id?.let(::byStoredId) ?: default
}
