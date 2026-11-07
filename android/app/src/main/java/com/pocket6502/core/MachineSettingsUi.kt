package com.pocket6502.core

/**
 * SYS → MODEL, SPEED, AUDIO and VIDEO: what each shows
 * ([EmulatorUiState]), applied to the machine ([MachineSettings]) and kept
 * ([MachineSettingsStore]). Nothing here restarts the machine: a model
 * switch or a Mockingboard change says when the IIgs must restart, and the
 * caller restarts it ([MachineBoot.restart]).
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
    fun useModel(model: AppleModel) {
        store.appleModelId = model.nativeId
        store.setLastModel(model)
        settings.rejectedSpeedPresets(model).takeIf { it.isNotEmpty() }?.let { rejected ->
            log.warn(
                "${model.label} speed presets $rejected are outside its engine's " +
                    "${machine.speedLimits(model)}; left out of the menu"
            )
        }
        ui.update { it.copy(
            appleModel = model,
            appleIIModel = if (model.isAppleII) model else it.appleIIModel,
            speedPresets = settings.speedPresets(model),
            speedPercent = settings.speedPercent(model)
        ) }
    }

    fun selectVideoMode(modeIndex: Int) {
        if (modeIndex == ui.current.videoMode.nativeIndex) return
        ui.update { it.copy(videoMode = VideoMode.fromIndexOrDefault(modeIndex)) }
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
        show(settings.speed(ui.current.appleModel, percent)) { it.copy(speedPercent = percent) }
    }

    fun setAudioMuted(muted: Boolean) {
        ui.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun setShowBorder(show: Boolean) {
        // TEMPORARY (BORDER's first tap on the IIgs): whether the tap arrives.
        log.info("setShowBorder($show), showing ${ui.current.showBorder}")
        if (show == ui.current.showBorder) return
        ui.update { it.copy(showBorder = show) }
        settings.showBorder(show)
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == ui.current.speakerVolumePercent) return
        show(settings.speakerVolume(percent)) { it.copy(speakerVolumePercent = percent) }
    }

    fun selectMockingboardVolume(percent: Int) {
        if (percent == ui.current.mockingboardVolumePercent) return
        show(settings.mockingboardVolume(percent)) { it.copy(mockingboardVolumePercent = percent) }
    }

    /**
     * Reads whether the IIgs's Mockingboard is on (slot 4 in its battery
     * RAM): after a start, and when SYS → AUDIO opens, since the IIgs's own
     * Control Panel can change it too.
     */
    suspend fun readMockingboard() {
        if (ui.current.appleModel.mockingboard != AppleModel.Mockingboard.CONTROL_PANEL) return
        val on = machine.onControl { capabilities.soundCardSwitch?.isOn() }
        ui.update { it.copy(mockingboardOn = on) }
    }

    /**
     * SYS → AUDIO → MOCKINGBOARD on the IIgs: sets slot 4 to Your Card (the
     * Mockingboard) or back to the mouse port. True when the running IIgs
     * must now restart, as the ROM reads slot 4 at power-on (the user is
     * told); with nothing running it takes effect at the next start.
     * Inside [MachineController.exclusive].
     */
    suspend fun setMockingboard(on: Boolean): Boolean {
        if (ui.current.appleModel.mockingboard != AppleModel.Mockingboard.CONTROL_PANEL) return false
        if (ui.current.mockingboardOn == on) return false
        val result = machine.onControl { capabilities.soundCardSwitch?.set(on) }
        if (result == null || result < 0) {
            ui.report("Start the IIgs once, then switch the Mockingboard.")
            return false
        }
        ui.update { it.copy(mockingboardOn = on) }
        if (!machine.alive) return false
        ui.notice(if (on) "Mockingboard on: restarting the IIgs" else "Mockingboard off: restarting the IIgs")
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
