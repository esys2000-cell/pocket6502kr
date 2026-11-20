package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.FrontMark
import com.rainbowdev.pocket.core.KeyFront
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MarkLook
import com.rainbowdev.pocket.core.PowerOnFronts

/**
 * What the Atari's keys have printed on them besides the characters: what
 * SHIFT and CTRL make them do (CLEAR on `<`, the cursor arrows on `-` `=`
 * `+` `*`), lit while the modifier is held. Printed on the keys, not drawn
 * by the machine, so the same for every model, before a start and during
 * one (no running Atari gives fronts of its own).
 */
internal object AtariFronts : PowerOnFronts {
    private val SHIFT = setOf("LSHIFT", "RSHIFT")
    private val CTRL = setOf("CTRL")

    /** What's printed for SHIFT, then CTRL, on each key that has it; the same word for both where either does it. */
    private val FRONTS = KeyFronts(
        mapOf(
            "<" to front("CLEAR" to SHIFT + CTRL),
            ">" to front("INSERT" to SHIFT + CTRL),
            "DEL" to front("DELETE" to SHIFT + CTRL),
            "TAB" to front("SET" to SHIFT, "CLR" to CTRL),
            "-" to front("↑" to CTRL),
            "=" to front("↓" to CTRL),
            "+" to front("←" to CTRL),
            "*" to front("→" to CTRL)
        )
    )

    override fun read(model: MachineModel, romDirectory: String?): KeyFronts = FRONTS

    private fun front(vararg marks: Pair<String, Set<String>>) =
        KeyFront(marks.map { (word, keys) -> FrontMark(MarkLook.Word(word), keys) })
}
