package com.pocket6502.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import androidx.documentfile.provider.DocumentFile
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.FileProvider
import com.pocket6502.custominput.CustomInputEditor
import com.pocket6502.custominput.CustomInputProfile
import com.pocket6502.custominput.CustomInputProfileStore
import com.pocket6502.custominput.CustomInputStrip
import com.pocket6502.custominput.CustomSide
import com.pocket6502.custominput.CustomProfileDestination
import com.pocket6502.custominput.CustomProfileDialog
import com.pocket6502.custominput.CustomProfileManager
import com.pocket6502.custominput.CustomProfilesViewModel
import com.pocket6502.custominput.CustomProfileDialogs
import com.pocket6502.custominput.EditorReturnTarget
import com.pocket6502.custominput.ProfileNameAction
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.InputMode
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.Pocket6502Application
import com.pocket6502.R
import com.pocket6502.disk.DiskLibrary
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.QuickSwap
import com.pocket6502.disk.library.FolderEntry
import com.pocket6502.disk.library.FolderLister
import com.pocket6502.disk.library.GameLibrary
import com.pocket6502.disk.library.GameLibraryPane
import com.pocket6502.disk.library.LibraryActions
import com.pocket6502.disk.QuickSwapMenu
import com.pocket6502.input.FullKeyboardOverlay
import com.pocket6502.input.KeyboardViewportSide
import com.pocket6502.input.ViewportControlButton
import com.pocket6502.input.ViewportKeyboard
import com.pocket6502.input.ViewportKeyboardLayoutLoader
import com.pocket6502.input.ViewportLockControl
import com.pocket6502.ui.components.ConfirmDialog
import com.pocket6502.disk.SaveStateDiskExporter
import com.pocket6502.ui.components.EmulatorToolbar
import com.pocket6502.ui.components.SlideOverlay
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.Pocket6502Theme
import com.pocket6502.AsimovFeature
import com.pocket6502.BuildConfig
import com.pocket6502.core.displayName
import com.pocket6502.roms.RomSetupOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

