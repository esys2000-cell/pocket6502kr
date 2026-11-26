package com.rainbowdev.pocket.online

/**
 * A long list of titles as an archive's top lists it, a shelf a letter (A
 * to Z), then [OTHERS] for titles starting with anything else: a digit, a
 * symbol, a letter outside A to Z. A title's shelf is its first letter or
 * digit's ("'Bruce' Lee" is a B).
 */
object LetterShelves {
    /** Titles starting with anything but a letter. */
    const val OTHERS = "0–9"

    /** The shelf [title] is on. */
    fun of(title: String): String =
        title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.takeIf { it in 'A'..'Z' }?.toString() ?: OTHERS

    /** The shelves [titles] fill, in order: the letters, then [OTHERS]. */
    fun filledBy(titles: Iterable<String>): List<String> =
        titles.map(::of).distinct().sortedWith(compareBy({ it == OTHERS }, { it }))
}
