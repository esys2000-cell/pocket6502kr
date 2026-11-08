package com.pocket6502.custominput

import android.content.Context
import com.pocket6502.core.KeyboardCatalog
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.KeyboardLayout
import com.pocket6502.input.TouchpadFeel
import org.json.JSONArray
import org.json.JSONObject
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
 *   are converted step by step in [CustomProfileVersions.upgrade]; anything
 *   newer gets [CustomProfileVersions.NEWER_VERSION_MESSAGE].
 * - Exports are written at the lowest version that can describe the profile
 *   ([CustomProfileVersions.minimumSchemaVersion]), so older apps can still
 *   import profiles that don't use newer features. Files kept on the phone are
 *   only read by this app, so they are saved at the current version.
 * - Keep a sample file for every version in the test resources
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
 */
const val CUSTOM_SCHEMA_VERSION = 3
const val CUSTOM_PROFILE_EXPORT_VERSION = 1
const val CUSTOM_PROFILE_EXPORT_FORMAT = "pocket6502-custom-profile"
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
    /** Moves the machine's mouse, so only on a machine with one. */
    val mouse: Boolean = false,
    /** The profile format that added it (see the version history above). */
    val sinceSchema: Int = 1
) {
    KEY(2f..CUSTOM_CANVAS_WIDTH, 2f..8f, round = false, ControlSize(4f, 3.5f)),
    DPAD(3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_WIDTH, round = true, ControlSize(9f, 9f)),
    JOYSTICK(3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_WIDTH, round = true, ControlSize(9f, 9f)),
    PADDLE_BUTTON(2f..8f, 2f..8f, round = true, ControlSize(4f, 4f)),
    TOUCHPAD(
        3f..CUSTOM_CANVAS_WIDTH, 3f..CUSTOM_CANVAS_HEIGHT, round = false,
        ControlSize(CUSTOM_CANVAS_WIDTH, 16f), mouse = true, sinceSchema = 3
    ),
    MOUSE_BUTTON(
        2f..CUSTOM_CANVAS_WIDTH, 2f..CUSTOM_CANVAS_HEIGHT, round = false,
        ControlSize(CUSTOM_CANVAS_WIDTH, 8f), mouse = true, sinceSchema = 3
    )
}

enum class DpadSector(val jsonName: String) {
    NORTH_WEST("northWest"),
    NORTH("north"),
    NORTH_EAST("northEast"),
    WEST("west"),
    CENTRE("centre"),
    EAST("east"),
    SOUTH_WEST("southWest"),
    SOUTH("south"),
    SOUTH_EAST("southEast")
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

    /** Fire button 0, 1, or both (2). */
    data class PaddleButton(val index: Int) : ControlSettings {
        override val type get() = CustomControlType.PADDLE_BUTTON
    }

    /** The machine's mouse as a touchpad, and how its pointer follows a finger. */
    data class Touchpad(val feel: TouchpadFeel = TouchpadFeel.DEFAULT) : ControlSettings {
        override val type get() = CustomControlType.TOUCHPAD
    }

    /** The machine's mouse button. */
    data object MouseButton : ControlSettings {
        override val type get() = CustomControlType.MOUSE_BUTTON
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

    /** Normalises a single line as typed into the dialog (no trimming of inner spaces). */
    fun cleanLine(line: String): String {
        val printable = line.filterNot { it.isISOControl() }.trim()
        return printable.takeCodePoints(MAX_CHARS_PER_LINE).trim()
    }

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
        family: KeyboardLayout? = null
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
        listOf(0, 1, 2).forEach { button ->
            if (profile.controls.count { it.settings == ControlSettings.PaddleButton(button) } > 1) {
                add("Button $button may only be placed once")
            }
        }
        profile.controller?.let { addAll(ControllerMapValidator.validate(it, family)) }
    }.distinct()

