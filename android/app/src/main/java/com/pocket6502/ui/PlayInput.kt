package com.pocket6502.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pocket6502.core.AppleModel
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.InputMode
import com.pocket6502.core.InputSelection
import com.pocket6502.core.SavedControls
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.core.usesProfile
import com.pocket6502.custominput.BuiltInProfiles
import com.pocket6502.custominput.ControllerMap
import com.pocket6502.custominput.CustomInputProfile
import com.pocket6502.custominput.CustomProfileDestination
import com.pocket6502.custominput.CustomProfilesUiState
import com.pocket6502.custominput.CustomProfilesViewModel
import com.pocket6502.custominput.EditorReturnTarget
import com.pocket6502.custominput.ProfileNameAction
import com.pocket6502.disk.GameBookmark
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.words.WordListChoice
import com.pocket6502.words.WordListSettings

/**
 * How the game is played: the input in use ([InputSelection], every change
 * through its rules) and the touch / controller profile it plays with.
 *
 * INPUT's menu, the profile manager, a controller found, the machine
 * changing and a save state being loaded all change the input; they all go
 * through here. Each change lets go of anything held first, so no key stays
 * down across it. Made by [rememberPlayInput], which also runs its effects.
 */
@Stable
class PlayInput internal constructor(
    selection: MutableState<InputSelection>,
    restoring: MutableState<Boolean>,
    private val profilesState: State<CustomProfilesUiState>,
    private val emulatorFamily: () -> AppleKeyboardFamily,
    private val profiles: CustomProfilesViewModel,
    private val wordLists: WordListSettings,
    private val emulator: EmulatorViewModel
) {
    /** The input in use, with whether FULL's keys are hidden and where a pulled-down keyboard goes back to. */
    var selection by selection
        private set

    /**
     * A save state of another machine is being loaded: the family change it
     * causes keeps the restored input instead of resetting it.
     */
    private var restoringOtherFamily by restoring

    val mode: InputMode get() = selection.mode

    private val profileState get() = profilesState.value

    /** The machine's active profile, if it has one (TOUCHSCREEN's strips, CONTROLLER's buttons). */
    val profile: CustomInputProfile? get() = profileState.activeProfile

    /** This machine's profiles are loaded, so a profile can be used. */
    val profileLoaded: Boolean
        get() = profileState.initialized && !profileState.loading && profileState.family == emulatorFamily()

    /**
     * Controllers play in CONTROLLER and TOUCHSCREEN, with the active
     * profile's buttons or the built-in default. Not with the keyboard pulled
     * down: the mode is FULL then, a deliberate choice to type.
     */
    val controllerMap: ControllerMap?
        get() = if (mode.usesProfile && profileLoaded) {
            profile?.controller ?: ControllerMap.default(emulatorFamily())
        } else {
            null
        }

    /** What a save state (or the session save) keeps of the controls. */
    fun savedControls(viewportScale: Float) = SavedControls(
        profileState.activeProfileId, mode.name, viewportScale, selection.returnMode?.name, wordLists.choice.serialize()
    )

    private fun releaseHeld() = emulator.keyInput.cancelAll()

    private fun change(next: InputSelection) {
        releaseHeld()
        selection = next
    }

    fun chooseSplit() = change(selection.chooseSplit())

    fun chooseFull() = change(selection.chooseFull())

    fun chooseWords() = change(selection.chooseWords())

    /** The toolbar's keyboard button: pull the keys down, hide them, or go back. */
    fun keyboardButton() {
        releaseHeld()
        val next = selection.keyboardButton(profileAvailable = profile != null)
        // Back to CONTROLLER or TOUCHSCREEN: put its profile to use again.
        if (next.mode.usesProfile) profile?.let { profiles.useProfile(it.id) }
        selection = next
    }

    /** INPUT → TOUCHSCREEN: the active profile on the strips, or name a new one when there's none. */
    fun useTouchscreen() {
        if (!profileLoaded) return
        val active = profile
        if (active == null) {
            profiles.beginNameAction(action = ProfileNameAction.NEW, returnTo = EditorReturnTarget.Gameplay)
        } else {
            change(selection.chooseTouchscreen())
            profiles.useProfile(active.id)
        }
    }

    /**
     * INPUT → CONTROLLER (or YES when one is found): the active profile's
     * controller buttons, no touch controls on the strips. The built-in
     * Gamepad profile when this machine has none.
     */
    fun useController() {
        if (!profileLoaded) return
        change(selection.chooseController())
        profiles.useProfile(profile?.id ?: BuiltInProfiles.gamepadId(emulatorFamily()))
    }

    /** "Controller found, use it?" answered. */
    fun answerControllerFound(yes: Boolean) {
        emulator.controllerPrompt.answer(yes)
        if (yes) useController()
    }

    /** The profile manager's USE: CONTROLLER stays CONTROLLER; from SPLIT or FULL, TOUCHSCREEN. */
    fun play(profile: CustomInputProfile) {
        change(selection.playProfile())
        profiles.useProfile(profile.id)
    }

    /** The profile manager's EDIT: opens on the controller view when playing with one. */
    fun edit(profile: CustomInputProfile) {
        val inController = mode == InputMode.CONTROLLER
        change(selection.playProfile())
        profiles.editProfile(profile.id, controllerView = inController)
    }

    /**
     * A save state being loaded: its machine, input, profile and WORDS's word
     * lists come back. The machine first, so the profile and lists are put
     * back for the right keyboard.
     */
    fun restore(bookmark: GameBookmark) {
        val restoredModel = bookmark.appleModelId?.let { AppleModel.fromNativeIdOrDefault(it) }
        val family = emulatorFamily()
        val restoredFamily = restoredModel?.keyboardFamily ?: family
        // Only when the family really changes: left set without a change, it
        // would wrongly skip the next real reset.
        restoringOtherFamily = restoredFamily != family
        restoredModel?.let { emulator.setAppleModelForRestore(it.nativeId) }
        val restored = selection.restored(bookmark.inputMode, bookmark.fullReturnMode)
        // A profile in use, or to go back to from a pulled-down keyboard: bring it back.
        if (restored.usesProfile && bookmark.profileId != null) {
            profiles.activateProfileById(restoredFamily, bookmark.profileId)
        }
        bookmark.wordLists?.let { wordLists.restore(WordListChoice.parse(it), restoredFamily) }
        selection = restored
    }

    /** The machine changed (or the screen started): [familyChanged] from the one before. */
    internal fun machineChanged(family: AppleKeyboardFamily, familyChanged: Boolean) {
        if (restoringOtherFamily) {
            restoringOtherFamily = false
        } else if (familyChanged) {
            selection = selection.familyChanged()
        }
        profiles.loadFamily(family)
    }

    /** The profile screens moved on: an editor plays its profile; a profile gone from gameplay drops it. */
    internal fun profilesChanged() {
        when (profileState.destination) {
            is CustomProfileDestination.Editor -> selection = selection.playProfile()
            CustomProfileDestination.Gameplay -> if (profileLoaded && profile == null) selection = selection.profileMissing()
            is CustomProfileDestination.Manager -> Unit
        }
    }
}

