package com.pocket6502.ui.components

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
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.HapticsUi
import com.pocket6502.input.TouchHaptics
import com.pocket6502.core.MachineModel
import com.pocket6502.core.InputMode
import com.pocket6502.core.MediaSlot
import com.pocket6502.core.MachineSpeeds
import com.pocket6502.core.SessionOnStart
import com.pocket6502.core.SlotId
import com.pocket6502.core.VideoModeChoice
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.core.ShaderSpec
import com.pocket6502.disk.QuickSwapMenu
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.BuildConfig
import com.pocket6502.ui.theme.Pocket6502Colors

enum class SystemMenuPage { ROOT, SPEED, AUDIO, MODEL }
enum class ViewMenuPage { ROOT, VIDEO, SHADER, SHADER_SETTINGS }
enum class InputMenuPage { ROOT, HAPTICS }

@Composable
fun EmulatorToolbar(
    emuState: EmulatorUiState,
    /** The drives with a light on the drive pill. */
    driveLights: List<MediaSlot>,
    /** SYS → MODEL's models. */
    models: List<MachineModel>,
    inputMode: InputMode,
    /** FULL with its keys hidden by the keyboard button. */
    fullKeyboardHidden: Boolean = false,
    /** FULL was opened with the keyboard button, which goes back to the input before. */
    fullKeyboardReturns: Boolean = false,
    customProfileLoaded: Boolean,
    customProfile: com.pocket6502.custominput.CustomInputProfile?,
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
    var showGameMenu by remember { mutableStateOf(false) }
    var showHelpMenu by remember { mutableStateOf(false) }
    var gameMenuOnStartPage by remember { mutableStateOf(false) }
    var viewMenuPage by remember { mutableStateOf(ViewMenuPage.ROOT) }
    val toolbarScroll = rememberScrollState()
    // The Full keyboard's keys are over the picture, which is then always as
    // big as it can be: no resizing until they're hidden.
    val keysOverPicture = inputMode == InputMode.FULL_KEYBOARD && !fullKeyboardHidden

    val anyMenuOpen = showSystemMenu || showInputMenu || showViewMenu || showGameMenu || showHelpMenu ||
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
            .background(Pocket6502Colors.PanelRaised)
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
                    showGameMenu = false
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
                        .background(Pocket6502Colors.Panel)
                        .border(1.dp, Pocket6502Colors.Divider)
                ) {
                    SystemMenuContent(
                        page = systemMenuPage,
                        emuState = emuState,
                        models = models,
                        onPageChange = { systemMenuPage = it },
                        onReset = { showSystemMenu = false; actions.system.onReset() },
                        onPowerOff = { showSystemMenu = false; actions.system.onPowerOff() },
                        onSelectSpeed = actions.system.onSelectSpeed,
                        onSetAudioMuted = actions.system.onSetAudioMuted,
                        onSelectSpeakerVolume = actions.system.onSelectSpeakerVolume,
                        onSelectSoundCardVolume = actions.system.onSelectSoundCardVolume,
                        onSwitchSoundCard = { showSystemMenu = false; actions.system.onSwitchSoundCard(it) },
                        onShowAudio = actions.system.onShowAudio,
                        onSelectModel = { showSystemMenu = false; actions.system.onSelectModel(it) },
                        onShowRoms = { showSystemMenu = false; actions.system.onShowRoms() }
                    )
                }
            }

            // GAME menu: save and load states, set the card picture
            Box(Modifier.hintTarget(HintTarget.GAME_BUTTON)) {
                ToolbarCommandButton(
                    label = "GAME",
                    contentDescription = "Save, load and set picture",
                    active = showGameMenu
                ) {
                    showSystemMenu = false
                    showInputMenu = false
                    showViewMenu = false
                    gameMenuOnStartPage = false
                    showGameMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showGameMenu,
                    onDismissRequest = { showGameMenu = false; gameMenuOnStartPage = false },
                    modifier = Modifier
                        .background(Pocket6502Colors.Panel)
                        .border(1.dp, Pocket6502Colors.Divider)
                ) {
                    if (gameMenuOnStartPage) {
                        // What the last session (saved on leaving) does when the app starts.
                        CommandMenuItem("<  GAME") { gameMenuOnStartPage = false }
                        SessionOnStart.entries.forEach { mode ->
                            CommandMenuItem(
                                label = mode.label,
                                value = if (mode == emuState.sessionOnStart) "ACTIVE" else ""
                            ) {
                                showGameMenu = false
                                gameMenuOnStartPage = false
                                actions.game.onSetSessionOnStart(mode)
                            }
                        }
                        return@DropdownMenu
                    }
                    CommandMenuItem("★ SAVE") { showGameMenu = false; actions.game.onSave() }
                    CommandMenuItem("▶ LOAD") { showGameMenu = false; actions.game.onLoad() }
                    CommandMenuItem(
                        "▣ SET AS PICTURE",
                        enabled = emuState.emuRunning && (emuState.runningGame != null ||
                            emuState.media.isNotEmpty())
                    ) { showGameMenu = false; actions.game.onSetPicture() }
                    CommandMenuItem(
                        label = "AUTOSAVE SESSION",
                        value = emuState.sessionOnStart.shortLabel,
                        opensPage = true
                    ) { gameMenuOnStartPage = true }
                }
            }

            // DISK button
            ToolbarCommandButton(
                label = "DISK",
                contentDescription = "Disk library"
            ) {
                showSystemMenu = false
                showInputMenu = false
                showViewMenu = false
                showGameMenu = false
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
                    showGameMenu = false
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
                        .background(Pocket6502Colors.Panel)
                        .border(1.dp, Pocket6502Colors.Divider)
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
                        canPaste = emuState.emuRunning,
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
                    showGameMenu = false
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
                        .background(Pocket6502Colors.Panel)
                        .border(1.dp, Pocket6502Colors.Divider)
                ) {
                    ViewMenuContent(
                        page = viewMenuPage,
                        videoMode = emuState.videoMode,
                        videoModes = emuState.model.videoModes,
                        hasBorder = emuState.model.hasBorder,
                        showBorder = emuState.showBorder,
                        videoShader = emuState.videoShader,
                        shaderSettingPercents = emuState.shaderSettingPercents,
                        gameViewportUnlocked = gameViewportUnlocked,
                        viewportAdjustable = !keysOverPicture,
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
                    showGameMenu = false
                    showHelpMenu = true
                    actions.onMenuOpen()
                }
                DropdownMenu(
                    expanded = showHelpMenu,
                    onDismissRequest = { showHelpMenu = false },
                    modifier = Modifier
                        .background(Pocket6502Colors.Panel)
                        .border(1.dp, Pocket6502Colors.Divider)
                ) {
                    // ABOUT has the link to the online help page.
                    CommandMenuItem("ABOUT") { showHelpMenu = false; actions.help.onAbout() }
                    CommandMenuSectionHeader("")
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
        if (emuState.speedPercent != MachineSpeeds.STOCK_PERCENT && emuState.paste == null) {
            val speed = emuState.model.speeds.label(emuState.speedPercent)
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
                showGameMenu = false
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
                activity = emuState.diskActivity,
                lights = driveLights,
                onDriveTap = { drive: SlotId ->
                    showSystemMenu = false
                    showInputMenu = false
                    showViewMenu = false
                    showGameMenu = false
                    showHelpMenu = false
                    actions.drives.onDriveTap(drive)
                }
            )
            DropdownMenu(
                expanded = quickSwap != null,
                onDismissRequest = actions.drives.onQuickSwapDismiss,
                modifier = Modifier
                    .background(Pocket6502Colors.Panel)
                    .border(1.dp, Pocket6502Colors.Divider)
            ) {
                quickSwap?.let { menu ->
                    val writeProtected = emuState.diskActivity.isProtected(menu.drive)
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
                                CommandMenuSectionHeader(driveLights.first { it.id == menu.drive }.label)
                                // Stays open, so the ON/OFF change is seen.
                                CommandMenuItem(
                                    label = "WRITE PROTECT",
                                    value = if (writeProtected) "ON" else "OFF"
                                ) {
                                    actions.drives.onWriteProtect(menu.drive, !writeProtected)
                                }
                                CommandMenuSectionHeader("")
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
                                CommandMenuSectionHeader("")
                                CommandMenuItem(label = "OPEN DISK BROWSER", opensPage = true) {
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

// The IIgs's Mockingboard (KEGS's, in slot 4). On a IIgs every interrupt
// goes through the ROM first, and some Apple II games' Mockingboard music
// doesn't expect it (KEGS/doc/README.a2.compatibility.txt). On a real IIgs
// too, so switching it on warns rather than anything being fixed.
internal const val MOCKINGBOARD_IIGS_WARNING =
    "The IIgs restarts with a Mockingboard in slot 4, in place of its mouse port. " +
        "IIgs programs can still use the mouse, but Apple II programs that need one " +
        "through slot 4 won't find it.\n\n" +
        "Some Apple II games don't work with a Mockingboard on a IIgs, for example " +
        "Ultima IV and V. Real IIgs machines have the same problem. If a game crashes " +
        "or hangs, switch the Mockingboard off, or play the game on the IIe instead."

@Composable
private fun SystemMenuContent(
    page: SystemMenuPage,
    emuState: EmulatorUiState,
    models: List<MachineModel>,
    onPageChange: (SystemMenuPage) -> Unit,
    onReset: () -> Unit,
    onPowerOff: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSetAudioMuted: (Boolean) -> Unit,
    onSelectSpeakerVolume: (Int) -> Unit,
    onSelectSoundCardVolume: (Int) -> Unit,
    onSwitchSoundCard: (Boolean) -> Unit,
    onShowAudio: () -> Unit,
    onSelectModel: (Int) -> Unit,
    onShowRoms: () -> Unit
) {
    when (page) {
        SystemMenuPage.ROOT -> {
            CommandMenuItem("RESET") { onReset() }
            // Greyed out with nothing running: there's nothing to switch off.
            CommandMenuItem("POWER OFF", enabled = emuState.emuRunning) { onPowerOff() }
            CommandMenuItem(
                label = "SPEED",
                value = emuState.model.speeds.label(emuState.speedPercent),
                opensPage = true
            ) { onPageChange(SystemMenuPage.SPEED) }
            CommandMenuItem(
                label = "AUDIO",
                value = when {
                    emuState.audioMuted -> "MUTED"
                    emuState.hasSoundCard ->
                        "S ${emuState.speakerVolumePercent}%  MB ${emuState.soundCard.volumePercent}%"
                    else -> "${emuState.speakerVolumePercent}%"
                },
                opensPage = true
            ) { onPageChange(SystemMenuPage.AUDIO) }
            CommandMenuItem(
                label = "MODEL",
                value = emuState.model.label,
                opensPage = true
            ) { onPageChange(SystemMenuPage.MODEL) }
            if (!BuildConfig.BUNDLED_ROMS) {
                CommandMenuItem(
                    label = "ROMS",
                    value = "USER SUPPLIED",
                    opensPage = true
                ) { onShowRoms() }
            }
        }
        SystemMenuPage.SPEED -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            emuState.speedPresets.forEach { percent ->
                CommandMenuItem(
                    label = emuState.model.speeds.label(percent),
                    value = if (percent == emuState.speedPercent) "ACTIVE" else ""
                ) { onSelectSpeed(percent) }
            }
        }
        SystemMenuPage.AUDIO -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            CommandMenuItem(
                label = "MUTE",
                value = if (emuState.audioMuted) "ON" else "OFF"
            ) { onSetAudioMuted(!emuState.audioMuted) }
            CommandMenuSlider(
                label = "SPEAKER",
                value = emuState.speakerVolumePercent,
                onValueChange = onSelectSpeakerVolume
            )
            val switched = emuState.model.soundCard?.switched == true
            if (switched) {
                LaunchedEffect(Unit) { onShowAudio() }
                // Slot 4: the IIgs's mouse port, or Your Card (the Mockingboard).
                // Known once a IIgs has run; switching restarts it.
                val on = emuState.soundCard.on
                // Switching it on asks first: some games fail with it (below).
                var confirmOn by remember { mutableStateOf(false) }
                CommandMenuItem(
                    label = "MOCKINGBOARD",
                    value = when (on) {
                        true -> "ON"
                        false -> "OFF"
                        null -> "START THE IIgs FIRST"
                    },
                    enabled = on != null
                ) { if (on == true) onSwitchSoundCard(false) else confirmOn = true }
                if (confirmOn) {
                    ConfirmDialog(
                        title = "MOCKINGBOARD ON?",
                        message = MOCKINGBOARD_IIGS_WARNING,
                        confirmLabel = "SWITCH ON",
                        onConfirm = { confirmOn = false; onSwitchSoundCard(true) },
                        onDismiss = { confirmOn = false }
                    )
                }
            }
            if (emuState.hasSoundCard) {
                CommandMenuSlider(
                    // Under the IIgs's ON / OFF row, which says MOCKINGBOARD.
                    label = if (switched) "MB VOLUME" else "MOCKINGBOARD",
                    value = emuState.soundCard.volumePercent,
                    onValueChange = onSelectSoundCardVolume
                )
            }
        }
        SystemMenuPage.MODEL -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            models.forEach { model ->
                CommandMenuItem(
                    label = model.label,
                    value = if (model == emuState.model) "ACTIVE" else ""
                ) { onSelectModel(model.storedId) }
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
    customProfile: com.pocket6502.custominput.CustomInputProfile?,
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
    // How to play (CONTROLLER_INPUT_DESIGN.md, Part 3): the two keyboards,
    // then the active profile played with a controller or on the screen.
    CommandMenuItem(
        label = "SPLIT",
        value = if (inputMode == InputMode.SPLIT) "ACTIVE" else ""
    ) { onSplit() }
    CommandMenuItem(
        label = "FULL",
        value = if (inputMode == InputMode.FULL_KEYBOARD) "ACTIVE" else ""
    ) { onFull() }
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
        label = "WORDS",
        value = if (inputMode == InputMode.WORDS) "ACTIVE" else ""
    ) { onWords() }
    CommandMenuItem(
        label = "PROFILES",
        value = customProfile?.name ?: "NONE",
        opensPage = true,
        enabled = customProfileLoaded
    ) { onProfiles() }
    CommandMenuSectionHeader("")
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
        CommandMenuNote("THIS PHONE CAN ONLY CHANGE LENGTH.")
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
    videoMode: VideoModeChoice,
    /** The model's colour modes; none (the IIgs): VIDEO is left out. */
    videoModes: List<VideoModeChoice>,
    /** The model has a border ([com.pocket6502.core.MachineModel.hasBorder]): BORDER is offered. */
    hasBorder: Boolean,
    showBorder: Boolean,
    videoShader: ShaderSpec,
    shaderSettingPercents: Map<String, Int>,
    gameViewportUnlocked: Boolean,
    /** False in Full mode, which always shows the largest picture. */
    viewportAdjustable: Boolean,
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
            if (videoModes.isNotEmpty()) {
                CommandMenuItem(
                    label = "VIDEO",
                    value = videoMode.label,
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
