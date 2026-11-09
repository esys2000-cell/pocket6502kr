package com.rainbowdev.pocket.core.settings

import android.content.Context
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineSettingsStore
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.Pocket6502Constants

/**
 * [MachineSettingsStore] in the app's settings, under the [family]'s names
 * where every family has its own ([FamilySettings]):
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Model | input_system | [FamilySettings.modelKey] (`apple_model`) | none: the catalog's default ([ModelCatalog.default]) |
 * | Each group's last model (what its games start on) | input_system | [ModelGroup.settingKey] (`apple_ii_model`) | [com.rainbowdev.pocket.core.LastModels.of] |
 * | Video mode | input_system | video_mode | [FamilySettings.defaultVideoMode] |
 * | Border | input_system | show_border | on |
 * | Speed, for each family of speeds | emulator_settings | [MachineSpeeds.settingKey] (`speed_percent`, `speed_percent_iigs`) | [MachineSpeeds.STOCK_PERCENT] |
 * | Mute | emulator_settings | audio_muted | off |
 * | Speaker volume | emulator_settings | speaker_volume_percent | [Pocket6502Constants.DEFAULT_VOLUME_PERCENT] |
 * | Sound card volume | emulator_settings | [FamilySettings.soundCardVolumeKey] (`mockingboard_volume_percent`) | [Pocket6502Constants.DEFAULT_VOLUME_PERCENT] |
 */
class AppMachineSettingsStore(context: Context, private val family: FamilySettings) : MachineSettingsStore {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)
    private val emulator = SettingsFiles.open(context, SettingsFiles.EMULATOR)

    override val modelId: Int?
        get() = input.getInt(family.modelKey, -1).takeIf { it >= 0 }

    override fun setModel(model: MachineModel) = input.save { putInt(family.modelKey, model.storedId) }

    /** Under the group's own key ([ModelGroup.settingKey]); the II / IIe group's is `apple_ii_model`. */
    override fun lastModelId(group: ModelGroup): Int? =
        group.settingKey?.let { key -> input.getInt(key, -1).takeIf { it >= 0 } }

    override fun setLastModel(model: MachineModel) {
        val key = model.group.settingKey ?: return
        input.save { putInt(key, model.storedId) }
    }

    override var videoModeIndex: Int
        get() = input.getInt(VIDEO_MODE, family.defaultVideoMode.index)
        set(value) = input.save { putInt(VIDEO_MODE, value) }

    override var showBorder: Boolean
        get() = input.getBoolean(SHOW_BORDER, true)
        set(value) = input.save { putBoolean(SHOW_BORDER, value) }

    /** Each machine's pick under its own key ([MachineSpeeds.settingKey]); the II/IIe's is the old `speed_percent`. */
    override fun speedPercent(speeds: MachineSpeeds): Int =
        speeds.validOrStock(emulator.getInt(speeds.settingKey, MachineSpeeds.STOCK_PERCENT))

    override fun setSpeedPercent(speeds: MachineSpeeds, percent: Int) =
        emulator.save { putInt(speeds.settingKey, percent) }

    override var audioMuted: Boolean
        get() = emulator.getBoolean(AUDIO_MUTED, false)
        set(value) = emulator.save { putBoolean(AUDIO_MUTED, value) }

    override var speakerVolumePercent: Int
        get() = emulator.getInt(SPEAKER_VOLUME, Pocket6502Constants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = emulator.save { putInt(SPEAKER_VOLUME, value) }

    override var soundCardVolumePercent: Int
        get() = emulator.getInt(family.soundCardVolumeKey, Pocket6502Constants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = emulator.save { putInt(family.soundCardVolumeKey, value) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val VIDEO_MODE = "video_mode"
        const val SHOW_BORDER = "show_border"
        const val AUDIO_MUTED = "audio_muted"
        const val SPEAKER_VOLUME = "speaker_volume_percent"
    }
}
