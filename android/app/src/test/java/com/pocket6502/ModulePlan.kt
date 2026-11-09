package com.pocket6502

/**
 * Where stage B puts each main file (SHARED_MODULES_DESIGN.md sections 3
 * and 5): a module by its package, unless [FILES] names it. Paths are
 * from `src/main/java/com/pocket6502`.
 */
object ModulePlan {

    /** The modules and who each may use (design 3.2): its [uses] and theirs. */
    enum class Module(vararg val uses: Module) {
        CORE,
        /** What every screen is built with: the theme, components and the hint engine. */
        DESIGN(CORE),
        MEDIA(CORE),
        ROMS(DESIGN),
        INPUT(DESIGN),
        SAVES(MEDIA, ROMS),
        LIBRARY(SAVES, DESIGN),
        WORDS(INPUT),
        CONTROLS(INPUT),
        UI(CONTROLS, WORDS, LIBRARY),
        APPLE(UI),
        APP(APPLE);

        val shared: Boolean get() = this != APPLE && this != APP

        /** Every module this one may use, itself included. */
        val reach: Set<Module> by lazy { setOf(this) + uses.flatMap { it.reach } }
    }

    /** The module [path] goes to, or null when the plan doesn't say. */
    fun moduleOf(path: String): Module? =
        FILES[path] ?: PACKAGES.entries.firstOrNull { (folder, _) -> path.startsWith(folder) }?.value

    /** By package; the longest folder first, so `disk/library/` wins over `disk/`. */
    private val PACKAGES: Map<String, Module> = linkedMapOf(
        "core/settings/" to Module.CORE,
        "core/storage/" to Module.CORE,
        "core/" to Module.CORE,
        "disk/library/" to Module.LIBRARY,
        "disk/" to Module.MEDIA,
        "roms/" to Module.ROMS,
        "input/" to Module.INPUT,
        "split/" to Module.INPUT,
        "custominput/" to Module.CONTROLS,
        "words/" to Module.WORDS,
        "hints/" to Module.DESIGN,
        "ui/theme/" to Module.DESIGN,
        "ui/components/" to Module.DESIGN,
        "ui/" to Module.UI
    )

    /** The Apple family's files (going to `:families:apple`). */
    val APPLE = listOf(
        "AppleFamily.kt", "AppleHints.kt", "AppleWordLists.kt",
        "core/AppSystemDiskStore.kt", "core/AppleDiskNaming.kt", "core/AppleEngines.kt",
        "core/AppleLibrary.kt", "core/AppleModel.kt", "core/AppleProgramStartStep.kt",
        "core/AppleRoms.kt", "core/AppleSaves.kt", "core/AppleSlots.kt", "core/AppleSpeeds.kt",
        "core/AppleStart.kt", "core/AppleTextScreen.kt", "core/AppleWinBridge.kt", "core/AutoStart.kt",
        "core/DiskDirectory.kt", "core/DiskImageDecoder.kt", "core/IigsDisk.kt", "core/IigsRom.kt",
        "core/IigsSystemDisk.kt", "core/IigsSystemDiskStarter.kt", "core/IigsSystemDiskStep.kt",
        "core/KegsBridge.kt", "core/KegsWriteProtect.kt", "core/ProdosImage.kt", "core/SystemDiskScreen.kt",
        "disk/DiskSetMatcher.kt", "disk/ProdosVolume.kt", "disk/TwoImgHeader.kt", "disk/library/DiskNames.kt",
        "input/AppleKeyboardFamily.kt", "input/AppleKeys.kt", "input/ApplePhysicalKeys.kt",
        "ui/AppleScreens.kt"
    )

    /** Pocket6502's own files: its Application, its hint catalogue and its settings' history. */
    val APP = listOf(
        "Pocket6502Application.kt", "Pocket6502Hints.kt", "core/settings/SettingsMigrationSteps.kt"
    )

    /** Files that don't go where their package does. */
    private val FILES: Map<String, Module> =
        APPLE.associateWith { Module.APPLE } + APP.associateWith { Module.APP } + mapOf(
            // The machine contracts a model and an engine name: its keyboard, and its screen as text.
            "input/KeyboardLayout.kt" to Module.CORE,
            "input/KeyboardKeys.kt" to Module.CORE,
            "input/KeyActionRegistry.kt" to Module.CORE,
            "input/KeyDef.kt" to Module.CORE,
            "input/strips/StripLayers.kt" to Module.CORE,
            "words/TextGrid.kt" to Module.CORE,

            "core/FindState.kt" to Module.DESIGN,
            "ui/LocalAppConfig.kt" to Module.DESIGN,
            "ui/LocalFamilyTerms.kt" to Module.DESIGN,

            "core/DiskOperations.kt" to Module.MEDIA,
            "core/DiskUnpack.kt" to Module.MEDIA,
            "core/DriveDisplay.kt" to Module.MEDIA,
            "core/Drives.kt" to Module.MEDIA,

            "core/AppRoms.kt" to Module.ROMS,
            "core/RomScreen.kt" to Module.ROMS,
            "core/RomSetup.kt" to Module.ROMS,

            "core/ClipboardPaste.kt" to Module.INPUT,
            "core/HapticsSettings.kt" to Module.INPUT,
            "core/InputMode.kt" to Module.INPUT,
            "core/InputSelection.kt" to Module.INPUT,

            "core/AppSaveFiles.kt" to Module.SAVES,
            "core/AppSessionSetting.kt" to Module.SAVES,
            "core/GameSaves.kt" to Module.SAVES,
            "core/MachineBoot.kt" to Module.SAVES,
            "core/SaveFiles.kt" to Module.SAVES,
            "core/SaveStateCapture.kt" to Module.SAVES,
            "core/SaveStateDisks.kt" to Module.SAVES,
            "core/SessionOnStart.kt" to Module.SAVES,
            "disk/BookmarkCodec.kt" to Module.SAVES,
            "disk/GameBookmarkManager.kt" to Module.SAVES,
            "disk/RunningGame.kt" to Module.SAVES,
            "disk/SaveStateDiskExporter.kt" to Module.SAVES,
            "disk/SaveStatePicks.kt" to Module.SAVES,
            "disk/SavedMedium.kt" to Module.SAVES,

            "disk/DiskBrowserViewModel.kt" to Module.LIBRARY,
            "disk/DiskLibraryOverlay.kt" to Module.LIBRARY,
            "disk/QuickSwap.kt" to Module.LIBRARY,

            // The whole screen and the family, which hold every module's parts.
            "core/EmulatorViewModel.kt" to Module.UI,
            "core/FamilyOwners.kt" to Module.UI,
            "core/MachineFamily.kt" to Module.UI,
            "ui/components/ToolbarActions.kt" to Module.UI,
            "ui/components/ToolbarMenu.kt" to Module.UI,
            "core/ShaderSettingsUi.kt" to Module.UI,
            "core/VideoShader.kt" to Module.UI,
            "PocketApplication.kt" to Module.UI
        )
}
