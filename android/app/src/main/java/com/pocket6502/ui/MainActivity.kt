package com.pocket6502.ui

import android.content.Intent
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pocket6502.custominput.BuiltInProfiles
import com.pocket6502.custominput.ControllerFoundDialog
import com.pocket6502.custominput.ControllerMap
import com.pocket6502.custominput.CustomInputEditor
import com.pocket6502.custominput.CustomInputProfile
import com.pocket6502.custominput.CustomProfileDestination
import com.pocket6502.custominput.CustomProfileDialog
import com.pocket6502.custominput.CustomProfileManager
import com.pocket6502.custominput.CustomProfilesViewModel
import com.pocket6502.custominput.CustomProfileDialogs
import com.pocket6502.custominput.EditorReturnTarget
import com.pocket6502.custominput.ProfileNameAction
import com.pocket6502.core.AppleModel
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.PasteStyle
import com.pocket6502.core.PauseReason
import com.pocket6502.core.InputMode
import com.pocket6502.input.PasteText
import com.pocket6502.words.UserWordsStore
import com.pocket6502.words.WordsPicture
import com.pocket6502.words.WordsBar
import com.pocket6502.words.WordsInput
import com.pocket6502.words.WordsLeftStrip
import com.pocket6502.words.WordsRightStrip
import com.pocket6502.words.WordsSession
import com.pocket6502.core.InputSelection
import com.pocket6502.core.usesProfile
import com.pocket6502.core.SavedControls
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.Pocket6502Application
import com.pocket6502.R
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.QuickSwap
import com.pocket6502.disk.DiskBrowserViewModel
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.FullKeyboardOverlay
import com.pocket6502.input.ViewportControlButton
import com.pocket6502.input.ViewportLockControl
import com.pocket6502.ui.components.EmulatorToolbar
import com.pocket6502.ui.components.DriveActions
import com.pocket6502.ui.components.GameActions
import com.pocket6502.ui.components.HelpActions
import com.pocket6502.hints.HintHost
import com.pocket6502.hints.HintLayer
import com.pocket6502.hints.HintSignals
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.ui.components.InputActions
import com.pocket6502.ui.components.SystemActions
import com.pocket6502.ui.components.ToolbarActions
import com.pocket6502.ui.components.ViewActions
import com.pocket6502.ui.components.SlideOverlay
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.Pocket6502Theme
import com.pocket6502.AsimovFeature
import com.pocket6502.BuildConfig
import com.pocket6502.roms.RomSetupOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class MainActivity : ComponentActivity() {
    private val customProfilesViewModel: CustomProfilesViewModel by viewModels {
        CustomProfilesViewModel.factory(applicationContext)
    }
    private val emulatorVm: EmulatorViewModel by viewModels()
    var incomingProfileUri by mutableStateOf<Uri?>(null)
        private set

    fun consumeIncomingProfileUri() { incomingProfileUri = null }

    // Set just before the app opens a system picker (disk folder, ROM folder,
    // profile import). That picker hides the app, which is not the user
    // leaving, so the next stop skips the session save.
    private var pickerOpening = false

    fun markPickerOpening() { pickerOpening = true }

    override fun onStart() {
        super.onStart()
        pickerOpening = false
    }

    override fun onResume() {
        super.onResume()
        emulatorVm.setPaused(PauseReason.BACKGROUND, false)
    }

    override fun onPause() {
        // Let go of every held key, button and joystick so nothing stays
        // pressed while the app is away.
        if (emulatorVm.nativeAlive) emulatorVm.keyInput.cancelAll()
        emulatorVm.setPaused(PauseReason.BACKGROUND, true)
        // Going to the background: save what games wrote to their disks.
        emulatorVm.saveDisksForBackground()
        super.onPause()
    }

    override fun onStop() {
        // Left the screen: keep the game as the last session, in case Android
        // closes the app before the user comes back. Not when our own picker
        // covered the screen.
        if (!pickerOpening) emulatorVm.saveSessionForBackground()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && emulatorVm.nativeAlive) emulatorVm.keyInput.cancelAll()
    }

    /**
     * A physical keyboard types into the game while no menu or dialog is
     * open; the app's own screens are used with touch or a mouse. Only
     * typing keyboards count. Game controllers are checked first: their
     * D-pad also sends arrow key codes, and some handhelds may report their
     * built-in controls as a keyboard too.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Any key or controller button closes a hint; it still does what it does.
        if (event.action == KeyEvent.ACTION_DOWN) emulatorVm.hints.dismiss(SystemClock.uptimeMillis())
        if (dispatchControllerKey(event)) return true
        val keys = emulatorVm.keyInput
        when (event.action) {
            KeyEvent.ACTION_UP ->
                // Let go of anything this key pressed, even if a menu opened since.
                if (keys.physicalKeyUp(event.keyCode)) return true
            KeyEvent.ACTION_DOWN -> if (
                event.device?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC &&
                !event.isMetaPressed &&
                emulatorVm.acceptsGameKeys()
            ) {
                val typed = event.getUnicodeChar(
                    event.metaState and
                        (KeyEvent.META_CTRL_MASK or KeyEvent.META_ALT_MASK).inv()
                )
                if (keys.physicalKeyDown(
                        keyCode = event.keyCode,
                        typedChar = typed,
                        ctrl = event.isCtrlPressed,
                        isRepeat = event.repeatCount > 0
                    )
                ) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * A controller button or D-pad key. On the game screen it's taken even
     * while the controller is off (FULL, SPLIT, a pulled-down keyboard), so
     * an unused B never turns into Back and leaves the app. Elsewhere (menus,
     * dialogs, other screens) it goes to Android as usual.
     */
    private fun dispatchControllerKey(event: KeyEvent): Boolean {
        if (!ControllerEvents.isControllerCached(event.device)) return false
        val pad = emulatorVm.controllerInput
        val key = ControllerEvents.padKey(event.keyCode)
        if (key == null) {
            // An extra button the editor's CONTROLLER view can't set; Home /
            // Guide always stays with Android.
            if (!KeyEvent.isGamepadButton(event.keyCode) || event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE) return false
            return when (event.action) {
                KeyEvent.ACTION_DOWN -> pad.picker != null &&
                    pad.unknownButton(event.deviceId, event.keyCode, down = true)
                KeyEvent.ACTION_UP -> pad.unknownButton(event.deviceId, event.keyCode, down = false)
                else -> false
            }
        }
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> pad.keyDown(
                deviceId = event.deviceId,
                keyCode = event.keyCode,
                key = key,
                gameScreen = emulatorVm.acceptsGameKeys(),
                isRepeat = event.repeatCount > 0
            )
            KeyEvent.ACTION_UP -> pad.keyUp(event.deviceId, event.keyCode)
            else -> false
        }
    }

    /** Controller sticks, triggers and hat (a D-pad sent as axes). */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (ControllerEvents.isControllerMotion(event) &&
            emulatorVm.controllerInput.motion(
                event.deviceId,
                ControllerEvents.axes(event),
                gameScreen = emulatorVm.acceptsGameKeys()
            )
        ) return true
        return super.dispatchGenericMotionEvent(event)
    }

    private val controllerListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            ControllerEvents.forget(deviceId)
            val device = InputDevice.getDevice(deviceId)
            if (ControllerEvents.isControllerCached(device)) {
                emulatorVm.controllerInput.deviceAdded(deviceId, device?.name, device?.descriptor)
            }
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            ControllerEvents.forget(deviceId)
            // A pad that drops mid-press never sends its key-up: let go now.
            emulatorVm.controllerInput.deviceRemoved(deviceId)
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            ControllerEvents.forget(deviceId)
            if (!ControllerEvents.isControllerCached(InputDevice.getDevice(deviceId))) {
                emulatorVm.controllerInput.deviceRemoved(deviceId)
            }
        }
    }

    override fun onDestroy() {
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(controllerListener)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 12+ sends the app to the background on Back at the game
        // screen; older versions close it, which would lose the last session
        // being saved. Do the same as 12+ there. Registered first, so the
        // screen's own Back handlers (editors, ROM setup) still come first.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    moveTaskToBack(true)
                }
            })
        }
        incomingProfileUri = intent.data.takeIf { intent.action == Intent.ACTION_VIEW }
        // Controllers: the first one found drives the Apple joystick.
        getSystemService(InputManager::class.java).registerInputDeviceListener(controllerListener, null)
        ControllerEvents.connectedIds().forEach { id ->
            val device = InputDevice.getDevice(id)
            emulatorVm.controllerInput.deviceAdded(id, device?.name, device?.descriptor)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            Pocket6502Theme {
                // Hints are drawn over the whole screen, from one place.
                HintHost(emulatorVm.hints) {
                    EmulatorScreen(customProfilesViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingProfileUri = intent.data.takeIf { intent.action == Intent.ACTION_VIEW }
    }
}

@Composable
fun EmulatorScreen(customProfilesViewModel: CustomProfilesViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val app = context.applicationContext as Pocket6502Application
    val prefs = app.preferencesManager

    val emulatorViewModel: EmulatorViewModel = viewModel()
    val emuState by emulatorViewModel.state.collectAsState()
    val keyboardFamily = emuState.keyboardFamily

    val keyInputHandler = emulatorViewModel.keyInput
    // Goes up on every cancel; touch controls use it to drop a gesture in progress.
    val customInputEpoch = keyInputHandler.cancellationEpoch

    /** Lets go of every key, button and joystick held (touch, keyboard and controllers). */
    fun releaseHeldInput() {
        keyInputHandler.cancelAll()
    }

    LaunchedEffect(Unit) { AsimovFeature.cleanupTemporaryFiles(context) }

    // Initialize SurfaceView state with splash bitmap
    val surfaceState = rememberEmulatorSurfaceState()
    LaunchedEffect(Unit) {
        val splash = createSplashBitmap(context.resources, R.drawable.splash)
        surfaceState.setSplash(splash)
    }
    LaunchedEffect(emuState.emuRunning) {
        surfaceState.setRunning(emuState.emuRunning)
    }
    LaunchedEffect(emuState.nativeReady) {
        surfaceState.setNativeReady(emuState.nativeReady)
    }
    LaunchedEffect(emuState.videoShader, emuState.shaderSettingPercents) {
        val spec = emuState.videoShader
        surfaceState.setShader(spec.id, ShaderCatalog.uniformValues(spec, emuState.shaderSettingPercents))
    }

    // Keyboard layouts, their cameras and the game's size (see ScreenLayoutState).
    val screenLayout = rememberScreenLayoutState(prefs, keyboardFamily)

    // --- UI state ---
    // rememberSaveable: kept if Android rebuilds the screen or kills the app
    // in the background (configChanges in the manifest covers the common
    // cases: keyboard plugged in, split screen, fold).
    var showAbout by rememberSaveable { mutableStateOf(false) }
    /** Clipboard text waiting in the PASTE preview dialog (in the ViewModel: no size limit). */
    var pasteText by emulatorViewModel::pastePreview
    // The save list is live (GameBookmarkManager.saves); read it once.
    LaunchedEffect(Unit) { emulatorViewModel.refreshSaves() }

    // The input in use, with whether FULL's keys are hidden and where a
    // pulled-down keyboard goes back to. Every change goes through
    // InputSelection's rules; kept across launches.
    var input by rememberSaveable(stateSaver = InputSelectionSaver) { mutableStateOf(prefs.inputSelection) }
    LaunchedEffect(input) { prefs.inputSelection = input }
    val inputMode = input.mode

    // --- WORDS: big keys, English words and the screen's; RETURN types the command ---
    val words = remember { WordsInput() }
    val userWordsStore = remember { UserWordsStore.inAppFiles(context.filesDir) }
    WordsSession(
        words = words,
        active = inputMode == InputMode.WORDS,
        running = emuState.emuRunning,
        store = userWordsStore,
        assets = context.assets,
        readScreen = emulatorViewModel::readTextScreen
    )

    /** WORDS, RETURN: the line typed into the Apple with RETURN (capitals as the keyboard would). */
    fun sendWordsCommand() {
        if (!emuState.emuRunning) {
            context.toast("Start the machine first.")
            return
        }
        val command = words.send() ?: return   // the word list is still loading
        val uppercase = keyboardFamily == AppleKeyboardFamily.APPLE_II || keyInputHandler.capsLockActive
        emulatorViewModel.startPaste(PasteText.prepare(command + "\n", uppercase), PasteStyle.COMMAND)
    }
    var restoringBookmark by rememberSaveable { mutableStateOf(false) }

    // --- Disk browser (its state lives in DiskBrowserViewModel) ---
    val diskBrowser: DiskBrowserViewModel = viewModel()

    fun launchFromBookmark(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String> = emptyList()
    ) {
        // Restore model FIRST so keyboard family is correct before profile activation
        val restoredModel = bookmark.appleModelId?.let { AppleModel.fromNativeIdOrDefault(it) }
        val restoredFamily = restoredModel?.keyboardFamily ?: keyboardFamily
        // Only when the family really changes: the family effect then keeps
        // the restored TOUCHSCREEN once instead of resetting it. Left set
        // without a change, it would wrongly skip the next real reset.
        restoringBookmark = restoredFamily != keyboardFamily
        restoredModel?.let { emulatorViewModel.setAppleModelForRestore(it.nativeId) }
        val restoredInput = input.restored(bookmark.inputMode, bookmark.fullReturnMode)
        // A profile in use, or to go back to from a pulled-down keyboard: bring it back.
        if (restoredInput.usesProfile && bookmark.profileId != null) {
            customProfilesViewModel.activateProfileById(restoredFamily, bookmark.profileId)
        }
        input = restoredInput
        bookmark.viewportScale?.let { screenLayout.gameViewportScale = it }
        // Loading from a game page's LOAD SAVE goes straight to the game, as BOOT does.
        diskBrowser.close()
        emulatorViewModel.launchBookmark(bookmark, allowRollback, confirmedMissing)
    }

    // Save states: the list, loading (with its disk checks) and EXPORT DISKS.
    val saveStates = rememberSaveStatesState(emulatorViewModel, coroutineScope) { bookmark, allowRollback, missing ->
        launchFromBookmark(bookmark, allowRollback, missing)
    }

    var keyboardOpacityPercent by rememberSaveable { mutableStateOf(prefs.fullKeyboardOpacityPercent) }
    // A toolbar menu (or quick swap) is open: the game is paused, so the Full
    // keyboard's keys step aside until it closes. Not saved: menus close on rotation.
    var toolbarMenuOpen by remember { mutableStateOf(false) }

    // --- Custom profile state ---
    val customState by customProfilesViewModel.state.collectAsState()
    // Keep the session save's copy of the controls current.
    SideEffect {
        emulatorViewModel.setSessionControls(
            SavedControls(customState.activeProfileId, inputMode.name, screenLayout.gameViewportScale, input.returnMode?.name)
        )
    }
    val customProfiles = customState.profiles
    val customProfile = customState.activeProfile
    val customEditor = customState.editor
    val customDraft = customEditor?.draft ?: customProfile ?: CustomInputProfile()
    val customEditing = customEditor != null
    val customError = (customState.dialog as? CustomProfileDialog.Error)?.message.orEmpty()
    val customProfileLoaded = customState.initialized &&
        !customState.loading && customState.family == keyboardFamily
    // Controllers play in CONTROLLER and TOUCHSCREEN, with the active
    // profile's buttons or the built-in default. Not with the keyboard pulled
    // down: the mode is FULL then, a deliberate choice to type.
    val controllerMap = if (inputMode.usesProfile && customProfileLoaded) {
        customProfile?.controller ?: ControllerMap.default(keyboardFamily)
    } else {
        null
    }
    SideEffect { emulatorViewModel.controllerInput.setMap(controllerMap) }
    val customSaving = customState.saving
    val showProfileManager = customState.destination is CustomProfileDestination.Manager

    // The machine the controls were last set up for. Saved, so a rebuilt
    // screen sees the same machine and keeps TOUCHSCREEN instead of resetting.
    var controlsFamily by rememberSaveable { mutableStateOf<AppleKeyboardFamily?>(null) }
    LaunchedEffect(keyboardFamily) {
        val familyChanged = controlsFamily != null && controlsFamily != keyboardFamily
        controlsFamily = keyboardFamily
        if (restoringBookmark) {
            restoringBookmark = false
        } else if (familyChanged) {
            input = input.familyChanged()
        }
        customProfilesViewModel.loadFamily(keyboardFamily)
    }
    LaunchedEffect(customState.destination, customState.activeProfileId, customProfileLoaded) {
        when (customState.destination) {
            is CustomProfileDestination.Editor -> input = input.playProfile()
            CustomProfileDestination.Gameplay -> {
                if (customProfileLoaded && customProfile == null) input = input.profileMissing()
            }
            is CustomProfileDestination.Manager -> Unit
        }
    }

    fun useTouchscreen() {
        if (!customProfileLoaded) return
        val active = customProfile
        if (active == null) {
            customProfilesViewModel.beginNameAction(
                action = ProfileNameAction.NEW,
                returnTo = EditorReturnTarget.Gameplay
            )
        } else {
            releaseHeldInput()
            input = input.chooseTouchscreen()
            customProfilesViewModel.useProfile(active.id)
        }
    }

    // --- Controllers (CONTROLLER_INPUT_DESIGN.md, Part 3) ---

    /**
     * INPUT → CONTROLLER (or YES when one is found): the active profile's
     * controller buttons, no touch controls on the strips. The built-in
     * Gamepad profile when this machine has none.
     */
    fun useController() {
        if (!customProfileLoaded) return
        releaseHeldInput()
        input = input.chooseController()
        customProfilesViewModel.useProfile(customProfile?.id ?: BuiltInProfiles.gamepadId(keyboardFamily))
    }

    // A controller found (at start-up or plugged in): ask once per controller, ever.
    // Waits for the profiles, so YES has one to use.
    val controllersFound = emulatorViewModel.controllerInput.foundCount
    LaunchedEffect(controllersFound, customProfileLoaded) {
        if (!customProfileLoaded) return@LaunchedEffect
        emulatorViewModel.controllerPrompt.onFound(
            found = controllersFound,
            connected = emulatorViewModel.controllerInput.connected.map { it.identity },
            inController = inputMode == InputMode.CONTROLLER
        )
    }

    fun answerControllerFound(yes: Boolean) {
        emulatorViewModel.controllerPrompt.answer(yes)
        if (yes) useController()
    }

    // --- Disk browser (declared above, for launchFromBookmark) ---
    val gameLibrary = diskBrowser.library
    val showDiskLibrary = diskBrowser.visible
    // A disk that's gone from its folder means the folder changed: offer UPDATE.
    LaunchedEffect(Unit) {
        emulatorViewModel.diskUnavailable.collect { gameLibrary.noteMissingDisk() }
    }
    // START A PROGRAM: "Starting Spy Hunter…".
    LaunchedEffect(Unit) {
        emulatorViewModel.notices.collect { n ->
            context.toast(n.text, n.long)
        }
    }

    // --- Quick disk swap (tapping D1 / D2 on the toolbar) ---
    // In the ViewModel so it survives the screen being rebuilt.
    var quickSwap by emulatorViewModel::quickSwap

    fun openDiskBrowserFor(drive: Int) {
        releaseHeldInput()
        diskBrowser.open(drive)
    }

    fun onDriveTap(drive: Int) {
        val folderPath = emulatorViewModel.diskSlots.folderPath(drive)
        val root = diskBrowser.folderUri
        val hasDisk = emulatorViewModel.diskSlots.hasDisk(drive)
        if (!hasDisk || folderPath == null || root == null) {
            openDiskBrowserFor(drive)
            return
        }
        coroutineScope.launch {
            val menu = withContext(Dispatchers.IO) {
                runCatching { QuickSwap.menuFor(context, root, folderPath, drive) }.getOrNull()
            }
            if (menu == null) {
                // The disk or its folder is gone: browse for one instead.
                openDiskBrowserFor(drive)
            } else {
                emulatorViewModel.setPaused(PauseReason.MENU, true)
                toolbarMenuOpen = true
                quickSwap = menu
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) diskBrowser.appResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { treeUri ->
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            diskBrowser.setFolder(treeUri)
        }
    }

    val romFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { treeUri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            emulatorViewModel.importRomFolder(treeUri)
        }
    }

    // --- Profile import/share ---
    val activity = context as? MainActivity
    val profileTransfer = rememberProfileTransfer(customProfilesViewModel, customProfileLoaded) {
        if (showProfileManager) customState.family else keyboardFamily
    }

    // --- Back handlers ---
    BackHandler(enabled = customEditing && customState.dialog is CustomProfileDialog.None) {
        if (!customSaving) customProfilesViewModel.requestEditorExit()
    }
    BackHandler(enabled = showProfileManager && customState.dialog is CustomProfileDialog.None) {
        customProfilesViewModel.dismissManager()
    }
    // Registered last so it wins while ROM SETUP covers the screen.
    // Ignored while an import runs, matching the disabled CLOSE button.
    BackHandler(enabled = emuState.showRomSetup) {
        if (!emuState.romSetupBusy) emulatorViewModel.dismissRomSetup()
    }

    // --- Pause management ---
    // Resize mode only applies while the Full keyboard's keys aren't over the
    // picture (matches the viewport gesture guard).
    val resizingViewport = screenLayout.gameViewportUnlocked && !input.keysShowing
    val shouldPauseForCustomUi =
        customState.shouldPauseEmulator || showDiskLibrary || emuState.showRomSetup ||
            showAbout || saveStates.busy || resizingViewport ||
            emuState.errorMsg.isNotEmpty() || pasteText != null ||
            emulatorViewModel.controllerPrompt.showing
    LaunchedEffect(shouldPauseForCustomUi) {
        emulatorViewModel.setPaused(PauseReason.UI, shouldPauseForCustomUi)
    }
    // Hints (HINTS_DESIGN.md): what the screen is doing, for HintController's
    // rules. front: the screen in front, or null while something covers it
    // (a popup with a hint host makes it DIALOG by itself).
    val hintFront = when {
        toolbarMenuOpen || emuState.romSetupBusy || showAbout || saveStates.busy ||
            emuState.errorMsg.isNotEmpty() || emulatorViewModel.controllerPrompt.showing ||
            quickSwap != null || showProfileManager -> null
        emuState.showRomSetup -> HintLayer.ROM_SETUP
        saveStates.visible -> HintLayer.SAVE_STATES
        showDiskLibrary -> HintLayer.LIBRARY
        customEditing -> HintLayer.EDITOR
        else -> HintLayer.GAME
    }
    val hintSignals = HintSignals(
        front = hintFront,
        controllerMode = inputMode == InputMode.CONTROLLER,
        controllerConnected = emulatorViewModel.controllerInput.connected.isNotEmpty(),
        splitMode = inputMode == InputMode.VIEWPORT_KEYBOARD,
        fullKeysHidden = inputMode == InputMode.FULL_KEYBOARD && input.keysHidden,
        keysShowing = input.keysShowing,
        touchscreenMode = inputMode == InputMode.TOUCHSCREEN,
        writeProtected = emuState.diskActivity.drive1Protected || emuState.diskActivity.drive2Protected,
        playingDisk = emuState.emuRunning && emuState.currentDiskPath != null,
        running = emuState.emuRunning && emuState.runningGame != null,
        viewportUnlocked = resizingViewport
    )
    SideEffect { emulatorViewModel.hints.report(hintSignals) }
    DisposableEffect(context) {
        onDispose {
            // This screen's dialogs and menu are gone with it.
            emulatorViewModel.setPaused(PauseReason.UI, false)
            emulatorViewModel.setPaused(PauseReason.MENU, false)
            keyInputHandler.cancelAll()
        }
    }

    // --- Toolbar: what each button and menu item does ---
    val toolbarActions = ToolbarActions(
        system = SystemActions(
            onReset = {
                releaseHeldInput()
                emulatorViewModel.resetOrBoot()
            },
            onPowerOff = {
                releaseHeldInput()
                emulatorViewModel.powerOff()
            },
            onSelectSpeed = emulatorViewModel::selectSpeed,
            onSetAudioMuted = emulatorViewModel::setAudioMuted,
            onSelectSpeakerVolume = emulatorViewModel::selectSpeakerVolume,
            onSelectMockingboardVolume = emulatorViewModel::selectMockingboardVolume,
            onSelectModel = { modelId ->
                releaseHeldInput()
                emulatorViewModel.selectAppleModel(modelId)
            },
            onShowRoms = {
                emulatorViewModel.showRomSetup()
            }
        ),
        game = GameActions(
            onSave = {
                val controls = SavedControls(
                    customState.activeProfileId, inputMode.name, screenLayout.gameViewportScale, input.returnMode?.name
                )
                coroutineScope.launch {
                    val result = emulatorViewModel.bookmarkCurrentGame(controls)
                    context.toast(result.message, long = result is EmulatorViewModel.BookmarkResult.Error)
                }
            },
            onLoad = { saveStates.showAll() },
            onSetPicture = {
                // SET AS PICTURE (DISK_BROWSER_DESIGN.md section 7): the
                // screen now becomes the picture of the running game's card:
                // the game last booted, not whatever disk was swapped into D1.
                val tree = diskBrowser.folderUri
                val slots = emulatorViewModel.diskSlots
                val path = emuState.runningGame?.bootPath
                    ?: slots.folderPath(DiskSlotManager.DRIVE_1)
                    ?: slots.folderPath(DiskSlotManager.DRIVE_HD)
                coroutineScope.launch {
                    val message = if (tree == null || path == null) {
                        "This disk isn't in your disk folder"
                    } else {
                        gameLibrary.setPicture(tree, path) { file ->
                            emulatorViewModel.saveScreenPicture(file.path)
                        }
                    }
                    context.toast(message)
                }
            },
            onSetSessionOnStart = emulatorViewModel::setSessionOnStart
        ),
        input = InputActions(
            onSplit = {
                releaseHeldInput()
                input = input.chooseSplit()
            },
            onFull = {
                releaseHeldInput()
                input = input.chooseFull()
            },
            onToggleFull = {
                releaseHeldInput()
                val next = input.keyboardButton(profileAvailable = customProfile != null)
                // Back to CONTROLLER or TOUCHSCREEN: put its profile to use again.
                if (next.mode.usesProfile) customProfile?.let { customProfilesViewModel.useProfile(it.id) }
                input = next
            },
            onController = { useController() },
            onTouchscreen = { useTouchscreen() },
            onWords = {
                releaseHeldInput()
                input = input.chooseWords()
            },
            onProfiles = {
                releaseHeldInput()
                customProfilesViewModel.openManager()
            },
            onPaste = {
                val text = context.clipboardText()
                if (text == null) context.toast("The clipboard has no text to paste.") else pasteText = text
            },
            onSetHapticsEnabled = emulatorViewModel::setHapticsEnabled,
            onSetHapticStrength = emulatorViewModel::setHapticStrength,
            onSetHapticLength = emulatorViewModel::setHapticLength,
            onTestHaptic = emulatorViewModel::testHaptic
        ),
        view = ViewActions(
            onViewportToggle = { screenLayout.gameViewportUnlocked = !screenLayout.gameViewportUnlocked },
            onViewportMax = { screenLayout.gameViewportScale = 1f },
            onSelectVideoMode = emulatorViewModel::selectVideoMode,
            onSelectVideoShader = emulatorViewModel::selectVideoShader,
            onShaderSettingChange = emulatorViewModel::setShaderSettingPercent,
            onResetShaderSettings = emulatorViewModel::resetShaderSettings
        ),
        drives = DriveActions(
            onDriveTap = { drive -> onDriveTap(drive) },
            onQuickSwapPick = pick@{ disk ->
                val drive = quickSwap?.drive ?: return@pick
                quickSwap = null
                emulatorViewModel.loadDiskFromUri(disk.uri, disk.name, drive, disk.folderPath)
            },
            onQuickSwapBrowse = { drive ->
                quickSwap = null
                openDiskBrowserFor(drive)
            },
            onQuickSwapDismiss = { quickSwap = null },
            onWriteProtect = emulatorViewModel::setWriteProtect
        ),
        onDiskLibrary = {
            releaseHeldInput()
            diskBrowser.open()
        },
        help = HelpActions(
            onAbout = { showAbout = true },
            onSetHintsEnabled = emulatorViewModel.hints::switchOn,
            onResetHints = {
                emulatorViewModel.hints.resetSeen()
                context.toast("Hints will show again")
            }
        ),
        onMenuOpen = {
            // The Full keyboard's keys go away: let go of anything held first.
            if (inputMode == InputMode.FULL_KEYBOARD) releaseHeldInput()
            toolbarMenuOpen = true
            emulatorViewModel.setPaused(PauseReason.MENU, true)
        },
        onMenuClose = {
            toolbarMenuOpen = false
            emulatorViewModel.setPaused(PauseReason.MENU, false)
        }
    )

    // --- Layout ---
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Pocket6502Colors.Background)
    ) {
        val toolbarHeight = Pocket6502Constants.TOOLBAR_HEIGHT
        // WORDS: its bar gets its own row under the picture, so it hides none of the game.
        val wordsBarHeight = if (inputMode == InputMode.WORDS) WORDS_BAR_HEIGHT else 0.dp
        // The Full keyboard's keys are up, over the picture: the biggest
        // picture, at the bottom, no strips, no resizing. Full with its keys
        // hidden is laid out like CONTROLLER (blank strips, the user's size).
        val keysOverPicture = input.keysShowing
        val layout = GameLayout(
            screenWidth = maxWidth.value,
            screenHeight = maxHeight.value,
            toolbarHeight = (toolbarHeight + wordsBarHeight).value,
            viewportScale = screenLayout.gameViewportScale,
            keyboardOverPicture = keysOverPicture
        )
        val stripWidth = layout.stripWidth
        val centerWidth = layout.centerWidth
        val stripProfile = customProfile?.takeIf { inputMode == InputMode.TOUCHSCREEN }
        // CONTROLLER, and FULL with its keys hidden: nothing to play on the strips, so they're black.
        val stripsBlank = inputMode == InputMode.CONTROLLER || inputMode == InputMode.FULL_KEYBOARD

        Box(modifier = Modifier.fillMaxSize()) {
        if (!(inputMode.usesProfile && customEditing)) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left strip (a hint points at it in CONTROLLER)
                Box(Modifier.hintTarget(HintTarget.LEFT_STRIP)) {
                    if (inputMode == InputMode.WORDS) {
                        WordsLeftStrip(words = words, width = stripWidth, onHaptic = emulatorViewModel::keyHaptic)
                    } else {
                        GameSideStrip(left = true, customProfile = stripProfile, screenLayout = screenLayout, keys = keyInputHandler, width = stripWidth, blank = stripsBlank)
                    }
                }

                // Center viewport + toolbar. Under the Full keyboard's keys they sit
                // at the bottom so the toolbar is exactly where the keys stop (they're
                // padded by toolbarHeight); spare height goes above.
                Box(
                    modifier = Modifier
                        .width(centerWidth)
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
                        // Emulator viewport
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(layout.gameHeight)
                                .border(
                                    width = if (screenLayout.gameViewportUnlocked && !keysOverPicture) 2.dp else 0.dp,
                                    color = Pocket6502Colors.Warning
                                )
                                .hintTarget(HintTarget.VIEWPORT)
                                .pointerInput(screenLayout.gameViewportUnlocked, keysOverPicture) {
                                    if (screenLayout.gameViewportUnlocked && !keysOverPicture) {
                                        detectTransformGestures { _, _, zoom, _ ->
                                            screenLayout.gameViewportScale = (screenLayout.gameViewportScale * zoom).coerceIn(Pocket6502Constants.VIEWPORT_SCALE_RANGE)
                                        }
                                    }
                                }
                        ) {
                            EmulatorSurfaceView(
                                surfaceState = surfaceState,
                                modifier = Modifier.fillMaxSize()
                            )
                            // AUTOSAVE SESSION: CONTINUE, on the start screen. Nothing
                            // waits for it; starting anything hides it.
                            emuState.sessionOffer
                                ?.takeIf { !it.atOnce && !emuState.emuRunning && !emuState.showRomSetup }?.session
                                ?.let { session ->
                                    ContinuePanel(
                                        session = session,
                                        onContinue = {
                                            emulatorViewModel.consumeSessionOffer()
                                            saveStates.requestLaunch(session)
                                        },
                                        onHide = emulatorViewModel::hideSessionOffer,
                                        modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                                            .hintTarget(HintTarget.CONTINUE_PANEL)
                                    )
                                }
                            // WORDS on the picture: tap a word in the game's text; the word wheel.
                            // Only while running, so the start screen's CONTINUE panel stays tappable,
                            // and not over the paste bar's cancel button.
                            if (inputMode == InputMode.WORDS && emuState.paste?.shown != true && emuState.emuRunning) {
                                WordsPicture(
                                    words = words,
                                    readScreen = emulatorViewModel::readTextScreen,
                                    onHaptic = emulatorViewModel::keyHaptic
                                )
                            }
                            emuState.paste?.takeIf { it.shown }?.let { paste ->
                                PasteProgressBar(
                                    paste = paste,
                                    onCancel = emulatorViewModel::cancelPaste,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                            if (screenLayout.gameViewportUnlocked && !keysOverPicture) {
                                Row(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ViewportControlButton("FIT") { screenLayout.gameViewportScale = 1f }
                                    ViewportLockControl(locked = false) { screenLayout.gameViewportUnlocked = false }
                                }
                            }
                        }

                        // WORDS: the command so far and the words to tap, on its own row.
                        if (inputMode == InputMode.WORDS) {
                            WordsBar(
                                words = words,
                                onHaptic = emulatorViewModel::keyHaptic,
                                modifier = Modifier.height(wordsBarHeight)
                            )
                        }

                        // Toolbar: shown in every mode, Full included (the
                        // Full keyboard sits above it, so taps never overlap).
                        EmulatorToolbar(
                            emuState = emuState,
                            inputMode = inputMode,
                            fullKeyboardHidden = input.keysHidden,
                            fullKeyboardReturns = input.pulledDown,
                            customProfileLoaded = customProfileLoaded,
                            customProfile = customProfile,
                            gameViewportUnlocked = screenLayout.gameViewportUnlocked,
                            toolbarHeight = toolbarHeight,
                            quickSwap = quickSwap,
                            actions = toolbarActions,
                            hintsEnabled = emulatorViewModel.hints.enabled
                        )
                    }
                }

                // Right strip (a hint points at it in CONTROLLER)
                Box(Modifier.hintTarget(HintTarget.RIGHT_STRIP)) {
                    if (inputMode == InputMode.WORDS) {
                        WordsRightStrip(words = words, width = stripWidth,
                            onHaptic = emulatorViewModel::keyHaptic, onReturn = ::sendWordsCommand)
                    } else {
                        GameSideStrip(left = false, customProfile = stripProfile, screenLayout = screenLayout, keys = keyInputHandler, width = stripWidth, blank = stripsBlank)
                    }
                }
            }
            // Full keyboard: part of the game area, over the picture and above
            // the toolbar (which stays usable). Every screen opened from the
            // toolbar is drawn after the game area, so it covers this too.
            SlideOverlay(
                // Hidden keys slide away; the game stays as it is in FULL.
                visible = input.keysShowing,
                modifier = Modifier.padding(bottom = toolbarHeight)
            ) {
                FullKeyboardOverlay(
                    keyboardFamily = keyboardFamily,
                    onKeyDown = keyInputHandler::pressKey,
                    onKeyUp = keyInputHandler::releaseKey,
                    cancellationKey = customInputEpoch,
                    ctrlActive = keyInputHandler.ctrlActive,
                    shiftActive = keyInputHandler.activeShiftKeys.isNotEmpty(),
                    capsActive = keyInputHandler.capsLockActive,
                    opacityPercent = keyboardOpacityPercent,
                    onOpacityChange = { keyboardOpacityPercent = it },
                    onOpacityChangeFinished = { prefs.fullKeyboardOpacityPercent = keyboardOpacityPercent },
                    menuOpen = toolbarMenuOpen
                )
            }
        }
        SlideOverlay(visible = inputMode.usesProfile && customEditing) {
            val editorFamily = customEditor?.family ?: keyboardFamily
            val editorLayout = screenLayout.layoutFor(customEditor?.family)
            CustomInputEditor(
                profile = customDraft,
                profileFamily = editorFamily,
                keyboardLayout = editorLayout,
                errorMessage = customError,
                saving = customSaving,
                sideWidth = stripWidth,
                centerWidth = centerWidth,
                onProfileChange = customProfilesViewModel::updateDraft,
                onSave = customProfilesViewModel::saveEditor,
                onCancel = customProfilesViewModel::requestEditorExit,
                modifier = Modifier.fillMaxSize(),
                controllers = emulatorViewModel.controllerInput,
                startInControllerView = customEditor?.controllerView == true ||
                    emulatorViewModel.controllerInput.connected.isNotEmpty()
            )
        }
        }
    }

    // --- Overlays ---
    val profileManagerState = customState.destination as? CustomProfileDestination.Manager
    SlideOverlay(target = profileManagerState) { manager ->
        CustomProfileManager(
            profiles = customProfiles,
            builtInIds = customState.builtInIds,
            activeProfileId = customState.activeProfileId,
            emulatorFamily = keyboardFamily,
            loading = customState.loading,
            manager = manager,
            onUse = { profile ->
                releaseHeldInput()
                // CONTROLLER stays CONTROLLER; from SPLIT or FULL, TOUCHSCREEN.
                input = input.playProfile()
                customProfilesViewModel.useProfile(profile.id)
            },
            onEdit = { profile ->
                releaseHeldInput()
                val inController = input.mode == InputMode.CONTROLLER
                input = input.playProfile()
                customProfilesViewModel.editProfile(profile.id, controllerView = inController)
            },
            onNew = { customProfilesViewModel.beginNameAction(ProfileNameAction.NEW) },
            onDuplicate = { profile ->
                customProfilesViewModel.beginNameAction(ProfileNameAction.DUPLICATE, sourceId = profile.id)
            },
            onRename = { profile ->
                customProfilesViewModel.beginNameAction(ProfileNameAction.RENAME, sourceId = profile.id)
            },
            onDelete = { profile -> customProfilesViewModel.requestDelete(profile.id) },
            onShare = { profile -> profileTransfer.share(profile, customState.family) },
            onImport = {
                activity?.markPickerOpening()
                profileTransfer.pickFileToImport()
            },
            onDismiss = customProfilesViewModel::dismissManager,
            onFamilySelect = customProfilesViewModel::selectManagerFamily,
            onSelect = customProfilesViewModel::selectManagerProfile,
            onFindChange = customProfilesViewModel::updateManagerFind
        )
    }

    // Custom-profile dialogs (naming, deleting, discarding edits, errors)
    if (emulatorViewModel.controllerPrompt.showing) {
        val pads = emulatorViewModel.controllerInput.connected
        ControllerFoundDialog(
            controllerName = pads.lastOrNull()?.name,
            onAnswer = ::answerControllerFound
        )
    }
    CustomProfileDialogs(
        state = customState,
        viewModel = customProfilesViewModel,
        onDiscard = { releaseHeldInput() }
    )

    // Disk Library overlay
    SlideOverlay(visible = showDiskLibrary) {
        DiskBrowserContent(
            browser = diskBrowser,
            emulator = emulatorViewModel,
            emuState = emuState,
            onSetFolder = {
                activity?.markPickerOpening()
                folderLauncher.launch(null)
            },
            onShowSaves = saveStates::showFor
        )
    }

    // ROM setup overlay
    SlideOverlay(visible = emuState.showRomSetup) {
        RomSetupOverlay(
            statuses = emuState.romStatuses,
            bundledRomsAvailable = BuildConfig.BUNDLED_ROMS,
            folderLabel = emuState.romFolderUri?.lastPathSegment?.let { segment ->
                segment.substringAfter(':', segment)
            }?.ifEmpty { null },
            busy = emuState.romSetupBusy,
            message = emuState.romSetupMessage,
            canClose = true,
            onSelectFolder = {
                activity?.markPickerOpening()
                romFolderLauncher.launch(null)
            },
            onRescan = {
                val selected = emuState.romFolderUri
                if (selected == null) {
                    emulatorViewModel.showRomSetup("Select a ROM folder first.")
                } else {
                    emulatorViewModel.importRomFolder(selected)
                }
            },
            onClose = { emulatorViewModel.dismissRomSetup() }
        )
    }

    // (The Full keyboard is drawn inside the game area above, so every screen
    // here — library, ROM setup, profiles, saves, About — covers it.)

    // About overlay
    SlideOverlay(visible = showAbout) {
        AboutOverlay(onClose = { showAbout = false })
    }

    // Save states, resuming the last session at once (not over ROM setup:
    // that comes first) and their questions.
    SaveStatesOverlays(
        state = saveStates,
        emulator = emulatorViewModel,
        resumeAtOnce = emuState.sessionOffer?.takeIf { it.atOnce && !emuState.showRomSetup }?.session
    )

    pasteText?.let { text ->
        PasteDialog(
            clipboardText = text,
            uppercaseByDefault =
                emuState.keyboardFamily == AppleKeyboardFamily.APPLE_II,
            onPaste = { prepared ->
                pasteText = null
                if (!emulatorViewModel.startPaste(prepared)) {
                    context.toast("Start the machine first, then paste.")
                }
            },
            onDismiss = { pasteText = null }
        )
    }

    // Errors and warnings: an OK dialog instead of a line over the game, so
    // long disk names wrap cleanly and the message goes away when read.
    if (emuState.errorMsg.isNotEmpty() && saveStates.pendingRollback == null) {
        MessageDialog(
            message = emuState.errorMsg,
            onDismiss = emulatorViewModel::dismissError
        )
    }
}

@Composable
internal fun MessageDialog(message: String, onDismiss: () -> Unit) {
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Pocket6502Colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.border(
                1.dp,
                Pocket6502Colors.Error,
                RoundedCornerShape(8.dp)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "PROBLEM",
                    color = Pocket6502Colors.Error,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    // One message per paragraph when several things went wrong.
                    text = message.replace("\n", "\n\n"),
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    modifier = Modifier
                        .heightIn(max = maxMessageHeight)
                        .verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text("OK", fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}

/** Keeps [InputSelection] through rotation and the app being closed in the background. */
/** INPUT → WORDS: its bar's row under the picture. */
private val WORDS_BAR_HEIGHT = 36.dp

private val InputSelectionSaver = listSaver<InputSelection, Any?>(
    save = { listOf(it.mode.name, it.keysHidden, it.returnMode?.name) },
    restore = { saved ->
        InputSelection.of(
            mode = InputSelection.parse(saved[0] as String?) ?: InputSelection.FIRST_LAUNCH.mode,
            keysHidden = saved[1] as Boolean,
            returnMode = InputSelection.parse(saved[2] as String?)
        )
    }
)
