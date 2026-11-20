package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.core.storage.StoredJson
import com.rainbowdev.pocket.core.storage.VersionedFormat
import com.rainbowdev.pocket.input.TouchpadFeel
import com.rainbowdev.pocket.input.Turbo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Custom input profiles as JSON, and back ([VersionedFormat]): a profile as
 * its file keeps it, and an export (the profile with its keyboard family).
 * The format's version history is at [CUSTOM_SCHEMA_VERSION]. Reading throws
 * [IllegalArgumentException], with a message that says why.
 */
object ProfileCodec {
    private val profiles = VersionedFormat(
        StoredProfile.serializer(), CUSTOM_SCHEMA_VERSION,
        // No step converts anything: 2 added optional D-pad fields, 3 and 4 new control types,
        // 5 an optional mouse button field, 6 an optional fire button field.
        listOf(
            FormatUpgrade.unchanged(1), FormatUpgrade.unchanged(2), FormatUpgrade.unchanged(3), FormatUpgrade.unchanged(4),
            FormatUpgrade.unchanged(5)
        ),
        newer = VersionedFormat.Newer.Refused(CustomProfileVersions.NEWER_VERSION_MESSAGE),
        label = "custom profile schema",
        json = StoredJson.readable
    )

    private val exports = VersionedFormat(
        StoredExport.serializer(), CUSTOM_PROFILE_EXPORT_VERSION, upgrades = emptyList(),
        newer = VersionedFormat.Newer.Refused(CustomProfileVersions.NEWER_VERSION_MESSAGE),
        label = "profile export version", versionKey = "exportVersion",
        json = StoredJson.readable
    )

    /** A profile read, the version its file was at, and how many of its key labels were cut to fit ([KeyLabelRules.cuts]). */
    data class Stored(val profile: CustomInputProfile, val version: Int, val shortenedLabels: Int)

    /** An export read: its keyboard family's id, its profile, and how many key labels were cut to fit. */
    data class Export(val familyId: String, val profile: CustomInputProfile, val shortenedLabels: Int)

    fun encode(profile: CustomInputProfile, version: Int = CUSTOM_SCHEMA_VERSION): JsonObject =
        profiles.encode(StoredProfile.of(profile), version)

    fun decode(text: String): CustomInputProfile = decodeStored(text).profile

    fun decodeStored(text: String): Stored = decodeStored(StoredJson.format.parseToJsonElement(text).jsonObject)

    /** Exports are written at the lowest version that describes the profile, so older apps can read them. */
    fun encodeExport(format: String, family: KeyboardLayout, profile: CustomInputProfile): JsonObject = exports.encode(
        StoredExport(format, family.id, encode(profile, CustomProfileVersions.minimumSchemaVersion(profile)))
    )

    /** Reads an export, refusing one whose "format" isn't [format] (see [com.rainbowdev.pocket.core.KeyboardCatalog.profileFormat]). */
    fun decodeExport(text: String, format: String): Export {
        val root = StoredJson.format.parseToJsonElement(text).jsonObject
        require((root["format"] as? JsonPrimitive)?.contentOrNull == format) { "Not a custom profile this app can open" }
        val export = exports.decode(root)
        val stored = decodeStored(export.profile)
        return Export(export.keyboardFamily, stored.profile, stored.shortenedLabels)
    }

    /** [json] as a file holds it: indented, for people who open it. */
    fun text(json: JsonObject): String = StoredJson.readable.encodeToString(JsonObject.serializer(), json)

    private fun decodeStored(json: JsonObject): Stored {
        // The version is checked first, so a newer profile gets "please update", not an error about its contents.
        val version = profiles.versionOf(json)
        val stored = profiles.decode(json)
        return Stored(stored.toProfile(), version, stored.shortenedLabels)
    }
}

/** An export's JSON, key for key ([ProfileCodec.encodeExport]). */
@Serializable
private data class StoredExport(val format: String, val keyboardFamily: String, val profile: JsonObject)

