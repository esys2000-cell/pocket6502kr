package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.VideoModeChoice
import com.rainbowdev.pocket.design.LocalAppConfig
import com.rainbowdev.pocket.design.components.CommandMenuItem
import com.rainbowdev.pocket.design.components.CommandMenuNote
import com.rainbowdev.pocket.design.components.CommandMenuSectionHeader
import com.rainbowdev.pocket.design.components.CommandMenuSeparator
import com.rainbowdev.pocket.roms.RomOrigin
import com.rainbowdev.pocket.design.components.CommandMenuSlider
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.DiskActivityChip
import com.rainbowdev.pocket.design.components.QuickSwapDiskItem
import com.rainbowdev.pocket.design.components.TapeDeckRow
import com.rainbowdev.pocket.design.components.ToolbarBadge
import com.rainbowdev.pocket.design.components.ToolbarCommandButton
import com.rainbowdev.pocket.design.components.ToolbarKeyboardButton
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PopupHintHost
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.input.HapticsUi
import com.rainbowdev.pocket.input.InputMode
import com.rainbowdev.pocket.input.TouchHaptics
import com.rainbowdev.pocket.library.QuickSwapMenu
import com.rainbowdev.pocket.saves.SessionOnStart
import kotlin.math.roundToInt

enum class SystemMenuPage { ROOT, SPEED, AUDIO, CONTROL_PORTS, MODEL }
enum class ViewMenuPage { ROOT, VIDEO, SHADER, SHADER_SETTINGS, MAGNIFIER }
enum class InputMenuPage { ROOT, HAPTICS }

