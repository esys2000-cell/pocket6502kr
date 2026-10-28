package com.pocket6502.custominput

import com.pocket6502.input.JoystickResponse
import com.pocket6502.input.KeyDef
import com.pocket6502.input.KeyInputHandler
import com.pocket6502.input.PhysicalKeyTokens
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** A controller key event, after Android's key codes are sorted out. */
sealed interface PadKey {
    data class Button(val button: PadButton) : PadKey
    data class Dpad(val direction: DpadDirection) : PadKey
}

enum class DpadDirection { UP, DOWN, LEFT, RIGHT }

/**
 * One reading of a controller's axes: sticks -1..1 (y is down), triggers
 * 0..1, the hat (a D-pad sent as an axis) -1, 0 or 1.
 */
data class PadAxes(
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val hatX: Float = 0f,
    val hatY: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f
)

/**
 * Game controllers → Apple keys, fire buttons and joystick, using the
 * [ControllerMap] in force ([setMap]; null = the controller is off). No
 * Android code, so every rule is unit tested.
 *
 * - A press is taken or passed on as a whole: [keyDown] decides, and the
 *   matching [keyUp] (and repeats) follow it, even if a menu opened since.
 * - With the map off, or on a screen other than the game, presses still
 *   taken on the game screen do nothing.
 * - A button reported twice (L2 as a key and a trigger axis, the D-pad as
 *   keys and a hat) is one press: held while either says so.
 * - Anything held when input is cancelled ([KeyInputHandler.cancelAll]) or
 *   the map changes is let go, and stays dead until it's let go and pressed
 *   again.
 * - Only the first controller found drives the Apple joystick; the others'
 *   joystick inputs do nothing (their keys and fire buttons still work).
 */
class ControllerInput(private val keys: KeyInputHandler) {
    private var map: ControllerMap? = null
    private val devices = LinkedHashMap<Int, Device>()
    private var seenEpoch = keys.cancellationEpoch

    /** True while the controller plays the game (CUSTOM mode). */
    val isOn: Boolean get() = map != null

    private sealed interface Press {
        data class Key(val token: Long, val keyDef: KeyDef) : Press
        data class Fire(val mask: Int, val source: String) : Press
        /** Held, but pressing nothing (cancelled, or nothing assigned). */
        data object Dead : Press
    }

    private enum class Directional { DPAD, LEFT_STICK, RIGHT_STICK }

    private class Device(val id: Int) {
        /** Taken key presses still down: Android key code → input. */
        val keysDown = mutableMapOf<Int, PadKey>()
        var axes = PadAxes()
        var leftTriggerHeld = false
        var rightTriggerHeld = false
        val buttonPresses = mutableMapOf<PadButton, Press>()
        val sectors = mutableMapOf<Directional, DpadSector>()
        val sectorPresses = mutableMapOf<Directional, Press>()
        var holdsJoystick = false
    }

    fun setMap(next: ControllerMap?) {
        if (next == map) return
        syncCancellation()
        devices.values.forEach(::letGoOfAll)
        map = next
        devices.values.forEach(::update)
    }

    /** A controller key went down; true if it's taken (not passed to Android). */
    fun keyDown(deviceId: Int, keyCode: Int, key: PadKey, gameScreen: Boolean, isRepeat: Boolean = false): Boolean {
        syncCancellation()
        devices[deviceId]?.let { if (keyCode in it.keysDown) return true }
        // A repeat of a press Android had stays with Android.
        if (!gameScreen || isRepeat) return false
        val device = device(deviceId)
        device.keysDown[keyCode] = key
        update(device)
        return true
    }

    /** A controller key came up; true if its key-down was taken. */
    fun keyUp(deviceId: Int, keyCode: Int): Boolean {
        syncCancellation()
        val device = devices[deviceId] ?: return false
        device.keysDown.remove(keyCode) ?: return false
        update(device)
        return true
    }

    /**
     * The controller's sticks, triggers or hat moved. Off the game screen
     * they count as let go. True if taken.
     */
    fun motion(deviceId: Int, axes: PadAxes, gameScreen: Boolean): Boolean {
        syncCancellation()
        val device = device(deviceId)
        device.axes = if (gameScreen) axes else PadAxes()
        update(device)
        return gameScreen
    }

    /** A controller is connected; the first one drives the joystick. */
    fun deviceAdded(deviceId: Int) {
        device(deviceId)
    }

    /** A controller went away: let go of everything it held. */
    fun deviceRemoved(deviceId: Int) {
        syncCancellation()
        val device = devices.remove(deviceId) ?: return
        letGoOfAll(device)
        // The next controller may now drive the joystick.
        devices.values.firstOrNull()?.let(::update)
    }

    private fun device(id: Int): Device = devices.getOrPut(id) { Device(id) }

