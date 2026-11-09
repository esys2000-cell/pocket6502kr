package com.pocket6502

import com.pocket6502.ModulePlan.Module
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * No main file uses one from a module its own may not use
 * ([ModulePlan.Module.reach]), so stage B can move the files as they are.
 * Until the modules exist the compiler can't hold the boundaries; this
 * test does, by name: a file uses another's top-level declaration when it
 * names it and shares its package or imports it. Once Gradle holds them,
 * stage B deletes this test.
 */
class ModulePlanTest {
    private val root = File("src/main/java/com/pocket6502")

    private class Source(val path: String, code: String) {
        val module: Module? = ModulePlan.moduleOf(path)
        val pkg = KotlinCode.packageOf(code)
        val imports = KotlinCode.importsOf(code)
        val declares = KotlinCode.topLevelNamesOf(code)
        val names = KotlinCode.namesIn(code)

        /** This file can see [name] from [other] without qualifying it. */
        fun sees(other: Source, name: String) = other.pkg == pkg || "${other.pkg}.$name" in imports
    }

    private val sources: List<Source> by lazy {
        root.walk().filter { it.extension == "kt" }
            .map { Source(it.relativeTo(root).invariantSeparatorsPath, KotlinCode.codeOf(it.readText())) }
            .toList()
    }

    @Test
    fun everyFileHasAModule() {
        assertEquals("Files the plan doesn't place", emptyList<String>(), sources.filter { it.module == null }.map { it.path })
    }

    @Test
    fun noFileUsesOneItsModuleMayNot() {
        val declaring = sources.flatMap { s -> s.declares.map { it to s } }.groupBy({ it.first }, { it.second })
        val found = sources.flatMap { user ->
            val from = user.module ?: return@flatMap emptyList()
            user.names.flatMap { name ->
                declaring[name].orEmpty().filter { it !== user && user.sees(it, name) }.map { it to name }
            }
                .filter { (used, _) -> used.module?.let { it !in from.reach } ?: false }
                .groupBy({ it.first }, { it.second })
                .map { (used, names) -> "${user.path} -> ${used.path}: ${names.sorted().joinToString()}" }
        }.sorted()
        assertEquals(
            "Uses across the plan's boundaries (fix them, then shorten KNOWN)",
            KNOWN.joinToString("\n"),
            found.joinToString("\n")
        )
    }

    private companion object {
        /** Today's, each to be fixed before stage B moves its files. */
        val KNOWN = listOf(
            "core/EmulatorViewModel.kt -> core/AppleModel.kt: VideoMode",
            "core/GameSaves.kt -> core/EmulatorViewModel.kt: SessionOffer",
            "core/GameSaves.kt -> core/VideoShader.kt: ShaderCatalog",
            "core/HapticsSettings.kt -> core/EmulatorViewModel.kt: HapticsUi",
            "core/MachineSettingsUi.kt -> core/EmulatorViewModel.kt: EmulatorUiState",
            "core/MachineSettingsUi.kt -> core/VideoShader.kt: ShaderCatalog",
            "core/UiFeedback.kt -> core/EmulatorViewModel.kt: EmulatorUiState",
            "core/settings/PreferencesManager.kt -> core/InputSelection.kt: InputSelection",
            "core/settings/PreferencesManager.kt -> core/SessionOnStart.kt: SessionOnStart",
            "core/settings/PreferencesManager.kt -> core/VideoShader.kt: ShaderCatalog",
            "core/settings/PreferencesManager.kt -> input/FullKeyboardOpacity.kt: FullKeyboardOpacity",
            "core/settings/PreferencesManager.kt -> input/TouchHaptics.kt: TouchHaptics",
            "core/settings/PreferencesManager.kt -> words/WordListSettings.kt: WordListsStore",
            "core/settings/SettingsMigrations.kt -> core/settings/SettingsMigrationSteps.kt: SettingsMigrationSteps",
            "custominput/CustomProfilesViewModel.kt -> PocketApplication.kt: PocketApplication",
            "disk/DiskBrowserViewModel.kt -> PocketApplication.kt: PocketApplication"
        )
    }
}
