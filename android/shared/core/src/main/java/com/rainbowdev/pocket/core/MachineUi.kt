package com.rainbowdev.pocket.core

/** The machine as the screen shows it: which one, whether it runs, and SYS's settings for it. */
data class MachineUi(
    val emuRunning: Boolean = false,
    val nativeReady: Boolean = false,
    /** The current model's speed: percent of its stock speed ([MachineSpeeds]). */
    val speedPercent: Int = MachineSpeeds.STOCK_PERCENT,
    /** The current model's speed menu choices its engine can run (see MachineSettings.speedPresets). */
    val speedPresets: List<Int> = emptyList(),
    val audioMuted: Boolean = false,
    val speakerVolumePercent: Int = PocketConstants.DEFAULT_VOLUME_PERCENT,
    /** The model's sound card ([MachineModel.soundCard]): its volume, and whether a switched one is in. */
    val soundCard: SoundCardUi = SoundCardUi(),
    val model: MachineModel,
    /** Each group's model in use or last used: a game starts on its group's. */
    val lastModels: LastModels,
    /** VIEW → VIDEO's pick, kept for the models that have modes ([MachineModel.videoModes]). */
    val videoMode: VideoModeChoice,
    /** VIEW → BORDER, on a model with one ([MachineModel.hasBorder]). */
    val showBorder: Boolean = true,
    /** SYS → JOYSTICK PORT's pick, kept for the models with a choice ([MachineModel.joystickPorts]); null before one was. */
    val pickedJoystickPort: Int? = null,
    /** The port device picked in SYS, kept for the models that take one ([MouseHardware.InPort]); null for none. */
    val pickedPortDevice: Int? = null
) {
    val keyboard: KeyboardLayout
        get() = model.keyboard

    /** The port the stick drives (0 is PORT 1); null on a model with no choice of ports. */
    val joystickPort: Int?
        get() = model.joystickPorts?.inUse(pickedJoystickPort)

    /** The port device picked, if the model takes it; null for none, or on a model that takes none. */
    val portDevice: PortDeviceChoice?
        get() = (model.mouse as? MouseHardware.InPort)?.of(pickedPortDevice)

    /** The port a device goes in: the one the stick isn't in; null on a model that takes none. */
    val portDevicePort: Int?
        get() {
            if (model.mouse !is MouseHardware.InPort) return null
            val ports = checkNotNull(model.joystickPorts) { "a model that takes port devices has joystick ports" }
            return ports.other(ports.inUse(pickedJoystickPort))
        }

    /** [portDevice] in [portDevicePort]; null with none in. */
    val plugged: PluggedIn?
        get() = portDevice?.let { PluggedIn(it.index, checkNotNull(portDevicePort)) }

    /** What the strips' touchpads and mouse buttons read: the port device's names, else a mouse's. */
    val mouseControlNames: MouseControlNames
        get() = portDevice?.controlNames ?: MouseControlNames.MOUSE

    /** The model's mouse is in now, so the picture is its touchpad ([MachineModel.mouse]). */
    val mouseIn: Boolean
        get() = when (model.mouse) {
            null -> false
            MouseHardware.BuiltIn -> true
            is MouseHardware.InPort -> portDevice != null
        }

    /** The model's sound card if it's in now: always, or a switched one when switched on. */
    val soundCardIn: SoundCard?
        get() = model.soundCard?.takeIf { !it.switched || soundCard.on == true }
}

/**
 * SYS → AUDIO's sound card: [volumePercent] (one setting for every model's
 * card), and whether a switched card is in: null when not known (no model
 * with it has run since the app started).
 */
data class SoundCardUi(
    val volumePercent: Int = PocketConstants.DEFAULT_VOLUME_PERCENT,
    val on: Boolean? = null
)
