package com.rainbowdev.pocket.core.settings

import android.content.Context
import com.rainbowdev.pocket.core.ControlPortHardware
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineSettingsStore
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.core.PocketConstants
import com.rainbowdev.pocket.core.VideoModeChoice
import com.rainbowdev.pocket.core.VideoModes

/**
 * [MachineSettingsStore] in the app's settings, under the [family]'s names
 * for a setting only some families have ([FamilySettings]):
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Model | input_system | machine_model (Pocket6502's `apple_model` before its settings step 6) | none: the catalog's default ([ModelCatalog.default]) |
 * | Each family's last model (what its games start on) | input_system | [ModelFamily.settingKey] (`c64_model`; Pocket6502's Apple II's was `apple_ii_model` before its settings step 7) | [com.rainbowdev.pocket.core.LastModels.of] |
 * | Video mode, for each set of modes | input_system | [VideoModes.settingKey] (`video_mode`, `video_mode_c64`) | [VideoModes.default] |
 * | Border | input_system | show_border | on |
 * | What's in each control port | input_system | `<ports' id>_control_port_<n>` (`c64_control_port_1`), [ControlPorts.stored]'s names | none: what the ports start with ([ControlPortHardware.default]) |
 * | Fast loading | emulator_settings | fast_loading | off |
 * | Speed, for each family of speeds | emulator_settings | [MachineSpeeds.settingKey] (`speed_percent`, `speed_percent_iigs`) | [MachineSpeeds.STOCK_PERCENT] |
 * | Mute | emulator_settings | audio_muted | off |
 * | Speaker volume | emulator_settings | speaker_volume_percent | [PocketConstants.DEFAULT_VOLUME_PERCENT] |
 * | Sound card volume | emulator_settings | [FamilySettings.soundCardVolumeKey] (`mockingboard_volume_percent`) | [PocketConstants.DEFAULT_VOLUME_PERCENT] |
 */
class AppMachineSettingsStore(context: Context, private val family: FamilySettings) : MachineSettingsStore {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)
    private val emulator = SettingsFiles.open(context, SettingsFiles.EMULATOR)

    override val modelId: Int?
        get() = input.getInt(MODEL, NONE_CHOSEN).takeIf { it >= 0 }

    override fun setModel(model: MachineModel) = input.save { putInt(MODEL, model.storedId) }

    /** Under the family's own key ([ModelFamily.settingKey]). */
    override fun lastModelId(family: ModelFamily): Int? =
        family.settingKey?.let { key -> input.getInt(key, -1).takeIf { it >= 0 } }

    override fun setLastModel(model: MachineModel) {
        val key = model.group.family.settingKey ?: return
        input.save { putInt(key, model.storedId) }
    }

    /** Each set's pick under its own key ([VideoModes.settingKey]); the Apple II's is the old `video_mode`. */
    override fun videoMode(modes: VideoModes): VideoModeChoice =
        modes.keptOrDefault(input.getInt(modes.settingKey, NONE_CHOSEN).takeIf { it >= 0 })

    override fun setVideoMode(modes: VideoModes, mode: VideoModeChoice) =
        input.save { putInt(modes.settingKey, mode.index) }

    override var showBorder: Boolean
        get() = input.getBoolean(SHOW_BORDER, true)
        set(value) = input.save { putBoolean(SHOW_BORDER, value) }

    /** One key per port; null unless every port has one. */
    override fun controlPorts(hardware: ControlPortHardware): List<String>? =
        (1..hardware.count).map { n -> input.getString(controlPortKey(hardware, n), null) ?: return null }

    override fun setControlPorts(ports: ControlPorts) = input.save {
        ports.stored.forEachIndexed { port, name -> putString(controlPortKey(ports.hardware, port + 1), name) }
    }

    private fun controlPortKey(hardware: ControlPortHardware, n: Int) = "${hardware.id}_control_port_$n"

    /** Each machine's pick under its own key ([MachineSpeeds.settingKey]); the II/IIe's is the old `speed_percent`. */
    override fun speedPercent(speeds: MachineSpeeds): Int =
        speeds.validOrStock(emulator.getInt(speeds.settingKey, MachineSpeeds.STOCK_PERCENT))

    override fun setSpeedPercent(speeds: MachineSpeeds, percent: Int) =
        emulator.save { putInt(speeds.settingKey, percent) }

    override var fastLoading: Boolean
        get() = emulator.getBoolean(FAST_LOADING, false)
        set(value) = emulator.save { putBoolean(FAST_LOADING, value) }

    override var audioMuted: Boolean
        get() = emulator.getBoolean(AUDIO_MUTED, false)
        set(value) = emulator.save { putBoolean(AUDIO_MUTED, value) }

    override var speakerVolumePercent: Int
        get() = emulator.getInt(SPEAKER_VOLUME, PocketConstants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(PocketConstants.PERCENT_RANGE)
        set(value) = emulator.save { putInt(SPEAKER_VOLUME, value) }

    override var soundCardVolumePercent: Int
        get() = family.soundCardVolumeKey?.let { emulator.getInt(it, PocketConstants.DEFAULT_VOLUME_PERCENT) }
            ?.coerceIn(PocketConstants.PERCENT_RANGE) ?: PocketConstants.DEFAULT_VOLUME_PERCENT
        set(value) {
            val key = checkNotNull(family.soundCardVolumeKey) { "no model has a sound card to set the volume of" }
            emulator.save { putInt(key, value) }
        }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val MODEL = "machine_model"
        const val SHOW_BORDER = "show_border"
        const val AUDIO_MUTED = "audio_muted"
        const val FAST_LOADING = "fast_loading"
        const val SPEAKER_VOLUME = "speaker_volume_percent"
        const val NONE_CHOSEN = -1
    }
}