@Composable
fun EmulatorToolbar(
    emuState: EmulatorUiState,
    /** The drives with a light on the drive pill. */
    driveLights: List<MediaSlot>,
    /** SYS → MODEL's models, under their makers. */
    makers: List<MakerModels>,
    /** Where the model's ROMs come from: SYS → ROMS. */
    romOrigin: RomOrigin,
    inputMode: InputMode,
    /** FULL with its keys hidden by the keyboard button. */
    fullKeyboardHidden: Boolean = false,
    /** FULL was opened with the keyboard button, which goes back to the input before. */
    fullKeyboardReturns: Boolean = false,
    customProfileLoaded: Boolean,
    customProfile: com.rainbowdev.pocket.controls.CustomInputProfile?,
    gameViewportUnlocked: Boolean,
    toolbarHeight: Dp,
    actions: ToolbarActions,
    modifier: Modifier = Modifier,
    quickSwap: QuickSwapMenu? = null,
    /** HELP → HINTS is on. */
    hintsEnabled: Boolean = false
) {
    var showSystemMenu by remember { mutableStateOf(false) }
    var systemMenuPage by remember { mutableStateOf(SystemMenuPage.ROOT) }
    var showInputMenu by remember { mutableStateOf(false) }
    var inputMenuPage by remember { mutableStateOf(InputMenuPage.ROOT) }
    var showViewMenu by remember { mutableStateOf(false) }
    var showSavesMenu by remember { mutableStateOf(false) }
    var showHelpMenu by remember { mutableStateOf(false) }
    var savesMenuOnStartPage by remember { mutableStateOf(false) }
    var viewMenuPage by remember { mutableStateOf(ViewMenuPage.ROOT) }
    val toolbarScroll = rememberScrollState()
    // The Full keyboard's keys are over the picture, which is then always as
    // big as it can be: no resizing until they're hidden.
    val keysOverPicture = inputMode == InputMode.FULL_KEYBOARD && !fullKeyboardHidden

    val anyMenuOpen = showSystemMenu || showInputMenu || showViewMenu || showSavesMenu || showHelpMenu ||
        quickSwap != null
    var wasMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(anyMenuOpen) {
        if (wasMenuOpen && !anyMenuOpen) actions.onMenuClose()
        wasMenuOpen = anyMenuOpen
    }
    // If the toolbar is removed while a menu is open (e.g. PROFILES → EDIT opens
    // the editor in place of the game area), its menus go with it, so their
    // pause has to go too. Otherwise the game stays frozen afterwards.
    val latestOnMenuClose by rememberUpdatedState(actions.onMenuClose)
    DisposableEffect(Unit) {
        onDispose { latestOnMenuClose() }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(toolbarHeight)
            .background(PocketTheme.colors.PanelRaised)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                // Only while some buttons are cut off: then dragging shows them.
                .hintTarget(HintTarget.TOOLBAR_COMMANDS, enabled = toolbarScroll.maxValue > 0)
                .horizontalScroll(toolbarScroll),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // SYS menu
            Box {
                ToolbarCommandButton(
                    label = "SYS",
                    contentDescription = "System",
                    active = showSystemMenu
                ) {
                    systemMenuPage = SystemMenuPage.ROOT
                    showInputMenu = false
                    showViewMenu = false
                    showSavesMenu = false
                    showHelpMenu = false
                    showSystemMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showSystemMenu,
                    onDismissRequest = {
                        showSystemMenu = false
                        systemMenuPage = SystemMenuPage.ROOT
                    },
                    modifier = Modifier
                        .background(PocketTheme.colors.Panel)
                        .border(1.dp, PocketTheme.colors.Divider)
                ) {
                    SystemMenuContent(
                        page = systemMenuPage,
                        emuState = emuState,
                        makers = makers,
                        romOrigin = romOrigin,
                        onPageChange = { systemMenuPage = it },
                        onReset = { showSystemMenu = false; actions.system.onReset() },
                        onPowerOff = { showSystemMenu = false; actions.system.onPowerOff() },
                        onSelectSpeed = actions.system.onSelectSpeed,
                        onSetFastLoading = actions.system.onSetFastLoading,
                        onSetAudioMuted = actions.system.onSetAudioMuted,
                        onSelectSpeakerVolume = actions.system.onSelectSpeakerVolume,
                        onSelectSoundCardVolume = actions.system.onSelectSoundCardVolume,
                        onPlug = actions.system.onPlug,
                        onSwitchSoundCard = { showSystemMenu = false; actions.system.onSwitchSoundCard(it) },
                        onShowAudio = actions.system.onShowAudio,
                        onSelectModel = { showSystemMenu = false; actions.system.onSelectModel(it) },
                        onShowRoms = { showSystemMenu = false; actions.system.onShowRoms() }
                    )
                }
            }

            // SAVES menu: save and load states, set the card picture
            Box(Modifier.hintTarget(HintTarget.SAVES_BUTTON)) {
                ToolbarCommandButton(
                    label = "SAVES",
                    contentDescription = "Save, load and set picture",
                    active = showSavesMenu
                ) {
                    showSystemMenu = false
                    showInputMenu = false
                    showViewMenu = false
                    savesMenuOnStartPage = false
                    showSavesMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showSavesMenu,
                    onDismissRequest = { showSavesMenu = false; savesMenuOnStartPage = false },
                    modifier = Modifier
                        .background(PocketTheme.colors.Panel)
                        .border(1.dp, PocketTheme.colors.Divider)
                ) {
                    if (savesMenuOnStartPage) {
                        // What the last session (saved on leaving) does when the app starts.
                        CommandMenuItem("<  SAVES") { savesMenuOnStartPage = false }
                        SessionOnStart.entries.forEach { mode ->
                            CommandMenuItem(
                                label = mode.label,
                                value = if (mode == emuState.session.onStart) "ACTIVE" else ""
                            ) {
                                showSavesMenu = false
                                savesMenuOnStartPage = false
                                actions.saves.onSetSessionOnStart(mode)
                            }
                        }
                        return@DropdownMenu
                    }
                    CommandMenuItem("★ SAVE") { showSavesMenu = false; actions.saves.onSave() }
                    CommandMenuItem("▶ LOAD") { showSavesMenu = false; actions.saves.onLoad() }
                    CommandMenuItem(
                        "▣ SET AS PICTURE",
                        enabled = emuState.machine.emuRunning && (emuState.runningGame != null ||
                            emuState.drives.anyDiskIn(emuState.machine.model))
                    ) { showSavesMenu = false; actions.saves.onSetPicture() }
                    CommandMenuItem(
                        label = "AUTOSAVE SESSION",
                        value = emuState.session.onStart.shortLabel,
                        opensPage = true
                    ) { savesMenuOnStartPage = true }
                }
            }

            // LIBRARY button
            ToolbarCommandButton(
                label = "LIBRARY",
                contentDescription = "Game library"
            ) {
                showSystemMenu = false
                showInputMenu = false
                showViewMenu = false
                showSavesMenu = false
                showHelpMenu = false
                actions.onDiskLibrary()
            }

            // INPUT menu
            Box {
                ToolbarCommandButton(
                    label = "INPUT",
                    contentDescription = "Input",
                    active = showInputMenu
                ) {
                    showSystemMenu = false
                    showViewMenu = false
                    showSavesMenu = false
                    showHelpMenu = false
                    inputMenuPage = InputMenuPage.ROOT
                    showInputMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showInputMenu,
                    onDismissRequest = {
                        showInputMenu = false
                        inputMenuPage = InputMenuPage.ROOT
                    },
                    modifier = Modifier
                        .background(PocketTheme.colors.Panel)
                        .border(1.dp, PocketTheme.colors.Divider)
                ) {
                    InputMenuContent(
                        page = inputMenuPage,
                        onPageChange = { inputMenuPage = it },
                        haptics = emuState.haptics,
                        onSetHapticsEnabled = actions.input.onSetHapticsEnabled,
                        onSetHapticStrength = actions.input.onSetHapticStrength,
                        onSetHapticLength = actions.input.onSetHapticLength,
                        onTestHaptic = actions.input.onTestHaptic,
                        inputMode = inputMode,
                        customProfileLoaded = customProfileLoaded,
                        customProfile = customProfile,
                        onSplit = { showInputMenu = false; actions.input.onSplit() },
                        onFull = { showInputMenu = false; actions.input.onFull() },
                        onController = { showInputMenu = false; actions.input.onController() },
                        onTouchscreen = { showInputMenu = false; actions.input.onTouchscreen() },
                        onWords = { showInputMenu = false; actions.input.onWords() },
                        onProfiles = { showInputMenu = false; actions.input.onProfiles() },
                        canPaste = emuState.machine.emuRunning,
                        onPaste = { showInputMenu = false; actions.input.onPaste() }
                    )
                }
            }

            // VIEW menu
            Box(Modifier.hintTarget(HintTarget.VIEW_BUTTON)) {
                ToolbarCommandButton(
                    label = "VIEW",
                    contentDescription = "View",
                    active = showViewMenu || (gameViewportUnlocked && !keysOverPicture)
                ) {
                    viewMenuPage = ViewMenuPage.ROOT
                    showSystemMenu = false
                    showInputMenu = false
                    showSavesMenu = false
                    showHelpMenu = false
                    showViewMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showViewMenu,
                    onDismissRequest = {
                        showViewMenu = false
                        viewMenuPage = ViewMenuPage.ROOT
                    },
                    modifier = Modifier
                        .background(PocketTheme.colors.Panel)
                        .border(1.dp, PocketTheme.colors.Divider)
                ) {
                    ViewMenuContent(
                        page = viewMenuPage,
                        videoMode = emuState.machine.videoMode,
                        videoModes = emuState.machine.model.videoModes?.choices.orEmpty(),
                        hasBorder = emuState.machine.model.hasBorder,
                        showBorder = emuState.machine.showBorder,
                        videoShader = emuState.shader.spec,
                        shaderSettingPercents = emuState.shader.settingPercents,
                        gameViewportUnlocked = gameViewportUnlocked,
                        viewportAdjustable = !keysOverPicture,
                        magnifier = emuState.magnifier.zoom,
                        onPickMagnifier = actions.view.onPickMagnifier,
                        onPageChange = { viewMenuPage = it },
                        onViewportToggle = { showViewMenu = false; actions.view.onViewportToggle() },
                        onViewportMax = { showViewMenu = false; actions.view.onViewportMax() },
                        onSelectVideoMode = { showViewMenu = false; viewMenuPage = ViewMenuPage.ROOT; actions.view.onSelectVideoMode(it) },
                        onSetShowBorder = actions.view.onSetShowBorder,
                        onSelectVideoShader = actions.view.onSelectVideoShader,
                        onShaderSettingChange = actions.view.onShaderSettingChange,
                        onResetShaderSettings = actions.view.onResetShaderSettings
                    )
                }
            }

            // HELP menu: ABOUT, the online help, hints
            Box {
                ToolbarCommandButton(
                    label = "HELP",
                    contentDescription = "Help",
                    active = showHelpMenu
                ) {
                    showSystemMenu = false
                    showInputMenu = false
                    showViewMenu = false
                    showSavesMenu = false
                    showHelpMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showHelpMenu,
                    onDismissRequest = { showHelpMenu = false },
                    modifier = Modifier
                        .background(PocketTheme.colors.Panel)
                        .border(1.dp, PocketTheme.colors.Divider)
                ) {
                    // ABOUT has the link to the online help page.
                    CommandMenuItem("ABOUT") { showHelpMenu = false; actions.help.onAbout() }
                    CommandMenuSeparator()
                    // Stays open, so the ON/OFF change is seen.
                    CommandMenuItem(
                        label = "HINTS",
                        value = if (hintsEnabled) "ON" else "OFF"
                    ) { actions.help.onSetHintsEnabled(!hintsEnabled) }
                    CommandMenuItem("RESET HINTS", enabled = hintsEnabled) {
                        showHelpMenu = false
                        actions.help.onResetHints()
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        // The paste bar already explains the temporary top speed.
        if (emuState.machine.speedPercent != MachineSpeeds.STOCK_PERCENT && emuState.paste == null) {
            val speed = emuState.machine.model.speeds.label(emuState.machine.speedPercent)
            Box(Modifier.fillMaxHeight().hintTarget(HintTarget.SPEED_BADGE)) {
                ToolbarBadge(label = speed, contentDescription = "Speed $speed")
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        // A real mouse captured for the machine: Android's arrow is gone, this says why.
        if (emuState.mouse.captured) {
            ToolbarBadge(label = "MOUSE", contentDescription = "Mouse captured for the game")
            Spacer(modifier = Modifier.width(6.dp))
        }
        // Next to the drives: in SPLIT, CONTROLLER or TOUCHSCREEN it pulls FULL down, and then
        // goes back. In a FULL chosen in INPUT (or at launch) it hides and
        // shows the keys. Lit while the keys are showing.
        val inFull = inputMode == InputMode.FULL_KEYBOARD
        Box(Modifier.hintTarget(HintTarget.KEYBOARD_BUTTON)) {
            ToolbarKeyboardButton(
                contentDescription = when {
                    !inFull -> "Open the full keyboard"
                    fullKeyboardReturns -> "Close the keyboard"
                    fullKeyboardHidden -> "Show the keyboard"
                    else -> "Hide the keyboard"
                },
                active = inFull && !fullKeyboardHidden
            ) {
                showSystemMenu = false
                showInputMenu = false
                showViewMenu = false
                showSavesMenu = false
                showHelpMenu = false
                actions.input.onToggleFull()
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        // Where the drive lights sit on screen: the quick swap menu opens above them.
        var driveLightsTopPx by remember { mutableIntStateOf(0) }
        Box(
            Modifier
                .hintTarget(HintTarget.DRIVE_LIGHTS)
                .onGloballyPositioned { driveLightsTopPx = it.positionInWindow().y.roundToInt() }
        ) {
            DiskActivityChip(
                activity = emuState.drives.diskActivity,
                lights = driveLights,
                onDriveTap = { drive: SlotId ->
                    showSystemMenu = false
                    showInputMenu = false
                    showViewMenu = false
                    showSavesMenu = false
                    showHelpMenu = false
                    actions.drives.onDriveTap(drive)
                }
            )
            DropdownMenu(
                expanded = quickSwap != null,
                onDismissRequest = actions.drives.onQuickSwapDismiss,
                modifier = Modifier
                    .background(PocketTheme.colors.Panel)
                    .border(1.dp, PocketTheme.colors.Divider)
            ) {
                // The menu's own hints (the tape deck's keys) show inside it, as a popup's do.
                PopupHintHost {
                quickSwap?.let { menu ->
                    val drive = driveLights.first { it.id == menu.drive }
                    val writeProtected = emuState.drives.diskActivity.isProtected(menu.drive)
                    // Room for the menu: from the screen's top margin down to
                    // the drive lights it opens above, less its own padding.
                    val menuRoom = with(LocalDensity.current) { driveLightsTopPx.toDp() } -
                        MENU_SCREEN_MARGIN - MENU_VERTICAL_PADDING * 2
                    // Only the disks scroll: a long folder can't push the rows
                    // above and below off the screen.
                    FixedRowsAroundList(
                        maxHeight = menuRoom,
                        top = {
                            Column {
                                // It opens from a drive light.
                                CommandMenuSectionHeader(drive.label)
                                if (drive.takesWriteProtect) {
                                    // Stays open, so the ON/OFF change is seen.
                                    CommandMenuItem(
                                        label = "WRITE PROTECT",
                                        value = if (writeProtected) "ON" else "OFF"
                                    ) {
                                        actions.drives.onWriteProtect(menu.drive, !writeProtected)
                                    }
                                    CommandMenuSeparator()
                                }
                                emuState.tapeDeck?.takeIf { it.slot == menu.drive }?.let { deck ->
                                    TapeDeckRow(deck.now, actions.drives.onTapeKey, Modifier.hintTarget(HintTarget.TAPE_DECK_KEYS))
                                    CommandMenuSeparator()
                                }
                            }
                        },
                        list = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                menu.disks.forEachIndexed { index, disk ->
                                    val inDrive = index == 0
                                    QuickSwapDiskItem(name = disk.name, inDrive = inDrive) {
                                        if (inDrive) actions.drives.onQuickSwapDismiss() else actions.drives.onQuickSwapPick(disk)
                                    }
                                }
                            }
                        },
                        bottom = {
                            Column {
                                CommandMenuSeparator()
                                CommandMenuItem(label = "BROWSE FILES", opensPage = true) {
                                    actions.drives.onQuickSwapBrowse(menu.drive)
                                }
                            }
                        }
                    )
                }
                }
            }
        }
    }
}

/**
 * Material3 1.1.2's dropdown menu keeps 48 dp from the screen edges and pads
 * its items by 8 dp above and below (`MenuVerticalMargin`,
 * `DropdownMenuVerticalPadding` in its Menu.kt; checked in the library).
 */
private val MENU_SCREEN_MARGIN = 48.dp
private val MENU_VERTICAL_PADDING = 8.dp

/**
 * [top], [list] and [bottom] stacked, with [list] given whatever height
 * [maxHeight] leaves once [top] and [bottom] are measured (at least one row),
 * so the fixed rows always fit and only the list scrolls.
 */
@Composable
private fun FixedRowsAroundList(
    maxHeight: Dp,
    top: @Composable () -> Unit,
    list: @Composable () -> Unit,
    bottom: @Composable () -> Unit
) {
    Layout(contents = listOf(top, list, bottom)) { (topParts, listParts, bottomParts), constraints ->
        val free = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val topRow = topParts.single().measure(free)
        val bottomRow = bottomParts.single().measure(free)
        val listRoom = (maxHeight.roundToPx() - topRow.height - bottomRow.height)
            .coerceAtLeast(MIN_LIST_HEIGHT.roundToPx())
        val listRow = listParts.single().measure(free.copy(maxHeight = listRoom))
        val width = maxOf(topRow.width, listRow.width, bottomRow.width)
        layout(width, topRow.height + listRow.height + bottomRow.height) {
            topRow.place(0, 0)
            listRow.place(0, topRow.height)
            bottomRow.place(0, topRow.height + listRow.height)
        }
    }
}

/** One disk row, so the list never disappears on a very short screen. */
private val MIN_LIST_HEIGHT = 48.dp

@Composable
private fun SystemMenuContent(
    page: SystemMenuPage,
    emuState: EmulatorUiState,
    makers: List<MakerModels>,
    romOrigin: RomOrigin,
    onPageChange: (SystemMenuPage) -> Unit,
    onReset: () -> Unit,
    onPowerOff: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSetFastLoading: (Boolean) -> Unit,
    onSetAudioMuted: (Boolean) -> Unit,
    onSelectSpeakerVolume: (Int) -> Unit,
    onSelectSoundCardVolume: (Int) -> Unit,
    onPlug: (port: Int, occupant: PortOccupant) -> Unit,
    onSwitchSoundCard: (Boolean) -> Unit,
    onShowAudio: () -> Unit,
    onSelectModel: (MachineModel) -> Unit,
    onShowRoms: () -> Unit
) {
    when (page) {
        SystemMenuPage.ROOT -> {
            CommandMenuItem("RESET") { onReset() }
            // Greyed out with nothing running: there's nothing to switch off.
            CommandMenuItem("POWER OFF", enabled = emuState.machine.emuRunning) { onPowerOff() }
            CommandMenuItem(
                label = "SPEED",
                value = emuState.machine.model.speeds.label(emuState.machine.speedPercent),
                opensPage = true
            ) { onPageChange(SystemMenuPage.SPEED) }
            if (emuState.machine.model.loadsFast) {
                CommandMenuItem(
                    label = "FAST LOADING",
                    value = if (emuState.machine.fastLoading) "ON" else "OFF"
                ) { onSetFastLoading(!emuState.machine.fastLoading) }
            }
            val card = emuState.machine.soundCardIn
            CommandMenuItem(
                label = "AUDIO",
                value = when {
                    emuState.machine.audioMuted -> "MUTED"
                    card != null ->
                        "S ${emuState.machine.speakerVolumePercent}%  ${card.shortName} ${emuState.machine.soundCard.volumePercent}%"
                    else -> "${emuState.machine.speakerVolumePercent}%"
                },
                opensPage = true
            ) { onPageChange(SystemMenuPage.AUDIO) }
            emuState.machine.controlPorts?.let { ports ->
                CommandMenuItem(
                    label = ports.hardware.title,
                    value = ports.occupants.joinToString(" · ", transform = ports.hardware::shortLabel),
                    opensPage = true
                ) { onPageChange(SystemMenuPage.CONTROL_PORTS) }
            }
            CommandMenuItem(
                label = "MODEL",
                value = emuState.machine.model.label,
                opensPage = true
            ) { onPageChange(SystemMenuPage.MODEL) }
            if (!LocalAppConfig.current.bundledRoms) {
                CommandMenuItem(
                    label = "ROMS",
                    value = when (romOrigin) {
                        RomOrigin.USER_SUPPLIED -> "USER SUPPLIED"
                        RomOrigin.BUILT_IN -> "BUILT IN"
                    },
                    opensPage = true
                ) { onShowRoms() }
            }
        }
        SystemMenuPage.SPEED -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            emuState.machine.speedPresets.forEach { percent ->
                CommandMenuItem(
                    label = emuState.machine.model.speeds.label(percent),
                    value = if (percent == emuState.machine.speedPercent) "ACTIVE" else ""
                ) { onSelectSpeed(percent) }
            }
        }
        SystemMenuPage.AUDIO -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            CommandMenuItem(
                label = "MUTE",
                value = if (emuState.machine.audioMuted) "ON" else "OFF"
            ) { onSetAudioMuted(!emuState.machine.audioMuted) }
            CommandMenuSlider(
                label = "SPEAKER",
                value = emuState.machine.speakerVolumePercent,
                onValueChange = onSelectSpeakerVolume
            )
            val model = emuState.machine.model
            val card = model.soundCard
            val switch = card?.switch
            if (switch != null) {
                LaunchedEffect(Unit) { onShowAudio() }
                // Known once the model has run; switching restarts it.
                val on = emuState.machine.soundCard.on
                // Switching it on asks first, with the card's warning.
                var confirmOn by remember { mutableStateOf(false) }
                CommandMenuItem(
                    label = card.name.uppercase(),
                    value = when (on) {
                        true -> "ON"
                        false -> "OFF"
                        null -> "START THE ${model.label} FIRST"
                    },
                    enabled = on != null
                ) { if (on == true) onSwitchSoundCard(false) else confirmOn = true }
                if (confirmOn) {
                    ConfirmDialog(
                        title = "${card.name.uppercase()} ON?",
                        message = switch.warning,
                        confirmLabel = "SWITCH ON",
                        onConfirm = { confirmOn = false; onSwitchSoundCard(true) },
                        onDismiss = { confirmOn = false }
                    )
                }
            }
            emuState.machine.soundCardIn?.let { inCard ->
                CommandMenuSlider(
                    // Under a switched card's ON / OFF row, which has its name.
                    label = if (inCard.switched) "${inCard.shortName} VOLUME" else inCard.name.uppercase(),
                    value = emuState.machine.soundCard.volumePercent,
                    onValueChange = onSelectSoundCardVolume
                )
            }
        }
        SystemMenuPage.CONTROL_PORTS -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            emuState.machine.controlPorts?.let { ControlPortsPage(it, onPlug) }
        }
        SystemMenuPage.MODEL -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            makers.forEach { maker ->
                CommandMenuSectionHeader(maker.maker)
                maker.models.forEach { model ->
                    CommandMenuItem(
                        label = model.label,
                        value = if (model == emuState.machine.model) "ACTIVE" else ""
                    ) { onSelectModel(model) }
                }
            }
        }
    }
}

@Composable
private fun InputMenuContent(
    page: InputMenuPage,
    onPageChange: (InputMenuPage) -> Unit,
    haptics: HapticsUi,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetHapticStrength: (Int) -> Unit,
    onSetHapticLength: (Int) -> Unit,
    onTestHaptic: () -> Unit,
    inputMode: InputMode,
    customProfileLoaded: Boolean,
    customProfile: com.rainbowdev.pocket.controls.CustomInputProfile?,
    onSplit: () -> Unit,
    onFull: () -> Unit,
    onController: () -> Unit,
    onTouchscreen: () -> Unit,
    onWords: () -> Unit,
    onProfiles: () -> Unit,
    canPaste: Boolean,
    onPaste: () -> Unit
) {
    if (page == InputMenuPage.HAPTICS) {
        HapticsMenuPage(
            haptics = haptics,
            onBack = { onPageChange(InputMenuPage.ROOT) },
            onSetEnabled = onSetHapticsEnabled,
            onSetStrength = onSetHapticStrength,
            onSetLength = onSetHapticLength,
            onTest = onTestHaptic
        )
        return
    }
    // How to play (CONTROLLER_INPUT_DESIGN.md, Part 3): the two keyboards and
    // WORDS; then, set apart, the two ways to play the profile chosen in
    // PROFILES (with a controller or on the screen), with PROFILES itself.
    CommandMenuItem(
        label = "SPLIT",
        value = if (inputMode == InputMode.SPLIT) "ACTIVE" else ""
    ) { onSplit() }
    CommandMenuItem(
        label = "FULL",
        value = if (inputMode == InputMode.FULL_KEYBOARD) "ACTIVE" else ""
    ) { onFull() }
    CommandMenuItem(
        label = "WORDS",
        value = if (inputMode == InputMode.WORDS) "ACTIVE" else ""
    ) { onWords() }
    CommandMenuSeparator()
    CommandMenuItem(
        label = "CONTROLLER",
        value = if (inputMode == InputMode.CONTROLLER) "ACTIVE" else "",
        enabled = customProfileLoaded
    ) { onController() }
    CommandMenuItem(
        label = "TOUCHSCREEN",
        value = if (inputMode == InputMode.TOUCHSCREEN) "ACTIVE" else "",
        enabled = customProfileLoaded
    ) { onTouchscreen() }
    CommandMenuItem(
        label = "PROFILES",
        value = customProfile?.name ?: "NONE",
        opensPage = true,
        enabled = customProfileLoaded
    ) { onProfiles() }
    CommandMenuSeparator()
    CommandMenuItem(
        label = "HAPTICS",
        value = when {
            !haptics.available -> "N/A"
            haptics.enabled -> "ON"
            else -> "OFF"
        },
        opensPage = true
    ) { onPageChange(InputMenuPage.HAPTICS) }
    CommandMenuItem(
        label = "PASTE",
        value = "CLIPBOARD",
        enabled = canPaste
    ) { onPaste() }
}

@Composable
private fun HapticsMenuPage(
    haptics: HapticsUi,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetStrength: (Int) -> Unit,
    onSetLength: (Int) -> Unit,
    onTest: () -> Unit
) {
    CommandMenuItem("<  INPUT") { onBack() }
    if (!haptics.available) {
        CommandMenuNote("THIS DEVICE CAN'T VIBRATE.")
        return
    }
    CommandMenuItem(
        label = "HAPTICS",
        value = if (haptics.enabled) "ON" else "OFF"
    ) { onSetEnabled(!haptics.enabled) }
    CommandMenuSlider(
        label = "STRENGTH",
        value = haptics.strengthPercent,
        onValueChange = onSetStrength,
        enabled = haptics.enabled && haptics.strengthAdjustable,
        onValueChangeFinished = onTest
    )
    if (!haptics.strengthAdjustable) {
        CommandMenuNote("THIS PHONE CAN ONLY CHANGE THE LENGTH.")
    }
    CommandMenuSlider(
        label = "LENGTH",
        value = haptics.lengthMs,
        onValueChange = onSetLength,
        range = TouchHaptics.MIN_LENGTH_MS..TouchHaptics.MAX_LENGTH_MS,
        unit = "ms",
        enabled = haptics.enabled,
        onValueChangeFinished = onTest
    )
    CommandMenuNote("BUZZES ON TOUCH CONTROLS ONLY.")
}

@Composable
private fun ViewMenuContent(
    page: ViewMenuPage,
    /** The model's colour mode now; null on a model with none (the IIgs), and VIDEO is left out. */
    videoMode: VideoModeChoice?,
    /** The model's colour modes, in menu order. */
    videoModes: List<VideoModeChoice>,
    /** The model has a border ([com.rainbowdev.pocket.core.MachineModel.hasBorder]): BORDER is offered. */
    hasBorder: Boolean,
    showBorder: Boolean,
    videoShader: ShaderSpec,
    shaderSettingPercents: Map<String, Int>,
    gameViewportUnlocked: Boolean,
    /** False in Full mode, which always shows the largest picture. */
    viewportAdjustable: Boolean,
    /** MAGNIFIER's zoom; null: OFF. */
    magnifier: LensZoom?,
    onPickMagnifier: (LensZoom?) -> Unit,
    onPageChange: (ViewMenuPage) -> Unit,
    onViewportToggle: () -> Unit,
    onViewportMax: () -> Unit,
    onSelectVideoMode: (Int) -> Unit,
    onSetShowBorder: (Boolean) -> Unit,
    onSelectVideoShader: (String) -> Unit,
    onShaderSettingChange: (key: String, percent: Int) -> Unit,
    onResetShaderSettings: (shaderId: String) -> Unit
) {
    when (page) {
        ViewMenuPage.ROOT -> {
            CommandMenuItem(
                label = "VIEWPORT",
                value = when {
                    !viewportAdjustable -> "FULL"
                    gameViewportUnlocked -> "EDIT"
                    else -> "LOCKED"
                },
                enabled = viewportAdjustable
            ) { onViewportToggle() }
            CommandMenuItem("MAX VIEWPORT", enabled = viewportAdjustable) { onViewportMax() }
            CommandMenuItem(
                label = "MAGNIFIER",
                value = magnifier?.label ?: "OFF",
                opensPage = true
            ) { onPageChange(ViewMenuPage.MAGNIFIER) }
            videoMode?.let { mode ->
                CommandMenuItem(
                    label = "VIDEO",
                    value = mode.label,
                    opensPage = true
                ) { onPageChange(ViewMenuPage.VIDEO) }
            }
            // A toggle: the menu stays open, so the change is seen behind it.
            if (hasBorder) {
                CommandMenuItem(
                    label = "BORDER",
                    value = if (showBorder) "SHOW" else "HIDE"
                ) { onSetShowBorder(!showBorder) }
            }
            CommandMenuItem(
                label = "SHADER",
                value = videoShader.shortLabel,
                opensPage = true
            ) { onPageChange(ViewMenuPage.SHADER) }
        }
        ViewMenuPage.VIDEO -> {
            CommandMenuItem("<  VIEW") { onPageChange(ViewMenuPage.ROOT) }
            videoModes.forEach { mode ->
                CommandMenuItem(
                    label = mode.label,
                    value = if (mode == videoMode) "ACTIVE" else ""
                ) { onSelectVideoMode(mode.index) }
            }
        }
        ViewMenuPage.SHADER -> {
            CommandMenuItem("<  VIEW") { onPageChange(ViewMenuPage.ROOT) }
            // A shader with settings turns on and opens its settings page;
            // one without just turns on, and the menu stays open.
            ShaderCatalog.all.forEach { spec ->
                CommandMenuItem(
                    label = spec.label,
                    value = if (spec == videoShader) "ACTIVE" else "",
                    opensPage = spec.settings.isNotEmpty()
                ) {
                    onSelectVideoShader(spec.id)
                    if (spec.settings.isNotEmpty()) onPageChange(ViewMenuPage.SHADER_SETTINGS)
                }
            }
        }
        ViewMenuPage.MAGNIFIER -> {
            // A pick shows at once, behind the menu, which stays open.
            CommandMenuItem("<  VIEW") { onPageChange(ViewMenuPage.ROOT) }
            CommandMenuItem(label = "OFF", value = if (magnifier == null) "ACTIVE" else "") { onPickMagnifier(null) }
            LensZoom.entries.forEach { zoom ->
                CommandMenuItem(label = zoom.label, value = if (zoom == magnifier) "ACTIVE" else "") { onPickMagnifier(zoom) }
            }
        }
        ViewMenuPage.SHADER_SETTINGS -> {
            // Always the active shader: it was turned on when its page opened.
            CommandMenuItem("<  SHADER") { onPageChange(ViewMenuPage.SHADER) }
            videoShader.settings.forEach { setting ->
                val key = ShaderCatalog.settingKey(videoShader, setting)
                CommandMenuSlider(
                    label = setting.label,
                    value = shaderSettingPercents[key] ?: setting.defaultPercent,
                    onValueChange = { onShaderSettingChange(key, it) }
                )
            }
            if (videoShader.settings.isNotEmpty()) {
                CommandMenuItem("RESET TO DEFAULTS") { onResetShaderSettings(videoShader.id) }
            }
        }
    }
}
