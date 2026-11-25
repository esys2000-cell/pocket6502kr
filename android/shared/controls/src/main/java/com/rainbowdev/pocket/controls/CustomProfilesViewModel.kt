package com.rainbowdev.pocket.controls

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rainbowdev.pocket.core.KeyboardCatalog
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.design.FindState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

const val CUSTOM_PROFILE_NAME_MAX_LENGTH = 48

/**
 * Stored as the active profile when the user deleted the one in use: "no
 * profile chosen", as opposed to "never chosen" (no value), which picks the
 * first profile. Never a real ID (IDs can't be empty).
 */
internal const val NO_ACTIVE_PROFILE = ""

enum class ProfileNameAction { NEW, DUPLICATE, RENAME, IMPORT }
sealed interface EditorReturnTarget {
    data object Gameplay : EditorReturnTarget
    data class ProfileManager(
        val manager: CustomProfileDestination.Manager
    ) : EditorReturnTarget
}

sealed interface CustomProfileDestination {
    data object Gameplay : CustomProfileDestination

    data class Manager(
        val family: KeyboardLayout,
        val selectedId: String?,
        /** The FIND box over the list (kept through the editor and back). */
        val find: FindState = FindState()
    ) : CustomProfileDestination

    data class Editor(
        val family: KeyboardLayout,
        val draft: CustomInputProfile,
        val baseline: CustomInputProfile?,
        val returnTo: EditorReturnTarget,
        /** Edited while playing INPUT → CONTROLLER: starts in the CONTROLLER view. */
        val controllerView: Boolean = false
    ) : CustomProfileDestination
}

sealed interface CustomProfileDialog {
    data object None : CustomProfileDialog

    data class Name(
        val action: ProfileNameAction,
        val family: KeyboardLayout,
        val familyEditable: Boolean,
        val template: CustomInputProfile,
        val input: String,
        val returnTo: EditorReturnTarget,
        val error: String = "",
        val conflictId: String? = null,
        /** The editor that follows starts in the CONTROLLER view. */
        val controllerView: Boolean = false,
        /** IMPORT: what reading the file found, told under the name. */
        val notices: ProfileNotices = ProfileNotices.NONE
    ) : CustomProfileDialog

    data class ConfirmDelete(val profileId: String) : CustomProfileDialog
    data class ConfirmDiscard(val returnTo: EditorReturnTarget) : CustomProfileDialog
    /** The pencil was tapped on a built-in profile: offer to make a copy to edit. */
    data class CopyBuiltIn(val profileId: String, val controllerView: Boolean = false) : CustomProfileDialog
    data class Error(val message: String) : CustomProfileDialog
}

data class CustomProfilesUiState(
    val emulatorFamily: KeyboardLayout,
    val family: KeyboardLayout = emulatorFamily,
    val profiles: List<CustomInputProfile> = emptyList(),
    /** IDs of the profiles that ship with the app; they can't be changed. */
    val builtInIds: Set<String> = emptySet(),
    val activeProfileId: String? = null,
    val destination: CustomProfileDestination = CustomProfileDestination.Gameplay,
    val dialog: CustomProfileDialog = CustomProfileDialog.None,
    val initialized: Boolean = false,
    val loading: Boolean = false,
    val saving: Boolean = false
) {
    val activeProfile: CustomInputProfile?
        get() = if (family == emulatorFamily) {
            profiles.firstOrNull { it.id == activeProfileId }
        } else {
            null
        }

    /**
     * The active profile when these are [running]'s profiles, else null.
     * [emulatorFamily] only follows a machine change once its profiles start
     * loading, so the screen asks with the machine it is actually running.
     */
    fun activeProfileFor(running: KeyboardLayout): CustomInputProfile? =
        activeProfile?.takeIf { family == running }

    fun isBuiltIn(profileId: String?): Boolean = profileId != null && profileId in builtInIds

    val editor: CustomProfileDestination.Editor?
        get() = destination as? CustomProfileDestination.Editor

    val shouldPauseEmulator: Boolean
        get() = destination !is CustomProfileDestination.Gameplay ||
            dialog !is CustomProfileDialog.None
}