/**
 * The screen's [PlayInput], kept across rotation and launches, with its
 * effects: the choice saved, the machine changing, the profile screens, the
 * controller map and the "controller found" question.
 */
@Composable
fun rememberPlayInput(
    prefs: PreferencesManager,
    emulator: EmulatorViewModel,
    profiles: CustomProfilesViewModel,
    wordLists: WordListSettings,
    family: AppleKeyboardFamily
): PlayInput {
    val selection = rememberSaveable(stateSaver = InputSelectionSaver) { mutableStateOf(prefs.inputSelection) }
    val restoring = rememberSaveable { mutableStateOf(false) }
    val profilesState = profiles.state.collectAsState()
    val currentFamily by rememberUpdatedState(family)
    val play = remember {
        PlayInput(selection, restoring, profilesState, { currentFamily }, profiles, wordLists, emulator)
    }

    LaunchedEffect(play.selection) { prefs.inputSelection = play.selection }

    // The machine the controls were last set up for. Saved, so a rebuilt
    // screen sees the same machine and keeps TOUCHSCREEN instead of resetting.
    var controlsFamily by rememberSaveable { mutableStateOf<AppleKeyboardFamily?>(null) }
    LaunchedEffect(family) {
        val familyChanged = controlsFamily != null && controlsFamily != family
        controlsFamily = family
        play.machineChanged(family, familyChanged)
    }

    val state = profilesState.value
    val loaded = play.profileLoaded
    LaunchedEffect(state.destination, state.activeProfileId, loaded) { play.profilesChanged() }

    SideEffect { emulator.controllerInput.setMap(play.controllerMap) }

    // A controller found (at start-up or plugged in): ask once per controller, ever.
    // Waits for the profiles, so YES has one to use.
    val controllersFound = emulator.controllerInput.foundCount
    LaunchedEffect(controllersFound, loaded) {
        if (!loaded) return@LaunchedEffect
        emulator.controllerPrompt.onFound(
            found = controllersFound,
            connected = emulator.controllerInput.connected.map { it.identity },
            inController = play.mode == InputMode.CONTROLLER
        )
    }
    return play
}

/** Keeps [InputSelection] through rotation and the app being closed in the background. */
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
