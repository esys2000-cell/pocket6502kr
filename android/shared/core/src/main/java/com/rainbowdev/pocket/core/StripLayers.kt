package com.rainbowdev.pocket.core

/**
 * The keys of the strips beside the picture in WORDS and SPLIT: one key per cell,
 * [COLUMNS] across, [ROWS] down, on [StripLayer]s. A key is a
 * [com.rainbowdev.pocket.core.KeyActionRegistry] action ("A", "1", "CAPS", "ESC"…); [NONE] is an
 * empty cell. What a key does is the mode's: WORDS types characters into its line,
 * SPLIT presses them on the Apple's keyboard.
 */
const val COLUMNS = 3
const val ROWS = 5
const val NONE = "NONE"

/** What the strips show. The layer key goes on to [next] and is labelled with it. */
enum class StripLayer(val label: String) {
    LETTERS("ABC"), DIGITS("123"), KEYS("KEYS");

    val next: StripLayer get() = entries[(ordinal + 1) % entries.size]
}

/**
 * The letters, A–M on the left and N–Z on the right: 13 cells of each strip's 15. Each
 * mode fills the last 2 (WORDS: punctuation; SPLIT: CTRL, ESC, ⇧, CAPS).
 */
const val LEFT_LETTERS = "ABCDEFGHIJKLM"
const val RIGHT_LETTERS = "NOPQRSTUVWXYZ"

/** How many keys a mode puts beside the letters on the LETTERS layer: the cells both strips have spare ([LetterLayout.strip]). */
const val LETTER_EXTRAS = 2 * COLUMNS * ROWS - 26

/** A strip's cells, and the mark for a spare one in a [LetterLayout]. */
private const val CELLS = COLUMNS * ROWS
private const val SPARE = '.'

/**
 * Where the 26 letters lie on the strips' LETTERS layer, each strip's 15 cells in
 * reading order: a letter, or `.` for a cell the mode fills ([strip]). Holding the
 * layer key goes on to the [next]; [label] names it on that key for a moment.
 *
 * - [ALPHABET]: A–M on the left, N–Z on the right, easy to scan.
 * - [TUNED]: for QWERTY typists, tools/pocket6502_joint_optimizer.py's qwerty profile.
 *   Each letter stays on its QWERTY hand (QWERT ASDFG ZXCVB left) with its QWERTY
 *   neighbours near it, so a QWERTY typist knows where to look, and the commonest
 *   letters sit nearest the strip's middle.
 */
enum class LetterLayout(val label: String, private val leftCells: String, private val rightCells: String) {
    ALPHABET("A–Z", "$LEFT_LETTERS..", "$RIGHT_LETTERS.."),
    TUNED("TUNED", "VFBCRGDETXSAZWQ", "PUYONHLIMKJ....");

    init {
        require(leftCells.length == CELLS && rightCells.length == CELLS) { "$name: $CELLS cells a strip" }
        require((leftCells + rightCells).filter { it != SPARE }.toSortedSet().joinToString("") == ('A'..'Z').joinToString("")) {
            "$name: each letter once"
        }
        require((leftCells + rightCells).count { it == SPARE } == LETTER_EXTRAS) { "$name: $LETTER_EXTRAS spare cells" }
    }

    val next: LetterLayout get() = entries[(ordinal + 1) % entries.size]

    /**
     * One strip's keys: its letters, and [extras] (one key each, [LETTER_EXTRAS] of them) in the
     * spare cells of both strips in reading order, the left strip's first. With A–Z the
     * left strip gets the first two and the right the last two.
     */
    fun strip(left: Boolean, extras: List<String>): List<String> {
        require(extras.size == LETTER_EXTRAS) { "$LETTER_EXTRAS keys for the spare cells, not ${extras.size}" }
        val spares = extras.iterator()
        val both = (leftCells + rightCells).map { if (it == SPARE) spares.next() else it.toString() }
        return if (left) both.take(CELLS) else both.drop(CELLS)
    }
}

/**
 * Digits and symbols, for BASIC, DOS and the Monitor. Left: a number pad as on a phone
 * (1–9, then . 0 ,) and BASIC's string and statement marks ($ " :). Right: sums as on
 * a calculator (+ - * / ^ =), then ( ) ; < > # ? ' !. The rarer symbols are on KEYS.
 */
const val LEFT_DIGITS = "123456789.0,$\":"
const val RIGHT_DIGITS = "+-*/^=();<>#?'!"

/** The 12 characters left over, for the KEYS layer. */
const val RARE_CHARACTERS = "&@%_`~[]\\{}|"

/** A keyboard's four cursor keys, as actions. */
data class CursorKeys(val up: String, val left: String, val down: String, val right: String) {
    val all: List<String> get() = listOf(up, left, down, right)

    companion object {
        /** The shared ones, ↑ ← ↓ →: a keyboard's own cursor keys. */
        val ARROWS = CursorKeys(up = "↑", left = "←", down = "↓", right = "→")
    }
}

/**
 * The bottom two rows of a KEYS strip with [cursor] keys: an upside-down T, as on the
 * IIe's keyboard and near the thumb, with [besideUp] in the cells either side of up.
 * A keyboard with fewer leaves its missing ones empty in the same cells (the II's ← →).
 */
fun arrowKeys(besideUp: Pair<String, String> = NONE to NONE, cursor: CursorKeys = CursorKeys.ARROWS): List<String> =
    listOf(besideUp.first, cursor.up, besideUp.second, cursor.left, cursor.down, cursor.right)

/**
 * The three rows above [arrowKeys] on a right KEYS strip: the [RARE_CHARACTERS] a
 * keyboard [has], in their order, as many as fit; empty cells after them.
 */
fun rareCharactersAboveArrows(has: (String) -> Boolean): List<String> {
    val cells = 3 * COLUMNS
    val kept = characters(RARE_CHARACTERS).filter(has).take(cells)
    return kept + List(cells - kept.size) { NONE }
}

/** [keys] (one character each) as actions. */
fun characters(keys: String): List<String> = keys.map(Char::toString)

/** A character for the line or the screen, not a key such as CAPS or ESC. */
fun String.isCharacter() = length == 1 && this[0] in ' '..'~'
