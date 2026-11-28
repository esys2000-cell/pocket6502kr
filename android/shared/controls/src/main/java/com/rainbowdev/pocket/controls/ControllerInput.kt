package com.rainbowdev.pocket.controls

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.input.JoystickResponse
import com.rainbowdev.pocket.input.KeyInputHandler
import com.rainbowdev.pocket.input.PhysicalKeyTokens
import kotlin.math.sqrt

/**
 * A connected controller: Android's device ID (changes on reconnect), its
 * name, and [identity], which stays the same for the same controller
 * (Android's descriptor), so the app asks about each one only once.
 */
data class ConnectedPad(val id: Int, val name: String, val identity: String)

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
 * - One controller drives the Apple joystick: the first found, or the one
 *   given it ([giveJoystick]); the others' joystick inputs do nothing (their
 *   keys and fire buttons still work).
 */
class ControllerInput(private val keys: KeyInputHandler) {
    private var map: ControllerMap? = null
    private val devices = LinkedHashMap<Int, Device>()
    private var seenEpoch = keys.cancellationEpoch

    /** The controllers known, oldest first (the joystick settings list them). */
    var connected: List<ConnectedPad> by mutableStateOf(emptyList())
        private set

    /**
     * Goes up each time START and SELECT are pressed together
     * (CONTROLLER_MENUS_DESIGN.md decisions 2, 15): on the game screen the
     * game sees both let go, and the bar takes the controller; while the app
     * has it, the bar says what it means (back to the game from the bar or a
     * menu). Their key-ups are taken.
     */
    var menuChords: Int by mutableIntStateOf(0)
        private set

    /** Goes up each time a controller not known before is found, so the app can offer to use it. */
    var foundCount: Int by mutableIntStateOf(0)
        private set

    /** The controller that drives the Apple joystick; null with none connected. */
    var joystickDeviceId: Int? by mutableStateOf(null)
        private set

    /** Given the joystick in the editor's joystick settings; forgotten when it goes away. */
    private var chosenJoystick: Int? = null

    /**
     * While set (the editor's CONTROLLER view), presses pick a slot instead of
     * playing: null means a button the view doesn't show.
     */
    var picker: ((ControllerSlot?) -> Unit)? = null

    /** Presses still down whose key-ups are taken too: a picker's, and the menu chord's ([menuChords]). */
    private val takenUntilUp = mutableSetOf<Pair<Int, Int>>()

    /** START and SELECT down while the app has the controller, per device and key code: half a chord. */
    private val chordKeysDown = mutableMapOf<Int, MutableMap<Int, PadKey>>()

    /** Inputs a stick / trigger / hat is picking now, per device (one pick per push). */
    private val pickedByMotion = mutableMapOf<Int, Set<ControllerSlot>>()

    private sealed interface Press {
        data class Key(val token: Long, val keyDef: KeyDef) : Press
        data class Fire(val mask: Int, val source: String) : Press
        /** Held, but pressing nothing (cancelled, or nothing assigned). */
        data object Dead : Press
    }

    private class Device(val id: Int, val name: String?, val identity: String?) {
        /** Taken key presses still down: Android key code → input. */
        val keysDown = mutableMapOf<Int, PadKey>()
        var axes = PadAxes()
        var leftTriggerHeld = false
        var rightTriggerHeld = false
        val buttonPresses = mutableMapOf<PadButton, Press>()
        /** Where each D-pad / stick points now. */
        val sectors = mutableMapOf<PadDirectional, DpadSector>()
        /** The direction whose key it plays: [sectors], except an empty diagonal keeps the one before. */
        val playing = mutableMapOf<PadDirectional, DpadSector>()
        val sectorPresses = mutableMapOf<PadDirectional, Press>()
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
        picker?.let { pick ->
            if (takenUntilUp.add(deviceId to keyCode) && !isRepeat) pick(slotOf(key))
            return true
        }
        // While the app has the controller, START and SELECT are the chord's alone (never Android's, which
        // could take a lone START as a press on what's framed); every other button is Android's.
        if (!gameScreen) return appChordKeyDown(deviceId, keyCode, key, isRepeat)
        // A repeat of a press Android had stays with Android.
        if (isRepeat) return false
        val device = device(deviceId)
        device.keysDown[keyCode] = key
        if (MENU_CHORD.all { it in device.keysDown.values }) {
            openMenusInstead(device)
            return true
        }
        update(device)
        return true
    }