    /** After [KeyInputHandler.cancelAll] everything was let go natively: forget it. */
    private fun syncCancellation() {
        val epoch = keys.cancellationEpoch
        if (epoch == seenEpoch) return
        seenEpoch = epoch
        devices.values.forEach { device ->
            device.buttonPresses.replaceAll { _, _ -> Press.Dead }
            device.sectorPresses.replaceAll { _, _ -> Press.Dead }
            device.holdsJoystick = false
        }
    }

    /** Lets go of every live press; still-held inputs stay held but dead. */
    private fun letGoOfAll(device: Device) {
        device.buttonPresses.replaceAll { _, press -> release(press); Press.Dead }
        device.sectorPresses.replaceAll { _, press -> release(press); Press.Dead }
        if (device.holdsJoystick) {
            keys.releasePaddleAxesSource(joystickSource(device))
            device.holdsJoystick = false
        }
    }

    private fun update(device: Device) {
        val map = map
        updateTriggers(device)
        val held = heldButtons(device)
        // Let go of buttons that came up.
        device.buttonPresses.keys.filter { it !in held }.forEach { button ->
            release(device.buttonPresses.remove(button)!!)
        }
        // Press buttons that went down.
        held.filter { it !in device.buttonPresses }.forEach { button ->
            device.buttonPresses[button] = press(device, map?.buttons?.get(button), button.name)
        }
        Directional.entries.forEach { directional ->
            updateSector(device, directional, map?.let { directionalMap(it, directional) })
        }
        updateJoystick(device, map)
    }

    private fun updateTriggers(device: Device) {
        device.leftTriggerHeld = triggerHeld(device.axes.leftTrigger, device.leftTriggerHeld)
        device.rightTriggerHeld = triggerHeld(device.axes.rightTrigger, device.rightTriggerHeld)
    }

    private fun heldButtons(device: Device): Set<PadButton> = buildSet {
        device.keysDown.values.forEach { if (it is PadKey.Button) add(it.button) }
        if (device.leftTriggerHeld) add(PadButton.L2)
        if (device.rightTriggerHeld) add(PadButton.R2)
    }

    private fun updateSector(device: Device, directional: Directional, setting: PadDirectionalMap?) {
        val previous = device.sectors[directional]
        val sector = sectorOf(device, directional, setting, previous)
        if (sector == previous) return
        device.sectorPresses.remove(directional)?.let(::release)
        if (sector == null) {
            device.sectors.remove(directional)
            return
        }
        device.sectors[directional] = sector
        val action = setting?.takeIf { it.mode == PadDirectionalMode.KEYS }?.keys?.get(sector)
        device.sectorPresses[directional] =
            press(device, action?.let(PadButtonAction::Key), "${directional.name}-${sector.name}")
    }

    private fun sectorOf(
        device: Device,
        directional: Directional,
        setting: PadDirectionalMap?,
        previous: DpadSector?
    ): DpadSector? {
        val (x, y) = position(device, directional)
        if (directional == Directional.DPAD) return digitalSector(x, y)
        val deadZone = setting?.deadZone ?: PadDirectionalMap.DEFAULT_STICK_DEAD_ZONE
        return ControllerSectors.stickSector(x, y, deadZone, previous)
    }

    private fun updateJoystick(device: Device, map: ControllerMap?) {
        val directional = map?.let { joystickDirectional(it) }
        val drives = directional != null && devices.keys.firstOrNull() == device.id
        if (!drives) {
            if (device.holdsJoystick) {
                keys.releasePaddleAxesSource(joystickSource(device))
                device.holdsJoystick = false
            }
            return
        }
        val (rawX, rawY) = position(device, directional!!)
        val (x, y) = if (directional == Directional.DPAD) {
            rawX to rawY
        } else {
            val setting = directionalMap(map!!, directional)
            val (cx, cy) = ControllerSectors.clampToCircle(rawX, rawY)
            JoystickResponse.apply(cx, cy, setting.deadZone, setting.sensitivity, setting.responseCurve)
        }
        if (x == 0f && y == 0f) {
            // At rest: let go, so a resting stick never takes the joystick from touch.
            if (device.holdsJoystick) keys.releasePaddleAxesSource(joystickSource(device))
            device.holdsJoystick = false
        } else {
            keys.setPaddleAxesSource(joystickSource(device), x, y, haptic = false)
            device.holdsJoystick = true
        }
    }

    private fun position(device: Device, directional: Directional): Pair<Float, Float> = when (directional) {
        Directional.DPAD -> {
            val pressed = device.keysDown.values.filterIsInstance<PadKey.Dpad>().map { it.direction }
            val keyX = (if (DpadDirection.RIGHT in pressed) 1 else 0) - (if (DpadDirection.LEFT in pressed) 1 else 0)
            val keyY = (if (DpadDirection.DOWN in pressed) 1 else 0) - (if (DpadDirection.UP in pressed) 1 else 0)
            // Keys and hat are the same D-pad: either one counts.
            val x = if (keyX != 0) keyX.toFloat() else hat(device.axes.hatX)
            val y = if (keyY != 0) keyY.toFloat() else hat(device.axes.hatY)
            x to y
        }
        Directional.LEFT_STICK -> device.axes.leftX to device.axes.leftY
        Directional.RIGHT_STICK -> device.axes.rightX to device.axes.rightY
    }

