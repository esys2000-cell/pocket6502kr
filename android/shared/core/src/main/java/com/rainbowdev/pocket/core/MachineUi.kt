package com.rainbowdev.pocket.core

/** The machine as the screen shows it: which one, whether it runs, and SYS's settings for it. */
data class MachineUi(
    val emuRunning: Boolean = false,
    val nativeReady: Boolean = false,
    /** The current model's speed: percent of its stock speed ([MachineSpeeds]). */
    val speedPercent: Int = MachineSpeeds.STOCK_PERCENT,
    /** The current model's speed menu choices its engine can run (see MachineSettings.speedPresets). */
    val speedPresets: List<Int> = emptyList(),
    /** SYS → FAST LOADING, for the models that load fast ([MachineModel.loadsFast]). */
    val fastLoading: Boolean = false,
    val audioMuted: Boolean = false,
    val speakerVolumePercent: Int = PocketConstants.DEFAULT_VOLUME_PERCENT,
    /** The model's sound card ([MachineModel.soundCard]): its volume, and whether a switched one is in. */
    val soundCard: SoundCardUi = SoundCardUi(),
    val model: MachineModel,
    /** Each group's model in use or last used: a game starts on its group's. */
    val lastModels: LastModels,
    /** VIEW → VIDEO's pick for the model, the one its modes keep ([MachineModel.videoModes]); null on a model with none. */
    val videoMode: VideoModeChoice?,
    /** VIEW → BORDER, on a model with one ([MachineModel.hasBorder]). */
    val showBorder: Boolean = true,
    /** SYS → CONTROL PORTS' pick for the model's ports ([MachineModel.controlPorts]); null before one was. */
    val pickedControlPorts: ControlPorts? = null
) {
    init {
        val modes = model.videoModes
        require(if (modes == null) videoMode == null else videoMode in modes.choices) {
            "VIEW → VIDEO shows one of ${model.label}'s modes, or none on a model without"
        }
    }

    val keyboard: KeyboardLayout
        get() = model.keyboard

    /** What's in the model's control ports: the pick if it's for these ports, else what they start with; null on a model without. */
    val controlPorts: ControlPorts?
        get() = model.controlPorts?.let { hardware -> pickedControlPorts?.takeIf { it.hardware === hardware } ?: hardware.default }

    /** The port the stick drives, from 0; null when it's unplugged. A model without control ports has it in its one port. */
    val stickPort: Int?
        get() = controlPorts.let { ports -> if (ports == null) 0 else ports.portOf(PortInput.Stick(0)) }

    /** The app's inputs nothing in the model's control ports takes now ([ControlPorts.unplugged]); none on a model without. */
    val unpluggedInputs: Set<PortInput>
        get() = controlPorts?.unplugged.orEmpty()

    /** The model's mouse is in now, so the picture is its touchpad ([MachineModel.mouse]). */
    val mouseIn: Boolean
        get() = when (model.mouse) {
            null -> false
            MouseHardware.BuiltIn -> true
            MouseHardware.InControlPort -> controlPorts?.portOf(PortInput.Mouse) != null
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
