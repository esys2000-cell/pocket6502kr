package com.pocket6502.core

import com.pocket6502.disk.BookmarkCodec
import com.pocket6502.disk.BookmarkCodec.Companion.optStringOrNull
import com.pocket6502.disk.SavedMedium
import org.json.JSONObject

/**
 * Pocket6502's saves ([BookmarkCodec]). Saves up to 0.9.0 kept D1, D2 and
 * the hard disk in fixed fields (`disk*`, `disk2*`, `hd*`); they read as
 * [AppleSlots]' media, and are written as `media` the next time they're saved.
 */
object AppleSaves {
    val codec = BookmarkCodec { json ->
        listOfNotNull(
            json.legacyMedium(AppleSlots.D1.id, "disk"),
            json.legacyMedium(AppleSlots.D2.id, "disk2"),
            json.legacyMedium(AppleSlots.HD.id, "hd")
        )
    }

    /** [slot]'s fields under [prefix] ("disk2Uri", "disk2Name" …); null when it held nothing. */
    private fun JSONObject.legacyMedium(slot: SlotId, prefix: String): SavedMedium? {
        val name = optStringOrNull("${prefix}Name")?.ifEmpty { null }
        val uri = optStringOrNull("${prefix}Uri")?.ifEmpty { null }
        val hash = optStringOrNull("${prefix}Hash")
        if (name == null && uri == null && hash == null) return null
        return SavedMedium(
            slot = slot,
            name = name,
            uri = uri,
            hash = hash,
            path = optStringOrNull("${prefix}Path"),
            writeProtected = optBoolean("${prefix}WriteProtected", false)
        )
    }
}
