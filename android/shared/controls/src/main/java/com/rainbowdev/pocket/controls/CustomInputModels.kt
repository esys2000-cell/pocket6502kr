package com.rainbowdev.pocket.controls

import android.content.Context
import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyboardCatalog
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.input.TouchpadFeel
import com.rainbowdev.pocket.input.Turbo
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/*
 * Profile format versions. Rules for changing them:
 *
 * - Bump only for a change an older app would misread. Older apps already
 *   ignore fields they don't know, so a purely optional new field needs no bump.
 * - Reading: accept every version from 1 up to the current one. Older files
 *   are converted step by step ([ProfileCodec]'s upgrade steps); anything
 *   newer gets [CustomProfileVersions.NEWER_VERSION_MESSAGE].
 * - Exports are written at the lowest version that can describe the profile
 *   ([CustomProfileVersions.minimumSchemaVersion]), so older apps can still
 *   import profiles that don't use newer features. Files kept on the phone are
 *   only read by this app, so they are saved at the current version.
 * - Keep a sample file for every version in the test fixtures' resources
 *   (custominput/profile-v*.json) so old profiles keep loading.
 *
 * Version history:
 * - 1: first format.
 * - 2: D-pads may carry "centreOnLift" / "centreOnSlide" (both default true).
 *   An older app would ignore them and press the centre key anyway, so a
 *   profile that turns either off is written as version 2.
 * - 3: "touchpad" (with "sensitivity" and "acceleration") and "mouse_button"
 *   controls (machines with a mouse). An older app can't read the type at
 *   all, so a profile with one is written as version 3 and gets the "please
 *   update" message there.
 * - 4: "dial" and "dial_fire" controls (machines with paddles), for the same
 *   reason written as version 4.
 * - 5: "mouse_button" may carry "buttonIndex" (default 0, the left button),
 *   for a mouse of two buttons. An older app would press the left button
 *   instead, so a profile with any other is written as version 5.
 * - 6: "paddle_button" may carry "turbo", presses a second while held
 *   ([Turbo]). An older app would hold the fire down instead, so a profile
 *   with a turbo button is written as version 6.
 */
const val CUSTOM_SCHEMA_VERSION = 6
const val CUSTOM_PROFILE_EXPORT_VERSION = 1
const val CUSTOM_CANVAS_WIDTH = 12f
const val CUSTOM_CANVAS_HEIGHT = 32f
const val CUSTOM_SNAP_UNITS = 0.25f

enum class CustomSide { LEFT, RIGHT }

/** A width and height in strip units. */
data class ControlSize(val width: Float, val height: Float)

/**
 * The kinds of control, each with its own rules: the sizes it may take (in
 * strip units), its shape, and what it needs. The validator, the editor and
 * the strips read them here.
 */
enum class CustomControlType(
    val widths: ClosedFloatingPointRange<Float>,
    val heights: ClosedFloatingPointRange<Float>,
    /** Round, so its width and height are always equal. */
    val round: Boolean,
    /** Its size when dropped from the palette. */
    val dropSize: ControlSize,
    /**
     * The device input it drives, so only on a keyboard whose devices take
     * it ([com.rainbowdev.pocket.core.DeviceControls]); null for keys and the sticks.
     */
    val input: PortInput? = null,
    /** What a device control reads, wherever it's shown ([DeviceControlNames]); null for the others. */
    val label: String? = null,
    /** The profile format that added it (see the version history above). */
    val sinceSchema: Int = 1
) {
    KEY(2f..CUSTOM_CANVAS_WIDTH, 2f..8f, round = false, ControlSize(4f, 3.5f)),
    DPAD(3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_WIDTH, round = true, ControlSize(9f, 9f)),
    JOYSTICK(3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_WIDTH, round = true, ControlSize(9f, 9f)),
    PADDLE_BUTTON(2f..8f, 2f..8f, round = true, ControlSize(4f, 4f)),
    TOUCHPAD(
        3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_HEIGHT, round = false,
        ControlSize(CUSTOM_CANVAS_WIDTH, 16f), PortInput.Mouse, DeviceControlNames.TOUCHPAD, sinceSchema = 3
    ),
    MOUSE_BUTTON(
        2f..CUSTOM_CANVAS_WIDTH, 2f..CUSTOM_CANVAS_HEIGHT, round = false,
        ControlSize(CUSTOM_CANVAS_WIDTH, 8f), PortInput.Mouse, DeviceControlNames.MOUSE_BUTTON, sinceSchema = 3
    ),
    DIAL(
        3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_WIDTH, round = true,
        ControlSize(9f, 9f), PortInput.Dial, DeviceControlNames.DIAL, sinceSchema = 4
    ),
    DIAL_FIRE(2f..8f, 2f..8f, round = true, ControlSize(4f, 4f), PortInput.Dial, DeviceControlNames.DIAL_FIRE, sinceSchema = 4)
}