interface CustomProfilesRepository {
    fun load(family: KeyboardLayout): Result<CustomInputProfileCatalog>
    fun save(family: KeyboardLayout, profile: CustomInputProfile): Result<Unit>
    fun delete(family: KeyboardLayout, profileId: String): Result<Unit>
    fun activeProfileId(family: KeyboardLayout): String?
    fun setActiveProfileId(family: KeyboardLayout, profileId: String?)
}

private class AndroidCustomProfilesRepository(
    private val context: Context,
    private val controls: AppControlsStore,
    private val keyboards: KeyboardCatalog
) : CustomProfilesRepository {
    private val catalog = ProfileCatalog(
        storage = object : ProfileStorage {
            override fun list(family: KeyboardLayout) =
                CustomInputProfileStore.list(context, family)
            override fun save(family: KeyboardLayout, profile: CustomInputProfile) =
                CustomInputProfileStore.save(context, family, profile)
            override fun delete(family: KeyboardLayout, profileId: String) =
                CustomInputProfileStore.delete(context, family, profileId)
        },
        builtIns = { family -> BuiltInProfiles.list(context, family, keyboards) }
    )

    override fun load(family: KeyboardLayout) = catalog.load(family)

    override fun save(family: KeyboardLayout, profile: CustomInputProfile) =
        catalog.save(family, profile)

    override fun delete(family: KeyboardLayout, profileId: String) =
        catalog.delete(family, profileId)

    override fun activeProfileId(family: KeyboardLayout): String? =
        controls.activeCustomProfileId(family)

    override fun setActiveProfileId(
        family: KeyboardLayout,
        profileId: String?
    ) {
        controls.setActiveCustomProfileId(family, profileId)
    }
}

/**
 * [keyboards]: the machines' keyboards, one PROFILES tab each. [startKeyboard]:
 * the one whose profiles show until the screen loads the machine's.
 */