/** A profile's JSON, key for key. */
@Serializable
private data class StoredProfile(
    val id: String,
    val name: String,
    val canvas: Canvas,
    val controls: List<StoredControl>,
    val controller: StoredController? = null
) {
    @Serializable
    data class Canvas(val widthUnits: Float, val heightUnits: Float, val snapUnits: Float)

    /** Its key labels that are cut to fit when read ([KeyLabelRules.cuts]). */
    val shortenedLabels: Int get() = controls.count { it.type.uppercase() == CustomControlType.KEY.name && it.text?.let(KeyLabelRules::cuts) == true }

    fun toProfile() = CustomInputProfile(
        id = id, name = name,
        widthUnits = canvas.widthUnits, heightUnits = canvas.heightUnits, snapUnits = canvas.snapUnits,
        controls = controls.map { it.toControl() },
        controller = controller?.toMap()
    )

    companion object {
        fun of(p: CustomInputProfile) = StoredProfile(
            p.id, p.name, Canvas(p.widthUnits, p.heightUnits, p.snapUnits),
            p.controls.map(StoredControl::of), p.controller?.let(StoredController::of)
        )
    }
}

/**
 * A control's JSON: its place, its type, and that type's settings at the
 * same level. A setting another type has is ignored.
 */
@Serializable
private data class StoredControl(
    val id: String,
    val type: String,
    val side: String,
    val bounds: Bounds,
    val text: String? = null,
    val action: String? = null,
    /** Every D-pad slice, a null one included: older apps require all nine. */
    val assignments: Map<String, String?>? = null,
    /** Written only when either is off (version 2), so a D-pad at the defaults exports as version 1. */
    val centreOnLift: Boolean? = null,
    val centreOnSlide: Boolean? = null,
    val deadZone: Float? = null,
    val sensitivity: Float? = null,
    val responseCurve: Float? = null,
    val acceleration: Float? = null,
    val buttonIndex: Int? = null,
    /** A fire button's TURBO, presses a second; written only when it's on (version 6). */
    val turbo: Int? = null
) {
    @Serializable
    data class Bounds(val x: Float, val y: Float, val width: Float, val height: Float)

    fun toControl(): CustomControl {
        val type = CustomControlType.valueOf(type.uppercase())
        return CustomControl(
            id = id,
            side = CustomSide.valueOf(side.uppercase()),
            bounds = LogicalBounds(bounds.x, bounds.y, bounds.width, bounds.height),
            settings = settings(type)
        )
    }

    private fun settings(type: CustomControlType): ControlSettings = when (type) {
        CustomControlType.KEY -> {
            val action = requireNotNull(action) { "Unsupported key action" }
            val label = KeyLabelRules.normalize(required(text, "text")).ifBlank {
                // A control code has nothing printable to show, so give it "^S" style text.
                if (KeyActionRegistry.isControlCharacter(action)) KeyActionRegistry.displayLabel(action) else ""
            }
            ControlSettings.Key(action, label)
        }
        CustomControlType.DPAD -> {
            val slices = required(assignments, "assignments")
            val missing = DpadSector.entries.map { it.jsonName }.toSet() - slices.keys
            require(missing.isEmpty()) { "Missing assignments fields: $missing" }
            ControlSettings.Dpad(
                assignments = DpadSector.entries.associateWith { slices[it.jsonName] },
                centreOnLift = centreOnLift ?: true,
                centreOnSlide = centreOnSlide ?: true
            )
        }
        CustomControlType.JOYSTICK -> {
            val d = JoystickShape.DEFAULT
            ControlSettings.Joystick(JoystickShape(deadZone ?: d.deadZone, sensitivity ?: d.sensitivity, responseCurve ?: d.responseCurve))
        }
        CustomControlType.PADDLE_BUTTON -> ControlSettings.PaddleButton(required(buttonIndex, "buttonIndex"), turbo?.let(::Turbo))
        CustomControlType.TOUCHPAD -> {
            val d = TouchpadFeel.DEFAULT
            ControlSettings.Touchpad(TouchpadFeel(sensitivity = sensitivity ?: d.sensitivity, acceleration = acceleration ?: d.acceleration))
        }
        CustomControlType.MOUSE_BUTTON -> ControlSettings.MouseButton(buttonIndex ?: 0)
        CustomControlType.DIAL -> ControlSettings.Dial
        CustomControlType.DIAL_FIRE -> ControlSettings.DialFire
    }

    private fun <T : Any> required(value: T?, field: String): T = requireNotNull(value) { "Missing control fields: [$field]" }

    companion object {
        fun of(c: CustomControl): StoredControl {
            val b = c.bounds
            val base = StoredControl(c.id, c.type.name.lowercase(), c.side.name.lowercase(), Bounds(b.x, b.y, b.width, b.height))
            return when (val s = c.settings) {
                is ControlSettings.Key -> base.copy(text = s.text, action = s.action)
                is ControlSettings.Dpad -> base.copy(
                    assignments = DpadSector.entries.associate { it.jsonName to s.assignments[it] },
                    centreOnLift = s.centreOnLift.takeIf { s.hasCustomCentre },
                    centreOnSlide = s.centreOnSlide.takeIf { s.hasCustomCentre }
                )
                is ControlSettings.Joystick ->
                    base.copy(deadZone = s.shape.deadZone, sensitivity = s.shape.sensitivity, responseCurve = s.shape.responseCurve)
                is ControlSettings.PaddleButton -> base.copy(buttonIndex = s.index, turbo = s.turbo?.pressesPerSecond)
                is ControlSettings.Touchpad -> base.copy(sensitivity = s.feel.sensitivity, acceleration = s.feel.acceleration)
                // Written only for a button other than the left (version 5), so a left one exports as version 3.
                is ControlSettings.MouseButton -> base.copy(buttonIndex = s.index.takeIf { it != 0 })
                ControlSettings.Dial, ControlSettings.DialFire -> base
            }
        }
    }
}

