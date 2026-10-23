package com.pocket6502.core.settings

/**
 * Converts saved settings when a new version changes how they're stored, like
 * Alembic does for databases. See SETTINGS_MIGRATIONS_DESIGN.md.
 *
 * [SettingsMigrationSteps.ALL] is a numbered list of steps (1, 2, 3, …).
 * "settings_version" in the "settings_meta" file is the last step that ran;
 * at start every newer step runs once, in order.
 */
class SettingsMigration(
    /** 1, 2, 3, … in list order. Never reused, renumbered or removed. */
    val version: Int,
    /** One line, written to the log when the step runs. */
    val description: String,
    val run: (SettingsStores) -> Unit
)

object SettingsMigrations {
    const val META_FILE = "settings_meta"
    const val VERSION_KEY = "settings_version"
    const val LAST_APP_VERSION_KEY = "last_app_version"

    /** What [runPending] did, for the log and for tests. */
    data class Result(
        /** "settings_version" before this start. */
        val from: Int,
        /** "settings_version" after this start. */
        val to: Int,
        val ran: List<Int>,
        /** The step that threw, if any; it's tried again next start. */
        val failed: Int? = null,
        /** The saved number was newer than this app knows, so nothing ran. */
        val newerThanApp: Boolean = false
    )

    /** Problem with the numbering of [steps], or null if it's 1, 2, 3, … with no gaps. */
    fun numberingProblem(steps: List<SettingsMigration>): String? {
        steps.forEachIndexed { index, step ->
            if (step.version != index + 1) {
                return "Step at position ${index + 1} is numbered ${step.version}; " +
                    "steps must be numbered 1, 2, 3, … in order with no gaps or repeats"
            }
        }
        return null
    }

    /**
     * Runs every step newer than the saved "settings_version", in order,
     * saving the number after each one, then records [appVersion] as the last
     * app version that ran. Never throws: problems are logged and the app
     * starts anyway (the getters' safety checks cover unconverted values).
     */
    fun runPending(
        stores: SettingsStores,
        appVersion: String,
        steps: List<SettingsMigration> = SettingsMigrationSteps.ALL,
        log: (message: String, error: Throwable?) -> Unit
    ): Result {
        val meta = stores.file(META_FILE)
        val stored = meta.getInt(VERSION_KEY, 0)
        val result = try {
            runSteps(meta, stored, stores, steps, log)
        } catch (e: Exception) {
            log("Settings migrations couldn't run", e)
            Result(from = stored, to = stored, ran = emptyList())
        }
        try {
            meta.putString(LAST_APP_VERSION_KEY, appVersion)
        } catch (e: Exception) {
            log("Couldn't record the app version", e)
        }
        return result
    }

    private fun runSteps(
        meta: SettingsFile,
        stored: Int,
        stores: SettingsStores,
        steps: List<SettingsMigration>,
        log: (String, Throwable?) -> Unit
    ): Result {
        numberingProblem(steps)?.let { problem ->
            log("Settings migrations not run: $problem", null)
            return Result(from = stored, to = stored, ran = emptyList())
        }
        val newest = steps.size
        if (stored > newest) {
            log(
                "Settings are at step $stored but this app only knows $newest " +
                    "(an older app installed over a newer one); leaving them alone",
                null
            )
            return Result(from = stored, to = stored, ran = emptyList(), newerThanApp = true)
        }
        val start = if (stored < 0) {
            log("Settings step number $stored isn't valid; starting from 0", null)
            0
        } else {
            stored
        }
        val ran = mutableListOf<Int>()
        for (step in steps.drop(start)) {
            try {
                step.run(stores)
            } catch (e: Exception) {
                log("Settings step ${step.version} failed: ${step.description}", e)
                return Result(from = stored, to = start + ran.size, ran = ran, failed = step.version)
            }
            meta.putInt(VERSION_KEY, step.version)
            ran += step.version
            log("Settings step ${step.version} ran: ${step.description}", null)
        }
        return Result(from = stored, to = start + ran.size, ran = ran)
    }
}
