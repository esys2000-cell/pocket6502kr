package com.pocket6502.core

/**
 * SYS → MODEL, SPEED, AUDIO and VIDEO: what each shows
 * ([EmulatorUiState]), applied to the machine ([MachineSettings]) and kept
 * ([MachineSettingsStore]). Nothing here restarts the machine: a model
 * switch or a sound card switched says when the machine must restart, and
 * the caller restarts it ([MachineBoot.restart]).
 */
class MachineSettingsUi(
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
        store.modelId = model.storedId
        store.setLastModel(model)
        settings.rejectedSpeedPresets(model).takeIf { it.isNotEmpty() }?.let { rejected ->
            log.warn(
                "${model.label} speed presets $rejected are outside its engine's " +
                    "${machine.speedLimits(model)}; left out of the menu"
            )
        }
        ui.update { it.copy(
            model = model,
            lastModels = it.lastModels.using(model),
            speedPresets = settings.speedPresets(model),
            speedPercent = settings.speedPercent(model)
        ) }
    }

    fun selectVideoMode(modeIndex: Int) {
        if (modeIndex == ui.current.videoMode.index) return
        val mode = ui.current.model.videoModes.firstOrNull { it.index == modeIndex } ?: return
        ui.update { it.copy(videoMode = mode) }
        val change = settings.videoMode(modeIndex)
        if (change is MachineSettings.Change.Failed) ui.report(change.message)
    }

    fun selectVideoShader(id: String) {
        val spec = ShaderCatalog.byIdOrOff(id)
        if (spec == ui.current.videoShader) return
        ui.update { it.copy(videoShader = spec) }
        store.videoShaderId = spec.id
    }

    /** Saved while dragging, so it survives the app closing mid-adjustment. */
    fun setShaderSettingPercent(key: String, percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        if (ui.current.shaderSettingPercents[key] == value) return
        ui.update { it.copy(shaderSettingPercents = it.shaderSettingPercents + (key to value)) }
        store.setShaderSettingPercent(key, value)
    }

    /** Puts every setting of [shaderId] back to its default. */
    fun resetShaderSettings(shaderId: String) {
        val spec = ShaderCatalog.byId(shaderId) ?: return
        for (setting in spec.settings) {
            setShaderSettingPercent(ShaderCatalog.settingKey(spec, setting), setting.defaultPercent)
        }
    }

    fun selectSpeed(percent: Int) {
        if (percent == ui.current.speedPercent) return
        show(settings.speed(ui.current.model, percent)) { it.copy(speedPercent = percent) }
    }

    fun setAudioMuted(muted: Boolean) {
        ui.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun setShowBorder(show: Boolean) {
        if (show == ui.current.showBorder) return
        ui.update { it.copy(showBorder = show) }
        settings.showBorder(show)
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == ui.current.speakerVolumePercent) return
        show(settings.speakerVolume(percent)) { it.copy(speakerVolumePercent = percent) }
    }

    fun selectSoundCardVolume(percent: Int) {
        if (percent == ui.current.soundCard.volumePercent) return
        show(settings.soundCardVolume(percent)) { it.copy(soundCard = it.soundCard.copy(volumePercent = percent)) }
    }

    /**
     * Reads whether a switched sound card is in: after a start, and when
     * SYS → AUDIO opens, since the machine can switch it itself (the IIgs's
     * Control Panel sets slot 4 in its battery RAM).
     */
    suspend fun readSoundCard() {
        if (ui.current.model.soundCard?.switched != true) return
        val on = machine.onControl { capabilities.soundCardSwitch?.isOn() }
        ui.update { it.copy(soundCard = it.soundCard.copy(on = on)) }
    }

    /**
     * SYS → AUDIO: switches the model's sound card in or out (the IIgs's
     * slot 4: Your Card, the Mockingboard, or its mouse port). True when the
     * running machine must now restart, as it takes the card at power-on
     * (the user is told); with nothing running it takes effect at the next
     * start. Inside [MachineController.exclusive].
     */
    suspend fun switchSoundCard(on: Boolean): Boolean {
        val model = ui.current.model
        val card = model.soundCard?.takeIf { it.switched } ?: return false
        if (ui.current.soundCard.on == on) return false
        val result = machine.onControl { capabilities.soundCardSwitch?.set(on) }
        if (result == null || result < 0) {
            ui.report("Start the ${model.label} once, then switch the ${card.name}.")
            return false
        }
        ui.update { it.copy(soundCard = it.soundCard.copy(on = on)) }
        if (!machine.alive) return false
        ui.notice("${card.name} ${if (on) "on" else "off"}: restarting the ${model.label}")
        return true
    }

    /** Shows [change]: the new value, or why the machine refused it. */
    private fun show(change: MachineSettings.Change, saved: (EmulatorUiState) -> EmulatorUiState) {
        when (change) {
            is MachineSettings.Change.Failed -> ui.report(change.message)
            MachineSettings.Change.Saved -> ui.update(saved)
        }
    }
}
