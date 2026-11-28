package com.rainbowdev.pocket.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import com.rainbowdev.pocket.design.components.LocalFocusLandings
import com.rainbowdev.pocket.design.components.RunFocusLandings
import com.rainbowdev.pocket.design.components.rememberFocusLandings
import androidx.compose.runtime.Composable
import com.rainbowdev.pocket.design.theme.LocalFocusFramesShown
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rainbowdev.pocket.controls.CustomProfileDestination
import com.rainbowdev.pocket.controls.CustomProfileDialog
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.core.PauseReason
import com.rainbowdev.pocket.design.LocalAppConfig
import com.rainbowdev.pocket.design.hints.HintSignals
import com.rainbowdev.pocket.input.InputMode
import com.rainbowdev.pocket.input.PasteStyle
import com.rainbowdev.pocket.input.PasteText
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.library.LocalOnlineLibraries
import com.rainbowdev.pocket.words.UserWordsStore
import com.rainbowdev.pocket.words.WordListSettings
import com.rainbowdev.pocket.words.WordsInput
import com.rainbowdev.pocket.words.WordsSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The game screen. Each part keeps its own state and rules: [PlayInput]
 * (the input in use and its profile), [DriveSwap] and [ToolbarMenuState]
 * (the toolbar's drives and menus), [SaveStatesState], the disk browser,
 * WORDS ([WordsInput]). Here they're made, joined up, and drawn as the
 * [GameArea] with the [ScreenOverlays] over it; [ScreenCovers] says what
 * covers the game, so whether it pauses and where hints go.
 */
@Composable
fun EmulatorScreen(customProfilesViewModel: CustomProfilesViewModel) {
    val profiles = customProfilesViewModel
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = (context.applicationContext as PocketApplication).settings

    val emulator: EmulatorViewModel = viewModel()
    val emuState by emulator.state.collectAsState()
    val keyboardFamily = emuState.machine.keyboard
    val profileUi by profiles.state.collectAsState()

    val onlineLibraries = LocalOnlineLibraries.current
    LaunchedEffect(Unit) { onlineLibraries.forEach { it.cleanupTemporaryFiles(context) } }

    // The game's picture: the splash until the machine starts, then its frames and shader.
    val surfaceState = rememberEmulatorSurfaceState(emulator.frames, emulator.machines.startFrame)
    val splash = LocalAppConfig.current.splash
    LaunchedEffect(Unit) {
        surfaceState.setSplash(withContext(Dispatchers.Default) { createSplashBitmap(context.resources, splash) })
    }
    LaunchedEffect(emuState.machine.emuRunning) { surfaceState.setRunning(emuState.machine.emuRunning) }
    LaunchedEffect(emuState.machine.nativeReady) { surfaceState.setNativeReady(emuState.machine.nativeReady) }
    LaunchedEffect(emuState.shader.spec, emuState.shader.settingPercents) {
        val spec = emuState.shader.spec
        surfaceState.setShader(spec.id, ShaderCatalog.uniformValues(spec, emuState.shader.settingPercents))
    }

    // WORDS's state, and the word lists chosen for each keyboard family (kept in save states too).
    val words = remember { WordsInput() }
    val wordLists = remember(words) { WordListSettings(settings.wordLists, words, emulator.machines::wordListCatalog) }
    val play = rememberPlayInput(settings.input, emulator, profiles, wordLists, keyboardFamily)
    // Keep the session save's copy of the controls current. Read here, not in the SideEffect,
    // so a change to any of them (a word list switched in the bar) composes this again.
    val sessionControls = play.savedControls(emuState.viewport.scale)
    SideEffect { emulator.saveStates.setSessionControls(sessionControls) }

    // rememberSaveable: kept if Android rebuilds the screen or kills the app
    // in the background (configChanges in the manifest covers the common cases).
    var showAbout by rememberSaveable { mutableStateOf(false) }
    // The save list is live (GameBookmarkManager.saves); read it once.
    LaunchedEffect(Unit) { emulator.saveStates.refresh() }

    // --- Disks: the browser (state in DiskBrowserViewModel), save states, the toolbar's drives ---
    val diskBrowser: DiskBrowserViewModel = viewModel(
        factory = DiskBrowserViewModel.factory(
            context.applicationContext as Application, settings.diskFolder,
            emulator.machines.games, emulator.machines.files, emulator.machines.roms, emulator.machines.models, emulator.machines.slots, emulator.machines.programs, emulator.machines.librarySnapshots
        )
    )
    val saveStates = rememberSaveStatesState(emulator, scope) { bookmark, allowRollback, missing ->
        play.restore(bookmark)
        bookmark.viewportScale?.let(emulator.viewport::restore)
        // Loading from a game page's LOAD SAVE goes straight to the game, as BOOT does.
        diskBrowser.close()
        emulator.saveStates.launch(bookmark, allowRollback, missing)
    }
    val menu = rememberToolbarMenuState(emulator)
    val drives = rememberDriveSwap(emulator, diskBrowser, menu)
    // A disk that's gone from its folder means the folder changed: offer UPDATE.
    LaunchedEffect(Unit) { emulator.diskUnavailable.collect { diskBrowser.library.noteMissingDisk() } }
    // START A PROGRAM: "Starting Spy Hunter…".
    LaunchedEffect(Unit) { emulator.notices.collect { n -> context.toast(n.text, n.long) } }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) diskBrowser.appResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // --- WORDS: big keys, the word lists' words and the screen's; RETURN types the command ---
    val userWordsStore = remember { UserWordsStore.inAppFiles(context.filesDir) }
    WordsSession(
        words = words,
        lists = wordLists,
        keyboard = keyboardFamily,
        lineLength = emuState.keyboardNow?.paste?.maxLineLength,
        active = play.mode == InputMode.WORDS,
        running = emuState.machine.emuRunning,
        // Not over the paste bar's cancel button.
        pictureFree = emuState.paste?.shown != true,
        store = userWordsStore,
        assets = context.assets,
        readScreen = emulator.screen::readText
    )

    /**
     * WORDS, RETURN: the line typed into the machine with RETURN, in the case
     * typing gives ([com.rainbowdev.pocket.input.KeyInputHandler.typesCapitals]);
     * the paste's switch off, as the line is already in it.
     */
    fun sendWordsCommand() {
        // Null while the machine is off (the bar says so) or a word list is still loading.
        val keyboard = emuState.keyboardNow ?: return
        val command = words.send() ?: return
        val typed = if (emulator.keyInput.typesCapitals(keyboard)) command.uppercase() else command
        emulator.startPaste(PasteText.prepare(typed + "\n", switchOn = false, keyboard.paste), PasteStyle.COMMAND)
    }

    // --- Profile import/share ---
    val profileTransfer = rememberProfileTransfer(profiles, play.profileLoaded) {
        if (profileUi.destination is CustomProfileDestination.Manager) profileUi.family else keyboardFamily
    }

    // --- Back handlers ---
    val profileEditing = profileUi.editor != null
    val profileManagerShowing = profileUi.destination is CustomProfileDestination.Manager
    BackHandler(enabled = profileEditing && profileUi.dialog is CustomProfileDialog.None) {
        if (!profileUi.saving) profiles.requestEditorExit()
    }
    BackHandler(enabled = profileManagerShowing && profileUi.dialog is CustomProfileDialog.None) {
        profiles.dismissManager()
    }
    // Registered last so it wins while ROM SETUP covers the screen.
    // Ignored while an import runs, matching the disabled CLOSE button.
    // Back (a controller's B too) closes the library; a page or a subfolder in it goes back first (GameLibraryPane).
    BackHandler(enabled = diskBrowser.visible) { diskBrowser.close() }
    // SAVE STATES (opened from a game's page too, over the library: so after it) and About.
    BackHandler(enabled = saveStates.visible) { saveStates.close() }
    BackHandler(enabled = showAbout) { showAbout = false }
    BackHandler(enabled = emuState.roms.showSetup) {
        if (!emuState.roms.busy) emulator.dismissRomSetup()
    }

    // --- What covers the game: pausing, and hints (HINTS_DESIGN.md) ---
    // Resize mode only applies while the Full keyboard's keys aren't over the
    // picture (matches the viewport gesture guard).
    val resizingViewport = emuState.viewport.resizing && !play.selection.keysShowing
    val covers = ScreenCovers(
        toolbarMenu = menu.isOpen,
        quickSwap = drives.quickSwap != null,
        profileScreens = profileUi.shouldPauseEmulator,
        profileManager = profileManagerShowing,
        profileEditor = profileEditing,
        diskLibrary = diskBrowser.visible,
        romSetup = emuState.roms.showSetup,
        romSetupBusy = emuState.roms.busy,
        about = showAbout,
        saveStates = saveStates.visible,
        saveStatesBusy = saveStates.busy,
        error = emuState.errorMsg.isNotEmpty(),
        pastePreview = emulator.pastePreview != null,
        controllerPrompt = emulator.controllerPrompt.showing,
        familyDialog = emulator.familyScreens.dialogShowing(),
        resizingViewport = resizingViewport
    )
    LaunchedEffect(covers.pausesGame) { emulator.setPaused(PauseReason.UI, covers.pausesGame) }
    val inputMode = play.mode
    val hintSignals = HintSignals(
        front = covers.hintFront,
        controllerMode = inputMode == InputMode.CONTROLLER,
        controllerConnected = emulator.controllerInput.connected.isNotEmpty(),
        splitMode = inputMode == InputMode.SPLIT,
        fullKeysHidden = inputMode == InputMode.FULL_KEYBOARD && play.selection.keysHidden,
        keysShowing = play.selection.keysShowing,
        touchscreenMode = inputMode == InputMode.TOUCHSCREEN,
        writeProtected = emuState.drives.diskActivity.anyProtected,
        tapeInDeck = emuState.tapeDeck != null,
        playingDisk = emuState.machine.emuRunning && emuState.machine.model.driveLights.firstOrNull()?.let { emuState.drives.diskIn(it.id) } != null,
        running = emuState.machine.emuRunning && emuState.runningGame != null,
        viewportUnlocked = resizingViewport,
        wordsTyping = inputMode == InputMode.WORDS && words.running,
        wordsLineEmpty = words.line.isEmpty,
        wordsOnScreen = words.onPicture && words.screenHasWords,
        wordsSent = words.sentAny,
        mouseOnPicture = emuState.mouse.over && !emuState.mouse.captured,
        unplugged = emuState.machine.unpluggedInputs,
        modifierWaiting = emulator.touchKeys.anyWaitsAgain
    )
    SideEffect { emulator.hints.report(hintSignals) }
    DisposableEffect(context) {
        onDispose {
            // This screen's dialogs and menu are gone with it.
            emulator.setPaused(PauseReason.UI, false)
            emulator.setPaused(PauseReason.MENU, false)
            emulator.keyInput.cancelAll()
        }
    }

    // Focus frames only while the app has the controller: nothing running, something over the game,
    // a toolbar menu or its bar, a drive's quick swap. While the game has it, none shows.
    val appHasController = !emuState.machine.emuRunning || covers.pausesGame || menu.isOpen || drives.quickSwap != null
    // The game screen's own landings (the start screen's CONTINUE and bar); a screen over it runs its own.
    val landings = rememberFocusLandings()
    RunFocusLandings(landings)
    CompositionLocalProvider(LocalFocusFramesShown provides appHasController, LocalFocusLandings provides landings) {
    GameArea(
        emulator = emulator,
        emuState = emuState,
        play = play,
        profiles = profiles,
        profileUi = profileUi,
        surfaceState = surfaceState,
        words = words,
        saveStates = saveStates,
        toolbarActions = gameToolbarActions(
            context = context,
            scope = scope,
            emulator = emulator,
            play = play,
            profiles = profiles,
            saveStates = saveStates,
            diskBrowser = diskBrowser,
            drives = drives,
            menu = menu,
            showAbout = { showAbout = true },
            showPastePreview = { emulator.pastePreview = it }
        ),
        drives = drives,
        menuOpen = menu.isOpen,
        screenOverGame = covers.pausesGame,
        inputStore = settings.input,
        onWordsReturn = ::sendWordsCommand,
        wordLists = wordLists.lists(keyboardFamily),
        onToggleWordList = wordLists::toggle
    )
    }
    ScreenOverlays(
        emulator = emulator,
        emuState = emuState,
        play = play,
        profiles = profiles,
        profileUi = profileUi,
        profileTransfer = profileTransfer,
        diskBrowser = diskBrowser,
        saveStates = saveStates,
        aboutVisible = showAbout,
        onCloseAbout = { showAbout = false }
    )
}
