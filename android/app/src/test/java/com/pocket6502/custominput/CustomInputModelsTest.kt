package com.pocket6502.custominput

import com.pocket6502.core.AppleModel
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.TouchpadFeel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class CustomInputModelsTest {
    @Test
    fun profileRoundTripsWithoutLosingAssignments() {
        val profile = CustomInputProfile(
            controls = listOf(
                CustomControl(
                    id = "left-dpad",
                    side = CustomSide.LEFT,
                    bounds = LogicalBounds(1f, 2f, 9f, 9f),
                    settings = ControlSettings.Dpad(
                        DpadSector.entries.associateWith { sector ->
                            if (sector == DpadSector.CENTRE) "SPC" else null
                        }
                    )
                ),
                CustomControl(
                    id = "right-stick",
                    side = CustomSide.RIGHT,
                    bounds = LogicalBounds(1f, 2f, 9f, 9f),
                    settings = ControlSettings.Joystick()
                ),
                button("dual-fire", CustomSide.RIGHT, 2)
            )
        )

        val parsed = CustomInputProfileStore.parse(
            CustomInputProfileStore.encode(profile).toString()
        )

        assertEquals(profile, parsed)
        assertTrue(CustomInputValidator.validate(parsed, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun legacyStringEncodedControlArrayIsRecovered() {
        val profile = CustomInputProfile(
            controls = listOf(key("left-s", CustomSide.LEFT, "S"))
        )
        val encoded = CustomInputProfileStore.encode(profile)
        encoded.put("controls", encoded.getJSONArray("controls").toString())

        val parsed = CustomInputProfileStore.parse(encoded.toString())

        assertEquals(profile, parsed)
    }

    @Test
    fun sharedProfileRoundTripsWithKeyboardFamily() {
        val profile = CustomInputProfile(
            id = "shared-profile",
            name = "Lode Runner",
            controls = listOf(key("left-s", CustomSide.LEFT, "S"))
        )

        val (family, parsed) = CustomInputProfileStore.parseExport(
            CustomInputProfileStore.encodeExport(
                AppleKeyboardFamily.APPLE_IIE,
                profile
            ).toString(),
            AppleModel.CATALOG.keyboards
        )

        assertEquals(AppleKeyboardFamily.APPLE_IIE, family)
        assertEquals(profile, parsed)
    }

    @Test
    fun sharedProfileForAnUnknownKeyboardIsRejected() {
        val exported = CustomInputProfileStore.encodeExport(
            AppleKeyboardFamily.APPLE_IIE,
            CustomInputProfile()
        )
        exported.put("keyboardFamily", "APPLE_IIC")

        val error = assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parseExport(exported.toString(), AppleModel.CATALOG.keyboards)
        }
        assertEquals("Unknown keyboard family APPLE_IIC", error.message)
    }

    @Test
    fun sharedProfileRejectsUnknownFormat() {
        val exported = CustomInputProfileStore.encodeExport(
            AppleKeyboardFamily.APPLE_IIE,
            CustomInputProfile()
        )
        exported.put("format", "some-other-app")

        assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parseExport(exported.toString(), AppleModel.CATALOG.keyboards)
        }
    }

    @Test
    fun sameKeyMayAppearOnceOnEachSide() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("left-a", CustomSide.LEFT, "A"),
                key("right-a", CustomSide.RIGHT, "A")
            )
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun reptIsAcceptedAsAKeyboardAction() {
        val profile = CustomInputProfile(
            controls = listOf(key("left-rept", CustomSide.LEFT, "REPT"))
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_II).isEmpty())
    }

    @Test
    fun validationRejectsActionsFromAnotherKeyboardFamily() {
        val appleIIeOnly = CustomInputProfile(
            controls = listOf(key("left-caps", CustomSide.LEFT, "CAPS"))
        )
        val appleIIOnly = CustomInputProfile(
            controls = listOf(key("left-rept", CustomSide.LEFT, "REPT"))
        )

        assertTrue(
            CustomInputValidator.validate(
                appleIIeOnly,
                AppleKeyboardFamily.APPLE_II
            ).any { "Unsupported key action" in it }
        )
        assertTrue(
            CustomInputValidator.validate(
                appleIIOnly,
                AppleKeyboardFamily.APPLE_IIE
            ).any { "Unsupported key action" in it }
        )
    }

    @Test
    fun sameKeyMayAppearOnDirectKeyAndDpadOnSameSide() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("left-a", CustomSide.LEFT, "A"),
                CustomControl(
                    id = "left-dpad",
                    side = CustomSide.LEFT,
                    bounds = LogicalBounds(1f, 8f, 9f, 9f),
                    settings = ControlSettings.Dpad(mapOf(DpadSector.NORTH to "A"))
                )
            )
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun sameKeyMayAppearTwiceOnOneStripWithDifferentLabels() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("left-fire", CustomSide.LEFT, "SPC", text = "FIRE"),
                key("left-pause", CustomSide.LEFT, "SPC", text = "PAUSE")
                    .copy(bounds = LogicalBounds(1f, 10f, 4f, 3f))
            )
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
        val parsed = CustomInputProfileStore.parse(
            CustomInputProfileStore.encode(profile).toString()
        )
        assertEquals(profile, parsed)
    }

    @Test
    fun sameKeyMayAppearOnSeveralSegmentsOfOneDpad() {
        val profile = CustomInputProfile(
            controls = listOf(
                CustomControl(
                    id = "left-dpad",
                    side = CustomSide.LEFT,
                    bounds = LogicalBounds(1f, 8f, 9f, 9f),
                    settings = ControlSettings.Dpad(
                        DpadSector.entries.associateWith { sector ->
                            if (sector == DpadSector.NORTH_WEST || sector == DpadSector.NORTH_EAST) "W"
                            else null
                        }
                    )
                )
            )
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun newerProfileVersionAsksTheUserToUpdate() {
        val encoded = CustomInputProfileStore.encode(CustomInputProfile())
        encoded.put("schemaVersion", CUSTOM_SCHEMA_VERSION + 1)
        // A newer version may also drop or rename fields; the version is
        // checked first so the message is still about updating.
        encoded.remove("canvas")

        val error = assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parse(encoded.toString())
        }
        assertEquals(CustomProfileVersions.NEWER_VERSION_MESSAGE, error.message)
    }

    @Test
    fun newerExportVersionAsksTheUserToUpdate() {
        val exported = CustomInputProfileStore.encodeExport(
            AppleKeyboardFamily.APPLE_IIE,
            CustomInputProfile()
        )
        exported.put("exportVersion", CUSTOM_PROFILE_EXPORT_VERSION + 1)
        exported.remove("keyboardFamily")

        val error = assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parseExport(exported.toString(), AppleModel.CATALOG.keyboards)
        }
        assertEquals(CustomProfileVersions.NEWER_VERSION_MESSAGE, error.message)
    }

    @Test
    fun profileVersionBelowOneIsRejected() {
        val encoded = CustomInputProfileStore.encode(CustomInputProfile())
        encoded.put("schemaVersion", 0)

        assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parse(encoded.toString())
        }
    }

    @Test
    fun exportIsWrittenAtTheLowestVersionThatDescribesTheProfile() {
        val profile = CustomInputProfile(
            controls = listOf(key("left-s", CustomSide.LEFT, "S"))
        )
        val exported = CustomInputProfileStore.encodeExport(AppleKeyboardFamily.APPLE_IIE, profile)

        assertEquals(
            CustomProfileVersions.minimumSchemaVersion(profile),
            exported.getJSONObject("profile").getInt("schemaVersion")
        )
    }

    @Test
    fun dpadIsLimitedToOnePerSide() {
        val profile = CustomInputProfile(
            controls = listOf(
                dpad("left-one", CustomSide.LEFT, 0f),
                dpad("left-two", CustomSide.LEFT, 10f),
                dpad("right-one", CustomSide.RIGHT, 0f)
            )
        )

        assertTrue(
            CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE)
                .any { "one D-pad" in it }
        )
    }

    @Test
    fun joystickAndButtonsAreGloballyUnique() {
        val profile = CustomInputProfile(
            controls = listOf(
                joystick("stick-left", CustomSide.LEFT),
                joystick("stick-right", CustomSide.RIGHT),
                button("b0-left", CustomSide.LEFT, 0),
                button("b0-right", CustomSide.RIGHT, 0)
            )
        )
        val errors = CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE)

        assertTrue(errors.any { "one analog joystick" in it })
        assertTrue(errors.any { "Button 0" in it })
    }

    @Test
    fun combinedButtonMayCoexistWithIndividualButtons() {
        val profile = CustomInputProfile(
            controls = listOf(
                button("b0", CustomSide.LEFT, 0),
                button("b1", CustomSide.RIGHT, 1),
                button("dual", CustomSide.RIGHT, 2)
            )
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun keyLabelKeepsTwoTrimmedLines() {
        assertEquals("A\nATK", KeyLabelRules.normalize("  A \n ATK  "))
        assertEquals("LOOK", KeyLabelRules.fromLines("LOOK", "   "))
        assertEquals("ATK", KeyLabelRules.fromLines("", "ATK"))
        assertEquals("", KeyLabelRules.fromLines(" ", ""))
    }

    @Test
    fun keyLabelIsCappedNotRejected() {
        assertEquals("ABCDEFGH", KeyLabelRules.normalize("ABCDEFGHIJKL"))
        assertEquals("ONE\nTWO", KeyLabelRules.normalize("ONE\nTWO\nTHREE"))
        assertEquals("AB", KeyLabelRules.normalize("A\tB"))
        assertEquals(listOf("A", "ATK"), KeyLabelRules.lines("A\r\nATK"))
    }

    @Test
    fun keyLabelCountsSymbolsAsOneCharacter() {
        assertEquals("⇧1★↑⇧1★↑", KeyLabelRules.normalize("⇧1★↑⇧1★↑⇧"))
    }

    @Test
    fun importShortensOverlongLabels() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("look", CustomSide.LEFT, "L", text = "LOOKAROUND\nHERE\nEXTRA")
            )
        )
        val parsed = CustomInputProfileStore.parse(
            CustomInputProfileStore.encode(profile).toString()
        )
        assertEquals(ControlSettings.Key("L", "LOOKAROU\nHERE"), parsed.controls.single().settings)
        assertTrue(CustomInputValidator.validate(parsed, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun shiftedKeysGetShiftArrowLabels() {
        val keys = AppleKeyboardFamily.APPLE_IIE.keys
        assertEquals("⇧1", keys.paletteName("!"))
        assertEquals("⇧0", keys.paletteName(")"))
        assertEquals("⇧8", keys.paletteName("*"))
        assertEquals("⇧/", keys.paletteName("?"))
        assertEquals("⇧=", keys.paletteName("+"))
        assertEquals("⇧'", keys.paletteName("\""))
        assertEquals("⇧`", keys.paletteName("~"))
        assertEquals("1", keys.paletteName("1"))
        assertEquals("A", keys.paletteName("A"))
        assertEquals("RETURN", keys.paletteName("RET"))
        assertEquals("^S", keys.paletteName("\u0013"))
        keys.shiftedKeys.forEach { assertTrue(it.text, it.text.startsWith("⇧")) }
    }

    @Test
    fun ctrlKeyStoresRawCodeAndShowsCaretLabel() {
        assertEquals("\u0013", KeyActionRegistry.ctrlAction('S'))
        assertEquals("\u0001", KeyActionRegistry.ctrlAction('a'))
        assertEquals("^S", KeyActionRegistry.displayLabel("\u0013"))
        assertEquals("^Z", KeyActionRegistry.displayLabel("\u001a"))
        assertEquals("!", KeyActionRegistry.displayLabel("!"))
        assertEquals("ESC", KeyActionRegistry.displayLabel("ESC"))
        AppleKeyboardFamily.entries.forEach { family ->
            assertTrue(family.has("\u0013"))
            family.keys.shiftedKeys.forEach { key ->
                assertTrue("${key.action} on $family", family.has(key.action))
            }
        }
    }

    @Test
    fun shiftTypesTwentyOneCharactersOnTheIIeAndAllButTildeOnTheII() {
        val iie = AppleKeyboardFamily.APPLE_IIE.keys.shiftedKeys.map { it.action }
        assertEquals(21, iie.size)
        assertEquals(21, iie.toSet().size)
        assertEquals(iie - "~", AppleKeyboardFamily.APPLE_II.keys.shiftedKeys.map { it.action })
    }

    @Test
    fun ctrlKeyRoundTripsAndBlankLabelGetsCaret() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("save", CustomSide.LEFT, "\u0013", text = ""),
                key("bang", CustomSide.RIGHT, "!")
            )
        )
        val parsed = CustomInputProfileStore.parse(
            CustomInputProfileStore.encode(profile).toString()
        )
        assertEquals(ControlSettings.Key("\u0013", "^S"), parsed.controls[0].settings)
        assertEquals(ControlSettings.Key("!", "!"), parsed.controls[1].settings)
        assertTrue(CustomInputValidator.validate(parsed, AppleKeyboardFamily.APPLE_II).isEmpty())
        assertTrue(CustomInputValidator.validate(parsed, AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun dpadAtTheDefaultsStillExportsAsVersionOne() {
        val profile = CustomInputProfile(
            controls = listOf(dpad("left-pad", CustomSide.LEFT, 20f))
        )
        val exported = CustomInputProfileStore.encodeExport(AppleKeyboardFamily.APPLE_IIE, profile)
        val pad = exported.getJSONObject("profile").getJSONArray("controls").getJSONObject(0)

        // An older app (0.4.1) can import it, and nothing new is written.
        assertEquals(1, exported.getJSONObject("profile").getInt("schemaVersion"))
        assertEquals(false, pad.has("centreOnLift"))
        assertEquals(false, pad.has("centreOnSlide"))
    }

    @Test
    fun dpadWithAChangedCentreExportsAsVersionTwo() {
        listOf(false to true, true to false, false to false).forEach { (lift, slide) ->
            val pad = dpad("left-pad", CustomSide.LEFT, 20f, ControlSettings.Dpad(centreOnLift = lift, centreOnSlide = slide))
            val exported = CustomInputProfileStore.encodeExport(
                AppleKeyboardFamily.APPLE_IIE,
                CustomInputProfile(controls = listOf(pad))
            )

            // An older app would ignore the settings, so it must refuse the file.
            assertEquals("lift=$lift slide=$slide", 2, exported.getJSONObject("profile").getInt("schemaVersion"))
            val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), AppleModel.CATALOG.keyboards)
            assertEquals(pad.settings, imported.controls.single().settings)
        }
    }

    @Test
    fun centreSettingsOnlyCountForDpads() {
        // Unknown fields are ignored, so a key carrying these loads unchanged.
        val json = CustomInputProfileStore.encode(
            CustomInputProfile(controls = listOf(key("left-s", CustomSide.LEFT, "S")))
        )
        json.getJSONArray("controls").getJSONObject(0).put("centreOnLift", false)

        val loaded = CustomInputProfileStore.parse(json.toString()).controls.single()

        assertEquals(ControlSettings.Key("S", "S"), loaded.settings)
    }

    @Test
    fun mouseControlsExportAsVersionThree() {
        val profile = CustomInputProfile(controls = listOf(touchpad("pad", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f))))
        val exported = CustomInputProfileStore.encodeExport(AppleKeyboardFamily.APPLE_IIGS, profile)

        // An older app can't read the type, so it must say "please update" instead.
        assertEquals(3, exported.getJSONObject("profile").getInt("schemaVersion"))
        val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), AppleModel.CATALOG.keyboards)
        assertEquals(profile.controls, imported.controls)
    }

    @Test
    fun mouseControlsNeedAMachineWithAMouse() {
        val profile = CustomInputProfile(controls = listOf(mouseButton("click", CustomSide.RIGHT, LogicalBounds(0f, 0f, 4f, 4f))))

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIGS).isEmpty())
        assertEquals(
            listOf("This machine has no mouse"),
            CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIE)
        )
    }

    @Test
    fun mouseControlsTakeAnyShapeAndMayRepeat() {
        val profile = CustomInputProfile(
            controls = listOf(
                touchpad("tall", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f)),
                touchpad("wide", CustomSide.RIGHT, LogicalBounds(0f, 0f, 12f, 3f)),
                mouseButton("narrow", CustomSide.RIGHT, LogicalBounds(0f, 4f, 2f, 20f)),
                mouseButton("small", CustomSide.RIGHT, LogicalBounds(4f, 4f, 2f, 2f))
            )
        )

        assertTrue(CustomInputValidator.validate(profile, AppleKeyboardFamily.APPLE_IIGS).isEmpty())
    }

    @Test
    fun aTouchpadFromThePaletteMovesLikeThePicture() {
        assertEquals(ControlSettings.Touchpad(TouchpadFeel.DEFAULT), PaletteTemplate.Touchpad.settings)
    }

    @Test
    fun touchpadFeelIsSavedWithTheProfile() {
        val pad = touchpad("pad", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f), TouchpadFeel(sensitivity = 1.8f, acceleration = 1f))
        val profile = CustomInputProfile(controls = listOf(pad))

        val reloaded = CustomInputProfileStore.parse(CustomInputProfileStore.encode(profile).toString())

        assertEquals(pad.settings, reloaded.controls.single().settings)
    }

    @Test
    fun touchpadFeelOutsideItsRangeIsRefused() {
        val tooFast = touchpad("pad", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f), TouchpadFeel(acceleration = 6f))

        assertEquals(
            listOf("Touchpad acceleration must be between 1.0 and 5.0"),
            CustomInputValidator.validate(CustomInputProfile(controls = listOf(tooFast)), AppleKeyboardFamily.APPLE_IIGS)
        )
    }

    @Test
    fun roundControlsMustStaySquare() {
        val stretched = joystick("stick", CustomSide.LEFT).copy(bounds = LogicalBounds(1f, 1f, 9f, 6f))

        assertEquals(
            listOf("JOYSTICK must be square"),
            CustomInputValidator.validate(CustomInputProfile(controls = listOf(stretched)), AppleKeyboardFamily.APPLE_IIE)
        )
    }

    private fun touchpad(id: String, side: CustomSide, bounds: LogicalBounds, feel: TouchpadFeel = TouchpadFeel.DEFAULT) =
        CustomControl(id = id, side = side, bounds = bounds, settings = ControlSettings.Touchpad(feel))

    private fun mouseButton(id: String, side: CustomSide, bounds: LogicalBounds) =
        CustomControl(id = id, side = side, bounds = bounds, settings = ControlSettings.MouseButton)

    private fun key(id: String, side: CustomSide, action: String, text: String = action) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 4f, 3f),
        settings = ControlSettings.Key(action, text)
    )

    private fun dpad(id: String, side: CustomSide, y: Float, settings: ControlSettings.Dpad = ControlSettings.Dpad()) =
        CustomControl(id = id, side = side, bounds = LogicalBounds(1f, y, 9f, 9f), settings = settings)

    private fun joystick(id: String, side: CustomSide) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 9f, 9f),
        settings = ControlSettings.Joystick()
    )

    private fun button(id: String, side: CustomSide, index: Int) = CustomControl(
        id = id,
        side = side,
        bounds = LogicalBounds(1f, 1f, 4f, 4f),
        settings = ControlSettings.PaddleButton(index)
    )
}
