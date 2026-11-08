package com.pocket6502.disk

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * One step of a stored save's upgrade: from format version [from] to the
 * next, on its JSON. The codec has the shared format's steps; a family
 * supplies those that know its old fields.
 */
class SaveUpgrade(val from: Int, val upgrade: (JsonObject) -> JsonObject)

/**
 * A [GameBookmark] as one entry of the stored save list ([GameBookmarkManager]),
 * and back. Saves are written at [CURRENT_VERSION]; an older one is upgraded
 * a step at a time ([SaveUpgrade]) before it's decoded, so decoding only
 * ever sees the current format.
 */
class BookmarkCodec(familyUpgrades: List<SaveUpgrade>) {
    private val upgrades: Map<Int, SaveUpgrade> = (SHARED_UPGRADES + familyUpgrades).associateBy { it.from }

    init {
        require(upgrades.size == SHARED_UPGRADES.size + familyUpgrades.size) { "two upgrades from the same version" }
        require(upgrades.keys.all { it in 0 until CURRENT_VERSION }) { "an upgrade from a version that isn't older" }
    }

    fun encode(b: GameBookmark): JsonObject =
        JsonObject(json.encodeToJsonElement(b).jsonObject + (VERSION_KEY to JsonPrimitive(CURRENT_VERSION)))

    /**
     * The save [stored] holds; null when it can't be read: written by a
     * newer version, from a version nothing upgrades, or not a save.
     */
    fun decode(stored: JsonObject): GameBookmark? {
        val version = stored[VERSION_KEY]?.jsonPrimitive?.intOrNull ?: UNVERSIONED
        if (version > CURRENT_VERSION) return null
        val current = (version until CURRENT_VERSION).fold(stored) { save, from ->
            upgrades[from]?.upgrade?.invoke(save) ?: return null
        }
        return runCatching { json.decodeFromJsonElement<GameBookmark>(JsonObject(current - VERSION_KEY)) }.getOrNull()
    }

    companion object {
        /**
         * 1: drives as `media` (A7). 2: the model, sound card volume and
         * ROM choice under shared names (R1). 3: `media` by slot (R5).
         */
        const val CURRENT_VERSION = 3

        /** Saves from before versions were written: 0.9.0's, and early 1's (see the family's upgrades). */
        const val UNVERSIONED = 0

        private const val VERSION_KEY = "formatVersion"

        /**
         * 2 → 3. `media`, a list of media each naming its slot, becomes an
         * object by slot number. Of two for one slot the first stays, as
         * loading took it.
         */
        private val MediaBySlot = SaveUpgrade(from = 2) { save ->
            val list = save["media"] as? JsonArray ?: return@SaveUpgrade save
            val bySlot = list.filterIsInstance<JsonObject>()
                .mapNotNull { medium ->
                    (medium["slot"] as? JsonPrimitive)?.intOrNull?.let { slot -> slot.toString() to JsonObject(medium - "slot") }
                }
                .distinctBy { (slot, _) -> slot }
                .toMap()
            JsonObject(save + ("media" to JsonObject(bySlot)))
        }

        private val SHARED_UPGRADES = listOf(MediaBySlot)

        private val json = Json {
            // A tolerant reader: a stray field, or a JSON null where a default stands, never hides a save.
            ignoreUnknownKeys = true
            coerceInputValues = true
            // A save holds every value it has, not only those unlike today's defaults
            // (lastPlayed's is the clock); an unset one is left out.
            encodeDefaults = true
            explicitNulls = false
        }
    }
}
