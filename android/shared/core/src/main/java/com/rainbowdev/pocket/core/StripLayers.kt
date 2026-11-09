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

/**
 * Digits and symbols, for BASIC, DOS and the Monitor. Left: a number pad as on a phone
 * (1–9, then . 0 ,) and BASIC's string and statement marks ($ " :). Right: sums as on
 * a calculator (+ - * / ^ =), then ( ) ; < > # ? ' !. The rarer symbols are on KEYS.
 */
const val LEFT_DIGITS = "123456789.0,$\":"
const val RIGHT_DIGITS = "+-*/^=();<>#?'!"

/** The 12 characters left over, for each mode's KEYS layer. */
const val RARE_CHARACTERS = "&@%_`~[]\\{}|"

/** [keys] (one character each) as actions. */
fun characters(keys: String): List<String> = keys.map(Char::toString)

/** A character for the line or the screen, not a key such as CAPS or ESC. */
fun String.isCharacter() = length == 1 && this[0] in ' '..'~'
