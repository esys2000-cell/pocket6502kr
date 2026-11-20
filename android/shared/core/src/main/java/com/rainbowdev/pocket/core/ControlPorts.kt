package com.rainbowdev.pocket.core

/**
 * One of the app's inputs that drives what's in a control port. Each
 * drives one occupant at a time ([ControlPorts]).
 */
sealed interface PortInput {
    /** The app's stick [number], from 0: the touch stick and a controller's are stick 0. */
    data class Stick(val number: Int) : PortInput

    /** The touchpads, MOUSE BUTTON and a captured mouse ([MousePort]). */
    data object Mouse : PortInput

    /** The dial: turned to a position, with its fire ([DialPort]). */
    data object Dial : PortInput
}

/** One of a model's devices for its control ports, beside the joystick ([ControlPortHardware.devices]). */
interface PortDeviceChoice {
    /** Given to the engine to say which device it is. */
    val index: Int
    /** Kept in settings and saves: never reused for another device. */
    val storedName: String
    /** "1351 MOUSE". */
    val label: String
    /** "MOUSE": SYS's CONTROL PORTS row, where every port shares one line. */
    val shortLabel: String
    /** The app's input it takes. */
    val input: PortInput
    /** It can go in [port] (from 0): VICE's light pens only go in port 1. */
    fun fits(port: Int): Boolean = true
}

/** What's plugged into one control port. */
sealed interface PortOccupant {
    /** The app's input it takes; null when it takes none. */
    val input: PortInput?
    /** Kept in settings and saves ([ControlPortHardware.resolve]). */
    val storedName: String

    /** The app's stick [stick], from 0. */
    data class Joystick(val stick: Int) : PortOccupant {
        override val input: PortInput get() = PortInput.Stick(stick)
        override val storedName: String get() = "joystick-${stick + 1}"
    }

    data class Device(val choice: PortDeviceChoice) : PortOccupant {
        override val input: PortInput get() = choice.input
        override val storedName: String get() = choice.storedName
    }

    /** Nothing in: SYS's NOTHING. */
    data object Empty : PortOccupant {
        override val input: PortInput? get() = null
        override val storedName: String get() = "empty"
    }
}

/**
 * A model's control ports ([MachineModel.controlPorts]), SYS → [title]:
 * each port's name, what can go in, and what's in them before the user
 * plugs anything ([default]). [id] keeps the user's choice apart from
 * other models' ports.
 */
class ControlPortHardware(
    val id: String,
    /** "CONTROL PORTS". */
    val title: String,
    /** "CONTROL PORT 1", "CONTROL PORT 2": one per port, first port first. */
    val portNames: List<String>,
    /** How many of the app's sticks can be plugged in. */
    val sticks: Int,
    val devices: List<PortDeviceChoice>,
    /** What's in the ports before the user plugs anything. */
    startsWith: List<PortOccupant>
) {
    init {
        require(portNames.isNotEmpty()) { "$id has a port" }
        require(sticks >= 0) { "$id's sticks are counted from 0" }
        val names = (0 until sticks).map { PortOccupant.Joystick(it).storedName } + PortOccupant.Empty.storedName +
            devices.map { it.storedName }
        require(names.distinct().size == names.size) { "two of $id's occupants share a stored name" }
        require(devices.distinctBy { it.index }.size == devices.size) { "two of $id's devices share an index" }
        devices.forEach { device ->
            require(portNames.indices.any(device::fits)) { "${device.label} fits none of $id's ports" }
        }
    }

    val count: Int get() = portNames.size

    /** The app's inputs something in these ports can take: each stick, and each device's input. */
    val inputs: Set<PortInput> =
        (0 until sticks).map { PortInput.Stick(it) }.toSet() + devices.map { it.input }

    /** What can go in [port], in SYS's order: the sticks, the devices that fit it, then NOTHING. */
    fun offers(port: Int): List<PortOccupant> {
        require(port in portNames.indices) { "$port isn't one of $id's ports" }
        return (0 until sticks).map { PortOccupant.Joystick(it) } +
            devices.filter { it.fits(port) }.map { PortOccupant.Device(it) } +
            PortOccupant.Empty
    }

    /** What SYS calls [occupant]: "JOYSTICK" (numbered when there are several), the device's name, "NOTHING". */
    fun label(occupant: PortOccupant): String = when (occupant) {
        is PortOccupant.Joystick -> if (sticks == 1) "JOYSTICK" else "JOYSTICK ${occupant.stick + 1}"
        is PortOccupant.Device -> occupant.choice.label
        PortOccupant.Empty -> "NOTHING"
    }

    /** [label] where every port shares one line (SYS's CONTROL PORTS row): "JOY", the device's short name, "–". */
    fun shortLabel(occupant: PortOccupant): String = when (occupant) {
        is PortOccupant.Joystick -> if (sticks == 1) "JOY" else "JOY ${occupant.stick + 1}"
        is PortOccupant.Device -> occupant.choice.shortLabel
        PortOccupant.Empty -> "–"
    }

    /**
     * What [stored] keeps in each port ([ControlPorts.stored]); [default]
     * when it's nothing, or isn't these ports' (another count, a name these
     * don't offer there, two on one input).
     */
    fun resolve(stored: List<String>?): ControlPorts {
        if (stored == null || stored.size != count) return default
        val occupants = stored.mapIndexed { port, name ->
            offers(port).firstOrNull { it.storedName == name } ?: return default
        }
        return if (ControlPorts.problem(this, occupants) == null) ControlPorts(this, occupants) else default
    }

    val default: ControlPorts = ControlPorts(this, startsWith)
}