    private fun validateControl(
        profile: CustomInputProfile,
        control: CustomControl,
        family: KeyboardLayout?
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
        if (control.type.mouse && family != null && !family.hasMouse) {
            return "This machine has no mouse"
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

        return when (val settings = control.settings) {
            is ControlSettings.Key ->
                if (!isValidAction(settings.action, family)) "Unsupported key action" else null
            is ControlSettings.Dpad ->
                if (settings.assignments.values.any { it != null && !isValidAction(it, family) }) {
                    "D-pad contains an unsupported key action"
                } else {
                    null
                }
            is ControlSettings.Joystick -> settings.shape.rangeProblems("Joystick").firstOrNull()
            is ControlSettings.PaddleButton ->
                if (settings.index !in 0..2) "Paddle button must be B0, B1, or B0+B1" else null
            is ControlSettings.Touchpad -> settings.feel.rangeProblems("Touchpad").firstOrNull()
            ControlSettings.MouseButton -> null
        }
    }

    private fun isValidAction(
        action: String?,
        family: KeyboardLayout?
    ): Boolean = if (family == null) {
        KeyActionRegistry.isValid(action)
    } else {
        family.has(action)
    }
}

object CustomProfileVersions {
    const val NEWER_VERSION_MESSAGE =
        "This profile was made with a newer version of Pocket6502 — please update"

    /**
     * Converts a stored profile's JSON from [fromVersion] to
     * [CUSTOM_SCHEMA_VERSION], one version at a time (1→2, 2→3, …).
     */
    fun upgrade(root: JSONObject, fromVersion: Int): JSONObject {
        requireReadable(fromVersion, CUSTOM_SCHEMA_VERSION, "custom profile schema")
        var json = root
        for (version in fromVersion until CUSTOM_SCHEMA_VERSION) {
            json = when (version) {
                // 1 -> 2 only added optional D-pad fields (a version 1 file
                // already means "both on"), 2 -> 3 only new control types,
                // so nothing to convert.
                1, 2 -> json
                else -> error("No conversion from custom profile schema $version")
            }
        }
        json.put("schemaVersion", CUSTOM_SCHEMA_VERSION)
        return json
    }

    /** Lowest version that describes [profile]; exports are written at this version. */
    fun minimumSchemaVersion(profile: CustomInputProfile): Int =
        profile.controls.maxOfOrNull { it.settings.schemaVersion } ?: 1

    /** Accepts 1..[newest]; anything newer gets the "please update" message. */
    fun requireReadable(version: Int, newest: Int, label: String) {
        require(version <= newest) { NEWER_VERSION_MESSAGE }
        require(version >= 1) { "Unsupported $label $version" }
    }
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
        val (profile, storedVersion) = parseStored(file.readText())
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
                output.write(encode(profile).toString(2).toByteArray(Charsets.UTF_8))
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

    internal fun parse(json: String): CustomInputProfile = parseStored(json).first

    /** Parses a profile; the second value is the version it was stored at. */
    internal fun parseStored(json: String): Pair<CustomInputProfile, Int> {
        val source = JSONObject(json)
        // Check the version before anything else, so a newer profile gets the
        // "please update" message rather than an error about its contents.
        requireKeys(source, setOf("schemaVersion"), "profile")
        val storedVersion = source.getInt("schemaVersion")
        val root = CustomProfileVersions.upgrade(source, storedVersion)
        requireKeys(
            root,
            setOf("schemaVersion", "id", "name", "canvas", "controls"),
            "profile"
        )
        val canvas = root.getJSONObject("canvas")
        requireKeys(canvas, setOf("widthUnits", "heightUnits", "snapUnits"), "canvas")
        val controlsJson = when (val controlsValue = root.get("controls")) {
            is JSONArray -> controlsValue
            is String -> JSONArray(controlsValue)
            else -> error("Custom profile controls must be a JSON array")
        }
        val controls = List(controlsJson.length()) { index ->
            parseControl(controlsJson.getJSONObject(index))
        }
        val profile = CustomInputProfile(
            schemaVersion = root.getInt("schemaVersion"),
            id = root.getString("id"),
            name = root.getString("name"),
            widthUnits = canvas.getDouble("widthUnits").toFloat(),
            heightUnits = canvas.getDouble("heightUnits").toFloat(),
            snapUnits = canvas.getDouble("snapUnits").toFloat(),
            controls = controls,
            controller = root.optJSONObject(ControllerMapJson.FIELD)?.let(ControllerMapJson::parse)
        )
        return profile to storedVersion
    }