/**
 * A slice of a D-pad, or a stick's way: the eight directions a digital
 * joystick has ([directions]), and the centre between them.
 */
enum class DpadSector(val jsonName: String, val directions: JoystickState) {
    NORTH_WEST("northWest", JoystickState.UP + JoystickState.LEFT),
    NORTH("north", JoystickState.UP),
    NORTH_EAST("northEast", JoystickState.UP + JoystickState.RIGHT),
    WEST("west", JoystickState.LEFT),
    CENTRE("centre", JoystickState.NONE),
    EAST("east", JoystickState.RIGHT),
    SOUTH_WEST("southWest", JoystickState.DOWN + JoystickState.LEFT),
    SOUTH("south", JoystickState.DOWN),
    SOUTH_EAST("southEast", JoystickState.DOWN + JoystickState.RIGHT);

    companion object {
        /** The sector a stick holding [directions] is in ([JoystickState.ofAxes]'s ways; none: the centre). */
        fun holding(directions: JoystickState): DpadSector = entries.first { it.directions == directions }
    }
}

data class LogicalBounds(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
) {
    fun snapped(step: Float = CUSTOM_SNAP_UNITS) = copy(
        x = x.snap(step),
        y = y.snap(step),
        width = width.snap(step),
        height = height.snap(step)
    )
}

/** A control on a strip: where it is, and what it is with its own settings. */
data class CustomControl(
    val id: String = UUID.randomUUID().toString(),
    val side: CustomSide,
    val bounds: LogicalBounds,
    val settings: ControlSettings
) {
    val type: CustomControlType get() = settings.type
}

/** What a control is, with only the settings its kind has. */
sealed interface ControlSettings {
    val type: CustomControlType

    /** The lowest profile format that describes these settings. */
    val schemaVersion: Int get() = type.sinceSchema

    /** Which of its kind's buttons it presses, for kinds with several (fire buttons, mouse buttons); else null. */
    val button: Int? get() = null

    /** A key: what it types, and its label ([KeyLabelRules]; blank shows the action). */
    data class Key(val action: String, val text: String = "") : ControlSettings {
        override val type get() = CustomControlType.KEY
    }

    /** A D-pad: the key on each slice (null for none), and what its centre does. */
    data class Dpad(
        val assignments: Map<DpadSector, String?> = DpadSector.entries.associateWith { null },
        /** Lifting off a direction taps the centre key once. */
        val centreOnLift: Boolean = true,
        /** Sliding into the middle presses the centre key. */
        val centreOnSlide: Boolean = true
    ) : ControlSettings {
        override val type get() = CustomControlType.DPAD

        /** True if either centre setting is changed from the default. */
        val hasCustomCentre: Boolean get() = !(centreOnLift && centreOnSlide)

        override val schemaVersion get() = if (hasCustomCentre) 2 else type.sinceSchema
    }

    /** The Apple joystick, and how it responds. */
    data class Joystick(val shape: JoystickShape = JoystickShape.DEFAULT) : ControlSettings {
        override val type get() = CustomControlType.JOYSTICK
    }

