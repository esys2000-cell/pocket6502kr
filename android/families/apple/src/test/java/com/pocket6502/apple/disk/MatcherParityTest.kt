package com.pocket6502.apple.disk

import com.pocket6502.apple.core.AsimovNaming
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The Kotlin name rules agree with the Python ones the catalog is built with,
 * on every disk name in the catalog. The expected answers come from
 * tools/asimov/parity_fixture.py (src/test/resources/matcher_parity.json);
 * rerun it after changing matcher.py or names.py.
 */
class MatcherParityTest {
    private val titleRules = AsimovNaming.NAMING.titles
    private val nameRules = AsimovNaming.NAMING.names

    /** The fixture: every catalog disk name, and Python's answer for each (null: none). */
    @Serializable
    private class Fixture(
        /** How it was made (parity_fixture.py). */
        val about: String,
        val names: List<String>,
        val titles: List<String?>,
        val displayTitles: List<String?>,
        val diskLabels: List<String?>,
        val workPrefixes: List<String?>,
        /** Indexes into [names] of the disks Python counts as the same game. */
        val sameGamePairs: List<List<Int>>
    )

    private val fixture = Json.decodeFromString<Fixture>(File("src/test/resources/matcher_parity.json").readText())
    private val names = fixture.names

    /** Up to 10 disagreements, readably, so a failure says what to fix. */
    private fun check(what: String, expected: List<String?>, actual: (String) -> String?) {
        val wrong = names.indices.mapNotNull { i ->
            val name = names[i]
            val got = actual(name)
            if (got == expected[i]) null else "  $name\n    python: ${expected[i]}\n    kotlin: $got"
        }
        assertTrue(
            "$what: ${wrong.size} of ${names.size} names differ from Python\n" + wrong.take(10).joinToString("\n"),
            wrong.isEmpty()
        )
    }

    @Test
    fun titlesMatch() =
        check("title", fixture.titles) { titleRules.title(it).joinToString(" ") }

    @Test
    fun displayTitlesMatch() =
        check("displayTitle", fixture.displayTitles, nameRules::displayTitle)

    @Test
    fun diskLabelsMatch() =
        check("diskLabel", fixture.diskLabels) { nameRules.diskLabel(it) }

    @Test
    fun workPrefixesMatch() =
        check("companionPrefix", fixture.workPrefixes, titleRules::companionPrefix)

    @Test
    fun sameGameMatches() {
        val expected = fixture.sameGamePairs.map { (i, j) -> i to j }.toSet()
        val titles = names.map(titleRules::title)
        // The same candidate pairs Python compares: titles that share a first word.
        val actual = mutableSetOf<Pair<Int, Int>>()
        titles.indices.filter { titles[it].isNotEmpty() }.groupBy { titles[it][0] }.values.forEach { members ->
            for (x in members.indices) for (y in 0 until x) {
                val i = members[x]; val j = members[y]
                if (titleRules.sameGame(titles[i], titles[j])) actual += j to i
            }
        }
        fun show(p: Pair<Int, Int>) = "  ${names[p.first]}  +  ${names[p.second]}"
        val missing = expected - actual
        val extra = actual - expected
        assertTrue(
            "sameGame differs from Python: ${missing.size} pairs Kotlin misses, ${extra.size} it adds\n" +
                missing.take(5).joinToString("\n", "missing:\n") { show(it) } + "\n" +
                extra.take(5).joinToString("\n", "extra:\n") { show(it) },
            missing.isEmpty() && extra.isEmpty()
        )
    }
}