    internal fun encode(
        profile: CustomInputProfile,
        schemaVersion: Int = CUSTOM_SCHEMA_VERSION
    ): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("id", profile.id)
        put("name", profile.name)
        put("canvas", JSONObject().apply {
            put("widthUnits", profile.widthUnits)
            put("heightUnits", profile.heightUnits)
            put("snapUnits", profile.snapUnits)
        })
        put("controls", JSONArray().apply {
            profile.controls.forEach { control ->
                put(encodeControl(control))
            }
        })
        profile.controller?.let { put(ControllerMapJson.FIELD, ControllerMapJson.encode(it)) }
    }

    internal fun encodeExport(
        keyboardFamily: KeyboardLayout,
        profile: CustomInputProfile
    ): JSONObject = JSONObject().apply {
        put("format", CUSTOM_PROFILE_EXPORT_FORMAT)
        put("exportVersion", CUSTOM_PROFILE_EXPORT_VERSION)
        put("keyboardFamily", keyboardFamily.id)
        put("profile", encode(profile, CustomProfileVersions.minimumSchemaVersion(profile)))
    }

    /** Reads an exported profile; [keyboards] knows the keyboard it names. */
    internal fun parseExport(json: String, keyboards: KeyboardCatalog): Pair<KeyboardLayout, CustomInputProfile> {
        val root = JSONObject(json)
        requireKeys(root, setOf("format", "exportVersion"), "profile export")
        require(root.getString("format") == CUSTOM_PROFILE_EXPORT_FORMAT) {
            "Not a Pocket6502 custom profile"
        }
        CustomProfileVersions.requireReadable(
            root.getInt("exportVersion"),
            CUSTOM_PROFILE_EXPORT_VERSION,
            "profile export version"
        )
        requireKeys(
            root,
            setOf("format", "exportVersion", "keyboardFamily", "profile"),
            "profile export"
        )
        val familyId = root.getString("keyboardFamily")
        val family = requireNotNull(keyboards.byId(familyId)) { "Unknown keyboard family $familyId" }
        val profile = parse(root.getJSONObject("profile").toString())
        val errors = CustomInputValidator.validate(profile, family)
        require(errors.isEmpty()) { errors.joinToString("; ") }
        return family to profile
    }

    private fun parseControl(json: JSONObject): CustomControl {
        val type = CustomControlType.valueOf(json.getString("type").uppercase())
        val permitted = mutableSetOf("id", "type", "side", "bounds")
        when (type) {
            CustomControlType.KEY -> permitted += setOf("text", "action")
            CustomControlType.DPAD -> permitted += "assignments"
            CustomControlType.PADDLE_BUTTON -> permitted += "buttonIndex"
            CustomControlType.JOYSTICK, CustomControlType.TOUCHPAD, CustomControlType.MOUSE_BUTTON -> Unit
        }
        requireKeys(json, permitted, "control")
        val bounds = json.getJSONObject("bounds")
        requireKeys(bounds, setOf("x", "y", "width", "height"), "bounds")
        return CustomControl(
            id = json.getString("id"),
            side = CustomSide.valueOf(json.getString("side").uppercase()),
            bounds = LogicalBounds(
                x = bounds.getDouble("x").toFloat(),
                y = bounds.getDouble("y").toFloat(),
                width = bounds.getDouble("width").toFloat(),
                height = bounds.getDouble("height").toFloat()
            ),
            settings = parseSettings(type, json)
        )
    }

