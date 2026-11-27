package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.library.QuickSwapDisk

/**
 * What the toolbar's buttons and menus do, one group per menu, so the
 * toolbar takes one parameter instead of forty. The toolbar closes its own
 * menu before calling these.
 */
class ToolbarActions(
    val system: SystemActions,
    val saves: SavesActions,
    val input: InputActions,
    val view: ViewActions,
    val drives: DriveActions,
    /** DISK: the disk browser. */
    val onDiskLibrary: () -> Unit,
    val help: HelpActions,
    /** A menu opened or (all) closed: the game pauses meanwhile. */
    val onMenuOpen: () -> Unit,
    val onMenuClose: () -> Unit
)

/** HELP: ABOUT (which links to the online help), hints on/off and showing them again. */
class HelpActions(
    val onAbout: () -> Unit,
    val onSetHintsEnabled: (Boolean) -> Unit,
    val onResetHints: () -> Unit
)

/** SYS: RESET, POWER OFF, speed, sound, control ports, model, ROMs. */
class SystemActions(
    val onReset: () -> Unit,
    /** Switches the Apple II off (the game kept as the session), back to the start screen. */
    val onPowerOff: () -> Unit,
    val onSelectSpeed: (Int) -> Unit,
    /** SYS → FAST LOADING on or off (a model that loads fast). */
    val onSetFastLoading: (Boolean) -> Unit,
    val onSetAudioMuted: (Boolean) -> Unit,
    val onSelectSpeakerVolume: (Int) -> Unit,
    val onSelectSoundCardVolume: (Int) -> Unit,
    /** SYS → CONTROL PORTS: [occupant] goes in [port] (a model with control ports). */
    val onPlug: (port: Int, occupant: PortOccupant) -> Unit,
    /** A switched sound card in or out (the IIgs's Mockingboard; the machine restarts). */
    val onSwitchSoundCard: (Boolean) -> Unit,
    /** SYS → AUDIO opened: the machine may have switched its sound card itself (the IIgs's Control Panel). */
    val onShowAudio: () -> Unit,
    val onSelectModel: (MachineModel) -> Unit,
    val onShowRoms: () -> Unit
)

/** SAVES: save and load states, set the card picture, what the last session does on start. */
class SavesActions(
    val onSave: () -> Unit,
    val onLoad: () -> Unit,
    val onSetPicture: () -> Unit,
    val onSetSessionOnStart: (com.rainbowdev.pocket.saves.SessionOnStart) -> Unit
)

/**
 * INPUT: how to play (SPLIT, FULL, CONTROLLER, TOUCHSCREEN, WORDS), profiles,
 * haptics, paste. [onToggleFull] is the keyboard button by the drives: pulls
 * FULL down from SPLIT / CONTROLLER / TOUCHSCREEN and goes back, or in a FULL
 * chosen in INPUT hides/shows its keys.
 */
class InputActions(
    val onSplit: () -> Unit,
    val onFull: () -> Unit,
    val onToggleFull: () -> Unit,
    /** INPUT → CONTROLLER: the active profile's controller buttons, no touch controls. */
    val onController: () -> Unit,
    /** INPUT → TOUCHSCREEN: the active profile's touch controls (a controller works too). */
    val onTouchscreen: () -> Unit,
    /** INPUT → WORDS: a key per letter and the game's words. */
    val onWords: () -> Unit,
    val onProfiles: () -> Unit,
    val onPaste: () -> Unit,
    val onSetHapticsEnabled: (Boolean) -> Unit,
    val onSetHapticStrength: (Int) -> Unit,
    val onSetHapticLength: (Int) -> Unit,
    val onTestHaptic: () -> Unit
)

/** VIEW: game area size, the magnifier, video mode, the IIgs's border, shader. */
class ViewActions(
    val onViewportToggle: () -> Unit,
    val onViewportMax: () -> Unit,
    /** MAGNIFIER's page: a zoom, or null for OFF. */
    val onPickMagnifier: (LensZoom?) -> Unit,
    val onSelectVideoMode: (Int) -> Unit,
    val onSetShowBorder: (Boolean) -> Unit,
    val onSelectVideoShader: (String) -> Unit,
    val onShaderSettingChange: (key: String, percent: Int) -> Unit,
    val onResetShaderSettings: (shaderId: String) -> Unit
)

/** The D1 / D2 / HD lights: tap for the quick swap menu. */
class DriveActions(
    val onDriveTap: (drive: SlotId) -> Unit,
    val onQuickSwapPick: (QuickSwapDisk) -> Unit,
    val onQuickSwapBrowse: (drive: SlotId) -> Unit,
    val onQuickSwapDismiss: () -> Unit,
    val onWriteProtect: (drive: SlotId, on: Boolean) -> Unit,
    /** A key of the tape deck in its light's menu. */
    val onTapeKey: (TapeKey) -> Unit
)
