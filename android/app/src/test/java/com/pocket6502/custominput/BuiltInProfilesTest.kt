package com.pocket6502.custominput

import com.pocket6502.core.AppleModel
import com.pocket6502.input.AppleKeyboardFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BuiltInProfilesTest {
    private val iie = AppleKeyboardFamily.APPLE_IIE
    private val ii = AppleKeyboardFamily.APPLE_II
    private val iigs = AppleKeyboardFamily.APPLE_IIGS

    @Test
    fun eachFileIsListedOnlyForItsOwnMachine() {
        val bundled = listOf(
            iie to game("game-lode", "Lode Runner"),
            ii to game("game-lode-ii", "Lode Runner"),
            ii to game("game-only-ii", "Apple II Only")
        )

        assertEquals(listOf("game-lode"), BuiltInProfiles.forFamily(bundled, iie).map { it.id })
        assertEquals(
            listOf("game-lode-ii", "game-only-ii"),
            BuiltInProfiles.forFamily(bundled, ii).map { it.id }
        )
    }

    @Test
    fun builtInIdsAreRecognised() {
        assertTrue(BuiltInProfiles.isBuiltIn("game-lode"))
        assertFalse(BuiltInProfiles.isBuiltIn("8c1e-uuid"))
        assertFalse(BuiltInProfiles.isBuiltIn(null))
    }

    @Test
    fun builtInFileMustUseTheBuiltInIdPrefix() {
        val json = CustomInputProfileStore.encodeExport(iie, game("not-builtin", "X")).toString()

        val result = runCatching { BuiltInProfiles.parse(json, AppleModel.CATALOG.keyboards) }

        assertTrue(result.isFailure)
    }

    /**
     * Every built-in ID that has ever shipped. Bookmarks and the "profile in
     * use" setting store these, so one must never be renamed or removed.
     * Add new games here; never delete a line.
     */
    private val shippedIds = setOf(
        "game-burgertime",
        "game-burgertime-ii",
        "game-karateka",
        "game-karateka-ii",
        "game-lode-runner",
        "game-lode-runner-ii",
        "game-ultima-iv",
        "game-ultima-iv-ii",
        "game-ultima-v",
        "game-ultima-v-ii",
        "game-wavy-navy",
        "game-wavy-navy-ii",
        "game-bards-tale",
        "game-beyond-castle-wolfenstein",
        "game-beyond-castle-wolfenstein-ii",
        "game-choplifter",
        "game-choplifter-ii",
        "game-drol",
        "game-drol-ii",
        "game-montezumas-revenge",
        "game-montezumas-revenge-ii",
        "game-prince-of-persia",
        "game-nox-archaist",
        "game-zaxxon",
        "game-zaxxon-ii",
        "game-controller",
        "game-controller-ii",
        "game-controller-gs",
        "game-mouse-gs"
    )

    /** The Gamepad built-ins carry exactly the app's default controller map. */
    @Test
    fun theGamepadBuiltInsHoldTheDefaultMap() {
        listOf("controller.json" to iie, "controller-ii.json" to ii, "controller-gs.json" to iigs).forEach { (name, family) ->
            val file = bundledFiles().first { it.name == name }
            val (fileFamily, profile) = BuiltInProfiles.parse(file.readText(), AppleModel.CATALOG.keyboards)
            assertEquals(name, family, fileFamily)
            assertEquals(name, "Gamepad", profile.name)
            assertEquals(name, ControllerMap.default(family), profile.controller)
            assertTrue("$name has no touch controls", profile.controls.isEmpty())
            assertEquals(name, family.gamepadProfileId, profile.id)
        }
    }

    @Test
    fun everyShippedBuiltInIdStillExists() {
        val ids = bundledFiles().map { BuiltInProfiles.parse(it.readText(), AppleModel.CATALOG.keyboards).second.id }.toSet()

        val missing = shippedIds - ids
        assertTrue(
            "Built-in IDs removed or renamed: $missing. Players' bookmarks use them; restore them.",
            missing.isEmpty()
        )
        val unlisted = ids - shippedIds
        assertTrue("New built-in IDs $unlisted: add them to shippedIds.", unlisted.isEmpty())
    }

    /** Every file that ships must load, be valid for its family, and have a unique ID and name. */
    @Test
    fun bundledGameProfilesAreValid() {
        val files = bundledFiles()
        val parsed = files.sortedBy { it.name }.map { file ->
            val (family, profile) = runCatching { BuiltInProfiles.parse(file.readText(), AppleModel.CATALOG.keyboards) }
                .getOrElse { throw AssertionError("${file.name}: ${it.message}", it) }
            // Checked against the file's own machine: an Apple II file can't
            // use keys the Apple II doesn't have (↑ ↓, TAB, DEL, CAPS...).
            val errors = CustomInputValidator.validate(profile, family)
            assertTrue("${file.name}: $errors", errors.isEmpty())
            family to profile
        }
        val ids = parsed.map { it.second.id }
        assertEquals("Duplicate built-in IDs: $ids", ids.size, ids.toSet().size)
        // The same game can ship for both machines, but only once per machine.
        parsed.groupBy({ it.first }, { it.second.name.lowercase() }).forEach { (family, names) ->
            assertEquals("Duplicate built-in names for $family: $names", names.size, names.toSet().size)
        }
    }

    private fun game(id: String, name: String) = CustomInputProfile(
        id = id,
        name = name,
        controls = listOf(key("left-space", "SPC"))
    )

    private fun key(id: String, action: String) = CustomControl(
        id = id,
        side = CustomSide.LEFT,
        bounds = LogicalBounds(1f, 1f, 4f, 3f),
        settings = ControlSettings.Key(action, text = action)
    )

    private fun bundledFiles(): List<File> {
        val directory = File("src/main/assets/${BuiltInProfiles.ASSET_DIRECTORY}")
        val files = directory.listFiles { file -> file.extension == "json" }.orEmpty().toList()
        assertTrue("No built-in profiles found in ${directory.absolutePath}", files.isNotEmpty())
        return files
    }
}