class CustomProfilesViewModel(
    private val repository: CustomProfilesRepository,
    val keyboards: KeyboardCatalog,
    startKeyboard: KeyboardLayout,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scopeOverride: CoroutineScope? = null
) : ViewModel() {
    private val _state = MutableStateFlow(CustomProfilesUiState(emulatorFamily = startKeyboard))
    val state: StateFlow<CustomProfilesUiState> = _state.asStateFlow()
    private val operationScope: CoroutineScope
        get() = scopeOverride ?: viewModelScope

    fun loadFamily(family: KeyboardLayout) {
        val current = _state.value
        if (current.destination !is CustomProfileDestination.Gameplay) {
            _state.update { it.copy(emulatorFamily = family) }
            return
        }
        if (
            (current.initialized || current.loading) &&
            current.family == family &&
            current.emulatorFamily == family
        ) return
        loadCatalog(family) {
            it.copy(
                emulatorFamily = family,
                family = family,
                destination = CustomProfileDestination.Gameplay,
                dialog = CustomProfileDialog.None
            )
        }
    }

    /**
     * Loads [family]'s profiles. [prepare] sets where the screen goes while
     * they load; the dialog it leaves open comes back once they're in.
     */
    private fun loadCatalog(
        family: KeyboardLayout,
        prepare: (CustomProfilesUiState) -> CustomProfilesUiState
    ) {
        val requestedDialog = _state.updateAndGet {
            prepare(it).copy(
                family = family,
                profiles = emptyList(),
                builtInIds = emptySet(),
                activeProfileId = null,
                initialized = false,
                loading = true
            )
        }.dialog
        operationScope.launch {
            val result = withContext(ioDispatcher) {
                repository.load(family)
            }
            if (_state.value.family != family) return@launch
            result.onSuccess { catalog ->
                val activeId = repository.activeProfileId(family)
                // NO_ACTIVE_PROFILE: the user deleted the profile in use and
                // hasn't chosen another, so don't pick one for them. Never
                // chosen: fall back to the first profile the player made, not
                // a built-in game profile, so INPUT → TOUCHSCREEN still offers to
                // create one rather than switching on some game's layout.
                val active = if (activeId == NO_ACTIVE_PROFILE) null
                else catalog.profiles.firstOrNull { it.id == activeId }
                    ?: catalog.profiles.firstOrNull { it.id !in catalog.builtInIds }
                if (active != null) persistActive(family, active.id)
                val dialog = if (catalog.errors.isEmpty()) {
                    requestedDialog
                } else {
                    CustomProfileDialog.Error(
                        "Skipped invalid profiles:\n${catalog.errors.joinToString("\n")}"
                    )
                }
                _state.update {
                    it.copy(
                        family = family,
                        profiles = catalog.profiles,
                        builtInIds = catalog.builtInIds,
                        activeProfileId = active?.id,
                        initialized = true,
                        loading = false,
                        dialog = dialog
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        family = family,
                        profiles = emptyList(),
                        builtInIds = emptySet(),
                        activeProfileId = null,
                        initialized = true,
                        loading = false,
                        dialog = CustomProfileDialog.Error(
                            "Custom profile error: ${error.message}"
                        )
                    )
                }
            }
        }
    }

    fun openManager() {
        _state.update {
            it.copy(
                destination = CustomProfileDestination.Manager(
                    family = it.emulatorFamily,
                    selectedId = it.activeProfileId
                ),
                dialog = CustomProfileDialog.None
            )
        }
    }

    fun dismissManager() {
        val toGameplay = { state: CustomProfilesUiState ->
            state.copy(
                destination = CustomProfileDestination.Gameplay,
                dialog = CustomProfileDialog.None
            )
        }
        val current = _state.value
        if (current.family == current.emulatorFamily) {
            _state.update(toGameplay)
        } else {
            loadCatalog(current.emulatorFamily, toGameplay)
        }
    }

    fun selectManagerFamily(family: KeyboardLayout) {
        val current = _state.value
        val manager = current.destination as? CustomProfileDestination.Manager ?: return
        if (family == manager.family && current.family == family) return
        loadCatalog(family) {
            it.copy(
                destination = CustomProfileDestination.Manager(
                    family = family,
                    selectedId = null
                ),
                dialog = CustomProfileDialog.None
            )
        }
    }

    fun selectManagerProfile(profileId: String?) {
        updateManager { it.copy(selectedId = profileId) }
    }

    /** The FIND box changed (opened, typed in or cleared). */
    fun updateManagerFind(find: FindState) {
        updateManager { it.copy(find = find) }
    }

    fun useProfile(profileId: String) {
        val current = _state.value
        if (current.family != current.emulatorFamily) {
            showError(
                "This profile requires ${current.family.title}. " +
                    "Select a compatible model in SYS → MODEL before using it."
            )
            return
        }
        val profile = current.profiles.firstOrNull { it.id == profileId } ?: return
        persistActive(current.family, profile.id)
        _state.update {
            it.copy(
                activeProfileId = profile.id,
                destination = CustomProfileDestination.Gameplay,
                dialog = CustomProfileDialog.None
            )
        }
    }

    /**
     * Makes [profileId] the active profile of [family] (used when loading a
     * bookmark). If that family's catalog isn't loaded yet, because the
     * bookmark also switches the machine to another keyboard family, the
     * choice is stored and applied when the catalog finishes loading.
     */
    fun activateProfileById(family: KeyboardLayout, profileId: String) {
        val current = _state.value
        if (current.family != family || !current.initialized || current.loading) {
            // loadCatalog() reads the stored choice once the profiles are in.
            persistActive(family, profileId)
            return
        }
        val profile = current.profiles.firstOrNull { it.id == profileId } ?: return
        persistActive(current.family, profile.id)
        _state.update {
            it.copy(
                activeProfileId = profile.id,
                destination = CustomProfileDestination.Gameplay
            )
        }
    }

    /**
     * PROFILES → EDIT: [profileId] becomes the active profile and opens in
     * the editor (a built-in asks to make a copy first). Same model rule as
     * USE. [controllerView]: start on the CONTROLLER view.
     */
    fun editProfile(profileId: String, controllerView: Boolean = false) {
        useProfile(profileId)
        val current = _state.value
        val profile = current.activeProfile
        if (profile?.id != profileId || current.dialog !is CustomProfileDialog.None) return
        if (current.isBuiltIn(profile.id)) {
            _state.update { it.copy(dialog = CustomProfileDialog.CopyBuiltIn(profile.id, controllerView)) }
            return
        }
        _state.update {
            it.copy(
                destination = CustomProfileDestination.Editor(
                    family = it.emulatorFamily,
                    draft = profile,
                    baseline = profile,
                    returnTo = EditorReturnTarget.Gameplay,
                    controllerView = controllerView
                )
            )
        }
    }

    fun beginNameAction(
        action: ProfileNameAction,
        sourceId: String? = null,
        imported: ImportedProfile? = null,
        returnTo: EditorReturnTarget = returnTargetFor(_state.value.destination),
        controllerView: Boolean = false
    ) {
        val current = _state.value
        val source = current.profiles.firstOrNull { it.id == sourceId }
            ?: current.activeProfile
        if (
            (action == ProfileNameAction.RENAME) &&
            current.isBuiltIn(source?.id)
        ) return
        val template = when (action) {
            ProfileNameAction.NEW -> CustomInputProfile(id = UUID.randomUUID().toString())
            ProfileNameAction.DUPLICATE ->
                source?.copy(id = UUID.randomUUID().toString())
            ProfileNameAction.RENAME -> source
            ProfileNameAction.IMPORT ->
                imported?.profile?.copy(id = UUID.randomUUID().toString())
        } ?: return
        val suggestedName = when (action) {
            ProfileNameAction.NEW -> uniqueName("New Profile", current.profiles)
            ProfileNameAction.DUPLICATE -> uniqueName("${source?.name} Copy", current.profiles)
            ProfileNameAction.RENAME -> source?.name.orEmpty()
            ProfileNameAction.IMPORT -> uniqueName(template.name, current.profiles)
        }
        val dialog = CustomProfileDialog.Name(
            action = action,
            family = current.family,
            familyEditable = action == ProfileNameAction.NEW &&
                returnTo is EditorReturnTarget.ProfileManager,
            template = template,
            input = suggestedName,
            returnTo = returnTo,
            controllerView = controllerView,
            notices = imported?.notices ?: ProfileNotices.NONE
        )
        _state.update { it.copy(dialog = dialog) }
    }

    fun updateNameFamily(family: KeyboardLayout) {
        val current = _state.value
        val dialog = current.dialog as? CustomProfileDialog.Name ?: return
        if (!dialog.familyEditable || dialog.family == family || current.loading) return
        val returnTo = when (val target = dialog.returnTo) {
            EditorReturnTarget.Gameplay -> target
            is EditorReturnTarget.ProfileManager -> EditorReturnTarget.ProfileManager(
                CustomProfileDestination.Manager(family = family, selectedId = null)
            )
        }
        val nextDialog = dialog.copy(
            family = family,
            returnTo = returnTo,
            error = "",
            conflictId = null
        )
        val nextDestination = when (val destination = current.destination) {
            is CustomProfileDestination.Manager ->
                CustomProfileDestination.Manager(family = family, selectedId = null)
            else -> destination
        }
        loadCatalog(family) {
            it.copy(destination = nextDestination, dialog = nextDialog)
        }
    }

    fun updateNameInput(input: String) {
        _state.update {
            val dialog = it.dialog as? CustomProfileDialog.Name ?: return@update it
            it.copy(
                dialog = dialog.copy(
                    input = input.take(CUSTOM_PROFILE_NAME_MAX_LENGTH),
                    error = "",
                    conflictId = null
                )
            )
        }
    }

    fun confirmName() {
        val current = _state.value
        val dialog = current.dialog as? CustomProfileDialog.Name ?: return
        if (current.loading || current.family != dialog.family) return
        val name = dialog.input.trim()
        if (name.isEmpty()) {
            _state.update { it.copy(dialog = dialog.copy(error = "Name cannot be blank")) }
            return
        }
        val conflict = current.profiles.firstOrNull {
            it.id != dialog.template.id && it.name.equals(name, ignoreCase = true)
        }
        if (conflict != null) {
            _state.update {
                it.copy(
                    dialog = dialog.copy(
                        error = "\"${conflict.name}\" already exists",
                        conflictId = conflict.id
                    )
                )
            }
            return
        }
        val named = dialog.template.copy(name = name)
        if (dialog.action == ProfileNameAction.RENAME) {
            saveRename(named)
            return
        }
        _state.update {
            it.copy(
                destination = CustomProfileDestination.Editor(
                    family = dialog.family,
                    draft = named,
                    baseline = null,
                    returnTo = dialog.returnTo,
                    controllerView = dialog.controllerView
                ),
                dialog = CustomProfileDialog.None
            )
        }
    }

    fun useNameConflict() {
        val current = _state.value
        val dialog = current.dialog as? CustomProfileDialog.Name ?: return
        val conflictId = dialog.conflictId ?: return
        val manager = current.destination as? CustomProfileDestination.Manager
        if (manager != null) {
            _state.update {
                it.copy(
                    destination = manager.copy(selectedId = conflictId),
                    dialog = CustomProfileDialog.None
                )
            }
        } else {
            useProfile(conflictId)
        }
    }

    fun dismissDialog() {
        if (_state.value.saving) return
        _state.update { it.copy(dialog = CustomProfileDialog.None) }
    }

    fun updateDraft(profile: CustomInputProfile) {
        val current = _state.value
        val editor = current.editor ?: return
        if (current.saving) return
        _state.update { it.copy(destination = editor.copy(draft = profile)) }
    }

    fun saveEditor() {
        val current = _state.value
        val editor = current.editor ?: return
        if (current.saving) return
        _state.update { it.copy(saving = true) }
        operationScope.launch {
            val result = withContext(ioDispatcher) {
                repository.save(editor.family, editor.draft)
            }
            result.onSuccess {
                val activateForGameplay = editor.returnTo is EditorReturnTarget.Gameplay
                if (activateForGameplay) {
                    persistActive(editor.family, editor.draft.id)
                }
                _state.update { fresh ->
                    val profiles = (
                        fresh.profiles.filterNot { it.id == editor.draft.id } +
                            editor.draft
                        ).sortedBy { it.name.lowercase() }
                    fresh.copy(
                        family = editor.family,
                        profiles = profiles,
                        activeProfileId = if (activateForGameplay) {
                            editor.draft.id
                        } else {
                            fresh.activeProfileId
                        },
                        destination = destinationFor(
                            editor.returnTo,
                            selectedId = editor.draft.id
                        ),
                        dialog = CustomProfileDialog.None,
                        saving = false
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        saving = false,
                        dialog = CustomProfileDialog.Error(
                            "Could not save controls: ${error.message}"
                        )
                    )
                }
            }
        }
    }

    fun requestEditorExit() {
        val current = _state.value
        val editor = current.editor ?: return
        if (current.saving) return
        if (editor.baseline != null && editor.draft == editor.baseline) {
            discardEditor()
        } else {
            _state.update {
                it.copy(dialog = CustomProfileDialog.ConfirmDiscard(editor.returnTo))
            }
        }
    }

    fun discardEditor() {
        val editor = _state.value.editor ?: return
        _state.update {
            it.copy(
                destination = destinationFor(
                    editor.returnTo,
                    selectedId = null
                ),
                dialog = CustomProfileDialog.None
            )
        }
    }

    fun requestDelete(profileId: String) {
        val current = _state.value
        if (current.isBuiltIn(profileId)) return
        if (current.profiles.none { it.id == profileId }) return
        _state.update { it.copy(dialog = CustomProfileDialog.ConfirmDelete(profileId)) }
    }

    fun confirmDelete() {
        val current = _state.value
        val dialog = current.dialog as? CustomProfileDialog.ConfirmDelete ?: return
        val deleting = current.profiles.firstOrNull { it.id == dialog.profileId } ?: return
        _state.update { it.copy(saving = true) }
        operationScope.launch {
            val result = withContext(ioDispatcher) {
                repository.delete(current.family, deleting.id)
            }
            result.onSuccess {
                // Deleting the profile in use leaves none in use: the user
                // picks the next one, so the controls never change by surprise.
                val latest = _state.value
                if (deleting.id == latest.activeProfileId) {
                    repository.setActiveProfileId(latest.family, NO_ACTIVE_PROFILE)
                }
                _state.update { fresh ->
                    val profiles = fresh.profiles.filterNot { it.id == deleting.id }
                        .sortedBy { it.name.lowercase() }
                    val activeId = fresh.activeProfileId.takeIf { it != deleting.id }
                    val destination = when (val manager = fresh.destination) {
                        is CustomProfileDestination.Manager -> manager.copy(
                            selectedId = manager.selectedId
                                ?.takeIf { id -> profiles.any { it.id == id } }
                                ?: activeId
                                ?: profiles.firstOrNull()?.id
                        )
                        else -> fresh.destination
                    }
                    fresh.copy(
                        profiles = profiles,
                        activeProfileId = activeId,
                        destination = destination,
                        dialog = CustomProfileDialog.None,
                        saving = false
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        dialog = CustomProfileDialog.Error(
                            "Could not delete profile: ${error.message}"
                        ),
                        saving = false
                    )
                }
            }
        }
    }

    fun showError(message: String) {
        _state.update { it.copy(dialog = CustomProfileDialog.Error(message)) }
    }

    /** "Make your own copy" chosen for a built-in: name the copy, then edit it. */
    fun copyBuiltInToEdit() {
        val dialog = _state.value.dialog as? CustomProfileDialog.CopyBuiltIn ?: return
        beginNameAction(
            ProfileNameAction.DUPLICATE,
            sourceId = dialog.profileId,
            returnTo = EditorReturnTarget.Gameplay,
            controllerView = dialog.controllerView
        )
    }

    private fun saveRename(renamed: CustomInputProfile) {
        val current = _state.value
        val family = (current.dialog as? CustomProfileDialog.Name)?.family ?: current.family
        _state.update { it.copy(saving = true) }
        operationScope.launch {
            val result = withContext(ioDispatcher) {
                repository.save(family, renamed)
            }
            result.onSuccess {
                _state.update { fresh ->
                    fresh.copy(
                        profiles = fresh.profiles
                            .map { if (it.id == renamed.id) renamed else it }
                            .sortedBy { it.name.lowercase() },
                        dialog = CustomProfileDialog.None,
                        saving = false
                    )
                }
            }.onFailure { error ->
                val message = "Could not rename profile: ${error.message}"
                _state.update { fresh ->
                    val dialog = fresh.dialog as? CustomProfileDialog.Name
                    fresh.copy(
                        dialog = dialog?.copy(error = message)
                            ?: CustomProfileDialog.Error(message),
                        saving = false
                    )
                }
            }
        }
    }

    private fun updateManager(
        transform: (CustomProfileDestination.Manager) -> CustomProfileDestination.Manager
    ) {
        _state.update {
            val manager = it.destination as? CustomProfileDestination.Manager
                ?: return@update it
            it.copy(destination = transform(manager))
        }
    }

    private fun persistActive(family: KeyboardLayout, profileId: String) {
        repository.setActiveProfileId(family, profileId)
    }

    private fun uniqueName(
        base: String,
        profiles: List<CustomInputProfile>
    ): String {
        val existing = profiles.map { it.name.lowercase() }.toSet()
        val root = base.trim().ifEmpty { "New Profile" }
            .take(CUSTOM_PROFILE_NAME_MAX_LENGTH)
        if (root.lowercase() !in existing) return root
        var suffix = 2
        while (true) {
            val suffixText = " $suffix"
            val candidate =
                root.take(CUSTOM_PROFILE_NAME_MAX_LENGTH - suffixText.length) + suffixText
            if (candidate.lowercase() !in existing) return candidate
            suffix += 1
        }
    }

    private fun returnTargetFor(destination: CustomProfileDestination) =
        if (destination is CustomProfileDestination.Manager) {
            EditorReturnTarget.ProfileManager(destination)
        } else {
            EditorReturnTarget.Gameplay
        }

    private fun destinationFor(
        target: EditorReturnTarget,
        selectedId: String?
    ): CustomProfileDestination = when (target) {
        EditorReturnTarget.Gameplay -> CustomProfileDestination.Gameplay
        is EditorReturnTarget.ProfileManager -> if (selectedId == null) {
            target.manager
        } else {
            target.manager.copy(selectedId = selectedId)
        }
    }

    companion object {
        fun factory(
            context: Context,
            controls: AppControlsStore,
            keyboards: KeyboardCatalog,
            startKeyboard: KeyboardLayout
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(CustomProfilesViewModel::class.java))
                    return CustomProfilesViewModel(
                        AndroidCustomProfilesRepository(context.applicationContext, controls, keyboards),
                        keyboards,
                        startKeyboard
                    ) as T
                }
            }
    }
}
