package com.pocket6502.custominput

import com.pocket6502.input.AppleKeyboardFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomProfilesViewModelTest {
    @Test
    fun managerSaveSelectsDraftWithoutSilentlyActivatingIt() {
        val pacman = profile("pacman", "Pacman")
        val lodeRunner = profile("lode", "Lode Runner")
        val repository = FakeRepository(listOf(pacman, lodeRunner), pacman.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.selectManagerProfile(lodeRunner.id)
        viewModel.openManagerSearch()
        viewModel.updateManagerSearchQuery("runner")
        viewModel.applyManagerFilter()
        viewModel.beginNameAction(ProfileNameAction.DUPLICATE, lodeRunner.id)
        viewModel.confirmName()

        val editor = viewModel.state.value.editor!!
        viewModel.updateDraft(editor.draft.copy(name = "Lode Runner Alt"))
        viewModel.saveEditor()

        val manager =
            viewModel.state.value.destination as CustomProfileDestination.Manager
        assertEquals("runner", manager.appliedFilter)
        assertEquals(pacman.id, viewModel.state.value.activeProfileId)
        assertEquals("Lode Runner Alt", viewModel.state.value.profiles
            .first { it.id == manager.selectedId }.name)
    }

    @Test
    fun discardReturnsToManagerWithoutLosingSelectionOrFilter() {
        val pacman = profile("pacman", "Pacman")
        val repository = FakeRepository(listOf(pacman), pacman.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.openManagerSearch()
        viewModel.updateManagerSearchQuery("pac")
        viewModel.applyManagerFilter()
        viewModel.beginNameAction(ProfileNameAction.NEW)
        viewModel.updateNameInput("New Controls")
        viewModel.confirmName()
        viewModel.requestEditorExit()
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.ConfirmDiscard)

        viewModel.discardEditor()

        val manager =
            viewModel.state.value.destination as CustomProfileDestination.Manager
        assertEquals(pacman.id, manager.selectedId)
        assertEquals("pac", manager.appliedFilter)
    }

    @Test
    fun duplicateNameIsValidatedOnlyWhenSubmitted() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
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

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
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

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.requestDelete(pacman.id)
        viewModel.confirmDelete()

        assertEquals(null, viewModel.state.value.activeProfileId)
        assertEquals(listOf(lodeRunner), viewModel.state.value.profiles)

        // A restart must not quietly pick Lode Runner.
        val restarted = viewModel(repository)
        restarted.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        assertEquals(null, restarted.state.value.activeProfileId)

        // Choosing one again works as usual.
        restarted.useProfile(lodeRunner.id)
        assertEquals(lodeRunner.id, restarted.state.value.activeProfileId)
    }

    @Test
    fun gameplayEditSavesBackToGameplayAndUnpauses() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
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

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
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

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.openManagerSearch()
        viewModel.updateManagerSearchQuery("pac")
        viewModel.applyManagerFilter()

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)

        val manager =
            viewModel.state.value.destination as CustomProfileDestination.Manager
        assertEquals("pac", manager.appliedFilter)
    }

    @Test
    fun managerCanBrowseAnotherFamilyWithoutChangingEmulatorFamily() {
        val appleIIProfile = profile("ii-game", "Apple II Game")
        val repository = FakeRepository(
            profiles = emptyList(),
            activeId = null,
            appleIIProfiles = listOf(appleIIProfile),
            appleIIActiveId = appleIIProfile.id
        )
        val viewModel = viewModel(repository)

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.selectManagerFamily(AppleKeyboardFamily.APPLE_II)

        val state = viewModel.state.value
        val manager = state.destination as CustomProfileDestination.Manager
        assertEquals(AppleKeyboardFamily.APPLE_IIE, state.emulatorFamily)
        assertEquals(AppleKeyboardFamily.APPLE_II, state.family)
        assertEquals(AppleKeyboardFamily.APPLE_II, manager.family)
        assertEquals(listOf(appleIIProfile), state.profiles)

        viewModel.useProfile(appleIIProfile.id)
        assertTrue(viewModel.state.value.dialog is CustomProfileDialog.Error)
        assertTrue(viewModel.state.value.destination is CustomProfileDestination.Manager)
    }

    @Test
    fun newProfileFamilyIsExplicitAndFixedInEditor() {
        val viewModel = viewModel(FakeRepository(emptyList(), null))

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.beginNameAction(ProfileNameAction.NEW)
        viewModel.updateNameFamily(AppleKeyboardFamily.APPLE_II)
        viewModel.updateNameInput("Integer Basic")
        viewModel.confirmName()

        val editor = viewModel.state.value.editor!!
        assertEquals(AppleKeyboardFamily.APPLE_II, editor.family)

        viewModel.saveEditor()

        val state = viewModel.state.value
        val manager = state.destination as CustomProfileDestination.Manager
        assertEquals(AppleKeyboardFamily.APPLE_II, manager.family)
        assertEquals("Integer Basic", state.profiles.single().name)
        assertEquals(AppleKeyboardFamily.APPLE_IIE, state.emulatorFamily)
    }

    @Test
    fun emulatorFamilyChangePreservesOpenManagerTab() {
        val pacman = profile("pacman", "Pacman")
        val viewModel = viewModel(FakeRepository(listOf(pacman), pacman.id))

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
        viewModel.openManager()
        viewModel.loadFamily(AppleKeyboardFamily.APPLE_II)

        val state = viewModel.state.value
        val manager = state.destination as CustomProfileDestination.Manager
        assertEquals(AppleKeyboardFamily.APPLE_IIE, manager.family)
        assertEquals(AppleKeyboardFamily.APPLE_II, state.emulatorFamily)
        assertEquals(listOf(pacman), state.profiles)
    }

    private fun viewModel(repository: FakeRepository) = CustomProfilesViewModel(
        repository = repository,
        ioDispatcher = Dispatchers.Unconfined,
        scopeOverride = CoroutineScope(Dispatchers.Unconfined)
    )

    @Test
    fun bookmarkProfileForAnotherFamilyIsActiveOnceThatFamilyLoads() {
        val iieDefault = profile("iie", "IIe controls")
        val iiDefault = profile("ii-default", "II default")
        val iiSaved = profile("ii-saved", "II from bookmark")
        val viewModel = viewModel(
            FakeRepository(
                listOf(iieDefault), iieDefault.id,
                appleIIProfiles = listOf(iiDefault, iiSaved),
                appleIIActiveId = iiDefault.id
            )
        )
        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)

        // Loading a bookmark made on a II: the profile is asked for before
        // the II catalog has loaded.
        viewModel.activateProfileById(AppleKeyboardFamily.APPLE_II, iiSaved.id)
        viewModel.loadFamily(AppleKeyboardFamily.APPLE_II)

        assertEquals(AppleKeyboardFamily.APPLE_II, viewModel.state.value.family)
        assertEquals(iiSaved.id, viewModel.state.value.activeProfileId)
    }

    @Test
    fun editingABuiltInOffersACopyAndTheCopyBecomesActiveWhenSaved() {
        val ultima = profile("game-ultima-v", "Ultima V")
        val repository = FakeRepository(listOf(ultima), ultima.id)
        val viewModel = viewModel(repository)

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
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

        viewModel.loadFamily(AppleKeyboardFamily.APPLE_IIE)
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
        appleIIProfiles: List<CustomInputProfile> = emptyList(),
        appleIIActiveId: String? = null
    ) : CustomProfilesRepository {
        private val profilesByFamily = mutableMapOf(
            AppleKeyboardFamily.APPLE_IIE to profiles.toMutableList(),
            AppleKeyboardFamily.APPLE_II to appleIIProfiles.toMutableList()
        )
        private val activeByFamily = mutableMapOf(
            AppleKeyboardFamily.APPLE_IIE to activeId,
            AppleKeyboardFamily.APPLE_II to appleIIActiveId
        )

        override fun load(family: AppleKeyboardFamily) = Result.success(
            CustomInputProfileCatalog(
                profiles = profilesByFamily[family].orEmpty().toList(),
                errors = emptyList(),
                builtInIds = profilesByFamily[family].orEmpty()
                    .map { it.id }.filter(BuiltInProfiles::isBuiltIn).toSet()
            )
        )

        override fun save(
            family: AppleKeyboardFamily,
            profile: CustomInputProfile
        ): Result<Unit> {
            val profiles = profilesByFamily.getOrPut(family) { mutableListOf() }
            profiles.removeAll { it.id == profile.id }
            profiles += profile
            return Result.success(Unit)
        }

        override fun delete(
            family: AppleKeyboardFamily,
            profileId: String
        ): Result<Unit> {
            profilesByFamily[family]?.removeAll { it.id == profileId }
            return Result.success(Unit)
        }

        override fun activeProfileId(family: AppleKeyboardFamily): String? =
            activeByFamily[family]

        override fun setActiveProfileId(
            family: AppleKeyboardFamily,
            profileId: String?
        ) {
            activeByFamily[family] = profileId
        }
    }
}