    /** START and SELECT are both down: the game lets go of them, and the menus open instead. */
    private fun openMenusInstead(device: Device) {
        device.keysDown.filterValues { it in MENU_CHORD }.keys.forEach { keyCode ->
            device.keysDown.remove(keyCode)
            takenUntilUp += device.id to keyCode
        }
        update(device)
        menuChords++
    }

    /** START or SELECT while the app has the controller: taken; both down, the chord. Any other key: Android's. */
    private fun appChordKeyDown(deviceId: Int, keyCode: Int, key: PadKey, isRepeat: Boolean): Boolean {
        if (key !in MENU_CHORD) return false
        takenUntilUp += deviceId to keyCode
        if (isRepeat) return true
        val down = chordKeysDown.getOrPut(deviceId) { mutableMapOf() }
        down[keyCode] = key
        if (MENU_CHORD.all { it in down.values }) {
            down.clear()
            menuChords++
        }
        return true
    }

    /** A controller key came up; true if its key-down was taken. */
    fun keyUp(deviceId: Int, keyCode: Int): Boolean {
        syncCancellation()
        chordKeysDown[deviceId]?.remove(keyCode)
        if (takenUntilUp.remove(deviceId to keyCode)) return true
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
        picker?.let { pick ->
            device.axes = PadAxes()
            update(device)
            val now = motionSlots(axes)
            val before = pickedByMotion[deviceId].orEmpty()
            pickedByMotion[deviceId] = now
            (now - before).firstOrNull()?.let(pick)
            return true
        }
        device.axes = if (gameScreen) axes else PadAxes()
        update(device)
        return gameScreen
    }

    /**
     * A controller button the CONTROLLER view doesn't show (e.g. an extra
     * handheld button): taken while picking, so the editor can say so.
     */
    fun unknownButton(deviceId: Int, keyCode: Int, down: Boolean): Boolean {
        val pick = picker ?: return takenUntilUp.remove(deviceId to keyCode)
        if (down) {
            if (takenUntilUp.add(deviceId to keyCode)) pick(null)
        } else {
            takenUntilUp.remove(deviceId to keyCode)
        }
        return true
    }

    private fun slotOf(key: PadKey): ControllerSlot = when (key) {
        is PadKey.Button -> ControllerSlot.of(key.button)
        is PadKey.Dpad -> ControllerSlot.DPAD
    }

    /** The slots a reading pushes past halfway (sticks, triggers, hat). */
    private fun motionSlots(axes: PadAxes): Set<ControllerSlot> = buildSet {
        fun pushed(x: Float, y: Float) = sqrt(x * x + y * y) > PICK_THRESHOLD
        if (pushed(axes.leftX, axes.leftY)) add(ControllerSlot.LEFT_STICK)
        if (pushed(axes.rightX, axes.rightY)) add(ControllerSlot.RIGHT_STICK)
        if (pushed(axes.hatX, axes.hatY)) add(ControllerSlot.DPAD)
        if (axes.leftTrigger > PICK_THRESHOLD) add(ControllerSlot.L2)
        if (axes.rightTrigger > PICK_THRESHOLD) add(ControllerSlot.R2)
    }

    /** A controller is connected; the first one drives the joystick. */
    fun deviceAdded(deviceId: Int, name: String? = null, identity: String? = null) {
        device(deviceId, name, identity)
    }

    /** Chosen in the joystick settings: [deviceId] drives the Apple joystick from now on. */
    fun giveJoystick(deviceId: Int) {
        if (deviceId !in devices || deviceId == joystickDeviceId) return
        syncCancellation()
        val before = joystickDeviceId
        chosenJoystick = deviceId
        refreshDevices()
        // The old one lets go first, then the new one picks it up as it is now.
        before?.let { devices[it] }?.let(::update)
        devices[deviceId]?.let(::update)
    }

    /** A controller went away: let go of everything it held. */
    fun deviceRemoved(deviceId: Int) {
        syncCancellation()
        takenUntilUp.removeAll { it.first == deviceId }
        pickedByMotion.remove(deviceId)
        val device = devices.remove(deviceId) ?: return
        if (chosenJoystick == deviceId) chosenJoystick = null
        refreshDevices()
        letGoOfAll(device)
        // The next controller may now drive the joystick.
        joystickDeviceId?.let { devices[it] }?.let(::update)
    }

    /**
     * The device [id], added if it's new (e.g. its first press came before
     * Android said it was connected). Added before [foundCount] goes up, so
     * whoever hears it sees the name and identity.
     */
    private fun device(id: Int, name: String? = null, identity: String? = null): Device {
        devices[id]?.let { return it }
        val device = Device(id, name, identity?.takeIf { it.isNotBlank() })
        devices[id] = device
        refreshDevices()
        foundCount++
        return device
    }

