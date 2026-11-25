package com.rainbowdev.pocket.core

/**
 * SYS → MODEL, SPEED, FAST LOADING, AUDIO, CONTROL PORTS and VIDEO: what
 * each shows ([MachineUi]), applied to the machine ([MachineSettings]) and
 * kept ([MachineSettingsStore]). Nothing here restarts the machine: a model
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
     * [model] is the machine from now on: kept, and SYS → SPEED and VIEW →
     * VIDEO show its choices with the picks it keeps (each machine has its
     * own, [MachineSpeeds], [VideoModes]). [use] says whether its group's
     * games on SYS (none chosen on their page) start on it from now on ([LastModels]).
     * Every change of model goes through here.
     */
    fun useModel(model: MachineModel, use: ModelUse) {
        store.setModel(model)
        if (use == ModelUse.GROUPS_FROM_NOW_ON) store.setLastModel(model)
        settings.rejectedSpeedPresets(model).takeIf { it.isNotEmpty() }?.let { rejected ->
            log.warn(
                "${model.label} speed presets $rejected are outside its engine's " +
                    "${machine.speedLimits(model)}; left out of the menu"
            )
        }
        shown.update { it.copy(
            model = model,
            lastModels = if (use == ModelUse.GROUPS_FROM_NOW_ON) it.lastModels.using(model) else it.lastModels,
            speedPresets = settings.speedPresets(model),
            speedPercent = settings.speedPercent(model),
            videoMode = settings.videoMode(model),
            pickedControlPorts = store.keptControlPorts(model)
        ) }
    }

    /** VIEW → VIDEO: the model's mode [modeIndex] from now on, kept for the models that share its modes. */
    fun selectVideoMode(modeIndex: Int) {
        val modes = shown.current.model.videoModes ?: return
        val mode = modes.of(modeIndex) ?: return
        if (mode == shown.current.videoMode) return
        shown.update { it.copy(videoMode = mode) }
        report(settings.videoMode(modes, mode))
    }

    fun selectSpeed(percent: Int) {
        if (percent == shown.current.speedPercent) return
        show(settings.speed(shown.current.model, percent)) { it.copy(speedPercent = percent) }
    }

    fun setFastLoading(on: Boolean) {
        if (on == shown.current.fastLoading) return
        shown.update { it.copy(fastLoading = on) }
        report(settings.fastLoading(on))
    }

    fun setAudioMuted(muted: Boolean) {
        shown.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun setShowBorder(show: Boolean) {
        if (show == shown.current.showBorder) return
        shown.update { it.copy(showBorder = show) }
        report(settings.showBorder(show))
    }

    /**
     * SYS → CONTROL PORTS: [occupant] plugged into [port] as hands would
     * do it ([ControlPorts.with]), now and at each start.
     */
    fun plug(port: Int, occupant: PortOccupant) {
        val now = shown.current.controlPorts ?: return
        if (port !in now.hardware.portNames.indices || occupant !in now.hardware.offers(port) || now.occupants[port] == occupant) return
        val next = now.with(port, occupant)
        shown.update { it.copy(pickedControlPorts = next) }
        report(settings.wire(next))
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

/** What making a model current ([MachineSettingsUi.useModel]) does to the model its group's games start on ([LastModels]). */
enum class ModelUse {
    /** It becomes its family's last used ([LastModels.forFamily]): SYS → MODEL, a game on AUTO, a save. */
    GROUPS_FROM_NOW_ON,
    /** The family's stays: a game started on its own or its catalog's model, or the app coming back to the model it was left on. */
    GROUPS_UNCHANGED
}
