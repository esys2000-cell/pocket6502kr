package com.rainbowdev.pocket.core.storage

import kotlinx.serialization.json.Json

/** How the app's stored JSON is read and written: saves, the library, input profiles. */
object StoredJson {
    val format = Json {
        // A tolerant reader: a stray field, or a JSON null where a default stands, never hides a file.
        ignoreUnknownKeys = true
        coerceInputValues = true
        // A file holds every value it has, not only those unlike today's defaults
        // (a save's lastPlayed default is the clock); an unset one is left out.
        encodeDefaults = true
        explicitNulls = false
    }

    /** [format], indented: for files people may open (an exported input profile). */
    val readable = Json(format) { prettyPrint = true }
}