    /**
     * One of the keyboard's fire buttons, by index ([com.rainbowdev.pocket.core.KeyboardLayout.fireButtons]),
     * and its TURBO: null when it's off, and the fire is down for as long as the button is held.
     */
    data class PaddleButton(val index: Int, val turbo: Turbo? = null) : ControlSettings {
        override val type get() = CustomControlType.PADDLE_BUTTON

        override val schemaVersion get() = if (turbo != null) 6 else type.sinceSchema

        override val button get() = index
    }

    /** The machine's mouse as a touchpad, and how its pointer follows a finger. */
    data class Touchpad(val feel: TouchpadFeel = TouchpadFeel.DEFAULT) : ControlSettings {
        override val type get() = CustomControlType.TOUCHPAD
    }

    /** One of the machine's mouse's buttons, by index ([com.rainbowdev.pocket.core.DeviceControls.mouseButtons]). */
    data class MouseButton(val index: Int = 0) : ControlSettings {
        override val type get() = CustomControlType.MOUSE_BUTTON

        override val schemaVersion get() = if (index != 0) 5 else type.sinceSchema

        override val button get() = index
    }

    /** The dial: a finger circling it turns what takes the dial (the C64's paddles). */
    data object Dial : ControlSettings {
        override val type get() = CustomControlType.DIAL
    }

    /** The dial's fire button. */
    data object DialFire : ControlSettings {
        override val type get() = CustomControlType.DIAL_FIRE
    }
}

/**
 * How a joystick responds, touch or a controller stick: the dead zone, how
 * far it moves for a given push, and the feel (the response curve).
 */
data class JoystickShape(
    val deadZone: Float = 0.12f,
    val sensitivity: Float = 1.0f,
    val responseCurve: Float = 1.0f
) {
    /** Each setting out of its range, said of [name] ("Joystick", "Left stick"). */
    fun rangeProblems(name: String): List<String> = buildList {
        if (!deadZone.isFinite() || deadZone !in DEAD_ZONE) {
            add("$name dead zone must be between ${DEAD_ZONE.start} and ${DEAD_ZONE.endInclusive}")
        }
        if (!sensitivity.isFinite() || sensitivity !in SENSITIVITY) {
            add("$name sensitivity must be between ${SENSITIVITY.start} and ${SENSITIVITY.endInclusive}")
        }
        if (!responseCurve.isFinite() || responseCurve !in RESPONSE_CURVE) {
            add("$name response curve must be between ${RESPONSE_CURVE.start} and ${RESPONSE_CURVE.endInclusive}")
        }
    }

    companion object {
        val DEFAULT = JoystickShape()
        val DEAD_ZONE = 0f..0.5f
        val SENSITIVITY = 0.5f..3.0f
        val RESPONSE_CURVE = 0.3f..3.0f
    }
}

/**
 * Rules for the label printed on a custom KEY control. The label is stored in
 * [ControlSettings.Key.text]; two lines are stored as "LINE1\nLINE2". A blank
 * label means "show the action".
 */
object KeyLabelRules {
    const val MAX_LINES = 2
    const val MAX_CHARS_PER_LINE = 8

    /** Splits a stored label into its (at most [MAX_LINES]) lines. */
    fun lines(text: String): List<String> = normalize(text).split('\n').filter { it.isNotEmpty() }

    /**
     * Trims each line, drops control characters and blank lines, and caps the
     * label at [MAX_LINES] lines of [MAX_CHARS_PER_LINE] characters. Overlong
     * labels are shortened rather than rejected.
     */
    fun normalize(text: String): String = text
        .split('\n', '\r')
        .map { line -> cleanLine(line) }
        .filter { it.isNotEmpty() }
        .take(MAX_LINES)
        .joinToString("\n")