    private fun parseSettings(type: CustomControlType, json: JSONObject): ControlSettings = when (type) {
        CustomControlType.KEY -> {
            require(!json.isNull("action")) { "Unsupported key action" }
            val action = json.getString("action")
            val text = KeyLabelRules.normalize(json.optString("text", "")).ifBlank {
                // A control code has nothing printable to show, so give it "^S" style text.
                if (KeyActionRegistry.isControlCharacter(action)) KeyActionRegistry.displayLabel(action) else ""
            }
            ControlSettings.Key(action, text)
        }
        CustomControlType.DPAD -> {
            val source = json.getJSONObject("assignments")
            requireKeys(source, DpadSector.entries.map { it.jsonName }.toSet(), "assignments")
            ControlSettings.Dpad(
                assignments = DpadSector.entries.associateWith { sector ->
                    if (source.isNull(sector.jsonName)) null else source.getString(sector.jsonName)
                },
                centreOnLift = json.optBoolean("centreOnLift", true),
                centreOnSlide = json.optBoolean("centreOnSlide", true)
            )
        }
        CustomControlType.JOYSTICK -> {
            val defaults = JoystickShape.DEFAULT
            ControlSettings.Joystick(
                JoystickShape(
                    deadZone = json.optDouble("deadZone", defaults.deadZone.toDouble()).toFloat(),
                    sensitivity = json.optDouble("sensitivity", defaults.sensitivity.toDouble()).toFloat(),
                    responseCurve = json.optDouble("responseCurve", defaults.responseCurve.toDouble()).toFloat()
                )
            )
        }
        CustomControlType.PADDLE_BUTTON -> ControlSettings.PaddleButton(json.getInt("buttonIndex"))
        CustomControlType.TOUCHPAD -> {
            val defaults = TouchpadFeel.DEFAULT
            ControlSettings.Touchpad(
                TouchpadFeel(
                    sensitivity = json.optDouble("sensitivity", defaults.sensitivity.toDouble()).toFloat(),
                    acceleration = json.optDouble("acceleration", defaults.acceleration.toDouble()).toFloat()
                )
            )
        }
        CustomControlType.MOUSE_BUTTON -> ControlSettings.MouseButton
    }

    private fun encodeControl(control: CustomControl) = JSONObject().apply {
        put("id", control.id)
        put("type", control.type.name.lowercase())
        put("side", control.side.name.lowercase())
        put("bounds", JSONObject().apply {
            put("x", control.bounds.x)
            put("y", control.bounds.y)
            put("width", control.bounds.width)
            put("height", control.bounds.height)
        })
        when (val settings = control.settings) {
            is ControlSettings.Key -> {
                put("text", settings.text)
                put("action", settings.action)
            }
            is ControlSettings.Dpad -> {
                put("assignments", JSONObject().apply {
                    DpadSector.entries.forEach { sector ->
                        put(sector.jsonName, settings.assignments[sector] ?: JSONObject.NULL)
                    }
                })
                // Written only when changed (version 2), so a D-pad left at
                // the defaults still exports as version 1 for older apps.
                if (settings.hasCustomCentre) {
                    put("centreOnLift", settings.centreOnLift)
                    put("centreOnSlide", settings.centreOnSlide)
                }
            }
            is ControlSettings.Joystick -> {
                put("deadZone", settings.shape.deadZone)
                put("sensitivity", settings.shape.sensitivity)
                put("responseCurve", settings.shape.responseCurve)
            }
            is ControlSettings.PaddleButton -> put("buttonIndex", settings.index)
            is ControlSettings.Touchpad -> {
                put("sensitivity", settings.feel.sensitivity)
                put("acceleration", settings.feel.acceleration)
            }
            ControlSettings.MouseButton -> Unit
        }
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

    private fun requireKeys(json: JSONObject, required: Set<String>, label: String) {
        val keys = json.keys().asSequence().toSet()
        val missing = required - keys
        require(missing.isEmpty()) {
            "Missing $label fields: $missing"
        }
    }
}

internal fun Float.snap(step: Float): Float =
    (kotlin.math.round(this / step) * step)
