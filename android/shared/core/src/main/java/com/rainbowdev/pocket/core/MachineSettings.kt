package com.rainbowdev.pocket.core

/** Where the machine settings are kept between runs ([com.rainbowdev.pocket.core.settings.AppMachineSettingsStore]; a map in tests). */
interface MachineSettingsStore {
    /** The pick kept for machines with these [speeds]: one of its presets, normal if none was. */
    fun speedPercent(speeds: MachineSpeeds): Int
    fun setSpeedPercent(speeds: MachineSpeeds, percent: Int)
    var audioMuted: Boolean
    var speakerVolumePercent: Int
    /** SYS → AUDIO: the sound card's volume, one for every model's card. */
    var soundCardVolumePercent: Int
    /** VIEW → VIDEO's pick kept for the models with [modes]: [VideoModes.default] if none was. */
    fun videoMode(modes: VideoModes): VideoModeChoice
    fun setVideoMode(modes: VideoModes, mode: VideoModeChoice)
    /** VIEW → BORDER: the border shown (true, the default) or hidden, on a model with one. */
    var showBorder: Boolean
    /** SYS → FAST LOADING, one for every model that loads fast; off by default. */
    var fastLoading: Boolean
    /** SYS → CONTROL PORTS: what's kept in [hardware]'s ports ([ControlPorts.stored]); null before anything was. */
    fun controlPorts(hardware: ControlPortHardware): List<String>?
    fun setControlPorts(ports: ControlPorts)
    /** The machine last chosen ([MachineModel.storedId]); null before one was. */
    val modelId: Int?
    fun setModel(model: MachineModel)
    /** [family]'s model last used ([MachineModel.storedId]); null before one was kept. */
    fun lastModelId(family: ModelFamily): Int?
    /** Keeps [model] as its family's last used (a family of one model keeps nothing). */
    fun setLastModel(model: MachineModel)
}

/** What's kept in [model]'s control ports ([ControlPortHardware.resolve]); null on a model without. */
fun MachineSettingsStore.keptControlPorts(model: MachineModel): ControlPorts? =
    model.controlPorts?.let { it.resolve(controlPorts(it)) }

/**
 * Speed, sound and video mode: applied to the running machine (if any) and
 * kept for the next run. Each returns whether the change took. The machine
 * gets them again at every start (see StartSettings), so a change made while
 * nothing runs is only stored.
 */
class MachineSettings(
    private val machine: MachineController,
    private val store: MachineSettingsStore
) {
    sealed interface Change {
        /** Applied (if running) and stored. */
        data object Saved : Change
        /** The machine refused it; nothing was stored. */
        data class Failed(val message: String) : Change
    }

    /** [model]'s speed presets its engine can run: what the speed menu offers. */
    fun speedPresets(model: MachineModel): List<Int> =
        model.speeds.presets.filter { it in machine.speedLimits(model) }

    /** [model]'s presets left out of [speedPresets]: a mistake in the list, worth a warning. */
    fun rejectedSpeedPresets(model: MachineModel): List<Int> =
        model.speeds.presets - speedPresets(model).toSet()

    /** [model]'s fastest set speed (3.9X on the II/IIe, 8 MHz on the IIgs): pasting runs at this. */
    fun fastestSpeedPercent(model: MachineModel): Int = machine.speedLimits(model).last

    /** [model]'s kept speed (each machine has its own; see [MachineSpeeds]). */
    fun speedPercent(model: MachineModel): Int = store.speedPercent(model.speeds)

    fun speed(model: MachineModel, percent: Int): Change =
        apply("Speed change failed", { setSpeedPercent(percent) }) {
            store.setSpeedPercent(model.speeds, percent)
        }

    fun speakerVolume(percent: Int): Change =
        apply("Speaker volume failed", { setVolume(percent) }) { store.speakerVolumePercent = percent }

    fun soundCardVolume(percent: Int): Change =
        apply("Sound card volume failed", { capabilities.soundCard?.setVolume(percent) }) {
            store.soundCardVolumePercent = percent
        }

    /** [model]'s kept VIEW → VIDEO mode (each set of modes has its own, [VideoModes]); null on a model with none. */
    fun videoMode(model: MachineModel): VideoModeChoice? = model.videoModes?.let(store::videoMode)

    /**
     * VIEW → VIDEO: [mode], one of [modes], is kept even if the running
     * machine refuses it: it's what the user picked, and the next start
     * applies it.
     */
    fun videoMode(modes: VideoModes, mode: VideoModeChoice): Change {
        require(mode in modes.choices) { "${mode.label} isn't one of the modes" }
        store.setVideoMode(modes, mode)
        val result = machine.ifAlive { capabilities.videoModes?.set(mode.index) }
        return if (result != null && result < 0) Change.Failed("Video mode failed (code $result)") else Change.Saved
    }

    fun audioMuted(muted: Boolean) {
        store.audioMuted = muted
        machine.ifAlive { setAudioMuted(muted) }
    }

    /** VIEW → BORDER: kept, even if the running machine refuses it, and its frames change at once. */
    fun showBorder(show: Boolean): Change {
        store.showBorder = show
        val result = machine.ifAlive { capabilities.border?.show(show) }
        return if (result is SettingResult.Failed) Change.Failed("Border change failed (code ${result.code})") else Change.Saved
    }

    /** SYS → FAST LOADING: kept, even if the running machine refuses it, and its loads change at once. */
    fun fastLoading(on: Boolean): Change {
        store.fastLoading = on
        val result = machine.ifAlive { capabilities.fastLoading?.set(on) }
        return if (result is SettingResult.Failed) Change.Failed("Fast loading change failed (code ${result.code})") else Change.Saved
    }

    /**
     * SYS → CONTROL PORTS: [ports] are what's in from now on, kept even if
     * the running machine refuses them, as [videoMode] is.
     */
    fun wire(ports: ControlPorts): Change {
        store.setControlPorts(ports)
        return if (machine.ifAlive { capabilities.controlPortWiring?.wire(ports) } == false) Change.Failed("Control port change failed")
        else Change.Saved
    }

    /** [call] answers null when the running engine hasn't the setting: it's kept for one that has. */
    private inline fun apply(failure: String, noinline call: Engine.() -> Int?, save: () -> Unit): Change {
        val result = machine.ifAlive(call)
        if (result != null && result < 0) return Change.Failed("$failure (code $result)")
        save()
        return Change.Saved
    }
}