    /**
     * [normalize] cuts some of [text] off to fit: a line longer than
     * [MAX_CHARS_PER_LINE], or more than [MAX_LINES] lines. Tidying (trimmed
     * spaces, control characters, blank lines) cuts nothing.
     */
    fun cuts(text: String): Boolean {
        val lines = text.split('\n', '\r').map(::tidy).filter { it.isNotEmpty() }
        return lines.size > MAX_LINES || lines.any { it.codePointCount(0, it.length) > MAX_CHARS_PER_LINE }
    }

    /** Normalises a single line as typed into the dialog (no trimming of inner spaces). */
    fun cleanLine(line: String): String = tidy(line).takeCodePoints(MAX_CHARS_PER_LINE).trim()

    /** [line] without control characters or the spaces at its ends. */
    private fun tidy(line: String): String = line.filterNot { it.isISOControl() }.trim()

    /** Joins the two dialog lines into the stored form. */
    fun fromLines(line1: String, line2: String): String = normalize("$line1\n$line2")

    private fun String.takeCodePoints(max: Int): String {
        if (codePointCount(0, length) <= max) return this
        return substring(0, offsetByCodePoints(0, max))
    }
}

data class CustomInputProfile(
    val schemaVersion: Int = CUSTOM_SCHEMA_VERSION,
    val id: String = "global-custom",
    val name: String = "My Custom Controls",
    val widthUnits: Float = CUSTOM_CANVAS_WIDTH,
    val heightUnits: Float = CUSTOM_CANVAS_HEIGHT,
    val snapUnits: Float = CUSTOM_SNAP_UNITS,
    val controls: List<CustomControl> = emptyList(),
    /** The controller's button map; null = use [ControllerMap.default]. */
    val controller: ControllerMap? = null
)

data class CustomInputProfileCatalog(
    val profiles: List<CustomInputProfile>,
    val errors: List<String>,
    /** IDs of the profiles that ship with the app (read-only). */
    val builtInIds: Set<String> = emptySet()
)

object CustomInputValidator {
    fun validate(
        profile: CustomInputProfile,
        family: KeyboardLayout
    ): List<String> = buildList {
        if (profile.schemaVersion > CUSTOM_SCHEMA_VERSION) {
            add(CustomProfileVersions.NEWER_VERSION_MESSAGE)
        } else if (profile.schemaVersion < 1) {
            add("Unsupported custom profile schema ${profile.schemaVersion}")
        }
        if (profile.id.isBlank()) add("Profile ID cannot be blank")
        if (profile.name.isBlank()) add("Profile name cannot be blank")
        if (!profile.widthUnits.isFinite() || profile.widthUnits <= 0f) {
            add("Canvas width must be positive")
        }
        if (!profile.heightUnits.isFinite() || profile.heightUnits <= 0f) {
            add("Canvas height must be positive")
        }
        if (!profile.snapUnits.isFinite() || profile.snapUnits <= 0f) {
            add("Snap size must be positive")
        } else if (
            profile.snapUnits > minOf(profile.widthUnits, profile.heightUnits) / 2f
        ) {
            add("Snap size is too large for the canvas")
        }

        val duplicateIds = profile.controls.groupingBy { it.id }
            .eachCount()
            .filterValues { it > 1 }
            .keys
        if (duplicateIds.isNotEmpty()) add("Control IDs must be unique")

        profile.controls.forEach { control ->
            validateControl(profile, control, family)?.let(::add)
        }

        CustomSide.entries.forEach { side ->
            val controls = profile.controls.filter { it.side == side }
            if (controls.count { it.type == CustomControlType.DPAD } > 1) {
                add("Only one D-pad is allowed on ${side.name.lowercase()}")
            }
            // The same key may appear more than once on a strip (e.g. SPC as
            // both FIRE and PAUSE). Each press is tracked on its own, so
            // letting go of one copy doesn't release the other.
        }

        if (profile.controls.count { it.type == CustomControlType.JOYSTICK } > 1) {
            add("Only one analog joystick is allowed")
        }
        family.fireButtons.indices.forEach { button ->
            if (profile.controls.count { it.settings == ControlSettings.PaddleButton(button) } > 1) {
                add("${family.fireButtons.label(button)} may only be placed once")
            }
        }
        profile.controller?.let { addAll(ControllerMapValidator.validate(it, family)) }
    }.distinct()

