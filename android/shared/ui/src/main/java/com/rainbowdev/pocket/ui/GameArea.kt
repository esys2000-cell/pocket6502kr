package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.controls.CustomInputEditor
import com.rainbowdev.pocket.controls.CustomInputProfile
import com.rainbowdev.pocket.controls.CustomProfileDialog
import com.rainbowdev.pocket.controls.CustomProfilesUiState
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.design.components.SlideOverlay
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.input.AppInputStore
import com.rainbowdev.pocket.input.FullKeyboardOverlay
import com.rainbowdev.pocket.input.InputMode
import com.rainbowdev.pocket.input.StripLetters
import com.rainbowdev.pocket.input.TouchMouse
import com.rainbowdev.pocket.input.split.SplitKeys
import com.rainbowdev.pocket.input.usesProfile
import com.rainbowdev.pocket.words.BuiltInWordList
import com.rainbowdev.pocket.words.WordsBar
import com.rainbowdev.pocket.words.WordsInput
import com.rainbowdev.pocket.words.WordsLeftStrip
import com.rainbowdev.pocket.words.WordsPicture
import com.rainbowdev.pocket.words.WordsRightStrip

/** The toolbar's row under the picture. */
private val TOOLBAR_HEIGHT = 36.dp

/** INPUT → WORDS: its bar's row under the picture. */
private val WORDS_BAR_HEIGHT = 36.dp

/**
 * The game area: the side strips, the picture with the toolbar under it,
 * the Full keyboard over them, and the profile editor in place of it all.
 * Every screen opened from the toolbar is drawn after this, so it covers
 * the game area, Full keyboard included.
 */