    private fun press(device: Device, action: PadButtonAction?, slot: String): Press = when {
        map == null || action == null -> Press.Dead
        action is PadButtonAction.Key -> {
            val token = PhysicalKeyTokens.next()
            val keyDef = KeyDef(id = "pad-${device.id}-$slot", text = action.action, action = action.action)
            keys.pressKey(token, keyDef, haptic = false)
            Press.Key(token, keyDef)
        }
        action is PadButtonAction.Fire -> {
            val source = "pad:${device.id}:$slot"
            keys.setPaddleButtonMaskSource(action.mask, source, pressed = true, haptic = false)
            Press.Fire(action.mask, source)
        }
        else -> Press.Dead
    }

    private fun release(press: Press) {
        when (press) {
            is Press.Key -> keys.releaseKey(press.token, press.keyDef)
            is Press.Fire -> keys.setPaddleButtonMaskSource(press.mask, press.source, pressed = false, haptic = false)
            Press.Dead -> Unit
        }
    }

    private fun joystickSource(device: Device) = "pad:${device.id}"

    private fun directionalMap(map: ControllerMap, directional: Directional) = when (directional) {
        Directional.DPAD -> map.dpad
        Directional.LEFT_STICK -> map.leftStick
        Directional.RIGHT_STICK -> map.rightStick
    }

    private fun joystickDirectional(map: ControllerMap): Directional? =
        Directional.entries.firstOrNull { directionalMap(map, it).mode == PadDirectionalMode.JOYSTICK }

    private fun hat(value: Float): Float = when {
        value > 0.5f -> 1f
        value < -0.5f -> -1f
        else -> 0f
    }

    private fun digitalSector(x: Float, y: Float): DpadSector? = when {
        x == 0f && y == 0f -> null
        x == 0f -> if (y < 0f) DpadSector.NORTH else DpadSector.SOUTH
        y == 0f -> if (x < 0f) DpadSector.WEST else DpadSector.EAST
        x < 0f -> if (y < 0f) DpadSector.NORTH_WEST else DpadSector.SOUTH_WEST
        else -> if (y < 0f) DpadSector.NORTH_EAST else DpadSector.SOUTH_EAST
    }

    private fun triggerHeld(value: Float, wasHeld: Boolean): Boolean =
        if (wasHeld) value > TRIGGER_RELEASE else value > TRIGGER_PRESS

    companion object {
        /** A trigger axis counts as pressed past this, and let go below [TRIGGER_RELEASE]. */
        const val TRIGGER_PRESS = 0.5f
        const val TRIGGER_RELEASE = 0.3f
    }
}

/** Stick maths shared by keys and joystick; plain functions for tests. */
internal object ControllerSectors {
    /** Extra degrees a stick must turn past a border to change direction. */
    private const val SECTOR_HYSTERESIS = 8.0

    /** Real sticks reach ~1.41 at the corners; pull them back onto the circle. */
    fun clampToCircle(x: Float, y: Float): Pair<Float, Float> {
        val magnitude = sqrt(x * x + y * y)
        return if (magnitude > 1f) (x / magnitude) to (y / magnitude) else x to y
    }

    /** The direction a stick points (8 slices), or null inside [deadZone]. */
    fun stickSector(x: Float, y: Float, deadZone: Float, previous: DpadSector?): DpadSector? {
        val (cx, cy) = clampToCircle(x, y)
        if (sqrt(cx * cx + cy * cy) <= deadZone) return null
        val angle = (Math.toDegrees(atan2(cy.toDouble(), cx.toDouble())) + 360.0) % 360.0
        if (previous != null) {
            val difference = abs(angle - angleOf(previous)).let { minOf(it, 360.0 - it) }
            if (difference <= 22.5 + SECTOR_HYSTERESIS) return previous
        }
        val slice = (((angle + 22.5) % 360.0) / 45.0).toInt()
        return SLICES[slice]
    }

    /** Clockwise from east, y down (as the screen). */
    private val SLICES = listOf(
        DpadSector.EAST, DpadSector.SOUTH_EAST, DpadSector.SOUTH, DpadSector.SOUTH_WEST,
        DpadSector.WEST, DpadSector.NORTH_WEST, DpadSector.NORTH, DpadSector.NORTH_EAST
    )

    private fun angleOf(sector: DpadSector): Double = SLICES.indexOf(sector) * 45.0
}
