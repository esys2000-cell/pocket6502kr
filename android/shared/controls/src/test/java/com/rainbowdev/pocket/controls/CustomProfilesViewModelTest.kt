package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.design.FindState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomProfilesViewModelTest {
    @Test
    fun anotherMachinesProfileIsNotActiveForTheMachineRunning() {
        val pacman = profile("pacman", "Pacman")
        // The machine has just changed: the state still holds the machine before's profiles.
        val state = CustomProfilesUiState(
            emulatorFamily = OrbKeyboard.FULL, profiles = listOf(pacman), activeProfileId = pacman.id
        )

        assertEquals(pacman, state.activeProfileFor(OrbKeyboard.FULL))
        assertNull(state.activeProfileFor(OrbKeyboard.SMALL))
    }

    @Test
    fun managerSaveSelectsDraftWithoutSilentlyActivatingIt() {
        val pacman = profile("pacman", "Pacman")
        val lodeRunner = profile("lode", "Lode Runner")
        val repository = FakeRepository(listOf(pacman, lodeRunner), pacman.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.selectManagerProfile(lodeRunner.id)
        viewModel.updateManagerFind(FindState().opened().typed("runner"))
        viewModel.beginNameAction(ProfileNameAction.DUPLICATE, lodeRunner.id)
        viewModel.confirmName()

        val editor = viewModel.state.value.editor!!
        viewModel.updateDraft(editor.draft.copy(name = "Lode Runner Alt"))
        viewModel.saveEditor()

        val manager =
            viewModel.state.value.destination as CustomProfileDestination.Manager
        assertEquals("runner", manager.find.query)
        assertEquals(pacman.id, viewModel.state.value.activeProfileId)
        assertEquals("Lode Runner Alt", viewModel.state.value.profiles
            .first { it.id == manager.selectedId }.name)
    }

    @Test
    fun discardReturnsToManagerWithoutLosingSelectionOrFilter() {
        val pacman = profile("pacman", "Pacman")
        val repository = FakeRepository(listOf(pacman), pacman.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.updateManagerFind(FindState().opened().typed("pac"))
        viewModel.beginNameAction(ProfileNameAction.NEW)
        viewModel.updateNameInput("New Controls")
        viewModel.confirmName()
        viewModel.requestEditorExit()
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.ConfirmDiscard)

        viewModel.discardEditor()

        val manager =
            viewModel.state.value.destination as CustomProfileDestination.Manager
        assertEquals(pacman.id, manager.selectedId)
        assertEquals("pac", manager.find.query)
    }

    @Test
    fun duplicateNameIsValidatedOnlyWhenSubmitted() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.beginNameAction(ProfileNameAction.NEW)
        viewModel.updateNameInput("PACMAN")

        val beforeSubmit = viewModel.state.value.dialog as CustomProfileDialog.Name
        assertEquals("", beforeSubmit.error)
        assertEquals(null, beforeSubmit.conflictId)

        viewModel.confirmName()

        val afterSubmit = viewModel.state.value.dialog as CustomProfileDialog.Name
        assertEquals(pacman.id, afterSubmit.conflictId)
        assertTrue(afterSubmit.error.contains("already exists"))
    }

    @Test
    fun deletingNonActiveProfileKeepsActiveProfile() {
        val pacman = profile("pacman", "Pacman")
        val lodeRunner = profile("lode", "Lode Runner")
        val viewModel = viewModel(
            FakeRepository(listOf(pacman, lodeRunner), pacman.id)
        )

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.requestDelete(lodeRunner.id)
        viewModel.confirmDelete()

        assertEquals(pacman.id, viewModel.state.value.activeProfileId)
        assertEquals(listOf(pacman), viewModel.state.value.profiles)
    }

    @Test
    fun deletingActiveProfileLeavesNoneInUseEvenAfterRestart() {
        val pacman = profile("pacman", "Pacman")
        val lodeRunner = profile("lode", "Lode Runner")
        val repository = FakeRepository(listOf(pacman, lodeRunner), pacman.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.requestDelete(pacman.id)
        viewModel.confirmDelete()

        assertEquals(null, viewModel.state.value.activeProfileId)
        assertEquals(listOf(lodeRunner), viewModel.state.value.profiles)

        // A restart must not quietly pick Lode Runner.
        val restarted = viewModel(repository)
        restarted.loadFamily(OrbKeyboard.FULL)
        assertEquals(null, restarted.state.value.activeProfileId)

        // Choosing one again works as usual.
        restarted.useProfile(lodeRunner.id)
        assertEquals(lodeRunner.id, restarted.state.value.activeProfileId)
    }

    @Test
    fun gameplayEditSavesBackToGameplayAndUnpauses() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.editProfile(pacman.id)
        assertTrue(viewModel.state.value.shouldPauseEmulator)

        viewModel.saveEditor()

        assertTrue(
            viewModel.state.value.destination is CustomProfileDestination.Gameplay
        )
        assertEquals(false, viewModel.state.value.shouldPauseEmulator)
    }

    @Test
    fun managerAndItsDialogsAlwaysKeepEmulatorPaused() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        assertTrue(viewModel.state.value.shouldPauseEmulator)

        viewModel.beginNameAction(ProfileNameAction.RENAME, pacman.id)
        assertTrue(viewModel.state.value.shouldPauseEmulator)

        viewModel.dismissDialog()
        assertTrue(viewModel.state.value.shouldPauseEmulator)
    }

    @Test
    fun repeatedFamilyLoadPreservesCurrentDestination() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.updateManagerFind(FindState().opened().typed("pac"))

        viewModel.loadFamily(OrbKeyboard.FULL)

        val manager =
            viewModel.state.value.destination as CustomProfileDestination.Manager
        assertEquals("pac", manager.find.query)
    }

    @Test
    fun managerCanBrowseAnotherFamilyWithoutChangingEmulatorFamily() {
        val smallProfile = profile("small-game", "Orb Mark I Game")
        val repository = FakeRepository(
            profiles = emptyList(),
            activeId = null,
            smallProfiles = listOf(smallProfile),
            smallActiveId = smallProfile.id
        )
        val viewModel = viewModel(repository)

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.selectManagerFamily(OrbKeyboard.SMALL)

        val state = viewModel.state.value
        val manager = state.destination as CustomProfileDestination.Manager
        assertEquals(OrbKeyboard.FULL, state.emulatorFamily)
        assertEquals(OrbKeyboard.SMALL, state.family)
        assertEquals(OrbKeyboard.SMALL, manager.family)
        assertEquals(listOf(smallProfile), state.profiles)

        viewModel.useProfile(smallProfile.id)
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.Error)
        assertTrue(viewModel.state.value.destination is CustomProfileDestination.Manager)
    }

    @Test
    fun newProfileFamilyIsExplicitAndFixedInEditor() {
        val viewModel = viewModel(FakeRepository(emptyList(), null))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.beginNameAction(ProfileNameAction.NEW)
        viewModel.updateNameFamily(OrbKeyboard.SMALL)
        viewModel.updateNameInput("Integer Basic")
        viewModel.confirmName()

        val editor = viewModel.state.value.editor!!
        assertEquals(OrbKeyboard.SMALL, editor.family)

        viewModel.saveEditor()

        val state = viewModel.state.value
        val manager = state.destination as CustomProfileDestination.Manager
        assertEquals(OrbKeyboard.SMALL, manager.family)
        assertEquals("Integer Basic", state.profiles.single().name)
        assertEquals(OrbKeyboard.FULL, state.emulatorFamily)
    }

    @Test
    fun emulatorFamilyChangePreservesOpenManagerTab() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.openManager()
        viewModel.loadFamily(OrbKeyboard.SMALL)

        val state = viewModel.state.value
        val manager = state.destination as CustomProfileDestination.Manager
        assertEquals(OrbKeyboard.FULL, manager.family)
        assertEquals(OrbKeyboard.SMALL, state.emulatorFamily)
        assertEquals(listOf(pacman), state.profiles)
    }

    private fun viewModel(repository: FakeRepository) = CustomProfilesViewModel(
        repository = repository,
        keyboards = OrbModel.CATALOG.keyboards,
        startKeyboard = OrbKeyboard.FULL,
        ioDispatcher = Dispatchers.Unconfined,
        scopeOverride = CoroutineScope(Dispatchers.Unconfined)
    )

    @Test
    fun bookmarkProfileForAnotherFamilyIsActiveOnceThatFamilyLoads() {
        val fullDefault = profile("full", "Mark III controls")
        val smallDefault = profile("small-default", "Mark I default")
        val smallSaved = profile("small-saved", "Mark I from bookmark")
        val viewModel = viewModel(
            FakeRepository(
                listOf(fullDefault), fullDefault.id,
                smallProfiles = listOf(smallDefault, smallSaved),
                smallActiveId = smallDefault.id
            )
        )
        viewModel.loadFamily(OrbKeyboard.FULL)

        // Loading a bookmark made on a Mark I: the profile is asked for before
        // its keyboard's catalog has loaded.
        viewModel.activateProfileById(OrbKeyboard.SMALL, smallSaved.id)
        viewModel.loadFamily(OrbKeyboard.SMALL)

        assertEquals(OrbKeyboard.SMALL, viewModel.state.value.family)
        assertEquals(smallSaved.id, viewModel.state.value.activeProfileId)
    }

    @Test
    fun editingABuiltInOffersACopyAndTheCopyBecomesActiveWhenSaved() {
        val ultima = profile("game-ultima-v", "Ultima V")
        val repository = FakeRepository(listOf(ultima), ultima.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.editProfile(ultima.id)
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.CopyBuiltIn)
        assertTrue(viewModel.state.value.editor == null)

        viewModel.copyBuiltInToEdit()
        val naming = viewModel.state.value.dialog as CustomProfileDialog.Name
        assertEquals(ProfileNameAction.DUPLICATE, naming.action)
        assertEquals("Ultima V Copy", naming.input)
        viewModel.confirmName()
        viewModel.saveEditor()

        val state = viewModel.state.value
        val copy = state.profiles.first { it.name == "Ultima V Copy" }
        assertTrue(!state.isBuiltIn(copy.id))
        assertEquals(copy.id, state.activeProfileId)
        assertTrue(state.profiles.any { it.id == ultima.id })
    }

    @Test
    fun builtInCannotBeRenamedOrDeleted() {
        val ultima = profile("game-ultima-v", "Ultima V")
        val viewModel = viewModel(FakeRepository(listOf(ultima), ultima.id))

        viewModel.loadFamily(OrbKeyboard.FULL)
        viewModel.beginNameAction(ProfileNameAction.RENAME, ultima.id)
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.None)
        viewModel.requestDelete(ultima.id)
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.None)
    }

    private fun profile(id: String, name: String) =
        CustomInputProfile(id = id, name = name)

    private class FakeRepository(
        profiles: List<CustomInputProfile>,
        activeId: String?,
        smallProfiles: List<CustomInputProfile> = emptyList(),
        smallActiveId: String? = null
    ) : CustomProfilesRepository {
        private val profilesByFamily = mutableMapOf<KeyboardLayout, MutableList<CustomInputProfile>>(
            OrbKeyboard.FULL to profiles.toMutableList(),
            OrbKeyboard.SMALL to smallProfiles.toMutableList()
        )
        private val activeByFamily = mutableMapOf<KeyboardLayout, String?>(
            OrbKeyboard.FULL to activeId,
            OrbKeyboard.SMALL to smallActiveId
        )

        override fun load(family: KeyboardLayout) = Result.success(
            CustomInputProfileCatalog(
                profiles = profilesByFamily[family].orEmpty().toList(),
                errors = emptyList(),
                builtInIds = profilesByFamily[family].orEmpty()
                    .map { it.id }.filter(BuiltInProfiles::isBuiltIn).toSet()
            )
        )

        override fun save(
            family: KeyboardLayout,
            profile: CustomInputProfile
        ): Result<Unit> {
            val profiles = profilesByFamily.getOrPut(family) { mutableListOf() }
            profiles.removeAll { it.id == profile.id }
            profiles += profile
            return Result.success(Unit)
        }

        override fun delete(
            family: KeyboardLayout,
            profileId: String
        ): Result<Unit> {
            profilesByFamily[family]?.removeAll { it.id == profileId }
            return Result.success(Unit)
        }

        override fun activeProfileId(family: KeyboardLayout): String? =
            activeByFamily[family]

        override fun setActiveProfileId(
            family: KeyboardLayout,
            profileId: String?
        ) {
            activeByFamily[family] = profileId
        }
    }
}
