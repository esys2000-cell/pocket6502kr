package com.rainbowdev.pocket.core.settings

import com.pocket6502.core.settings.SettingsMigrationSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The runner: which steps run, in what order, and what's saved. */
class SettingsMigrationsTest {
    private val stores = FakeSettingsStores()
    private val meta get() = stores.file(SettingsMigrations.META_FILE)
    private val ranOrder = mutableListOf<Int>()
    private val logged = mutableListOf<String>()

    private fun step(version: Int, fails: Boolean = false) =
        SettingsMigration(version, "step $version") {
            if (fails) error("boom")
            ranOrder += version
        }

    private fun run(steps: List<SettingsMigration>, appVersion: String = "1.0") =
        SettingsMigrations.runPending(stores, appVersion, steps) { message, _ -> logged += message }

    @Test
    fun newInstallRunsEveryStepInOrder() {
        val result = run(listOf(step(1), step(2), step(3)))

        assertEquals(listOf(1, 2, 3), ranOrder)
        assertEquals(3, meta.getInt(SettingsMigrations.VERSION_KEY, -1))
        assertEquals(SettingsMigrations.Result(from = 0, to = 3, ran = listOf(1, 2, 3)), result)
    }

    @Test
    fun stepsAlreadyRunAreSkipped() {
        meta.putInt(SettingsMigrations.VERSION_KEY, 2)

        val result = run(listOf(step(1), step(2), step(3)))

        assertEquals(listOf(3), ranOrder)
        assertEquals(3, result.to)
    }

    @Test
    fun nothingToDoWhenUpToDate() {
        meta.putInt(SettingsMigrations.VERSION_KEY, 2)

        val result = run(listOf(step(1), step(2)))

        assertTrue(ranOrder.isEmpty())
        assertEquals(SettingsMigrations.Result(from = 2, to = 2, ran = emptyList()), result)
    }

    @Test
    fun settingsNewerThanTheAppAreLeftAlone() {
        meta.putInt(SettingsMigrations.VERSION_KEY, 5)

        val result = run(listOf(step(1), step(2)))

        assertTrue(ranOrder.isEmpty())
        assertTrue(result.newerThanApp)
        assertEquals(5, meta.getInt(SettingsMigrations.VERSION_KEY, -1))
    }

    @Test
    fun aFailingStepStopsAndIsTriedAgainNextStart() {
        val steps = listOf(step(1), step(2, fails = true), step(3))

        val result = run(steps)

        assertEquals(listOf(1), ranOrder)
        assertEquals(2, result.failed)
        assertEquals(1, meta.getInt(SettingsMigrations.VERSION_KEY, -1))
        assertTrue(logged.any { "step 2 failed" in it })

        // Next start, with step 2 fixed, carries on from step 2.
        ranOrder.clear()
        run(listOf(step(1), step(2), step(3)))
        assertEquals(listOf(2, 3), ranOrder)
        assertEquals(3, meta.getInt(SettingsMigrations.VERSION_KEY, -1))
    }

    @Test
    fun aNegativeSavedNumberStartsFromTheBeginning() {
        meta.putInt(SettingsMigrations.VERSION_KEY, -4)

        run(listOf(step(1), step(2)))

        assertEquals(listOf(1, 2), ranOrder)
        assertEquals(2, meta.getInt(SettingsMigrations.VERSION_KEY, -1))
    }

    @Test
    fun badlyNumberedStepsDoNotRun() {
        val result = run(listOf(step(1), step(3)))

        assertTrue(ranOrder.isEmpty())
        assertEquals(0, result.to)
        assertTrue(logged.any { "not run" in it })
    }

    @Test
    fun theAppVersionIsRecordedEveryStart() {
        run(listOf(step(1)), appVersion = "0.5.0")
        assertEquals("0.5.0", meta.getString(SettingsMigrations.LAST_APP_VERSION_KEY))

        run(listOf(step(1)), appVersion = "0.6.0")
        assertEquals("0.6.0", meta.getString(SettingsMigrations.LAST_APP_VERSION_KEY))
    }

    @Test
    fun numberingProblemSpotsGapsRepeatsAndOrder() {
        assertNull(SettingsMigrations.numberingProblem(listOf(step(1), step(2))))
        assertNull(SettingsMigrations.numberingProblem(emptyList()))
        assertNotNull(SettingsMigrations.numberingProblem(listOf(step(2))))
        assertNotNull(SettingsMigrations.numberingProblem(listOf(step(1), step(1))))
        assertNotNull(SettingsMigrations.numberingProblem(listOf(step(2), step(1))))
    }

    /** Catches two branches both adding the same step number. */
    @Test
    fun theRealStepListIsNumberedOneTwoThree() {
        assertNull(SettingsMigrations.numberingProblem(SettingsMigrationSteps.ALL))
    }
}
