package com.pocket6502.disk

import org.json.JSONObject

/** A [GameBookmark] as one entry of the stored save list ([GameBookmarkManager]), and back. */
object BookmarkCodec {
    fun encode(b: GameBookmark) = JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("diskUri", b.diskUri)
        put("diskName", b.diskName)
        put("disk2Uri", b.disk2Uri ?: JSONObject.NULL)
        put("disk2Name", b.disk2Name ?: JSONObject.NULL)
        put("hdUri", b.hdUri ?: JSONObject.NULL)
        put("hdName", b.hdName ?: JSONObject.NULL)
        put("diskHash", b.diskHash ?: JSONObject.NULL)
        put("disk2Hash", b.disk2Hash ?: JSONObject.NULL)
        put("hdHash", b.hdHash ?: JSONObject.NULL)
        put("diskPath", b.diskPath ?: JSONObject.NULL)
        put("disk2Path", b.disk2Path ?: JSONObject.NULL)
        put("hdPath", b.hdPath ?: JSONObject.NULL)
        if (b.diskWriteProtected) put("diskWriteProtected", true)
        if (b.disk2WriteProtected) put("disk2WriteProtected", true)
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
        b.gameDisks?.let { put("gameDisks", org.json.JSONArray(it)) }
        b.iigsRom?.let { put("iigsRom", it) }
    }

    fun decode(json: JSONObject) = GameBookmark(
        id = json.getString("id"),
        name = json.optString("name", ""),
        diskUri = json.getString("diskUri"),
        diskName = json.getString("diskName"),
        disk2Uri = if (json.has("disk2Uri") && !json.isNull("disk2Uri")) json.getString("disk2Uri") else null,
        disk2Name = if (json.has("disk2Name") && !json.isNull("disk2Name")) json.getString("disk2Name") else null,
        hdUri = if (json.has("hdUri") && !json.isNull("hdUri")) json.getString("hdUri") else null,
        hdName = json.optStringOrNull("hdName"),
        diskHash = json.optStringOrNull("diskHash"),
        disk2Hash = json.optStringOrNull("disk2Hash"),
        hdHash = json.optStringOrNull("hdHash"),
        diskPath = json.optStringOrNull("diskPath"),
        disk2Path = json.optStringOrNull("disk2Path"),
        hdPath = json.optStringOrNull("hdPath"),
        diskWriteProtected = json.optBoolean("diskWriteProtected", false),
        disk2WriteProtected = json.optBoolean("disk2WriteProtected", false),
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

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null
}