@Composable
internal fun GameArea(
    emulator: EmulatorViewModel,
    emuState: EmulatorUiState,
    play: PlayInput,
    profiles: CustomProfilesViewModel,
    profileUi: CustomProfilesUiState,
    gameViewport: GameViewportState,
    surfaceState: EmulatorSurfaceState,
    words: WordsInput,
    saveStates: SaveStatesState,
    toolbarActions: ToolbarActions,
    drives: DriveSwap,
    menuOpen: Boolean,
    inputStore: AppInputStore,
    onWordsReturn: () -> Unit,
    /** The WORDS bar's book: a word list on or off. */
    wordLists: List<BuiltInWordList>,
    onToggleWordList: (BuiltInWordList) -> Unit
) {
    val input = play.selection
    val inputMode = input.mode
    val keys = emulator.keyInput
    // SPLIT's layer, shared by both strips.
    val split = remember(emulator.touchKeys) { SplitKeys(emulator.touchKeys) }
    // What the running machine's keys show on their fronts: none while nothing runs.
    val keyFronts = emuState.keyFronts
    val context = LocalContext.current
    val letters = remember(inputStore, context) {
        StripLetters(inputStore.letterLayout) {
            inputStore.letterLayout = it
            context.toast("Letters: ${it.label}")
        }
    }
    val editor = profileUi.editor
    val editing = editor != null
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(PocketTheme.colors.Background)
    ) {
        val toolbarHeight = TOOLBAR_HEIGHT
        // WORDS: its bar gets its own row under the picture, so it hides none of the game.
        val wordsBarHeight = if (inputMode == InputMode.WORDS) WORDS_BAR_HEIGHT else 0.dp
        // The Full keyboard's keys are up, over the picture: the biggest
        // picture, at the bottom, no strips, no resizing. Full with its keys
        // hidden is laid out like CONTROLLER (blank strips, the user's size).
        val keysOverPicture = input.keysShowing
        val picture = emulator.pictureShape(emuState.machine.model, emuState.machine.showBorder)
        SideEffect { surfaceState.setPictureShape(picture) }
        val layout = GameLayout(
            screenWidth = maxWidth.value,
            screenHeight = maxHeight.value,
            toolbarHeight = (toolbarHeight + wordsBarHeight).value,
            viewportScale = gameViewport.gameViewportScale,
            keyboardOverPicture = keysOverPicture,
            aspect = picture.aspect
        )
        val stripWidth = layout.stripWidth
        // The mouse's touch surfaces (the picture, strip touchpads and buttons) move at the scale the frame is drawn at.
        val drawnFrame by surfaceState.drawnFrame.collectAsState()
        val touchMouse = TouchMouse(
            mouse = emulator.machineMouse,
            frameScale = with(LocalDensity.current) { pictureScale(picture, drawnFrame, layout.gameWidth.toPx(), layout.gameHeight.toPx()) },
            buzz = emulator.haptics::keyPressed
        )
        val stripProfile = play.profile?.takeIf { inputMode == InputMode.TOUCHSCREEN }
        // CONTROLLER, FULL with its keys hidden, and TOUCHSCREEN until the machine's profile is
        // loaded: nothing to play on the strips, so they're black.
        val stripsBlank = inputMode == InputMode.CONTROLLER || inputMode == InputMode.FULL_KEYBOARD ||
            (inputMode == InputMode.TOUCHSCREEN && stripProfile == null)

        Box(modifier = Modifier.fillMaxSize()) {
            if (!(inputMode.usesProfile && editing)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left strip (a hint points at it in CONTROLLER)
                    Box(Modifier.hintTarget(HintTarget.LEFT_STRIP)) {
                        if (inputMode == InputMode.WORDS) {
                            WordsLeftStrip(words = words, letters = letters, family = emuState.machine.keyboard, keys = keys, machineLit = emuState.machineLitKeys, width = stripWidth, onHaptic = emulator.haptics::keyPressed)
                        } else {
                            GameSideStrip(left = true, customProfile = stripProfile, split = split, letters = letters, family = emuState.machine.keyboard, fronts = keyFronts, machineLit = emuState.machineLitKeys, keys = keys, touchMouse = touchMouse, touchDial = emulator.touchDial, width = stripWidth, onHaptic = emulator.haptics::keyPressed, blank = stripsBlank)
                        }
                    }

                    // Center viewport + toolbar. Under the Full keyboard's keys they sit
                    // at the bottom so the toolbar is exactly where the keys stop (they're
                    // padded by toolbarHeight); spare height goes above.
                    Box(
                        modifier = Modifier
                            .width(layout.centerWidth)
                            .fillMaxHeight()
                            .background(Color.Black)
                            .padding(vertical = layout.verticalPadding)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(layout.gameWidth)
                                .height(layout.gameHeight + wordsBarHeight + toolbarHeight)
                                .align(if (keysOverPicture) Alignment.BottomCenter else Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GamePicture(
                                emulator = emulator,
                                emuState = emuState,
                                inputMode = inputMode,
                                gameViewport = gameViewport,
                                surfaceState = surfaceState,
                                words = words,
                                saveStates = saveStates,
                                touchMouse = touchMouse,
                                resizable = gameViewport.gameViewportUnlocked && !keysOverPicture,
                                height = layout.gameHeight
                            )

                            // WORDS: the command so far and the words to tap, on its own row.
                            if (inputMode == InputMode.WORDS) {
                                WordsBar(
                                    words = words,
                                    capitals = keys.typesCapitals(emuState.keyboardNow),
                                    onHaptic = emulator.haptics::keyPressed,
                                    wordLists = wordLists,
                                    onToggleList = onToggleWordList,
                                    modifier = Modifier.height(wordsBarHeight)
                                )
                            }

                            // Toolbar: shown in every mode, Full included (the
                            // Full keyboard sits above it, so taps never overlap).
                            EmulatorToolbar(
                                emuState = emuState,
                                driveLights = emuState.machine.model.driveLights,
                                makers = emulator.makers,
                                romOrigin = emulator.romOrigin(emuState.machine.model, emuState.roms.statuses),
                                inputMode = inputMode,
                                fullKeyboardHidden = input.keysHidden,
                                fullKeyboardReturns = input.pulledDown,
                                customProfileLoaded = play.profileLoaded,
                                customProfile = play.profile,
                                gameViewportUnlocked = gameViewport.gameViewportUnlocked,
                                toolbarHeight = toolbarHeight,
                                quickSwap = drives.quickSwap,
                                actions = toolbarActions,
                                hintsEnabled = emulator.hints.enabled
                            )
                        }
                    }

                    // Right strip (a hint points at it in CONTROLLER)
                    Box(Modifier.hintTarget(HintTarget.RIGHT_STRIP)) {
                        if (inputMode == InputMode.WORDS) {
                            WordsRightStrip(words = words, letters = letters, family = emuState.machine.keyboard, keys = keys, machineLit = emuState.machineLitKeys, width = stripWidth,
                                onHaptic = emulator.haptics::keyPressed, onReturn = onWordsReturn)
                        } else {
                            GameSideStrip(left = false, customProfile = stripProfile, split = split, letters = letters, family = emuState.machine.keyboard, fronts = keyFronts, machineLit = emuState.machineLitKeys, keys = keys, touchMouse = touchMouse, touchDial = emulator.touchDial, width = stripWidth, onHaptic = emulator.haptics::keyPressed, blank = stripsBlank)
                        }
                    }
                }
                FullKeyboard(emulator, emuState, inputStore, visible = input.keysShowing, menuOpen = menuOpen, toolbarHeight = toolbarHeight)
            }
            SlideOverlay(visible = inputMode.usesProfile && editing) {
                CustomInputEditor(
                    profile = editor?.draft ?: play.profile ?: CustomInputProfile(),
                    profileFamily = editor?.family ?: emuState.machine.keyboard,
                    errorMessage = (profileUi.dialog as? CustomProfileDialog.Error)?.message.orEmpty(),
                    saving = profileUi.saving,
                    sideWidth = stripWidth,
                    centerWidth = layout.centerWidth,
                    onProfileChange = profiles::updateDraft,
                    onSave = profiles::saveEditor,
                    onCancel = profiles::requestEditorExit,
                    modifier = Modifier.fillMaxSize(),
                    controllers = emulator.controllerInput,
                    startInControllerView = editor?.controllerView == true ||
                        emulator.controllerInput.connected.isNotEmpty()
                )
            }
        }
    }
}