/** A profile's "controller" JSON (format in ControllerMap.kt). */
@Serializable
private data class StoredController(
    val buttons: Map<String, Button> = emptyMap(),
    val dpad: Directional? = null,
    val leftStick: Directional? = null,
    val rightStick: Directional? = null
) {
    /** A button's action: a key, or a fire button. */
    @Serializable
    data class Button(val key: String? = null, val fire: Int? = null)

    /** A D-pad or stick: its mode, its keys (keys mode), and its shape (a stick as the joystick). */
    @Serializable
    data class Directional(
        val mode: String,
        val keys: Map<String, String>? = null,
        val deadZone: Float? = null,
        val sensitivity: Float? = null,
        val responseCurve: Float? = null
    ) {
        fun toMap(): PadDirectionalMap {
            val mode = PadDirectionalMode.entries.firstOrNull { it.jsonName == mode }
                ?: throw IllegalArgumentException("Unknown controller mode \"$mode\"")
            val keys = keys.orEmpty().entries.associate { (name, action) ->
                val sector = DpadSector.entries.firstOrNull { it.jsonName == name && it != DpadSector.CENTRE }
                    ?: throw IllegalArgumentException("Unknown controller direction \"$name\"")
                sector to action
            }
            val d = PadDirectionalMap.STICK_SHAPE
            return PadDirectionalMap(mode, keys, JoystickShape(deadZone ?: d.deadZone, sensitivity ?: d.sensitivity, responseCurve ?: d.responseCurve))
        }

        companion object {
            fun of(map: PadDirectionalMap, stick: Boolean): Directional {
                val shape = map.shape.takeIf { stick && map.mode == PadDirectionalMode.JOYSTICK }
                return Directional(
                    mode = map.mode.jsonName,
                    keys = if (map.mode == PadDirectionalMode.KEYS) {
                        DpadSector.entries.mapNotNull { sector -> map.keys[sector]?.let { sector.jsonName to it } }.toMap()
                    } else null,
                    deadZone = shape?.deadZone,
                    sensitivity = shape?.sensitivity,
                    responseCurve = shape?.responseCurve
                )
            }
        }
    }

    fun toMap() = ControllerMap(
        buttons = buttons.entries.associate { (name, b) ->
            val button = PadButton.entries.firstOrNull { it.jsonName == name }
                ?: throw IllegalArgumentException("Unknown controller button \"$name\"")
            val action = b.key?.let(PadButtonAction::Key) ?: b.fire?.let(PadButtonAction::Fire)
                ?: throw IllegalArgumentException("Controller button \"$name\" needs \"key\" or \"fire\"")
            button to action
        },
        dpad = dpad?.toMap() ?: PadDirectionalMap.NONE,
        leftStick = leftStick?.toMap() ?: PadDirectionalMap.NONE,
        rightStick = rightStick?.toMap() ?: PadDirectionalMap.NONE
    )

    companion object {
        fun of(map: ControllerMap) = StoredController(
            // In the buttons' fixed order, so saved files don't change for no reason.
            buttons = PadButton.entries.mapNotNull { button ->
                map.buttons[button]?.let { action ->
                    button.jsonName to when (action) {
                        is PadButtonAction.Key -> Button(key = action.action)
                        is PadButtonAction.Fire -> Button(fire = action.index)
                    }
                }
            }.toMap(),
            dpad = Directional.of(map.dpad, stick = false),
            leftStick = Directional.of(map.leftStick, stick = true),
            rightStick = Directional.of(map.rightStick, stick = true)
        )
    }
}