    private fun validateControl(
        profile: CustomInputProfile,
        control: CustomControl,
        family: KeyboardLayout
    ): String? {
        if (control.id.isBlank()) return "Control ID cannot be blank"
        val bounds = control.bounds
        if (
            !bounds.x.isFinite() || !bounds.y.isFinite() ||
            !bounds.width.isFinite() || !bounds.height.isFinite()
        ) return "Control geometry must be finite"
        if (bounds.width <= 0f || bounds.height <= 0f) return "Control size must be positive"
        if (
            bounds.x < 0f || bounds.y < 0f ||
            bounds.x + bounds.width > profile.widthUnits ||
            bounds.y + bounds.height > profile.heightUnits
        ) return "Control ${control.id} is outside its strip"
        val input = control.type.input
        if (input != null && input !in family.deviceControls?.inputs.orEmpty()) {
            return "This machine has nothing a ${DeviceControlNames.inText(control.type.label.orEmpty())} could drive"
        }
        if (control.type.round && kotlin.math.abs(bounds.width - bounds.height) > 0.01f) {
            return "${control.type.name} must be square"
        }
        val values = listOf(bounds.x, bounds.y, bounds.width, bounds.height)
        if (values.any { value ->
                kotlin.math.abs(value.snap(profile.snapUnits) - value) > 0.001f
            }
        ) return "Control ${control.id} is not aligned to the profile grid"
        val snapped = bounds.snapped(profile.snapUnits)
        if (
            snapped.x < 0f || snapped.y < 0f ||
            snapped.x + snapped.width > profile.widthUnits ||
            snapped.y + snapped.height > profile.heightUnits
        ) return "Control ${control.id} exceeds its strip after snapping"
        if (bounds.width !in control.type.widths || bounds.height !in control.type.heights) {
            return "Control ${control.id} is outside its allowed size"
        }

        // A key the keyboard can't press isn't refused: it's an [UnpressableKey].
        return when (val settings = control.settings) {
            is ControlSettings.Key, is ControlSettings.Dpad -> null
            is ControlSettings.Joystick -> settings.shape.rangeProblems("Joystick").firstOrNull()
            is ControlSettings.PaddleButton -> when {
                settings.index !in family.fireButtons -> "Fire button must be ${family.fireButtons.choices}"
                else -> settings.turbo?.rangeProblems("Fire button")?.firstOrNull()
            }
            is ControlSettings.Touchpad -> settings.feel.rangeProblems("Touchpad").firstOrNull()
            is ControlSettings.MouseButton -> {
                val names = family.deviceControls?.mouseButtons.orEmpty()
                if (settings.index !in names.indices) {
                    "Mouse button must be ${names.joinToString(" or ", transform = DeviceControlNames::inText)}"
                } else {
                    null
                }
            }
            ControlSettings.Dial, ControlSettings.DialFire -> null
        }
    }
}

object CustomProfileVersions {
    const val NEWER_VERSION_MESSAGE =
        "This profile was made with a newer version of the app — please update"

    /** Lowest version that describes [profile]; exports are written at this version. */
    fun minimumSchemaVersion(profile: CustomInputProfile): Int =
        profile.controls.maxOfOrNull { it.settings.schemaVersion } ?: 1
}

object CustomInputProfileStore {
    private const val DIRECTORY = "input_profiles"
    private val SAFE_PROFILE_ID = Regex("[A-Za-z0-9._-]+")