private const val CUSTOM_PROFILE_MIME_TYPE = "application/vnd.pocket6502.profile+json"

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
        emulatorVm.setPaused(EmulatorViewModel.PauseReason.BACKGROUND, false)
    }

    override fun onPause() {
        // Let go of every held key, button and joystick so nothing stays
        // pressed while the app is away.
        if (emulatorVm.nativeAlive) emulatorVm.keyInput.cancelAll()
        emulatorVm.setPaused(EmulatorViewModel.PauseReason.BACKGROUND, true)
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
     * typing keyboards count; a game controller's D-pad also sends key
     * events and must not turn into arrow keys.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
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
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            Pocket6502Theme {
                EmulatorScreen(customProfilesViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingProfileUri = intent.data.takeIf { intent.action == Intent.ACTION_VIEW }
    }
}

private fun InputStream.readLimitedText(maxBytes: Int): String {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { "Profile file is larger than 1 MB" }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
}

@Composable
fun EmulatorScreen(customProfilesViewModel: CustomProfilesViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val app = context.applicationContext as Pocket6502Application
    val prefs = app.preferencesManager

    val emulatorViewModel: EmulatorViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val emuState by emulatorViewModel.state.collectAsState()
    val keyboardFamily = emuState.keyboardFamily

    val keyInputHandler = emulatorViewModel.keyInput
    // Goes up on every cancel; touch controls use it to drop a gesture in progress.
    val customInputEpoch = keyInputHandler.cancellationEpoch

    fun cancelCustomInput() {
        keyInputHandler.cancelAll()
    }

    LaunchedEffect(Unit) { AsimovFeature.cleanupTemporaryFiles(context) }

    // Initialize SurfaceView state with splash bitmap
    val surfaceState = rememberEmulatorSurfaceState()
    LaunchedEffect(Unit) {
        val splash = emulatorViewModel.createSplashBitmap(R.drawable.splash)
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

    // --- Keyboard layout state ---
    val allViewportKeyboardLayouts = remember(context) {
        ViewportKeyboardLayoutLoader.catalog(context)
    }
    val viewportKeyboardLayouts = remember(allViewportKeyboardLayouts, keyboardFamily) {
        allViewportKeyboardLayouts.filter { it.keyboardFamily == keyboardFamily }
    }
    val defaultViewportKeyboardLayout = viewportKeyboardLayouts.firstOrNull()
        ?: allViewportKeyboardLayouts.first()
    var viewportKeyboardLayoutId by remember(keyboardFamily) {
        mutableStateOf(
            prefs.viewportKeyboardLayoutId(keyboardFamily)
                ?.takeIf { id -> viewportKeyboardLayouts.any { it.id == id } }
                ?: defaultViewportKeyboardLayout.id
        )
    }
    val viewportKeyboardLayout = remember(viewportKeyboardLayouts, viewportKeyboardLayoutId) {
        viewportKeyboardLayouts.firstOrNull { it.id == viewportKeyboardLayoutId }
            ?: defaultViewportKeyboardLayout
    }

    LaunchedEffect(keyboardFamily, viewportKeyboardLayoutId) {
        prefs.setViewportKeyboardLayoutId(keyboardFamily, viewportKeyboardLayoutId)
    }

    // --- Camera state ---
    fun cameraPrefix(side: String) =
        if (viewportKeyboardLayoutId == "apple2e") side
        else "${viewportKeyboardLayoutId}_$side"

    var leftKeyboardCamera by remember(viewportKeyboardLayoutId) {
        mutableStateOf(prefs.loadCamera(cameraPrefix("left"), 0f))
    }
    var rightKeyboardCamera by remember(viewportKeyboardLayoutId) {
        mutableStateOf(prefs.loadCamera(cameraPrefix("right"), 1f))
    }
    var gameViewportScale by remember { mutableStateOf(prefs.gameViewportScale) }
    var gameViewportUnlocked by remember { mutableStateOf(false) }

    var leftCameraInitialized by remember(viewportKeyboardLayoutId) { mutableStateOf(false) }
    LaunchedEffect(viewportKeyboardLayoutId, leftKeyboardCamera) {
        if (!leftCameraInitialized) { leftCameraInitialized = true; return@LaunchedEffect }
        kotlinx.coroutines.delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.saveCamera(cameraPrefix("left"), leftKeyboardCamera)
    }
    var rightCameraInitialized by remember(viewportKeyboardLayoutId) { mutableStateOf(false) }
    LaunchedEffect(viewportKeyboardLayoutId, rightKeyboardCamera) {
        if (!rightCameraInitialized) { rightCameraInitialized = true; return@LaunchedEffect }
        kotlinx.coroutines.delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.saveCamera(cameraPrefix("right"), rightKeyboardCamera)
    }
    LaunchedEffect(gameViewportScale) {
        kotlinx.coroutines.delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.gameViewportScale = gameViewportScale
    }

    // --- UI state ---
    var showDiskLibrary by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    /** Clipboard text waiting in the PASTE preview dialog. */
    var pasteText by remember { mutableStateOf<String?>(null) }
    var showBookmarks by remember { mutableStateOf(false) }
    var bookmarks by remember { mutableStateOf(emulatorViewModel.bookmarkManager.getAll()) }

    var inputMode by remember { mutableStateOf(InputMode.VIEWPORT_KEYBOARD) }
    var restoringBookmark by remember { mutableStateOf(false) }

    fun launchFromBookmark(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String> = emptyList()
    ) {
        // Restore model FIRST so keyboard family is correct before profile activation
        val restoredModel = bookmark.appleModelId?.let { com.pocket6502.core.AppleModel.fromNativeIdOrDefault(it) }
        val restoredFamily = restoredModel?.keyboardFamily ?: keyboardFamily
        // Only when the family really changes: the family effect then keeps
        // the restored CUSTOM mode once instead of resetting it. Left set
        // without a change, it would wrongly skip the next real reset.
        restoringBookmark = restoredFamily != keyboardFamily
        restoredModel?.let { emulatorViewModel.setAppleModelForRestore(it.nativeId) }
        val restoredMode = bookmark.inputMode?.let {
            try { InputMode.valueOf(it) } catch (_: Exception) { null }
        }
        if (restoredMode == InputMode.CUSTOM && bookmark.profileId != null) {
            customProfilesViewModel.activateProfileById(restoredFamily, bookmark.profileId)
            inputMode = InputMode.CUSTOM
        } else if (restoredMode != null) {
            inputMode = restoredMode
        }
        bookmark.viewportScale?.let { gameViewportScale = it }
        emulatorViewModel.launchBookmark(bookmark, allowRollback, confirmedMissing)
        bookmarks = emulatorViewModel.bookmarkManager.getAll()
    }

    // A bookmark launch in progress: checking disks, or waiting for the
    // disk confirmation. The emulator stays paused throughout.
    var preparingBookmark by remember { mutableStateOf(false) }
    var pendingRollback by remember {
        mutableStateOf<Pair<GameBookmark, EmulatorViewModel.BookmarkLaunchCheck.NeedsConfirmation>?>(null)
    }

    fun requestBookmarkLaunch(bookmark: GameBookmark) {
        preparingBookmark = true
        coroutineScope.launch {
            try {
                when (val check = emulatorViewModel.prepareBookmarkLaunch(bookmark)) {
                    EmulatorViewModel.BookmarkLaunchCheck.Ready ->
                        launchFromBookmark(bookmark, allowRollback = false)
                    is EmulatorViewModel.BookmarkLaunchCheck.NeedsConfirmation ->
                        pendingRollback = bookmark to check
                    is EmulatorViewModel.BookmarkLaunchCheck.Error ->
                        android.widget.Toast.makeText(
                            context, check.message, android.widget.Toast.LENGTH_LONG
                        ).show()
                }
            } finally {
                preparingBookmark = false
            }
        }
    }

    // --- EXPORT DISKS (save states screen) ---
    var exportingDisks by remember { mutableStateOf(false) }
    var pendingReplace by remember {
        mutableStateOf<Pair<GameBookmark, SaveStateDiskExporter.Check.Ready>?>(null)
    }
    var exportProblem by remember { mutableStateOf<String?>(null) }

    suspend fun runDiskExport(items: List<SaveStateDiskExporter.Item>) {
        when (val result = emulatorViewModel.exportDisks(items)) {
            is SaveStateDiskExporter.Result.Saved -> android.widget.Toast.makeText(
                context,
                if (result.count == 1) "Saved 1 disk to your folder"
                else "Saved ${result.count} disks to your folder",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            is SaveStateDiskExporter.Result.Problem -> exportProblem = result.message
        }
        // The disk library re-lists its folder when opened, so new files show there.
    }

    var modeBeforeFullKeyboard by remember { mutableStateOf(InputMode.VIEWPORT_KEYBOARD) }
    var keyboardOpacityIndex by remember { mutableStateOf(prefs.fullKeyboardOpacityIndex) }
    var targetDrive by remember { mutableStateOf(1) }

    // --- Custom profile state ---
    val customState by customProfilesViewModel.state.collectAsState()
    // Keep the session save's copy of the controls current.
    SideEffect {
        emulatorViewModel.setSessionControls(customState.activeProfileId, inputMode.name, gameViewportScale)
    }
    val customProfiles = customState.profiles
    val customProfile = customState.activeProfile
    val customEditor = customState.editor
    val editorKeyboardLayout = customEditor?.let { editor ->
        allViewportKeyboardLayouts.firstOrNull { it.keyboardFamily == editor.family }
    } ?: viewportKeyboardLayout
    val customDraft = customEditor?.draft ?: customProfile ?: CustomInputProfile()
    val customEditing = customEditor != null
    val customError = (customState.dialog as? CustomProfileDialog.Error)?.message.orEmpty()
    val customProfileLoaded = customState.initialized &&
        !customState.loading && customState.family == keyboardFamily
    val customSaving = customState.saving
    val showProfileManager = customState.destination is CustomProfileDestination.Manager

    LaunchedEffect(keyboardFamily) {
        if (restoringBookmark) {
            restoringBookmark = false
        } else if (inputMode == InputMode.CUSTOM) {
            inputMode = InputMode.VIEWPORT_KEYBOARD
        }
        customProfilesViewModel.loadFamily(keyboardFamily)
    }
    LaunchedEffect(customState.destination, customState.activeProfileId, customProfileLoaded) {
        when (customState.destination) {
            is CustomProfileDestination.Editor -> inputMode = InputMode.CUSTOM
            CustomProfileDestination.Gameplay -> {
                if (customProfileLoaded && customProfile == null && inputMode == InputMode.CUSTOM) {
                    inputMode = InputMode.VIEWPORT_KEYBOARD
                }
            }
            is CustomProfileDestination.Manager -> Unit
        }
    }

    fun activateCustomMode() {
        if (!customProfileLoaded) return
        val active = customProfile
        if (active == null) {
            customProfilesViewModel.beginNameAction(
                action = ProfileNameAction.NEW,
                returnTo = EditorReturnTarget.Gameplay
            )
        } else {
            cancelCustomInput()
            inputMode = InputMode.CUSTOM
            customProfilesViewModel.useProfile(active.id)
        }
    }

    fun editCustomProfile() {
        if (!customProfileLoaded || customProfile == null) return
        cancelCustomInput()
        inputMode = InputMode.CUSTOM
        customProfilesViewModel.editActiveProfile(EditorReturnTarget.Gameplay)
    }

    // --- Disk folder state ---
    var diskFolderUri by remember { mutableStateOf(prefs.diskFolderUri) }
    var diskFolderFiles by remember { mutableStateOf<List<FolderEntry>>(emptyList()) }
    var diskFolderSubdirs by remember { mutableStateOf<List<FolderEntry>>(emptyList()) }
    var browseStack by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var currentBrowseFolder by remember { mutableStateOf<DocumentFile?>(null) }
    // Names of the subfolders from the disk folder down to currentBrowseFolder,
    // so a loaded disk remembers where it lives (for EXPORT DISKS).
    var browsePath by remember { mutableStateOf<List<String>>(emptyList()) }

    // Listing a folder is a slow cross-process query, so it runs on IO. Only
    // the newest request's result is shown if the user navigates quickly.
    var browseGeneration by remember { mutableStateOf(0) }
    // The game grid's cards for the folder being browsed.
    val gameLibrary = remember { GameLibrary(context.applicationContext, coroutineScope) }

    /** Lists [folder] for the plain list, with one query (FolderLister). */
    fun refreshBrowseFolder(folder: DocumentFile?, reopenCards: Boolean = true) {
        currentBrowseFolder = folder
        val generation = ++browseGeneration
        val tree = diskFolderUri
        val folderId = folder?.let(FolderLister::documentId)
        if (reopenCards) {
            gameLibrary.open(
                if (tree != null && folderId != null) GameLibrary.Folder(tree, folderId, browsePath) else null
            )
        }
        if (folder == null || tree == null || folderId == null) {
            diskFolderFiles = emptyList()
            diskFolderSubdirs = emptyList()
            return
        }
        coroutineScope.launch {
            val extensions = DiskSlotManager.SUPPORTED_EXTENSIONS
            val (subdirs, files) = withContext(Dispatchers.IO) {
                val entries = FolderLister.list(context, tree, folderId).orEmpty()
                val dirs = entries.filter { it.isDirectory }.sortedBy { it.name.lowercase() }
                val disks = entries.filter { !it.isDirectory && it.extension in extensions }
                    .sortedBy { it.name.lowercase() }
                dirs to disks
            }
            if (generation != browseGeneration) return@launch
            diskFolderSubdirs = subdirs
            diskFolderFiles = files
        }
    }

    fun refreshDiskFolder(uri: Uri?) {
        if (uri == null) {
            currentBrowseFolder = null; diskFolderFiles = emptyList(); diskFolderSubdirs = emptyList()
            return
        }
        browseStack = emptyList()
        browsePath = emptyList()
        refreshBrowseFolder(DocumentFile.fromTreeUri(context, uri))
    }

    LaunchedEffect(diskFolderUri) { refreshDiskFolder(diskFolderUri) }

    // --- Quick disk swap (tapping D1 / D2 on the toolbar) ---
    var quickSwap by remember { mutableStateOf<QuickSwapMenu?>(null) }

    fun openDiskBrowserFor(drive: Int) {
        cancelCustomInput()
        targetDrive = drive
        refreshBrowseFolder(currentBrowseFolder)
        gameLibrary.browserOpened()
        showDiskLibrary = true
    }

    fun onDriveTap(drive: Int) {
        val folderPath = emulatorViewModel.diskSlots.folderPath(drive)
        val root = diskFolderUri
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
                emulatorViewModel.setPaused(EmulatorViewModel.PauseReason.MENU, true)
                quickSwap = menu
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && showDiskLibrary) {
                // The plain list is re-read; the cards only make their cheap
                // "did the folder change?" check (DISK_BROWSER_DESIGN.md section 9).
                refreshBrowseFolder(currentBrowseFolder, reopenCards = false)
                gameLibrary.folder?.let(gameLibrary::open)
            }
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
            diskFolderUri = treeUri
            prefs.diskFolderUri = treeUri
            refreshDiskFolder(treeUri)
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
    fun importCustomProfile(uri: Uri) {
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readLimitedText(1_048_576)
                    } ?: error("Could not open profile")
                    CustomInputProfileStore.parseExport(json)
                }
            }
            result.onSuccess { (family, imported) ->
                val targetFamily = if (showProfileManager) customState.family else keyboardFamily
                if (family != targetFamily) {
                    customProfilesViewModel.showError(
                        "This file contains an ${family.displayName()} profile. " +
                            "Open the ${family.displayName()} tab in PROFILES, then import it again."
                    )
                } else {
                    customProfilesViewModel.beginNameAction(
                        action = ProfileNameAction.IMPORT, imported = imported
                    )
                }
            }.onFailure {
                customProfilesViewModel.showError("Could not import profile: ${it.message}")
            }
        }
    }

    val importProfileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let(::importCustomProfile) }

    val activity = context as? MainActivity
    val incomingProfileUri = activity?.incomingProfileUri
    LaunchedEffect(incomingProfileUri, customProfileLoaded) {
        if (incomingProfileUri != null && customProfileLoaded) {
            activity.consumeIncomingProfileUri()
            importCustomProfile(incomingProfileUri)
        }
    }

    fun shareCustomProfile(sharing: CustomInputProfile) {
        val profileFamily = customState.family
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val directory = File(context.cacheDir, "shared_profiles").apply { mkdirs() }
                    directory.listFiles()?.forEach { it.delete() }
                    val safeName = sharing.name.lowercase()
                        .replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "custom" }
                    val file = File(directory, "pocket6502-$safeName.pocket6502profile")
                    file.writeText(
                        CustomInputProfileStore.encodeExport(profileFamily, sharing).toString(2)
                    )
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            result.onSuccess { uri ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = CUSTOM_PROFILE_MIME_TYPE
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri(sharing.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "Share custom profile"))
            }.onFailure {
                customProfilesViewModel.showError("Could not share profile: ${it.message}")
            }
        }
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
    // Resize mode only applies outside full-keyboard mode (matches the viewport gesture guard).
    val resizingViewport = gameViewportUnlocked && inputMode != InputMode.FULL_KEYBOARD
    val shouldPauseForCustomUi =
        customState.shouldPauseEmulator || showDiskLibrary || emuState.showRomSetup ||
            showAbout || showBookmarks || resizingViewport ||
            preparingBookmark || pendingRollback != null ||
            emuState.errorMsg.isNotEmpty() || pasteText != null
    LaunchedEffect(shouldPauseForCustomUi) {
        emulatorViewModel.setPaused(EmulatorViewModel.PauseReason.UI, shouldPauseForCustomUi)
    }
    DisposableEffect(context) {
        onDispose {
            // This screen's dialogs and menu are gone with it.
            emulatorViewModel.setPaused(EmulatorViewModel.PauseReason.UI, false)
            emulatorViewModel.setPaused(EmulatorViewModel.PauseReason.MENU, false)
            keyInputHandler.cancelAll()
        }
    }

    // --- Layout calculation ---
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Pocket6502Colors.Background)
    ) {
        val screenWidthDp = maxWidth
        val screenHeightDp = maxHeight
        val toolbarHeight = Pocket6502Constants.TOOLBAR_HEIGHT
        val availableHeight = screenHeightDp - toolbarHeight
        val viewportAspect = Pocket6502Constants.VIEWPORT_WIDTH.toFloat() / Pocket6502Constants.VIEWPORT_HEIGHT.toFloat()
        val maxGameHeight = minOf(availableHeight, screenWidthDp / viewportAspect)
        val gameViewportHeight = maxGameHeight * gameViewportScale
        val gameViewportWidth = gameViewportHeight * viewportAspect
        val fullKeyboardMode = inputMode == InputMode.FULL_KEYBOARD
        val displayedGameHeight = if (fullKeyboardMode) {
            minOf(screenHeightDp, screenWidthDp / viewportAspect)
        } else gameViewportHeight
        val displayedGameWidth = displayedGameHeight * viewportAspect
        val displayedToolbarHeight = if (fullKeyboardMode) 0.dp else toolbarHeight
        val stripWidth = if (fullKeyboardMode) 0.dp
        else ((screenWidthDp - gameViewportWidth) / 2).coerceAtLeast(0.dp)
        val centerWidth = if (fullKeyboardMode) screenWidthDp else gameViewportWidth
        val activeKeyboardActions = keyInputHandler.activeKeyboardActions

        Box(modifier = Modifier.fillMaxSize()) {
        if (!(inputMode == InputMode.CUSTOM && customEditing)) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left strip
                if (inputMode == InputMode.CUSTOM && customProfile != null) {
                    CustomInputStrip(
                        profile = customProfile,
                        side = CustomSide.LEFT,
                        onKeyDown = keyInputHandler::pressKey,
                        onKeyUp = keyInputHandler::releaseKey,
                        onPaddleButtonChange = keyInputHandler::setPaddleButtonMaskSource,
                        onPaddleAxesChange = keyInputHandler::setPaddleAxesSource,
                        onPaddleAxesRelease = keyInputHandler::releasePaddleAxesSource,
                        cancellationKey = customInputEpoch,
                        modifier = Modifier.width(stripWidth).clipToBounds()
                    )
                } else {
                    ViewportKeyboard(
                        side = KeyboardViewportSide.LEFT,
                        layout = viewportKeyboardLayout,
                        camera = leftKeyboardCamera,
                        activeActions = activeKeyboardActions,
                        onCameraChange = { leftKeyboardCamera = it },
                        onKeyDown = keyInputHandler::pressKey,
                        onKeyUp = keyInputHandler::releaseKey,
                        cancellationKey = customInputEpoch,
                        modifier = Modifier.width(stripWidth).clipToBounds()
                    )
                }

                // Center viewport + toolbar
                Box(
                    modifier = Modifier
                        .width(centerWidth)
                        .fillMaxHeight()
                        .background(Color.Black)
                        .padding(vertical = ((screenHeightDp - displayedGameHeight - displayedToolbarHeight) / 2))
                ) {
                    Column(
                        modifier = Modifier
                            .width(displayedGameWidth)
                            .height(displayedGameHeight + displayedToolbarHeight)
                            .align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Emulator viewport
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(displayedGameHeight)
                                .border(
                                    width = if (gameViewportUnlocked && !fullKeyboardMode) 2.dp else 0.dp,
                                    color = Pocket6502Colors.Warning
                                )
                                .pointerInput(gameViewportUnlocked, fullKeyboardMode) {
                                    if (gameViewportUnlocked && !fullKeyboardMode) {
                                        detectTransformGestures { _, _, zoom, _ ->
                                            gameViewportScale = (gameViewportScale * zoom).coerceIn(Pocket6502Constants.VIEWPORT_SCALE_RANGE)
                                        }
                                    }
                                }
                        ) {
                            EmulatorSurfaceView(
                                surfaceState = surfaceState,
                                modifier = Modifier.fillMaxSize()
                            )
                            emuState.paste?.let { paste ->
                                PasteProgressBar(
                                    paste = paste,
                                    onCancel = emulatorViewModel::cancelPaste,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                            if (gameViewportUnlocked && !fullKeyboardMode) {
                                Row(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ViewportControlButton("FIT") { gameViewportScale = 1f }
                                    ViewportLockControl(locked = false) { gameViewportUnlocked = false }
                                }
                            }
                        }

                        // Toolbar
                        AnimatedVisibility(
                            visible = !fullKeyboardMode,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            EmulatorToolbar(
                                emuState = emuState,
                                inputMode = inputMode,
                                customProfileLoaded = customProfileLoaded,
                                customProfile = customProfile,
                                customEditing = customEditing,
                                customSaving = customSaving,
                                onReset = {
                                    cancelCustomInput()
                                    emulatorViewModel.resetOrBoot()
                                },
                                onSelectSpeed = emulatorViewModel::selectSpeed,
                                onSetAudioMuted = emulatorViewModel::setAudioMuted,
                                onSelectSpeakerVolume = emulatorViewModel::selectSpeakerVolume,
                                onSelectMockingboardVolume = emulatorViewModel::selectMockingboardVolume,
                                onSelectModel = { modelId ->
                                    cancelCustomInput()
                                    emulatorViewModel.selectAppleModel(modelId)
                                },
                                onShowRoms = {
                                    emulatorViewModel.showRomSetup()
                                },
                                onBookmark = {
                                    val profileId = customState.activeProfileId
                                    val modeName = inputMode.name
                                    val scale = gameViewportScale
                                    coroutineScope.launch {
                                        val result = emulatorViewModel.bookmarkCurrentGame(profileId, modeName, scale)
                                        if (result !is EmulatorViewModel.BookmarkResult.Error) {
                                            bookmarks = withContext(Dispatchers.IO) {
                                                emulatorViewModel.bookmarkManager.getAll()
                                            }
                                        }
                                        android.widget.Toast.makeText(
                                            context, result.message,
                                            if (result is EmulatorViewModel.BookmarkResult.Error) android.widget.Toast.LENGTH_LONG
                                            else android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                onPlay = {
                                    bookmarks = emulatorViewModel.bookmarkManager.getAll()
                                    showBookmarks = true
                                },
                                onSetPicture = {
                                    // SET AS PICTURE (DISK_BROWSER_DESIGN.md section 7): the
                                    // screen now becomes the picture of the running game's card:
                                    // the game last booted, not whatever disk was swapped into D1.
                                    val tree = diskFolderUri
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
                                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onDiskLibrary = {
                                    cancelCustomInput()
                                    refreshBrowseFolder(currentBrowseFolder)
                                    gameLibrary.browserOpened()
                                    showDiskLibrary = true
                                },
                                onInputSplit = {
                                    cancelCustomInput()
                                    inputMode = InputMode.VIEWPORT_KEYBOARD
                                },
                                onInputFull = {
                                    cancelCustomInput()
                                    modeBeforeFullKeyboard = inputMode
                                    inputMode = InputMode.FULL_KEYBOARD
                                },
                                onInputCustom = { activateCustomMode() },
                                onEditCustom = { editCustomProfile() },
                                onSaveCustom = { customProfilesViewModel.saveEditor() },
                                onProfiles = {
                                    cancelCustomInput()
                                    customProfilesViewModel.openManager()
                                },
                                onViewportToggle = { gameViewportUnlocked = !gameViewportUnlocked },
                                onViewportMax = { gameViewportScale = 1f },
                                onSelectVideoMode = emulatorViewModel::selectVideoMode,
                                onSelectVideoShader = emulatorViewModel::selectVideoShader,
                                onShaderSettingChange = emulatorViewModel::setShaderSettingPercent,
                                onResetShaderSettings = emulatorViewModel::resetShaderSettings,
                                onAbout = { showAbout = true },
                                onMenuOpen = { emulatorViewModel.setPaused(EmulatorViewModel.PauseReason.MENU, true) },
                                onMenuClose = { emulatorViewModel.setPaused(EmulatorViewModel.PauseReason.MENU, false) },
                                gameViewportUnlocked = gameViewportUnlocked,
                                toolbarHeight = toolbarHeight,
                                onSetHapticsEnabled = emulatorViewModel::setHapticsEnabled,
                                onSetHapticStrength = emulatorViewModel::setHapticStrength,
                                onSetHapticLength = emulatorViewModel::setHapticLength,
                                onTestHaptic = emulatorViewModel::testHaptic,
                                onPaste = {
                                    val clipboard = context.getSystemService(
                                        android.content.ClipboardManager::class.java
                                    )
                                    val text = clipboard?.primaryClip
                                        ?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)
                                        ?.coerceToText(context)
                                        ?.toString()
                                    if (text.isNullOrEmpty()) {
                                        android.widget.Toast.makeText(
                                            context, "The clipboard has no text to paste.",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        pasteText = text
                                    }
                                },
                                quickSwap = quickSwap,
                                onDriveTap = { drive -> onDriveTap(drive) },
                                onQuickSwapPick = { disk ->
                                    val drive = quickSwap?.drive ?: return@EmulatorToolbar
                                    quickSwap = null
                                    emulatorViewModel.loadDiskFromUri(disk.uri, disk.name, drive, disk.folderPath)
                                },
                                onQuickSwapBrowse = { drive ->
                                    quickSwap = null
                                    openDiskBrowserFor(drive)
                                },
                                onQuickSwapDismiss = { quickSwap = null }
                            )
                        }
                    }
                }

                // Right strip
                if (inputMode == InputMode.CUSTOM && customProfile != null) {
                    CustomInputStrip(
                        profile = customProfile,
                        side = CustomSide.RIGHT,
                        onKeyDown = keyInputHandler::pressKey,
                        onKeyUp = keyInputHandler::releaseKey,
                        onPaddleButtonChange = keyInputHandler::setPaddleButtonMaskSource,
                        onPaddleAxesChange = keyInputHandler::setPaddleAxesSource,
                        onPaddleAxesRelease = keyInputHandler::releasePaddleAxesSource,
                        cancellationKey = customInputEpoch,
                        modifier = Modifier.width(stripWidth).clipToBounds()
                    )
                } else {
                    ViewportKeyboard(
                        side = KeyboardViewportSide.RIGHT,
                        layout = viewportKeyboardLayout,
                        camera = rightKeyboardCamera,
                        activeActions = activeKeyboardActions,
                        onCameraChange = { rightKeyboardCamera = it },
                        onKeyDown = keyInputHandler::pressKey,
                        onKeyUp = keyInputHandler::releaseKey,
                        cancellationKey = customInputEpoch,
                        modifier = Modifier.width(stripWidth).clipToBounds()
                    )
                }
            }
        }
        SlideOverlay(visible = inputMode == InputMode.CUSTOM && customEditing) {
            val editorFamily = customEditor?.family ?: keyboardFamily
            val editorLayout = customEditor?.let { editor ->
                allViewportKeyboardLayouts.firstOrNull { it.keyboardFamily == editor.family }
            } ?: viewportKeyboardLayout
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
                modifier = Modifier.fillMaxSize()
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
                cancelCustomInput()
                inputMode = InputMode.CUSTOM
                customProfilesViewModel.useProfile(profile.id)
            },
            onNew = { customProfilesViewModel.beginNameAction(ProfileNameAction.NEW) },
            onDuplicate = { profile ->
                customProfilesViewModel.beginNameAction(ProfileNameAction.DUPLICATE, sourceId = profile.id)
            },
            onRename = { profile ->
                customProfilesViewModel.beginNameAction(ProfileNameAction.RENAME, sourceId = profile.id)
            },
            onDelete = { profile -> customProfilesViewModel.requestDelete(profile.id) },
            onShare = ::shareCustomProfile,
            onImport = {
                activity?.markPickerOpening()
                importProfileLauncher.launch(
                    arrayOf(CUSTOM_PROFILE_MIME_TYPE, "application/json", "text/plain", "application/octet-stream")
                )
            },
            onDismiss = customProfilesViewModel::dismissManager,
            onFamilySelect = customProfilesViewModel::selectManagerFamily,
            onSelect = customProfilesViewModel::selectManagerProfile,
            onSearchOpen = customProfilesViewModel::openManagerSearch,
            onSearchQueryChange = customProfilesViewModel::updateManagerSearchQuery,
            onFilter = customProfilesViewModel::applyManagerFilter,
            onClearFilter = customProfilesViewModel::clearManagerFilter
        )
    }

    // Custom-profile dialogs (naming, deleting, discarding edits, errors)
    CustomProfileDialogs(
        state = customState,
        viewModel = customProfilesViewModel,
        onDiscard = { cancelCustomInput() }
    )

    // Disk Library overlay
    SlideOverlay(visible = showDiskLibrary) {
        val hdExtensions = DiskSlotManager.HD_EXTENSIONS
        val filteredFiles = remember(diskFolderFiles, targetDrive) {
            if (targetDrive == DiskSlotManager.DRIVE_HD) {
                diskFolderFiles.filter { it.extension in hdExtensions }
            } else {
                diskFolderFiles.filter { it.extension !in hdExtensions }
            }
        }
        fun openSubfolder(name: String, documentId: String) {
            val tree = diskFolderUri ?: return
            val sub = DocumentFile.fromTreeUri(context, DocumentsContract.buildDocumentUriUsingTree(tree, documentId))
                ?: return
            currentBrowseFolder?.let { browseStack = browseStack + it }
            browsePath = browsePath + name
            refreshBrowseFolder(sub)
        }
        fun goBack() {
            if (browseStack.isNotEmpty()) {
                val parent = browseStack.last()
                browseStack = browseStack.dropLast(1)
                browsePath = browsePath.dropLast(1)
                refreshBrowseFolder(parent)
            }
        }
        DisposableEffect(Unit) { onDispose { gameLibrary.release() } }
        DiskLibrary(
            diskFolderFiles = filteredFiles,
            diskFolderSubdirs = diskFolderSubdirs,
            canGoBack = browseStack.isNotEmpty(),
            downloadFolder = currentBrowseFolder,
            currentDiskPath = emuState.currentDiskPath,
            currentDisk2Path = emuState.currentDisk2Path,
            currentHdPath = emuState.currentHdPath,
            hasDiskFolder = diskFolderUri != null,
            targetDrive = targetDrive,
            onTargetDriveChange = { targetDrive = it },
            onSelectDocument = { doc ->
                val folderPath = (browsePath + doc.name).takeIf { parts -> parts.none(String::isEmpty) }?.joinToString("/")
                emulatorViewModel.loadDiskFromUri(doc.uri, doc.name, targetDrive, folderPath)
            },
            onNavigateInto = { folder -> openSubfolder(folder.name, folder.documentId) },
            onNavigateBack = { goBack() },
            onEjectDrive = { drive -> emulatorViewModel.ejectDrive(drive) },
            onSetFolder = {
                activity?.markPickerOpening()
                folderLauncher.launch(null)
            },
            onRefreshFolder = {
                // The Asimov Library saved a file: the list re-reads; the
                // cards add the new disks without an UPDATE (section 9).
                refreshBrowseFolder(currentBrowseFolder, reopenCards = false)
                coroutineScope.launch {
                    val tree = diskFolderUri ?: return@launch
                    val folderId = currentBrowseFolder?.let(FolderLister::documentId) ?: return@launch
                    val entries = withContext(Dispatchers.IO) { FolderLister.list(context, tree, folderId) }.orEmpty()
                    val known = gameLibrary.files.keys
                    entries.filter { !it.isDirectory && it.name !in known }
                        .forEach { gameLibrary.addDownloaded(it.name, it.documentId) }
                }
            },
            onDismiss = {
                showDiskLibrary = false
            },
            gameGrid = { modifier, onShowList ->
                GameLibraryPane(
                    library = gameLibrary,
                    canGoBack = browseStack.isNotEmpty(),
                    currentDiskPath = emuState.currentDiskPath,
                    currentDisk2Path = emuState.currentDisk2Path,
                    currentHdPath = emuState.currentHdPath,
                    machineRunning = emuState.emuRunning,
                    runningGame = emuState.runningGame,
                    targetDrive = targetDrive,
                    actions = LibraryActions(
                        onOpenSubfolder = { sub -> openSubfolder(sub.name, sub.documentId) },
                        onBack = { goBack() },
                        onInsert = { uri, name, path, drive ->
                            emulatorViewModel.loadDiskFromUri(uri, name, drive, path.joinToString("/"))
                        },
                        onEject = { drive -> emulatorViewModel.ejectDrive(drive) },
                        onBoot = { game, uri, name, path, saveFirst ->
                            coroutineScope.launch {
                                if (saveFirst) {
                                    val result = emulatorViewModel.bookmarkCurrentGame(
                                        customState.activeProfileId, inputMode.name, gameViewportScale
                                    )
                                    android.widget.Toast.makeText(context, result.message, android.widget.Toast.LENGTH_SHORT).show()
                                    if (result is EmulatorViewModel.BookmarkResult.Error) return@launch
                                }
                                // Keep only drives holding disks of this same game.
                                val names = game.presentDisks.map { it.fileName }.toSet()
                                val keep = buildSet {
                                    if (emuState.currentDiskPath in names) add(DiskSlotManager.DRIVE_1)
                                    if (emuState.currentDisk2Path in names) add(DiskSlotManager.DRIVE_2)
                                    if (emuState.currentHdPath in names) add(DiskSlotManager.DRIVE_HD)
                                }
                                emulatorViewModel.bootDisk(
                                    uri, name, path.joinToString("/"), game.isHardDisk, keep,
                                    title = game.fullTitle, gameDisks = game.disks.map { it.fileName }.toSet()
                                )
                                showDiskLibrary = false
                            }
                        },
                        onShowSaves = { game ->
                            val names = game.presentDisks.map { it.fileName }.toSet()
                            bookmarks = emulatorViewModel.bookmarkManager.getAll().filter { b ->
                                b.diskName in names || b.disk2Name in names || b.hdName in names ||
                                    b.bootDisk in names
                            }
                            showBookmarks = true
                        },
                        onShowList = onShowList,
                        onDismiss = { showDiskLibrary = false }
                    ),
                    modifier = modifier
                )
            }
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

    // Full keyboard overlay
    SlideOverlay(visible = inputMode == InputMode.FULL_KEYBOARD) {
        FullKeyboardOverlay(
            keyboardFamily = keyboardFamily,
            onKeyDown = keyInputHandler::pressKey,
            onKeyUp = keyInputHandler::releaseKey,
            cancellationKey = customInputEpoch,
            onDismiss = {
                cancelCustomInput()
                inputMode = modeBeforeFullKeyboard
            },
            ctrlActive = keyInputHandler.ctrlActive,
            shiftActive = keyInputHandler.activeShiftKeys.isNotEmpty(),
            capsActive = keyInputHandler.capsLockActive,
            opacityIndex = keyboardOpacityIndex,
            onOpacityChange = { nextIndex ->
                keyboardOpacityIndex = nextIndex
                prefs.fullKeyboardOpacityIndex = nextIndex
            }
        )
    }

    // About overlay
    SlideOverlay(visible = showAbout) {
        AboutOverlay(onClose = { showAbout = false })
    }

    SlideOverlay(visible = showBookmarks) {
        BookmarksOverlay(
            bookmarks = bookmarks,
            onLaunch = { bookmark ->
                // Pause before the overlay closes so the check below sees
                // disks the game can't change underneath it.
                preparingBookmark = true
                showBookmarks = false
                coroutineScope.launch {
                    delay(300)
                    requestBookmarkLaunch(bookmark)
                }
            },
            onExportDisks = { bookmark ->
                if (exportingDisks) return@BookmarksOverlay
                exportingDisks = true
                coroutineScope.launch {
                    try {
                        when (val check = emulatorViewModel.checkDiskExport(bookmark)) {
                            is SaveStateDiskExporter.Check.Problem -> exportProblem = check.message
                            is SaveStateDiskExporter.Check.Ready ->
                                if (check.existing.isEmpty()) runDiskExport(check.items)
                                else pendingReplace = bookmark to check
                        }
                    } finally {
                        exportingDisks = false
                    }
                }
            },
            onDelete = { bookmark ->
                emulatorViewModel.bookmarkManager.delete(bookmark.id)
                bookmarks = emulatorViewModel.bookmarkManager.getAll()
            },
            onClose = { showBookmarks = false }
        )
    }

    // RESUME? after the app was closed. Not over ROM setup: that comes first.
    emuState.resumeOffer?.takeIf { !emuState.showRomSetup }?.let { session ->
        ResumeDialog(
            session = session,
            onResume = {
                emulatorViewModel.consumeResumeOffer()
                requestBookmarkLaunch(session)
            },
            onStartFresh = emulatorViewModel::discardSession
        )
    }

    pendingRollback?.let { (bookmark, check) ->
        BookmarkDiskDialog(
            savedAt = bookmark.createdAt ?: bookmark.lastPlayed,
            changed = check.changed,
            missing = check.missing,
            onConfirm = {
                pendingRollback = null
                launchFromBookmark(bookmark, allowRollback = true, confirmedMissing = check.missing)
            },
            onDismiss = { pendingRollback = null }
        )
    }

    pendingReplace?.let { (bookmark, check) ->
        ReplaceDiskFilesDialog(
            savedAt = bookmark.createdAt ?: bookmark.lastPlayed,
            existing = check.existing,
            onConfirm = {
                pendingReplace = null
                coroutineScope.launch { runDiskExport(check.items) }
            },
            onDismiss = { pendingReplace = null }
        )
    }

    exportProblem?.let { message ->
        MessageDialog(message = message, onDismiss = { exportProblem = null })
    }

    pasteText?.let { text ->
        PasteDialog(
            clipboardText = text,
            uppercaseByDefault =
                emuState.keyboardFamily == com.pocket6502.input.AppleKeyboardFamily.APPLE_II,
            onPaste = { prepared ->
                pasteText = null
                if (!emulatorViewModel.startPaste(prepared)) {
                    android.widget.Toast.makeText(
                        context, "Start the machine first, then paste.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { pasteText = null }
        )
    }

    // Errors and warnings: an OK dialog instead of a line over the game, so
    // long disk names wrap cleanly and the message goes away when read.
    if (emuState.errorMsg.isNotEmpty() && pendingRollback == null) {
        MessageDialog(
            message = emuState.errorMsg,
            onDismiss = emulatorViewModel::dismissError
        )
    }
}

@Composable
private fun MessageDialog(message: String, onDismiss: () -> Unit) {
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            color = Pocket6502Colors.Panel,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            modifier = Modifier.border(
                1.dp,
                Pocket6502Colors.Error,
                androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "PROBLEM",
                    color = Pocket6502Colors.Error,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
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
                    androidx.compose.material3.Button(onClick = onDismiss) {
                        Text("OK", fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplaceDiskFilesDialog(
    savedAt: Long,
    existing: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val savedTime = java.text.SimpleDateFormat("d MMM yyyy 'at' h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(savedAt))
    val single = existing.size == 1
    val text = buildString {
        append(if (single) "This disk file is already in your folder:" else "These disk files are already in your folder:")
        existing.forEach { append("\n  ").append(it) }
        append("\n\n")
        append(
            if (single) {
                "It'll be replaced with the disk from this save state (saved $savedTime). " +
                    "Any newer changes in that file will be lost."
            } else {
                "They'll be replaced with the disks from this save state (saved $savedTime). " +
                    "Any newer changes in those files will be lost."
            }
        )
    }
    // Long names wrap; the message scrolls so the buttons stay on screen.
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = if (single) "REPLACE DISK FILE?" else "REPLACE DISK FILES?",
        content = {
            Text(
                text = text,
                color = Pocket6502Colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier
                    .heightIn(max = maxMessageHeight)
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmLabel = "REPLACE",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
private fun BookmarkDiskDialog(
    savedAt: Long,
    changed: List<String>,
    missing: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val savedTime = java.text.SimpleDateFormat("d MMM yyyy 'at' h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(savedAt))
    fun names(list: List<String>) = list.joinToString(" and ") { "\"$it\"" }
    val paragraphs = mutableListOf<String>()
    if (changed.isNotEmpty()) {
        val single = changed.size == 1
        paragraphs += "This save state was made on $savedTime.\n" +
            "${names(changed)} ${if (single) "has" else "have"} changed since then."
        paragraphs += if (single) {
            "Loading it will replace the disk with the copy from the saved-state. " +
                "Any newer changes on the disk will be lost."
        } else {
            "Loading it will replace the disks with the copies from the saved-state. " +
                "Any newer changes on the disks will be lost."
        }
    }
    if (missing.isNotEmpty()) {
        val single = missing.size == 1
        paragraphs += "${names(missing)} ${if (single) "is" else "are"} no longer in your " +
            "disk folder (moved, renamed or deleted)."
        paragraphs += if (single) {
            "This save state has its own private copy of the disk, so you can still play. " +
                "Anything the game saves to the disk will only be saved to this private copy."
        } else {
            "This save state has its own private copies of the disks, so you can still play. " +
                "Anything the game saves to the disks will only be saved to these private copies."
        }
    }
    val title = when {
        changed.isEmpty() && missing.size == 1 -> "DISK FILE NOT FOUND"
        changed.isEmpty() -> "DISK FILES NOT FOUND"
        missing.isEmpty() && changed.size == 1 -> "ROLL BACK DISK?"
        missing.isEmpty() -> "ROLL BACK DISKS?"
        else -> "CHECK DISKS"
    }
    // Long disk names wrap; the message scrolls so the buttons stay on screen.
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = title,
        content = {
            Text(
                text = paragraphs.joinToString("\n\n"),
                color = Pocket6502Colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier
                    .heightIn(max = maxMessageHeight)
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmLabel = "PROCEED",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
