package com.rainbowdev.pocket.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.design.components.CommandMenuItem
import com.rainbowdev.pocket.design.components.DialogFrame
import com.rainbowdev.pocket.design.components.DialogItem
import com.rainbowdev.pocket.design.theme.PocketTheme

/** SYS → CONTROL PORTS: a row per port saying what's in it; tapping one asks what goes in. */
@Composable
internal fun ControlPortsPage(ports: ControlPorts, onPlug: (port: Int, occupant: PortOccupant) -> Unit) {
    var choosing by remember { mutableStateOf<Int?>(null) }
    ports.occupants.forEachIndexed { port, occupant ->
        CommandMenuItem(label = ports.hardware.portNames[port], value = occupantValue(ports, occupant)) { choosing = port }
    }
    choosing?.let { port ->
        val offers = ports.hardware.offers(port)
        DialogFrame(ports.hardware.portNames[port], onDismiss = { choosing = null }) {
            LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(offers.size) { i ->
                    DialogItem(ports.hardware.label(offers[i]), sub = plugNote(ports, port, offers[i])) {
                        choosing = null
                        onPlug(port, offers[i])
                    }
                }
                item { DialogItem("CANCEL", color = PocketTheme.colors.PhosphorMuted) { choosing = null } }
            }
        }
    }
}

/** What SYS says is in a port: what it is, and OFF for a joystick a device has off. */
internal fun occupantValue(ports: ControlPorts, occupant: PortOccupant): String {
    val label = ports.hardware.label(occupant)
    return if (occupant is PortOccupant.Joystick && ports.sticksOff) "$label · OFF" else label
}

/**
 * The line under [option] in [port]'s dialog: IN NOW, or what else choosing
 * it does ([ControlPorts.outcomeOf]); null when it does nothing else.
 */
internal fun plugNote(ports: ControlPorts, port: Int, option: PortOccupant): String? {
    if (ports.occupants[port] == option) return "IN NOW"
    val hardware = ports.hardware
    val outcome = ports.outcomeOf(port, option)
    val next = ports.with(port, option)
    val said = listOfNotNull(outcome.from?.let { "MOVES FROM ${hardware.portNames[it]}" }) +
        outcome.out.map { (at, was) ->
            if (at == port) "${hardware.label(was)} COMES OUT" else "${hardware.label(was)} COMES OUT OF ${hardware.portNames[at]}"
        } +
        listOfNotNull("JOYSTICK OFF WHILE IN".takeIf { next.sticksOff && next.occupants.any { it is PortOccupant.Joystick } })
    return said.joinToString(" · ").ifEmpty { null }
}
