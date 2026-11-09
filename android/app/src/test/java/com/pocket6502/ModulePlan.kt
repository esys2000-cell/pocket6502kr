package com.pocket6502

/**
 * Where stage B puts each main file (SHARED_MODULES_DESIGN.md sections 3
 * and 5). A shared file's package names its module:
 * `com.rainbowdev.pocket.<module>`. Pocket6502's files keep
 * `com.pocket6502`: [APP] lists the app's own, and the rest are the Apple
 * family's. Paths are from `src/main/java`.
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

    /** The module [path] goes to, or null when its folder names none. */
    fun moduleOf(path: String): Module? = when {
        path.startsWith(SHARED) -> {
            val name = path.removePrefix(SHARED).substringBefore('/')
            Module.entries.firstOrNull { it.shared && it.name.equals(name, ignoreCase = true) }
        }
        path.startsWith(OWN) -> if (path.removePrefix(OWN) in APP) Module.APP else Module.APPLE
        else -> null
    }

    /** Pocket6502's own files, from [OWN]: its Application and Activity, its hint catalogue and its settings' history. */
    val APP = listOf(
        "Pocket6502Application.kt", "Pocket6502Hints.kt", "core/settings/SettingsMigrationSteps.kt", "ui/MainActivity.kt"
    )

    const val SHARED = "com/rainbowdev/pocket/"
    const val OWN = "com/pocket6502/"
}
