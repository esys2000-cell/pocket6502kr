package com.rainbowdev.pocket.core

/**
 * SYS → MODEL, SPEED, AUDIO, JOYSTICK PORT, the port device and VIDEO: what each shows
 * ([MachineUi]), applied to the machine ([MachineSettings]) and kept
 * ([MachineSettingsStore]). Nothing here restarts the machine: a model
 * switch or a sound card switched says when the machine must restart, and
 * the caller restarts it.
 */
class MachineSettingsUi(
    private val shown: ScreenPart<MachineUi>,
    private val ui: UiFeedback,
    private val machine: MachineController,
    private val settings: MachineSettings,
    private val store: MachineSettingsStore,
    private val log: AppLog
) {
    /**
     * [model] is the machine from now on: kept, and SYS → SPEED shows its
     * speeds with the pick it keeps (each machine has its own, [MachineSpeeds]).
     * Every change of model goes through here.
     */
    fun useModel(model: MachineModel) {
        store.setModel(model)
        store.setLastModel(model)
        settings.rejectedSpeedPresets(model).takeIf { it.isNotEmpty() }?.let { rejected ->
            log.warn(
                "${model.label} speed presets $rejected are outside its engine's " +
                    "${machine.speedLimits(model)}; left out of the menu"
            )
        }
        shown.update { it.copy(
            model = model,
            lastModels = it.lastModels.using(model),
            speedPresets = settings.speedPresets(model),
            speedPercent = settings.speedPercent(model)
        ) }
    }

    fun selectVideoMode(modeIndex: Int) {
        if (modeIndex == shown.current.videoMode.index) return
        val mode = shown.current.model.videoModes.firstOrNull { it.index == modeIndex } ?: return
        shown.update { it.copy(videoMode = mode) }
        report(settings.videoMode(modeIndex))
    }

    fun selectSpeed(percent: Int) {
        if (percent == shown.current.speedPercent) return
        show(settings.speed(shown.current.model, percent)) { it.copy(speedPercent = percent) }
    }

    fun setAudioMuted(muted: Boolean) {
        shown.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun setShowBorder(show: Boolean) {
        if (show == shown.current.showBorder) return
        shown.update { it.copy(showBorder = show) }
        settings.showBorder(show)
    }

    /**
     * SYS → JOYSTICK PORT: the stick drives [port] from its next move, on
     * every model with a choice; a port device in moves to the other port.
     */
    fun selectJoystickPort(port: Int) {
        val ports = shown.current.model.joystickPorts ?: return
        if (port !in 0 until ports.count || port == shown.current.joystickPort) return
        shown.update { it.copy(pickedJoystickPort = port) }
        store.setJoystickPort(port)
        shown.current.plugged?.let { report(settings.plug(it)) }
    }

    /** SYS's port device ([MouseHardware.InPort]): [device] goes in the port the stick isn't in (none with null), now and at each start. */
    fun selectPortDevice(device: PortDeviceChoice?) {
        val takes = shown.current.model.mouse as? MouseHardware.InPort ?: return
        if ((device != null && device !in takes.devices) || device == shown.current.portDevice) return
        shown.update { it.copy(pickedPortDevice = device?.index) }
        report(settings.portDevice(device?.index, shown.current.plugged))
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == shown.current.speakerVolumePercent) return
        show(settings.speakerVolume(percent)) { it.copy(speakerVolumePercent = percent) }
    }

    fun selectSoundCardVolume(percent: Int) {
        if (percent == shown.current.soundCard.volumePercent) return
        show(settings.soundCardVolume(percent)) { it.copy(soundCard = it.soundCard.copy(volumePercent = percent)) }
    }

    /**
     * Reads whether a switched sound card is in: after a start, and when
     * SYS → AUDIO opens, since the machine can switch it itself (the IIgs's
     * Control Panel sets slot 4 in its battery RAM).
     */
    suspend fun readSoundCard() {
        if (shown.current.model.soundCard?.switched != true) return
        val on = machine.onControl { capabilities.soundCardSwitch?.isOn() }
        shown.update { it.copy(soundCard = it.soundCard.copy(on = on)) }
    }

    /**
     * SYS → AUDIO: switches the model's sound card in or out (the IIgs's
     * slot 4: Your Card, the Mockingboard, or its mouse port). True when the
     * running machine must now restart, as it takes the card at power-on
     * (the user is told); with nothing running it takes effect at the next
     * start. Inside [MachineController.exclusive].
     */
    suspend fun switchSoundCard(on: Boolean): Boolean {
        val model = shown.current.model
        val card = model.soundCard?.takeIf { it.switched } ?: return false
        if (shown.current.soundCard.on == on) return false
        val result = machine.onControl { capabilities.soundCardSwitch?.set(on) }
        if (result == null || result < 0) {
            ui.report("Start the ${model.label} once, then switch the ${card.name}.")
            return false
        }
        shown.update { it.copy(soundCard = it.soundCard.copy(on = on)) }
        if (!machine.alive) return false
        ui.notice("${card.name} ${if (on) "on" else "off"}: restarting the ${model.label}")
        return true
    }

    /** Says why the machine refused a change already shown and kept. */
    private fun report(change: MachineSettings.Change) {
        if (change is MachineSettings.Change.Failed) ui.report(change.message)
    }

    /** Shows [change]: the new value, or why the machine refused it. */
    private fun show(change: MachineSettings.Change, saved: (MachineUi) -> MachineUi) {
        when (change) {
            is MachineSettings.Change.Failed -> ui.report(change.message)
            MachineSettings.Change.Saved -> shown.update(saved)
        }
    }
}
