package com.rainbowdev.pocket.core

/** The machine settings kept in memory, as the app's settings keep them. */
class MemoryMachineSettingsStore : MachineSettingsStore {
    val speeds = mutableMapOf<MachineSpeeds, Int>()
    /** As the app's store: a kept speed that isn't one of the [speeds]' presets reads as normal. */
    override fun speedPercent(speeds: MachineSpeeds) = speeds.validOrStock(this.speeds[speeds] ?: MachineSpeeds.STOCK_PERCENT)
    override fun setSpeedPercent(speeds: MachineSpeeds, percent: Int) { this.speeds[speeds] = percent }
    override var audioMuted = false
    override var speakerVolumePercent = 50
    override var soundCardVolumePercent = 50
    /** Each set's pick, by its [VideoModes.settingKey]. */
    val videoModes = mutableMapOf<String, Int>()
    override fun videoMode(modes: VideoModes) = modes.keptOrDefault(videoModes[modes.settingKey])
    override fun setVideoMode(modes: VideoModes, mode: VideoModeChoice) { videoModes[modes.settingKey] = mode.index }
    override var showBorder = true
    override var fastLoading = false
    /** What's kept in each ports' [ControlPortHardware.id]. */
    val controlPorts = mutableMapOf<String, List<String>>()
    override fun controlPorts(hardware: ControlPortHardware) = controlPorts[hardware.id]
    override fun setControlPorts(ports: ControlPorts) { controlPorts[ports.hardware.id] = ports.stored }
    override var modelId: Int? = null
    override fun setModel(model: MachineModel) { modelId = model.storedId }
    /** The models kept as their group's last used, in order. */
    val keptModels = mutableListOf<MachineModel>()
    override fun lastModelId(family: ModelFamily): Int? = keptModels.lastOrNull { it.group.family == family }?.storedId
    override fun setLastModel(model: MachineModel) { keptModels += model }
}