/**
 * The game's picture, with what sits on it: CONTINUE on the start screen,
 * WORDS' tap-a-word and wheel, the paste bar, and FIT / the padlock while
 * the picture is being resized ([resizable], pinch to resize).
 */
@Composable
private fun GamePicture(
    emulator: EmulatorViewModel,
    emuState: EmulatorUiState,
    inputMode: InputMode,
    gameViewport: GameViewportState,
    surfaceState: EmulatorSurfaceState,
    words: WordsInput,
    saveStates: SaveStatesState,
    touchMouse: TouchMouse,
    resizable: Boolean,
    height: Dp
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .border(width = if (resizable) 2.dp else 0.dp, color = PocketTheme.colors.Warning)
            .hintTarget(HintTarget.VIEWPORT)
            .pointerInput(resizable) {
                if (resizable) {
                    detectTransformGestures { _, _, zoom, _ ->
                        gameViewport.gameViewportScale = (gameViewport.gameViewportScale * zoom).coerceIn(VIEWPORT_SCALE_RANGE)
                    }
                }
            }
    ) {
        EmulatorSurfaceView(surfaceState = surfaceState, modifier = Modifier.fillMaxSize())
        // A machine with its mouse in (the IIgs): the picture is its touchpad (not while pinch-resizing).
        if (emuState.machine.emuRunning && emuState.machine.mouseIn && !resizable) {
            PictureTouchpadLayer(touchMouse, emulator.capturedMouse, Modifier.fillMaxSize())
        }
        // AUTOSAVE SESSION: CONTINUE, on the start screen. Nothing
        // waits for it; starting anything hides it.
        emuState.session.offer
            ?.takeIf { !it.atOnce && !emuState.machine.emuRunning && !emuState.roms.showSetup }?.session
            ?.let { session ->
                ContinuePanel(
                    session = session,
                    slots = emulator.slots,
                    models = emulator.models,
                    onContinue = {
                        emulator.saveStates.closeSessionOffer()
                        saveStates.requestLaunch(session)
                    },
                    onHide = emulator.saveStates::closeSessionOffer,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                        .hintTarget(HintTarget.CONTINUE_PANEL)
                )
            }
        // WORDS on the picture: tap a word in the game's text; the word wheel.
        // Only while the picture is free for it (WordsInput.onPicture).
        if (inputMode == InputMode.WORDS && words.onPicture) {
            WordsPicture(
                words = words,
                readScreen = emulator.screen::readText,
                textOnScreen = emuState.machine.model.textOnScreen,
                onHaptic = emulator.haptics::keyPressed
            )
        }
        emuState.paste?.takeIf { it.shown }?.let { paste ->
            PasteProgressBar(
                paste = paste,
                onCancel = emulator::cancelPaste,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        if (resizable) ResizeControls(gameViewport)
    }
}

/** While resizing: FIT (the biggest picture) and the open padlock that ends it. */
@Composable
private fun BoxScope.ResizeControls(gameViewport: GameViewportState) {
    Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ViewportControlButton("FIT") { gameViewport.gameViewportScale = 1f }
        ViewportLockControl(locked = false) { gameViewport.gameViewportUnlocked = false }
    }
}

/**
 * The Full keyboard: part of the game area, over the picture and above the
 * toolbar (which stays usable). Hidden keys slide away; the game stays as
 * it is in FULL. Its keys step aside while a toolbar menu is open.
 */
@Composable
private fun FullKeyboard(
    emulator: EmulatorViewModel,
    emuState: EmulatorUiState,
    inputStore: AppInputStore,
    visible: Boolean,
    menuOpen: Boolean,
    toolbarHeight: Dp
) {
    val keys = emulator.keyInput
    var opacityPercent by rememberSaveable { mutableStateOf(inputStore.fullKeyboardOpacityPercent) }
    SlideOverlay(visible = visible, modifier = Modifier.padding(bottom = toolbarHeight)) {
        FullKeyboardOverlay(
            keyboardFamily = emuState.machine.keyboard,
            fronts = emuState.keyFronts,
            machineLit = emuState.machineLitKeys,
            touch = emulator.touchKeys,
            // Goes up on every cancel: a gesture in progress is dropped.
            cancellationKey = keys.cancellationEpoch,
            opacityPercent = opacityPercent,
            onOpacityChange = { opacityPercent = it },
            onOpacityChangeFinished = { inputStore.fullKeyboardOpacityPercent = opacityPercent },
            menuOpen = menuOpen
        )
    }
}