    fun list(
        context: Context,
        keyboardFamily: KeyboardLayout
    ): Result<CustomInputProfileCatalog> = runCatching {
        val directory = familyDirectory(context, keyboardFamily)
        if (!directory.isDirectory) {
            return@runCatching CustomInputProfileCatalog(emptyList(), emptyList())
        }
        val errors = mutableListOf<String>()
        val profiles = directory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.equals("json", ignoreCase = true) }
            .mapNotNull { file ->
                runCatching {
                    readStored(file, keyboardFamily)
                }.onFailure {
                    errors += "${file.name}: ${it.message ?: "invalid profile"}"
                }.getOrNull()
            }
            .sortedBy { it.name.lowercase() }
        CustomInputProfileCatalog(
            profiles = profiles,
            errors = errors
        )
    }

    /**
     * Reads and checks a profile file. A file stored at an older version is
     * saved straight back at the current one (only this app reads it). If that
     * rewrite fails, the profile still loads and the rewrite is tried next time.
     */
    private fun readStored(file: File, keyboardFamily: KeyboardLayout): CustomInputProfile {
        val (profile, storedVersion) = ProfileCodec.decodeStored(file.readText())
        val errors = CustomInputValidator.validate(profile, keyboardFamily)
        require(errors.isEmpty()) { errors.joinToString("; ") }
        if (storedVersion < CUSTOM_SCHEMA_VERSION) {
            runCatching { writeAtomically(file, profile) }
        }
        return profile
    }

    fun save(
        context: Context,
        keyboardFamily: KeyboardLayout,
        profile: CustomInputProfile
    ): Result<Unit> = runCatching {
        val errors = CustomInputValidator.validate(profile, keyboardFamily)
        require(errors.isEmpty()) { errors.joinToString("; ") }
        requireSafeProfileId(profile.id)

        val target = profileFile(context, keyboardFamily, profile.id)
        check(target.parentFile?.mkdirs() != false || target.parentFile?.isDirectory == true) {
            "Could not create input profile directory"
        }
        writeAtomically(target, profile)
    }

    private fun writeAtomically(target: File, profile: CustomInputProfile) {
        val temporary = File.createTempFile("custom-profile-", ".tmp", target.parentFile)
        try {
            FileOutputStream(temporary).use { output ->
                output.write(ProfileCodec.text(ProfileCodec.encode(profile)).toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    fun delete(
        context: Context,
        keyboardFamily: KeyboardLayout,
        profileId: String
    ): Result<Unit> = runCatching {
        requireSafeProfileId(profileId)
        val target = profileFile(context, keyboardFamily, profileId)
        if (target.exists()) {
            check(target.delete()) { "Could not delete custom profile" }
        }
    }

    /** [profile] as an export file holds it ([ProfileCodec.encodeExport]), in [keyboards]' format. */
    fun exportText(keyboards: KeyboardCatalog, keyboardFamily: KeyboardLayout, profile: CustomInputProfile): String =
        ProfileCodec.text(ProfileCodec.encodeExport(keyboards.profileFormat, keyboardFamily, profile))

    /** Reads and checks an exported profile; [keyboards] knows the keyboard it names. */
    fun parseExport(json: String, keyboards: KeyboardCatalog): ImportedProfile {
        val export = ProfileCodec.decodeExport(json, keyboards.profileFormat)
        val family = requireNotNull(keyboards.byId(export.familyId)) { "Unknown keyboard family ${export.familyId}" }
        val errors = CustomInputValidator.validate(export.profile, family)
        require(errors.isEmpty()) { errors.joinToString("; ") }
        return ImportedProfile(family, export.profile, ProfileNotices(UnpressableKeys.of(export.profile, family), export.shortenedLabels))
    }

    private fun profileFile(
        context: Context,
        keyboardFamily: KeyboardLayout,
        profileId: String
    ) = File(familyDirectory(context, keyboardFamily), "$profileId.json")

    private fun familyDirectory(
        context: Context,
        keyboardFamily: KeyboardLayout
    ) = File(File(context.filesDir, DIRECTORY), keyboardFamily.id.lowercase())

    private fun requireSafeProfileId(profileId: String) {
        require(SAFE_PROFILE_ID.matches(profileId)) { "Invalid profile ID" }
    }
}

internal fun Float.snap(step: Float): Float =
    (kotlin.math.round(this / step) * step)
