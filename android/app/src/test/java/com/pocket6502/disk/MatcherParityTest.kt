package com.pocket6502.disk

import com.pocket6502.disk.library.DiskNames
import org.json.JSONArray
import org.json.JSONObject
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
    private val fixture = JSONObject(File("src/test/resources/matcher_parity.json").readText())
    private val names = fixture.getJSONArray("names").strings()

    private fun JSONArray.strings(): List<String?> = (0 until length()).map { if (isNull(it)) null else getString(it) }

    /** Up to 10 disagreements, readably, so a failure says what to fix. */
    private fun check(what: String, expected: List<String?>, actual: (String) -> String?) {
        val wrong = names.indices.mapNotNull { i ->
            val name = names[i]!!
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
        check("DiskSetMatcher.title", fixture.getJSONArray("titles").strings()) { DiskSetMatcher.title(it).joinToString(" ") }

    @Test
    fun displayTitlesMatch() =
        check("DiskNames.displayTitle", fixture.getJSONArray("displayTitles").strings(), DiskNames::displayTitle)

    @Test
    fun diskLabelsMatch() =
        check("DiskNames.diskLabel", fixture.getJSONArray("diskLabels").strings()) { DiskNames.diskLabel(it) }

    @Test
    fun workPrefixesMatch() =
        check("DiskSetMatcher.workPrefix", fixture.getJSONArray("workPrefixes").strings(), DiskSetMatcher::workPrefix)

    @Test
    fun sameGameMatches() {
        val pairs = fixture.getJSONArray("sameGamePairs")
        val expected = (0 until pairs.length()).map { pairs.getJSONArray(it).let { p -> p.getInt(0) to p.getInt(1) } }.toSet()
        val titles = names.map { DiskSetMatcher.title(it!!) }
        // The same candidate pairs Python compares: titles that share a first word.
        val actual = mutableSetOf<Pair<Int, Int>>()
        titles.indices.filter { titles[it].isNotEmpty() }.groupBy { titles[it][0] }.values.forEach { members ->
            for (x in members.indices) for (y in 0 until x) {
                val i = members[x]; val j = members[y]
                if (DiskSetMatcher.sameGame(titles[i], titles[j])) actual += j to i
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