    private fun refreshDevices() {
        joystickDeviceId = chosenJoystick?.takeIf { it in devices } ?: devices.keys.firstOrNull()
        connected = devices.values.map { device ->
            ConnectedPad(device.id, device.name ?: UNNAMED, identity(device.name, device.identity))
        }
    }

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
            device.buttonPresses.remove(button)?.let(::release)
        }
        // Press buttons that went down.
        held.filter { it !in device.buttonPresses }.forEach { button ->
            device.buttonPresses[button] = press(device, map?.buttons?.get(button), button.name)
        }
        PadDirectional.entries.forEach { which -> updateSector(device, which, map?.get(which)) }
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

    /**
     * The D-pad or a stick moved. A diagonal with no key keeps playing the
     * direction already held next to it (up, then up + right, still plays
     * ↑), so rolling a thumb between arrows doesn't stop a walk: the Apple
     * holds one key at a time, so it can't play ↑ and → together anyway.
     */
    private fun updateSector(device: Device, directional: PadDirectional, setting: PadDirectionalMap?) {
        val sector = sectorOf(device, directional, setting, device.sectors[directional])
        if (sector == null) device.sectors.remove(directional) else device.sectors[directional] = sector
        val keys = setting?.takeIf { it.mode == PadDirectionalMode.KEYS }?.keys.orEmpty()
        val held = device.playing[directional]
        val play = when {
            sector == null -> null
            held != null && keys[sector] == null && held in ControllerSectors.besideDiagonal(sector) -> held
            else -> sector
        }
        if (play == held) return
        device.sectorPresses.remove(directional)?.let(::release)
        if (play == null) {
            device.playing.remove(directional)
            return
        }
        device.playing[directional] = play
        device.sectorPresses[directional] =
            press(device, keys[play]?.let(PadButtonAction::Key), "${directional.name}-${play.name}")
    }

    private fun sectorOf(
        device: Device,
        directional: PadDirectional,
        setting: PadDirectionalMap?,
        previous: DpadSector?
    ): DpadSector? {
        val (x, y) = position(device, directional)
        if (directional == PadDirectional.DPAD) return digitalSector(x, y)
        val deadZone = (setting?.shape ?: PadDirectionalMap.STICK_SHAPE).deadZone
        return ControllerSectors.stickSector(x, y, deadZone, previous)
    }

    /**
     * The joystick from [device], when it's the one driving it: the first of
     * its D-pad and sticks set to JOYSTICK that's pushed (a digital joystick's
     * may be several; an analogue one's, one), centred when none is.
     */
    private fun updateJoystick(device: Device, map: ControllerMap?) {
        val (x, y) = map?.takeIf { joystickDeviceId == device.id }?.let { pushed(device, it) } ?: CENTRED
        if (x == 0f && y == 0f) {
            // Not driving it, or at rest: let go, so a resting stick never
            // takes the joystick from touch.
            if (device.holdsJoystick) keys.releasePaddleAxesSource(joystickSource(device))
            device.holdsJoystick = false
        } else {
            keys.setPaddleAxesSource(joystickSource(device), x, y, haptic = false)
            device.holdsJoystick = true
        }
    }

    /** Where [device]'s first pushed joystick input in [map] puts it; null when none is pushed. */
    private fun pushed(device: Device, map: ControllerMap): Pair<Float, Float>? =
        map.joysticks.asSequence().map { joystickPosition(device, it, map) }.firstOrNull { it != CENTRED }

    /** Where [which] puts the joystick: the D-pad as it is, a stick shaped by its settings in [map]. */
    private fun joystickPosition(device: Device, which: PadDirectional, map: ControllerMap): Pair<Float, Float> {
        if (which == PadDirectional.DPAD) return position(device, which)
        val (rawX, rawY) = position(device, which)
        val (cx, cy) = ControllerSectors.clampToCircle(rawX, rawY)
        val shape = map[which].shape
        return JoystickResponse.apply(cx, cy, shape.deadZone, shape.sensitivity, shape.responseCurve)
    }

    private fun position(device: Device, directional: PadDirectional): Pair<Float, Float> = when (directional) {
        PadDirectional.DPAD -> {
            val pressed = device.keysDown.values.filterIsInstance<PadKey.Dpad>().map { it.direction }
            val keyX = (if (DpadDirection.RIGHT in pressed) 1 else 0) - (if (DpadDirection.LEFT in pressed) 1 else 0)
            val keyY = (if (DpadDirection.DOWN in pressed) 1 else 0) - (if (DpadDirection.UP in pressed) 1 else 0)
            // Keys and hat are the same D-pad: either one counts.
            val x = if (keyX != 0) keyX.toFloat() else hat(device.axes.hatX)
            val y = if (keyY != 0) keyY.toFloat() else hat(device.axes.hatY)
            x to y
        }
        PadDirectional.LEFT_STICK -> device.axes.leftX to device.axes.leftY
        PadDirectional.RIGHT_STICK -> device.axes.rightX to device.axes.rightY
    }

    private fun press(device: Device, action: PadButtonAction?, slot: String): Press = when (action) {
        null -> Press.Dead
        is PadButtonAction.Key -> {
            val token = PhysicalKeyTokens.next()
            val keyDef = KeyDef(id = "pad-${device.id}-$slot", text = action.action, action = action.action)
            keys.pressKey(token, keyDef, haptic = false)
            Press.Key(token, keyDef)
        }
        is PadButtonAction.Fire -> keys.fireButton(action.index)?.let { button ->
            val source = "pad:${device.id}:$slot"
            keys.setPaddleButtonMaskSource(button.held, source, pressed = true, haptic = false)
            Press.Fire(button.held, source)
        } ?: Press.Dead
    }

    private fun release(press: Press) {
        when (press) {
            is Press.Key -> keys.releaseKey(press.token)
            is Press.Fire -> keys.setPaddleButtonMaskSource(press.mask, press.source, pressed = false, haptic = false)
            Press.Dead -> Unit
        }
    }

    private fun joystickSource(device: Device) = "pad:${device.id}"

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

        /** In the CONTROLLER view, a stick or trigger pushed past this picks its slot. */
        const val PICK_THRESHOLD = 0.5f

        /** What a controller Android gives no name is called. */
        private const val UNNAMED = "CONTROLLER"

        /**
         * How a controller is known from one run to the next (the "use it?"
         * question is asked once per identity): Android's [descriptor], else
         * its [name].
         */
        fun identity(name: String?, descriptor: String?): String =
            descriptor?.takeIf { it.isNotBlank() } ?: "name:${name ?: UNNAMED}"

        /** [key] is START or SELECT, the chord's: in a window of its own (a menu), the app takes it. */
        fun isChordKey(key: PadKey): Boolean = key in MENU_CHORD

        /** Pressed together, the bar takes the controller, or gives it back to the game ([menuChords]). */
        private val MENU_CHORD: Set<PadKey> = setOf(PadKey.Button(PadButton.START), PadKey.Button(PadButton.SELECT))
    }
}

