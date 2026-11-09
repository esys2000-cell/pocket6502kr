package com.rainbowdev.pocket.design.components

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Row keys for a list on screen that never repeat. Compose stops the app if
 * two rows of one list share a key, and our keys are ids read from storage
 * (save states, cards, profiles), which a damaged or hand-edited file could
 * repeat. The first row with an id keeps it; later ones get "#2", "#3"… on
 * screen only. Stored ids are never changed.
 */
object UniqueKeys {
    class Keys(val keys: List<String>, val repeated: Set<String>)

    /** One key per item, in order: "[prefix][id]", with "#n" added to repeats. */
    fun <T> of(items: List<T>, prefix: String = "", id: (T) -> String): Keys {
        val seen = HashMap<String, Int>()
        val repeated = LinkedHashSet<String>()
        val keys = items.map { item ->
            val base = prefix + id(item)
            val count = (seen[base] ?: 0) + 1
            seen[base] = count
            if (count == 1) base else {
                repeated += base
                // "#n" could itself be someone's id: step on until it's free.
                var n = count
                var key = "$base#$n"
                while (key in seen) key = "$base#${++n}"
                seen[key] = 1
                key
            }
        }
        return Keys(keys, repeated)
    }
}

/**
 * [UniqueKeys.of] for a list being drawn, worked out again only when [items]
 * changes. A repeated id is logged under [what] (e.g. "save state"), so the
 * bad data can be found, instead of crashing.
 */
@Composable
fun <T> rememberUniqueKeys(items: List<T>, what: String, prefix: String = "", id: (T) -> String): List<String> =
    remember(items) {
        UniqueKeys.of(items, prefix, id).also { result ->
            if (result.repeated.isNotEmpty()) {
                Log.w("Pocket6502", "Repeated $what id(s) in a list, shown anyway: ${result.repeated}")
            }
        }.keys
    }
