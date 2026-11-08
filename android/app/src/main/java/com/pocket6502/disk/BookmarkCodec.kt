package com.pocket6502.disk

import com.pocket6502.core.SlotId
import org.json.JSONArray
import org.json.JSONObject

/**
 * A save's media as an older version stored it, before [GameBookmark.media]
 * (the family's own fixed fields, e.g. Apple's `disk*`, `disk2*`, `hd*`).
 */
fun interface LegacyMedia {
    fun read(json: JSONObject): List<SavedMedium>
}

/**
 * A [GameBookmark] as one entry of the stored save list ([GameBookmarkManager]),
 * and back. Saves are written with `media`; one without it is an older save,
 * read by [legacyMedia].
 */
class BookmarkCodec(private val legacyMedia: LegacyMedia) {
    fun encode(b: GameBookmark) = JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("media", JSONArray().apply { b.media.forEach { put(encode(it)) } })
        put("profileId", b.profileId ?: JSONObject.NULL)
        put("inputMode", b.inputMode ?: JSONObject.NULL)
        put("fullReturnMode", b.fullReturnMode ?: JSONObject.NULL)
        b.wordLists?.let { put("wordLists", it) }
        put("appleModelId", b.appleModelId ?: JSONObject.NULL)
        put("videoModeIndex", b.videoModeIndex ?: JSONObject.NULL)
        put("videoShaderId", b.videoShaderId ?: JSONObject.NULL)
        put("speedPercent", b.speedPercent ?: JSONObject.NULL)
        put("speakerVolume", b.speakerVolume ?: JSONObject.NULL)
        put("mockingboardVolume", b.mockingboardVolume ?: JSONObject.NULL)
        put("audioMuted", b.audioMuted ?: JSONObject.NULL)
        put("viewportScale", b.viewportScale?.toDouble() ?: JSONObject.NULL)
        put("saveStatePath", b.saveStatePath ?: JSONObject.NULL)
        put("createdAt", b.createdAt ?: JSONObject.NULL)
        put("lastPlayed", b.lastPlayed)
        if (b.hidden) put("hidden", true)
        b.gameTitle?.let { put("gameTitle", it) }
        b.bootDisk?.let { put("bootDisk", it) }
        b.bootPath?.let { put("bootPath", it) }
        b.gameDisks?.let { put("gameDisks", JSONArray(it)) }
        b.iigsRom?.let { put("iigsRom", it) }
    }

    fun decode(json: JSONObject) = GameBookmark(
        id = json.getString("id"),
        name = json.optString("name", ""),
        media = json.optJSONArray("media")?.let { a -> List(a.length()) { decodeMedium(a.getJSONObject(it)) } }
            ?: legacyMedia.read(json),
        profileId = if (json.has("profileId") && !json.isNull("profileId")) json.getString("profileId") else null,
        inputMode = if (json.has("inputMode") && !json.isNull("inputMode")) json.getString("inputMode") else null,
        fullReturnMode = json.optStringOrNull("fullReturnMode"),
        wordLists = json.optStringOrNull("wordLists"),
        appleModelId = if (json.has("appleModelId") && !json.isNull("appleModelId")) json.getInt("appleModelId") else null,
        videoModeIndex = if (json.has("videoModeIndex") && !json.isNull("videoModeIndex")) json.getInt("videoModeIndex") else null,
        videoShaderId = json.optStringOrNull("videoShaderId"),
        speedPercent = if (json.has("speedPercent") && !json.isNull("speedPercent")) json.getInt("speedPercent") else null,
        speakerVolume = if (json.has("speakerVolume") && !json.isNull("speakerVolume")) json.getInt("speakerVolume") else null,
        mockingboardVolume = if (json.has("mockingboardVolume") && !json.isNull("mockingboardVolume")) json.getInt("mockingboardVolume") else null,
        audioMuted = if (json.has("audioMuted") && !json.isNull("audioMuted")) json.getBoolean("audioMuted") else null,
        viewportScale = if (json.has("viewportScale") && !json.isNull("viewportScale")) json.getDouble("viewportScale").toFloat() else null,
        saveStatePath = if (json.has("saveStatePath") && !json.isNull("saveStatePath")) json.getString("saveStatePath") else null,
        createdAt = if (json.has("createdAt") && !json.isNull("createdAt")) json.getLong("createdAt") else null,
        lastPlayed = json.optLong("lastPlayed", 0L),
        hidden = json.optBoolean("hidden", false),
        gameTitle = json.optStringOrNull("gameTitle"),
        bootDisk = json.optStringOrNull("bootDisk"),
        bootPath = json.optStringOrNull("bootPath"),
        gameDisks = json.optJSONArray("gameDisks")?.let { a -> List(a.length()) { a.getString(it) } },
        iigsRom = json.optStringOrNull("iigsRom")
    )

    private fun encode(m: SavedMedium) = JSONObject().apply {
        put("slot", m.slot.number)
        put("name", m.name ?: JSONObject.NULL)
        put("uri", m.uri ?: JSONObject.NULL)
        put("hash", m.hash ?: JSONObject.NULL)
        put("path", m.path ?: JSONObject.NULL)
        if (m.writeProtected) put("writeProtected", true)
    }

    private fun decodeMedium(json: JSONObject) = SavedMedium(
        slot = SlotId(json.getInt("slot")),
        name = json.optStringOrNull("name"),
        uri = json.optStringOrNull("uri"),
        hash = json.optStringOrNull("hash"),
        path = json.optStringOrNull("path"),
        writeProtected = json.optBoolean("writeProtected", false)
    )

    companion object {
        /** [key]'s string; null when it's missing or JSON null. For [LegacyMedia] readers too. */
        fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) getString(key) else null
    }
}