/** A joystick at rest. */
private val CENTRED = 0f to 0f

/** Stick maths shared by keys and joystick; plain functions for tests. */
internal object ControllerSectors {
    /** The two arrows either side of a diagonal (none for an arrow). */
    fun besideDiagonal(sector: DpadSector): Set<DpadSector> = when (sector) {
        DpadSector.NORTH_EAST -> setOf(DpadSector.NORTH, DpadSector.EAST)
        DpadSector.SOUTH_EAST -> setOf(DpadSector.SOUTH, DpadSector.EAST)
        DpadSector.SOUTH_WEST -> setOf(DpadSector.SOUTH, DpadSector.WEST)
        DpadSector.NORTH_WEST -> setOf(DpadSector.NORTH, DpadSector.WEST)
        else -> emptySet()
    }

    /** Real sticks reach ~1.41 at the corners; pull them back onto the circle. */
    fun clampToCircle(x: Float, y: Float): Pair<Float, Float> {
        val magnitude = sqrt(x * x + y * y)
        return if (magnitude > 1f) (x / magnitude) to (y / magnitude) else x to y
    }

    /**
     * The direction a stick points, or null inside [deadZone]: eight ways
     * as a digital joystick takes them ([JoystickState.ofAxes]), so a stick
     * pressing keys feels the same, [previous] staying until clearly left.
     */
    fun stickSector(x: Float, y: Float, deadZone: Float, previous: DpadSector?): DpadSector? {
        val (cx, cy) = clampToCircle(x, y)
        if (sqrt(cx * cx + cy * cy) <= deadZone) return null
        return DpadSector.holding(JoystickState.ofAxes(cx, cy, previous?.directions ?: JoystickState.NONE))
    }
}
