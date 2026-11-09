package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.core.storage.VersionedFormat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * A [GameBookmark] as one entry of the stored save list ([GameBookmarkManager]),
 * and back ([VersionedFormat]). The codec has the shared format's upgrade
 * steps; [familyUpgrades] are the family's, which know its old fields.
 */
class BookmarkCodec(familyUpgrades: List<FormatUpgrade>) {
    private val format = VersionedFormat(
        GameBookmark.serializer(), CURRENT_VERSION, SHARED_UPGRADES + familyUpgrades,
        newer = VersionedFormat.Newer.Refused("This save was made by a newer version"),
        label = "save format", versionKey = "formatVersion", unversioned = UNVERSIONED
    )

    fun encode(b: GameBookmark): JsonObject = format.encode(b)

    /**
     * The save [stored] holds; null when it can't be read: written by a
     * newer version, from a version nothing upgrades, or not a save.
     */
    fun decode(stored: JsonObject): GameBookmark? = runCatching { format.decode(stored) }.getOrNull()

    companion object {
        /**
         * 1: drives as `media` (A7). 2: the model, sound card volume and
         * ROM choice under shared names (R1). 3: `media` by slot (R5).
         */
        const val CURRENT_VERSION = 3

        /** Saves from before versions were written: 0.9.0's, and early 1's (see the family's upgrades). */
        const val UNVERSIONED = 0

        /**
         * 2 → 3. `media`, a list of media each naming its slot, becomes an
         * object by slot number. Of two for one slot the first stays, as
         * loading took it.
         */
        private val MediaBySlot = FormatUpgrade(from = 2) { save ->
            val list = save["media"] as? JsonArray ?: return@FormatUpgrade save
            val bySlot = list.filterIsInstance<JsonObject>()
                .mapNotNull { medium ->
                    (medium["slot"] as? JsonPrimitive)?.intOrNull?.let { slot -> slot.toString() to JsonObject(medium - "slot") }
                }
                .distinctBy { (slot, _) -> slot }
                .toMap()
            JsonObject(save + ("media" to JsonObject(bySlot)))
        }

        private val SHARED_UPGRADES = listOf(MediaBySlot)
    }
}
