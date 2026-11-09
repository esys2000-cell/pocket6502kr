package com.pocket6502

import java.io.File

/**
 * Where stage B puts each file (SHARED_MODULES_DESIGN.md sections 3 and
 * 5), main and test alike. A shared file's package names its module:
 * `com.rainbowdev.pocket.<module>`. Pocket6502's files keep
 * `com.pocket6502`: [APP] and [APP_TESTS] list the app's own, and the rest
 * are the Apple family's. Paths are from the source folder's `java`.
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

    /** The module [path] goes to, or null when its folder names none; [app] lists the app's own in its source folder. */
    fun moduleOf(path: String, app: List<String> = APP): Module? = when {
        path.startsWith(SHARED) -> {
            val name = path.removePrefix(SHARED).substringBefore('/')
            Module.entries.firstOrNull { it.shared && it.name.equals(name, ignoreCase = true) }
        }
        path.startsWith(OWN) -> if (path.removePrefix(OWN) in app) Module.APP else Module.APPLE
        else -> null
    }

    /** Pocket6502's own files, from [OWN]: its Application and Activity, its hint catalogue, its look and its settings' history. */
    val APP = listOf(
        "Pocket6502Application.kt", "Pocket6502Hints.kt", "Pocket6502Look.kt", "core/settings/SettingsMigrationSteps.kt", "ui/MainActivity.kt"
    )

    /** The app's own tests, from [OWN] in `src/test/java`: its settings' history's, and these over every module's sources. */
    val APP_TESTS = listOf(
        "core/settings/SettingsMigrationStepsTest.kt",
        "KotlinCode.kt", "KotlinCodeTest.kt", "ModulePlan.kt", "ModulePlanTest.kt", "NoMachineNamesTest.kt"
    )

    const val SHARED = "com/rainbowdev/pocket/"

    /** The shared modules' folders, from the app's (a unit test's working folder). */
    val SHARED_MODULES = File("../../shared")

    /** Every Kotlin source folder of the shared modules moved out so far: main, test and test fixtures. */
    fun sharedSourceFolders(): List<File> =
        SHARED_MODULES.listFiles().orEmpty().sorted()
            .flatMap { module -> File(module, "src").listFiles().orEmpty().sorted().map { File(it, "java") } }
            .filter { it.isDirectory }
    const val OWN = "com/pocket6502/"
}
