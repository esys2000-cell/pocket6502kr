package com.rainbowdev.pocket.commodore

/**
 * The C64's keys as its keyboard is wired: an 8 × 8 matrix, CIA 1's port A
 * picking a row and port B reading its columns. A key's position is
 * row × 8 + column, the order the KERNAL's decode tables
 * ([KernalKeyTables]) give what each key types. Wiring, which no ROM says;
 * the KERNAL's unshifted table names every key here but the modifiers
 * (`C64KeyMatrixTest`).
 *
 * The keys are actions ([C64Keyboard]): the ↑, ← and £ keys are `^`, `_`
 * and `\`.
 */
internal object C64KeyMatrix {
    const val SIZE = 64

    /** The key at each position, row by row. */
    val KEYS: List<String> = listOf(
        "DEL", "RET", "→", "F7", "F1", "F3", "F5", "↓",
        "3", "W", "A", "4", "Z", "S", "E", "LSHIFT",
        "5", "R", "D", "6", "C", "F", "T", "X",
        "7", "Y", "G", "8", "B", "H", "U", "V",
        "9", "I", "J", "0", "M", "K", "O", "N",
        "+", "P", "L", "-", ".", ":", "@", ",",
        "\\", "*", ";", "CLR_HOME", "RSHIFT", "=", "^", "/",
        "1", "_", "CTRL", "2", "SPC", "CBM", "Q", "RUN_STOP"
    )

    /** The keys the KERNAL reads as SHIFT, C= and CTRL, not as keys that type. */
    val MODIFIERS: Set<String> = setOf("LSHIFT", "RSHIFT", "CBM", "CTRL")

    init {
        check(KEYS.size == SIZE && KEYS.toSet().size == SIZE) { "the matrix has $SIZE keys, each once" }
    }
}
