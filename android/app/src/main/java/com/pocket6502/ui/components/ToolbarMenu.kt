package com.pocket6502.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.HapticsUi
import com.pocket6502.input.TouchHaptics
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.InputMode
import com.pocket6502.core.PreferencesManager
import com.pocket6502.core.VideoMode
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.core.ShaderSpec
import com.pocket6502.disk.QuickSwapDisk
import com.pocket6502.disk.QuickSwapMenu
import com.pocket6502.BuildConfig
import com.pocket6502.ui.theme.Pocket6502Colors

enum class SystemMenuPage { ROOT, SPEED, AUDIO, MODEL }
enum class ViewMenuPage { ROOT, VIDEO, SHADER, SHADER_SETTINGS }
enum class InputMenuPage { ROOT, HAPTICS }

@Composable
fun EmulatorToolbar(
    emuState: EmulatorUiState,
    inputMode: InputMode,
    customProfileLoaded: Boolean,
    customProfile: com.pocket6502.custominput.CustomInputProfile?,
    customEditing: Boolean,
    customSaving: Boolean,
    onReset: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSetAudioMuted: (Boolean) -> Unit,
    onSelectSpeakerVolume: (Int) -> Unit,
    onSelectMockingboardVolume: (Int) -> Unit,
    onSelectModel: (Int) -> Unit,
    onShowRoms: () -> Unit,
    onBookmark: () -> Unit,
    onPlay: () -> Unit,
    onSetPicture: () -> Unit,
    onDiskLibrary: () -> Unit,
    onInputSplit: () -> Unit,
    onInputFull: () -> Unit,
    onInputCustom: () -> Unit,
    onEditCustom: () -> Unit,
    onSaveCustom: () -> Unit,
    onProfiles: () -> Unit,
    onViewportToggle: () -> Unit,
    onViewportMax: () -> Unit,
    onSelectVideoMode: (Int) -> Unit,
    onSelectVideoShader: (String) -> Unit,
    onShaderSettingChange: (key: String, percent: Int) -> Unit,
    onResetShaderSettings: (shaderId: String) -> Unit,
    onAbout: () -> Unit,
    onMenuOpen: () -> Unit,
    onMenuClose: () -> Unit,
    gameViewportUnlocked: Boolean,
    toolbarHeight: Dp,
    modifier: Modifier = Modifier,
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    onSetHapticStrength: (Int) -> Unit = {},
    onSetHapticLength: (Int) -> Unit = {},
    onTestHaptic: () -> Unit = {},
    onPaste: () -> Unit = {},
    quickSwap: QuickSwapMenu? = null,
    onDriveTap: ((drive: Int) -> Unit)? = null,
    onQuickSwapPick: (QuickSwapDisk) -> Unit = {},
    onQuickSwapBrowse: (drive: Int) -> Unit = {},
    onQuickSwapDismiss: () -> Unit = {}
) {
    var showSystemMenu by remember { mutableStateOf(false) }
    var systemMenuPage by remember { mutableStateOf(SystemMenuPage.ROOT) }
    var showInputMenu by remember { mutableStateOf(false) }
    var inputMenuPage by remember { mutableStateOf(InputMenuPage.ROOT) }
    var showViewMenu by remember { mutableStateOf(false) }
    var showGameMenu by remember { mutableStateOf(false) }
    var viewMenuPage by remember { mutableStateOf(ViewMenuPage.ROOT) }
    val toolbarScroll = rememberScrollState()

    val anyMenuOpen = showSystemMenu || showInputMenu || showViewMenu || showGameMenu ||
        quickSwap != null
    var wasMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(anyMenuOpen) {
        if (wasMenuOpen && !anyMenuOpen) onMenuClose()
        wasMenuOpen = anyMenuOpen
    }
    // If the toolbar is removed while a menu is open (e.g. EDIT CUSTOM opens
    // the editor in place of the game area), its menus go with it, so their
    // pause has to go too. Otherwise the game stays frozen afterwards.
    val latestOnMenuClose by rememberUpdatedState(onMenuClose)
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
                    showSystemMenu = true
                    onMenuOpen()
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
                        onPageChange = { systemMenuPage = it },
                        onDismiss = { showSystemMenu = false; systemMenuPage = SystemMenuPage.ROOT },
                        onReset = { showSystemMenu = false; onReset() },
                        onSelectSpeed = onSelectSpeed,
                        onSetAudioMuted = onSetAudioMuted,
                        onSelectSpeakerVolume = onSelectSpeakerVolume,
                        onSelectMockingboardVolume = onSelectMockingboardVolume,
                        onSelectModel = { showSystemMenu = false; onSelectModel(it) },
                        onShowRoms = { showSystemMenu = false; onShowRoms() }
                    )
                }
            }

            // GAME menu: save and load states, set the card picture
            Box {
                ToolbarCommandButton(
                    label = "GAME",
                    contentDescription = "Save, load and set picture",
                    active = showGameMenu
                ) {
                    showSystemMenu = false
                    showInputMenu = false
                    showViewMenu = false
                    showGameMenu = true
                    onMenuOpen()
                }
                DropdownMenu(
                    expanded = showGameMenu,
                    onDismissRequest = { showGameMenu = false },
                    modifier = Modifier
                        .background(Pocket6502Colors.Panel)
                        .border(1.dp, Pocket6502Colors.Divider)
                ) {
                    CommandMenuItem("★ SAVE") { showGameMenu = false; onBookmark() }
                    CommandMenuItem("▶ LOAD") { showGameMenu = false; onPlay() }
                    CommandMenuItem(
                        "▣ SET AS PICTURE",
                        enabled = emuState.emuRunning && (emuState.runningGame != null ||
                            emuState.currentDiskPath != null || emuState.currentHdPath != null)
                    ) { showGameMenu = false; onSetPicture() }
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
                onDiskLibrary()
            }

            // KEYS menu
            Box {
                ToolbarCommandButton(
                    label = "KEYS",
                    contentDescription = "Input",
                    active = showInputMenu
                ) {
                    showSystemMenu = false
                    showViewMenu = false
                    showGameMenu = false
                    inputMenuPage = InputMenuPage.ROOT
                    showInputMenu = true
                    onMenuOpen()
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
                        onSetHapticsEnabled = onSetHapticsEnabled,
                        onSetHapticStrength = onSetHapticStrength,
                        onSetHapticLength = onSetHapticLength,
                        onTestHaptic = onTestHaptic,
                        inputMode = inputMode,
                        customProfileLoaded = customProfileLoaded,
                        customProfile = customProfile,
                        customEditing = customEditing,
                        customSaving = customSaving,
                        onDismiss = { showInputMenu = false },
                        onSplit = { showInputMenu = false; onInputSplit() },
                        onFull = { showInputMenu = false; onInputFull() },
                        onCustom = { showInputMenu = false; onInputCustom() },
                        onEditCustom = { showInputMenu = false; onEditCustom() },
                        onSaveCustom = { showInputMenu = false; onSaveCustom() },
                        onProfiles = { showInputMenu = false; onProfiles() },
                        canPaste = emuState.emuRunning,
                        onPaste = { showInputMenu = false; onPaste() }
                    )
                }
            }

            // VIEW menu
            Box {
                ToolbarCommandButton(
                    label = "VIEW",
                    contentDescription = "View",
                    active = showViewMenu || gameViewportUnlocked
                ) {
                    viewMenuPage = ViewMenuPage.ROOT
                    showSystemMenu = false
                    showInputMenu = false
                    showGameMenu = false
                    showViewMenu = true
                    onMenuOpen()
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
                        videoShader = emuState.videoShader,
                        shaderSettingPercents = emuState.shaderSettingPercents,
                        gameViewportUnlocked = gameViewportUnlocked,
                        onPageChange = { viewMenuPage = it },
                        onDismiss = { showViewMenu = false; viewMenuPage = ViewMenuPage.ROOT },
                        onViewportToggle = { showViewMenu = false; onViewportToggle() },
                        onViewportMax = { showViewMenu = false; onViewportMax() },
                        onSelectVideoMode = { showViewMenu = false; viewMenuPage = ViewMenuPage.ROOT; onSelectVideoMode(it) },
                        onSelectVideoShader = onSelectVideoShader,
                        onShaderSettingChange = onShaderSettingChange,
                        onResetShaderSettings = onResetShaderSettings
                    )
                }
            }

            // ABOUT button
            ToolbarCommandButton(
                label = "ABOUT",
                contentDescription = "About"
            ) {
                showSystemMenu = false
                showInputMenu = false
                showViewMenu = false
                showGameMenu = false
                onAbout()
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        // The paste bar already explains the temporary top speed.
        if (emuState.speedPercent != 100 && emuState.paste == null) {
            SpeedBadge(label = formatSpeed(emuState.speedPercent))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Box {
            DiskActivityChip(
                activity = emuState.diskActivity,
                onDriveTap = onDriveTap?.let { tap ->
                    { drive: Int ->
                        showSystemMenu = false
                        showInputMenu = false
                        showViewMenu = false
                        showGameMenu = false
                        tap(drive)
                    }
                }
            )
            DropdownMenu(
                expanded = quickSwap != null,
                onDismissRequest = onQuickSwapDismiss,
                modifier = Modifier
                    .background(Pocket6502Colors.Panel)
                    .border(1.dp, Pocket6502Colors.Divider)
            ) {
                quickSwap?.let { menu ->
                    CommandMenuSectionHeader("DRIVE ${menu.drive}")
                    menu.disks.forEachIndexed { index, disk ->
                        val inDrive = index == 0
                        QuickSwapDiskItem(name = disk.name, inDrive = inDrive) {
                            if (inDrive) onQuickSwapDismiss() else onQuickSwapPick(disk)
                        }
                    }
                    CommandMenuSectionHeader("")
                    CommandMenuItem(label = "OPEN DISK BROWSER", opensPage = true) {
                        onQuickSwapBrowse(menu.drive)
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemMenuContent(
    page: SystemMenuPage,
    emuState: EmulatorUiState,
    onPageChange: (SystemMenuPage) -> Unit,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSetAudioMuted: (Boolean) -> Unit,
    onSelectSpeakerVolume: (Int) -> Unit,
    onSelectMockingboardVolume: (Int) -> Unit,
    onSelectModel: (Int) -> Unit,
    onShowRoms: () -> Unit
) {
    when (page) {
        SystemMenuPage.ROOT -> {
            CommandMenuItem("RESET") { onReset() }
            CommandMenuItem(
                label = "SPEED",
                value = formatSpeed(emuState.speedPercent),
                opensPage = true
            ) { onPageChange(SystemMenuPage.SPEED) }
            CommandMenuItem(
                label = "AUDIO",
                value = if (emuState.audioMuted) "MUTED"
                else "S ${emuState.speakerVolumePercent}%  MB ${emuState.mockingboardVolumePercent}%",
                opensPage = true
            ) { onPageChange(SystemMenuPage.AUDIO) }
            CommandMenuItem(
                label = "MODEL",
                value = emuState.appleModel.label,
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
            PreferencesManager.SPEED_PRESETS.forEach { percent ->
                CommandMenuItem(
                    label = formatSpeed(percent),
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
            CommandMenuSlider(
                label = "MOCKINGBOARD",
                value = emuState.mockingboardVolumePercent,
                onValueChange = onSelectMockingboardVolume
            )
        }
        SystemMenuPage.MODEL -> {
            CommandMenuItem("<  SYSTEM") { onPageChange(SystemMenuPage.ROOT) }
            EmulatorViewModel.APPLE_MODEL_OPTIONS.forEach { model ->
                CommandMenuItem(
                    label = model.label,
                    value = if (model == emuState.appleModel) "ACTIVE" else ""
                ) { onSelectModel(model.nativeId) }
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
    customEditing: Boolean,
    customSaving: Boolean,
    onDismiss: () -> Unit,
    onSplit: () -> Unit,
    onFull: () -> Unit,
    onCustom: () -> Unit,
    onEditCustom: () -> Unit,
    onSaveCustom: () -> Unit,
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
    CommandMenuItem(
        label = "SPLIT",
        value = if (inputMode == InputMode.VIEWPORT_KEYBOARD) "ACTIVE" else ""
    ) { onSplit() }
    CommandMenuItem(
        label = "FULL",
        value = if (inputMode == InputMode.FULL_KEYBOARD) "ACTIVE" else ""
    ) { onFull() }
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
    CommandMenuSectionHeader("CUSTOM CONTROLS")
    CommandMenuItem(
        label = "CUSTOM",
        value = if (inputMode == InputMode.CUSTOM) "ACTIVE" else "",
        enabled = customProfileLoaded,
        indent = true
    ) { onCustom() }
    CommandMenuItem(
        label = if (customEditing) "SAVE CUSTOM" else "EDIT CUSTOM",
        value = if (customEditing) "EDITING" else "",
        enabled = customProfileLoaded && customProfile != null,
        indent = true
    ) {
        if (customEditing) onSaveCustom() else onEditCustom()
    }
    CommandMenuItem(
        label = "PROFILES",
        value = customProfile?.name ?: "NONE",
        opensPage = true,
        enabled = customProfileLoaded,
        indent = true
    ) { onProfiles() }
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
    CommandMenuItem("<  KEYS") { onBack() }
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
    videoMode: VideoMode,
    videoShader: ShaderSpec,
    shaderSettingPercents: Map<String, Int>,
    gameViewportUnlocked: Boolean,
    onPageChange: (ViewMenuPage) -> Unit,
    onDismiss: () -> Unit,
    onViewportToggle: () -> Unit,
    onViewportMax: () -> Unit,
    onSelectVideoMode: (Int) -> Unit,
    onSelectVideoShader: (String) -> Unit,
    onShaderSettingChange: (key: String, percent: Int) -> Unit,
    onResetShaderSettings: (shaderId: String) -> Unit
) {
    when (page) {
        ViewMenuPage.ROOT -> {
            CommandMenuItem(
                label = "VIEWPORT",
                value = if (gameViewportUnlocked) "EDIT" else "LOCKED"
            ) { onViewportToggle() }
            CommandMenuItem("MAX VIEWPORT") { onViewportMax() }
            CommandMenuItem(
                label = "VIDEO",
                value = videoMode.label,
                opensPage = true
            ) { onPageChange(ViewMenuPage.VIDEO) }
            CommandMenuItem(
                label = "SHADER",
                value = videoShader.shortLabel,
                opensPage = true
            ) { onPageChange(ViewMenuPage.SHADER) }
        }
        ViewMenuPage.VIDEO -> {
            CommandMenuItem("<  VIEW") { onPageChange(ViewMenuPage.ROOT) }
            VideoMode.entries.forEach { mode ->
                CommandMenuItem(
                    label = mode.label,
                    value = if (mode == videoMode) "ACTIVE" else ""
                ) { onSelectVideoMode(mode.nativeIndex) }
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

internal fun formatSpeed(percent: Int): String {
    val value = percent / 100f
    return if (value == value.toLong().toFloat()) "${value.toLong()}X"
    else "${"%.1f".format(value)}X"
}