/**
 * What's in each of [hardware]'s ports, first port first. The ports are
 * independent; the one limit is the app's inputs: each drives one occupant
 * ([PortOccupant.input]).
 */
class ControlPorts(val hardware: ControlPortHardware, val occupants: List<PortOccupant>) {
    init {
        val problem = problem(hardware, occupants)
        require(problem == null) { problem.orEmpty() }
    }

    /** The port [input] drives, from 0; null when nothing in takes it. */
    fun portOf(input: PortInput): Int? = occupants.indexOfFirst { it.input == input }.takeIf { it >= 0 }

    /** What [input] drives; null when nothing in takes it. */
    fun takenBy(input: PortInput): PortOccupant? = portOf(input)?.let(occupants::get)

    /**
     * The app's inputs these ports could take but nothing in them does now:
     * a control that drives one does nothing until SYS plugs its occupant in.
     */
    val unplugged: Set<PortInput> get() = hardware.inputs.filterTo(mutableSetOf()) { portOf(it) == null }

    /** The devices in, each with its port. */
    val devices: List<Pair<Int, PortDeviceChoice>>
        get() = occupants.mapIndexedNotNull { port, it -> (it as? PortOccupant.Device)?.let { port to it.choice } }

    /** Kept in settings and saves: [ControlPortHardware.resolve] reads it back. */
    val stored: List<String> get() = occupants.map { it.storedName }

    /**
     * [occupant] plugged into [port], as hands would do it: it leaves the
     * port it was in, which is left empty; what was in [port] comes out;
     * and so does whatever had the input it takes.
     */
    fun with(port: Int, occupant: PortOccupant): ControlPorts {
        require(occupant in hardware.offers(port)) { "${hardware.label(occupant)} can't go in ${hardware.portNames[port]}" }
        return ControlPorts(hardware, occupants.mapIndexed { at, was ->
            when {
                at == port -> occupant
                was == occupant -> PortOccupant.Empty
                occupant.input != null && was.input == occupant.input -> PortOccupant.Empty
                else -> was
            }
        })
    }

    /** What else plugging [occupant] into [port] does ([with]), for SYS to say before it's chosen. */
    fun outcomeOf(port: Int, occupant: PortOccupant): PlugOutcome {
        val next = with(port, occupant)
        val from = occupants.indexOf(occupant).takeIf { it >= 0 && it != port && occupant != PortOccupant.Empty }
        val out = occupants.indices
            .filter { it != from && occupants[it] != next.occupants[it] && occupants[it] != PortOccupant.Empty }
            .map { it to occupants[it] }
        return PlugOutcome(from, out)
    }

    override fun equals(other: Any?): Boolean =
        other is ControlPorts && other.hardware === hardware && other.occupants == occupants

    override fun hashCode(): Int = occupants.hashCode()

    override fun toString(): String = "ControlPorts(${hardware.id}: ${stored.joinToString()})"

    companion object {
        /** Why [occupants] can't be what's in [hardware]'s ports; null when they can. */
        internal fun problem(hardware: ControlPortHardware, occupants: List<PortOccupant>): String? {
            if (occupants.size != hardware.count) return "${hardware.id} has ${hardware.count} ports, not ${occupants.size}"
            occupants.forEachIndexed { port, it ->
                if (it !in hardware.offers(port)) return "${hardware.label(it)} can't go in ${hardware.portNames[port]}"
            }
            val inputs = occupants.mapNotNull { it.input }
            if (inputs.distinct().size != inputs.size) return "one of the app's inputs drives two of ${hardware.id}'s occupants"
            return null
        }
    }
}

/**
 * What else plugging something in does ([ControlPorts.outcomeOf]): the port
 * it moves [from] (null when it wasn't in), and what comes [out], by port.
 */
data class PlugOutcome(val from: Int?, val out: List<Pair<Int, PortOccupant>>)
