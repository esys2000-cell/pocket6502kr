package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.DeviceControls
import com.rainbowdev.pocket.core.KitKeyboard
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.has
import com.rainbowdev.pocket.input.TouchpadFeel
import com.rainbowdev.pocket.input.Turbo
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomInputModelsTest {
    @Test
    fun theDeviceControlsNamesFitAKeysFace() {
        val labels = CustomControlType.entries.mapNotNull { it.label }
        assertEquals(4, labels.size)
        for (label in labels) assertEquals(label, KeyLabelRules.normalize(label))
    }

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

        val parsed = ProfileCodec.decode(
            ProfileCodec.encode(profile).toString()
        )

        assertEquals(profile, parsed)
        assertTrue(CustomInputValidator.validate(parsed, OrbKeyboard.FULL).isEmpty())
    }

    @Test
    fun sharedProfileRoundTripsWithKeyboardFamily() {
        val profile = CustomInputProfile(
            id = "shared-profile",
            name = "Lode Runner",
            controls = listOf(key("left-s", CustomSide.LEFT, "S"))
        )

        val (family, parsed) = CustomInputProfileStore.parseExport(
            ProfileCodec.encodeExport(
                OrbModel.CATALOG.keyboards.profileFormat,
                OrbKeyboard.FULL,
                profile
            ).toString(),
            OrbModel.CATALOG.keyboards
        )

        assertEquals(OrbKeyboard.FULL, family)
        assertEquals(profile, parsed)
    }

    @Test
    fun sharedProfileForAnUnknownKeyboardIsRejected() {
        val exported = ProfileCodec.encodeExport(
            OrbModel.CATALOG.keyboards.profileFormat,
            OrbKeyboard.FULL,
            CustomInputProfile()
        ).with("keyboardFamily", "MINI")

        val error = assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
        }
        assertEquals("Unknown keyboard family MINI", error.message)
    }

    @Test
    fun sharedProfileRejectsUnknownFormat() {
        val exported = ProfileCodec.encodeExport(
            OrbModel.CATALOG.keyboards.profileFormat,
            OrbKeyboard.FULL,
            CustomInputProfile()
        ).with("format", "some-other-app")

        assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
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

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.FULL).isEmpty())
    }

    @Test
    fun reptIsAcceptedAsAKeyboardAction() {
        val profile = CustomInputProfile(
            controls = listOf(key("left-rept", CustomSide.LEFT, "REPT"))
        )

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.SMALL).isEmpty())
    }

    @Test
    fun aKeyFromAnotherKeyboardIsMarkedButTheProfileStaysValid() {
        val fullOnly = CustomInputProfile(controls = listOf(key("left-caps", CustomSide.LEFT, "CAPS")))
        val smallOnly = CustomInputProfile(controls = listOf(key("left-rept", CustomSide.LEFT, "REPT")))

        assertTrue("CAPS doesn't make it invalid on the Mark I", CustomInputValidator.validate(fullOnly, OrbKeyboard.SMALL).isEmpty())
        assertTrue("REPT doesn't make it invalid on the Mark II", CustomInputValidator.validate(smallOnly, OrbKeyboard.FULL).isEmpty())
        assertEquals(
            listOf(UnpressableKey(KeyPlace.Strip("left-caps"), "CAPS")),
            UnpressableKeys.of(fullOnly, OrbKeyboard.SMALL)
        )
        assertEquals(
            listOf(UnpressableKey(KeyPlace.Strip("left-rept"), "REPT")),
            UnpressableKeys.of(smallOnly, OrbKeyboard.FULL)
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

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.FULL).isEmpty())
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

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.FULL).isEmpty())
        val parsed = ProfileCodec.decode(
            ProfileCodec.encode(profile).toString()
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

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.FULL).isEmpty())
    }

    @Test
    fun newerProfileVersionAsksTheUserToUpdate() {
        // A newer version may also drop or rename fields; the version is
        // checked first so the message is still about updating.
        val encoded = ProfileCodec.encode(CustomInputProfile())
            .with("schemaVersion", CUSTOM_SCHEMA_VERSION + 1)
            .without("canvas")

        val error = assertThrows(IllegalArgumentException::class.java) {
            ProfileCodec.decode(encoded.toString())
        }
        assertEquals(CustomProfileVersions.NEWER_VERSION_MESSAGE, error.message)
    }

    @Test
    fun newerExportVersionAsksTheUserToUpdate() {
        val exported = ProfileCodec.encodeExport(
            OrbModel.CATALOG.keyboards.profileFormat,
            OrbKeyboard.FULL,
            CustomInputProfile()
        ).with("exportVersion", CUSTOM_PROFILE_EXPORT_VERSION + 1).without("keyboardFamily")

        val error = assertThrows(IllegalArgumentException::class.java) {
            CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
        }
        assertEquals(CustomProfileVersions.NEWER_VERSION_MESSAGE, error.message)
    }

    @Test
    fun profileVersionBelowOneIsRejected() {
        val encoded = ProfileCodec.encode(CustomInputProfile()).with("schemaVersion", 0)

        assertThrows(IllegalArgumentException::class.java) {
            ProfileCodec.decode(encoded.toString())
        }
    }

    @Test
    fun exportIsWrittenAtTheLowestVersionThatDescribesTheProfile() {
        val profile = CustomInputProfile(
            controls = listOf(key("left-s", CustomSide.LEFT, "S"))
        )
        val exported = ProfileCodec.encodeExport(OrbModel.CATALOG.keyboards.profileFormat, OrbKeyboard.FULL, profile)

        assertEquals(
            CustomProfileVersions.minimumSchemaVersion(profile),
            exported.exportedProfileVersion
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
            CustomInputValidator.validate(profile, OrbKeyboard.FULL)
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
        val errors = CustomInputValidator.validate(profile, OrbKeyboard.FULL)

        assertTrue(errors.any { "one analog joystick" in it })
        assertTrue(errors.any { "B0 may only be placed once" in it })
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

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.FULL).isEmpty())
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
        val parsed = ProfileCodec.decode(
            ProfileCodec.encode(profile).toString()
        )
        assertEquals(ControlSettings.Key("L", "LOOKAROU\nHERE"), parsed.controls.single().settings)
        assertTrue(CustomInputValidator.validate(parsed, OrbKeyboard.FULL).isEmpty())
    }

    @Test
    fun shiftedKeysGetShiftArrowLabels() {
        val keys = OrbKeyboard.FULL.keys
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
        OrbKeyboard.entries.forEach { family ->
            assertTrue(family.has("\u0013"))
            family.keys.shiftedKeys.forEach { key ->
                assertTrue("${key.action} on $family", family.has(key.action))
            }
        }
    }

    @Test
    fun shiftTypesTwentyOneCharactersOnTheIIeAndAllButTildeOnTheII() {
        val full = OrbKeyboard.FULL.keys.shiftedKeys.map { it.action }
        assertEquals(21, full.size)
        assertEquals(21, full.toSet().size)
        assertEquals(full - "~", OrbKeyboard.SMALL.keys.shiftedKeys.map { it.action })
    }

    @Test
    fun ctrlKeyRoundTripsAndBlankLabelGetsCaret() {
        val profile = CustomInputProfile(
            controls = listOf(
                key("save", CustomSide.LEFT, "\u0013", text = ""),
                key("bang", CustomSide.RIGHT, "!")
            )
        )
        val parsed = ProfileCodec.decode(
            ProfileCodec.encode(profile).toString()
        )
        assertEquals(ControlSettings.Key("\u0013", "^S"), parsed.controls[0].settings)
        assertEquals(ControlSettings.Key("!", "!"), parsed.controls[1].settings)
        assertTrue(CustomInputValidator.validate(parsed, OrbKeyboard.SMALL).isEmpty())
        assertTrue(CustomInputValidator.validate(parsed, OrbKeyboard.FULL).isEmpty())
    }

    @Test
    fun dpadAtTheDefaultsStillExportsAsVersionOne() {
        val profile = CustomInputProfile(
            controls = listOf(dpad("left-pad", CustomSide.LEFT, 20f))
        )
        val exported = ProfileCodec.encodeExport(OrbModel.CATALOG.keyboards.profileFormat, OrbKeyboard.FULL, profile)
        val pad = exported.getValue("profile").jsonObject.getValue("controls").jsonArray[0].jsonObject

        // An older app (0.4.1) can import it, and nothing new is written.
        assertEquals(1, exported.exportedProfileVersion)
        assertFalse("centreOnLift" in pad)
        assertFalse("centreOnSlide" in pad)
    }

    @Test
    fun dpadWithAChangedCentreExportsAsVersionTwo() {
        listOf(false to true, true to false, false to false).forEach { (lift, slide) ->
            val pad = dpad("left-pad", CustomSide.LEFT, 20f, ControlSettings.Dpad(centreOnLift = lift, centreOnSlide = slide))
            val exported = ProfileCodec.encodeExport(
                OrbModel.CATALOG.keyboards.profileFormat,
                OrbKeyboard.FULL,
                CustomInputProfile(controls = listOf(pad))
            )

            // An older app would ignore the settings, so it must refuse the file.
            assertEquals("lift=$lift slide=$slide", 2, exported.exportedProfileVersion)
            val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
            assertEquals(pad.settings, imported.controls.single().settings)
        }
    }

    @Test
    fun centreSettingsOnlyCountForDpads() {
        // Unknown fields are ignored, so a key carrying these loads unchanged.
        val encoded = ProfileCodec.encode(
            CustomInputProfile(controls = listOf(key("left-s", CustomSide.LEFT, "S")))
        )
        val control = encoded.getValue("controls").jsonArray[0].jsonObject.with("centreOnLift", JsonPrimitive(false))
        val json = encoded.with("controls", JsonArray(listOf(control)))

        val loaded = ProfileCodec.decode(json.toString()).controls.single()

        assertEquals(ControlSettings.Key("S", "S"), loaded.settings)
    }

    @Test
    fun mouseControlsExportAsVersionThree() {
        val profile = CustomInputProfile(controls = listOf(touchpad("pad", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f))))
        val exported = ProfileCodec.encodeExport(OrbModel.CATALOG.keyboards.profileFormat, OrbKeyboard.GRAND, profile)

        // An older app can't read the type, so it must say "please update" instead.
        assertEquals(3, exported.exportedProfileVersion)
        val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
        assertEquals(profile.controls, imported.controls)
    }

    @Test
    fun aRightMouseButtonExportsAsVersionFiveAndComesBack() {
        val left = CustomInputProfile(controls = listOf(mouseButton("l", CustomSide.RIGHT, LogicalBounds(0f, 0f, 4f, 4f))))
        val both = left.copy(controls = left.controls + mouseButton("r", CustomSide.RIGHT, LogicalBounds(4f, 0f, 4f, 4f), index = 1))
        val format = KitModel.CATALOG.keyboards.profileFormat

        assertEquals(3, ProfileCodec.encodeExport(format, KitKeyboard, left).exportedProfileVersion)
        // An older app would press the left button for it, so it must say "please update" instead.
        val exported = ProfileCodec.encodeExport(format, KitKeyboard, both)
        assertEquals(5, exported.exportedProfileVersion)
        val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), KitModel.CATALOG.keyboards)
        assertEquals(both.controls, imported.controls)
    }

    @Test
    fun aVersionFiveMouseButtonsProfileLoads() {
        val json = requireNotNull(javaClass.classLoader?.getResource("custominput/profile-v5-mouse-buttons.json")).readText()
        val profile = ProfileCodec.decode(json)
        assertEquals(emptyList<String>(), CustomInputValidator.validate(profile, KitKeyboard))
        val byId = profile.controls.associateBy { it.id }

        assertEquals(ControlSettings.MouseButton(0), byId.getValue("right-left-button").settings)
        assertEquals(ControlSettings.MouseButton(1), byId.getValue("right-right-button").settings)
        assertEquals(profile, ProfileCodec.decode(ProfileCodec.encode(profile).toString()))
    }

    @Test
    fun aTurboFireButtonExportsAsVersionSixAndComesBack() {
        val plain = CustomInputProfile(controls = listOf(fireButton("f", turbo = null)))
        val turbo = CustomInputProfile(controls = listOf(fireButton("f", turbo = Turbo(12))))
        val format = OrbModel.CATALOG.keyboards.profileFormat

        assertEquals(1, ProfileCodec.encodeExport(format, OrbKeyboard.FULL, plain).exportedProfileVersion)
        // An older app would hold the fire down for it, so it must say "please update" instead.
        val exported = ProfileCodec.encodeExport(format, OrbKeyboard.FULL, turbo)
        assertEquals(6, exported.exportedProfileVersion)
        val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
        assertEquals(turbo.controls, imported.controls)
    }

    @Test
    fun aVersionSixTurboProfileLoads() {
        val json = requireNotNull(javaClass.classLoader?.getResource("custominput/profile-v6-turbo.json")).readText()
        val profile = ProfileCodec.decode(json)
        assertEquals(emptyList<String>(), CustomInputValidator.validate(profile, OrbKeyboard.FULL))
        val byId = profile.controls.associateBy { it.id }

        assertEquals(ControlSettings.PaddleButton(0), byId.getValue("plain-fire").settings)
        assertEquals(ControlSettings.PaddleButton(1, Turbo(12)), byId.getValue("turbo-fire").settings)
        assertEquals(profile, ProfileCodec.decode(ProfileCodec.encode(profile).toString()))
    }

    @Test
    fun aTurboRateOutOfItsRangeIsRefused() {
        val profile = CustomInputProfile(controls = listOf(fireButton("f", turbo = Turbo(40))))
        assertEquals(listOf("Fire button turbo must be between 5 and 15 presses a second"), CustomInputValidator.validate(profile, OrbKeyboard.FULL))
    }

    @Test
    fun aMouseButtonTheMouseHasntGotIsRefused() {
        val profile = CustomInputProfile(controls = listOf(mouseButton("r", CustomSide.RIGHT, LogicalBounds(0f, 0f, 4f, 4f), index = 1)))

        assertTrue(CustomInputValidator.validate(profile, KitKeyboard).isEmpty())
        assertEquals(listOf("Mouse button must be MOUSE BUTTON"), CustomInputValidator.validate(profile, OrbKeyboard.GRAND))
    }

    @Test
    fun mouseControlsNeedAMachineWithAMouse() {
        val profile = CustomInputProfile(controls = listOf(mouseButton("click", CustomSide.RIGHT, LogicalBounds(0f, 0f, 4f, 4f))))

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.GRAND).isEmpty())
        assertEquals(
            listOf("This machine has nothing a MOUSE BUTTON could drive"),
            CustomInputValidator.validate(profile, OrbKeyboard.FULL)
        )
    }

    @Test
    fun dialControlsNeedAMachineWithADial() {
        val profile = CustomInputProfile(controls = listOf(dial("dial", CustomSide.LEFT), dialFire("fire", CustomSide.RIGHT)))

        assertTrue(CustomInputValidator.validate(profile, KitKeyboard).isEmpty())
        assertEquals(
            "the Grand has a mouse, not a dial",
            listOf("This machine has nothing a DIAL could drive", "This machine has nothing a PADDLE FIRE could drive"),
            CustomInputValidator.validate(profile, OrbKeyboard.GRAND)
        )
    }

    @Test
    fun dialControlsExportAsVersionFourAndComeBack() {
        val profile = CustomInputProfile(controls = listOf(dial("dial", CustomSide.LEFT), dialFire("fire", CustomSide.RIGHT)))
        val exported = ProfileCodec.encodeExport(KitModel.CATALOG.keyboards.profileFormat, KitKeyboard, profile)

        // An older app can't read the types, so it must say "please update" instead.
        assertEquals(4, exported.exportedProfileVersion)
        val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), KitModel.CATALOG.keyboards)
        assertEquals(profile.controls, imported.controls)
    }

    @Test
    fun aVersionFourDialProfileLoads() {
        val json = requireNotNull(javaClass.classLoader?.getResource("custominput/profile-v4-dial.json")).readText()
        val profile = ProfileCodec.decode(json)
        assertEquals(emptyList<String>(), CustomInputValidator.validate(profile, KitKeyboard))
        val byId = profile.controls.associateBy { it.id }

        assertEquals(ControlSettings.Dial, byId.getValue("left-dial").settings)
        assertEquals(LogicalBounds(0f, 10f, 12f, 12f), byId.getValue("left-dial").bounds)
        assertEquals(ControlSettings.DialFire, byId.getValue("right-fire").settings)
        assertEquals(ControlSettings.Touchpad(), byId.getValue("right-pad").settings)
        assertEquals(profile, ProfileCodec.decode(ProfileCodec.encode(profile).toString()))
    }

    @Test
    fun thePaletteOffersTheTilesForTheInputsAKeyboardsDevicesTake() {
        assertEquals(
            listOf("TOUCHPAD", "MOUSE BUTTON"),
            PaletteTemplate.devices(DeviceControls.MOUSE).map { it.title }
        )
        assertEquals(
            listOf("TOUCHPAD", "LEFT BUTTON", "RIGHT BUTTON", "DIAL", "PADDLE FIRE"),
            PaletteTemplate.devices(checkNotNull(KitKeyboard.deviceControls)).map { it.title }
        )
    }

    @Test
    fun eachMouseButtonsTileShowsWhereThatButtonIs() {
        val (left, right) = PaletteTemplate.devices(checkNotNull(KitKeyboard.deviceControls))
            .filter { it.type == CustomControlType.MOUSE_BUTTON }
        val profile = CustomInputProfile(controls = listOf(mouseButton("r", CustomSide.RIGHT, LogicalBounds(0f, 0f, 4f, 4f), index = 1)))

        assertEquals("", stripUsage(profile, left))
        assertEquals("→", stripUsage(profile, right))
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

        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.GRAND).isEmpty())
    }

    @Test
    fun aTouchpadFromThePaletteMovesLikeThePicture() {
        val touchpad = PaletteTemplate.devices(DeviceControls.MOUSE).single { it.type == CustomControlType.TOUCHPAD }
        assertEquals(ControlSettings.Touchpad(TouchpadFeel.DEFAULT), touchpad.settings)
    }

    @Test
    fun touchpadFeelIsSavedWithTheProfile() {
        val pad = touchpad("pad", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f), TouchpadFeel(sensitivity = 1.8f, acceleration = 1f))
        val profile = CustomInputProfile(controls = listOf(pad))

        val reloaded = ProfileCodec.decode(ProfileCodec.encode(profile).toString())

        assertEquals(pad.settings, reloaded.controls.single().settings)
    }

    @Test
    fun touchpadFeelOutsideItsRangeIsRefused() {
        val tooFast = touchpad("pad", CustomSide.LEFT, LogicalBounds(0f, 0f, 12f, 32f), TouchpadFeel(acceleration = 6f))

        assertEquals(
            listOf("Touchpad acceleration must be between 1.0 and 5.0"),
            CustomInputValidator.validate(CustomInputProfile(controls = listOf(tooFast)), OrbKeyboard.GRAND)
        )
    }

    @Test
    fun roundControlsMustStaySquare() {
        val stretched = joystick("stick", CustomSide.LEFT).copy(bounds = LogicalBounds(1f, 1f, 9f, 6f))

        assertEquals(
            listOf("JOYSTICK must be square"),
            CustomInputValidator.validate(CustomInputProfile(controls = listOf(stretched)), OrbKeyboard.FULL)
        )
    }

    private fun touchpad(id: String, side: CustomSide, bounds: LogicalBounds, feel: TouchpadFeel = TouchpadFeel.DEFAULT) =
        CustomControl(id = id, side = side, bounds = bounds, settings = ControlSettings.Touchpad(feel))

    private fun fireButton(id: String, turbo: Turbo?) =
        CustomControl(id = id, side = CustomSide.RIGHT, bounds = LogicalBounds(0f, 8f, 4f, 4f), settings = ControlSettings.PaddleButton(0, turbo))

    private fun mouseButton(id: String, side: CustomSide, bounds: LogicalBounds, index: Int = 0) =
        CustomControl(id = id, side = side, bounds = bounds, settings = ControlSettings.MouseButton(index))

    private fun dial(id: String, side: CustomSide) =
        CustomControl(id = id, side = side, bounds = LogicalBounds(1f, 1f, 9f, 9f), settings = ControlSettings.Dial)

    private fun dialFire(id: String, side: CustomSide) =
        CustomControl(id = id, side = side, bounds = LogicalBounds(1f, 12f, 4f, 4f), settings = ControlSettings.DialFire)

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
