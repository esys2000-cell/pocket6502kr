package com.rainbowdev.pocket.commodore

import kotlin.math.roundToInt

/**
 * C64 BASIC programs for the tests, made here so no game is needed. Each
 * colours the screen, prints its title and holds a tone on the SID (a run
 * shows picture and sound), then does what its [Ending] says. As a `.prg`:
 * the load address, then the program.
 */
object TestPrograms {
    sealed interface Ending {
        /** Prints READY FOR INPUT and ends at BASIC's READY prompt, the tone playing on. */
        data object Ready : Ending

        /** Asks for a key, then loads and runs [name] from [device], as a game on two disks does. */
        data class Chain(val name: String, val device: Int = 8) : Ending

        /** Shows joystick port 2 on the third line, as JOY n (up 1, down 2, left 4, right 8, fire 16). */
        data object Joystick : Ending

        /** As [Joystick], after POT x y: SID's POTX and POTY, port 1's pots while the keyboard is scanned (its paddles, the 1351's X and Y). */
        data object PotAndJoystick : Ending

        /** Shows port 1's paddles on the third line, as PADDLES x y FIRE f: POTX, POTY, and their fire (paddle 1 4, paddle 2 8). */
        data object Paddles : Ending

        /** Shows POT x PORTS a b on the third line: POTX (port 1's), then each port's lines as [Joystick]'s, port 1 first. */
        data object PotAndPorts : Ending
    }

    fun program(title: String, ending: Ending, border: Int = 0, background: Int = 6, noteHz: Double = 440.0): ByteArray {
        val frequency = (noteHz * 16_777_216 / PAL_CLOCK).roundToInt()
        val lines = mutableListOf(
            10 to "POKE53280,$border:POKE53281,$background",
            20 to "PRINT\"$CLEAR_SCREEN${title.uppercase()}\"",
            30 to "S=$SID:POKE S+24,15:POKE S+5,9:POKE S+6,240",
            40 to "POKE S+1,${frequency shr 8}:POKE S,${frequency and 0xFF}:POKE S+4,17"
        )
        lines += when (ending) {
            Ending.Ready -> listOf(50 to "PRINT\"READY FOR INPUT\";")
            is Ending.Chain -> listOf(
                50 to "PRINT\"PRESS A KEY\"",
                60 to "GET A$:IF A$=\"\"THEN60",
                70 to "LOAD\"${ending.name.uppercase()}\",${ending.device}"
            )
            Ending.Joystick -> listOf(
                50 to "J=255-PEEK($JOYSTICK_PORT_2)AND31",
                // STR$, as PRINT puts a cursor right after a number, not a space: a shorter one would leave the longer's last digit
                60 to "PRINT\"$HOME$CURSOR_DOWN${CURSOR_DOWN}JOY\"STR$(J)\"   \"",
                70 to "GOTO50"
            )
            Ending.PotAndJoystick -> listOf(
                50 to "X=PEEK($POTX):Y=PEEK($POTY):J=255-PEEK($JOYSTICK_PORT_2)AND31",
                60 to "PRINT\"$HOME$CURSOR_DOWN${CURSOR_DOWN}POT\"STR$(X)STR$(Y)\" JOY\"STR$(J)\"   \"",
                70 to "GOTO50"
            )
            Ending.Paddles -> listOf(
                50 to "X=PEEK($POTX):Y=PEEK($POTY):F=255-PEEK($JOYSTICK_PORT_1)AND12",
                60 to "PRINT\"$HOME$CURSOR_DOWN${CURSOR_DOWN}PADDLES\"STR$(X)STR$(Y)\" FIRE\"STR$(F)\"   \"",
                70 to "GOTO50"
            )
            Ending.PotAndPorts -> listOf(
                50 to "X=PEEK($POTX):A=255-PEEK($JOYSTICK_PORT_1)AND31:B=255-PEEK($JOYSTICK_PORT_2)AND31",
                60 to "PRINT\"$HOME$CURSOR_DOWN${CURSOR_DOWN}POT\"STR$(X)\" PORTS\"STR$(A)STR$(B)\"   \"",
                70 to "GOTO50"
            )
        }
        return linked(lines)
    }

    /** The lines, each linked to the next, after the load address. */
    private fun linked(lines: List<Pair<Int, String>>): ByteArray {
        val out = mutableListOf<Byte>()
        out += word(LOAD_ADDRESS)
        var address = LOAD_ADDRESS
        for ((number, text) in lines) {
            val line = word(number) + tokenized(text) + 0.toByte()
            address += 2 + line.size
            out += word(address)
            out += line
        }
        out += listOf<Byte>(0, 0)
        return out.toByteArray()
    }

    /** BASIC's tokens for its keywords and operators outside quotes; the rest as it is. */
    private fun tokenized(text: String): List<Byte> {
        val out = mutableListOf<Byte>()
        var i = 0
        var quoted = false
        while (i < text.length) {
            if (text[i] == '"') quoted = !quoted
            val word = if (quoted) null else TOKENS.keys.firstOrNull { text.startsWith(it, i) }
            if (word != null) {
                out += TOKENS.getValue(word).toByte()
                i += word.length
            } else {
                out += text[i].code.toByte()
                i++
            }
        }
        return out
    }

    private fun word(value: Int): List<Byte> = listOf((value and 0xFF).toByte(), (value shr 8).toByte())

    private const val LOAD_ADDRESS = 0x0801
    private const val PAL_CLOCK = 985_248
    private const val SID = 54272
    /** CIA 1's port A ($DC00): bits 0 to 4 are up, down, left, right and fire, low when pressed. */
    private const val JOYSTICK_PORT_2 = 56320
    /** CIA 1's port B ($DC01), port 1's lines as port A's are port 2's: a paddle's fire pulls left (paddle 1) or right (paddle 2) low. */
    private const val JOYSTICK_PORT_1 = 56321
    /** SID's POTX ($D419): the paddle in the port CIA 1's port A bits 6 and 7 select. */
    private const val POTX = 54297
    /** SID's POTY ($D41A): that port's second paddle. */
    private const val POTY = 54298
    private const val CLEAR_SCREEN = '\u0093'
    private const val HOME = '\u0013'
    private const val CURSOR_DOWN = '\u0011'

    /** Only the keywords and operators these programs use. */
    private val TOKENS = mapOf(
        "PRINT" to 0x99, "POKE" to 0x97, "GOTO" to 0x89, "GET" to 0xA1, "IF" to 0x8B, "THEN" to 0xA7,
        "LOAD" to 0x93, "PEEK" to 0xC2, "STR$" to 0xC4, "AND" to 0xAF, "+" to 0xAA, "-" to 0xAB, "=" to 0xB2
    )
}
