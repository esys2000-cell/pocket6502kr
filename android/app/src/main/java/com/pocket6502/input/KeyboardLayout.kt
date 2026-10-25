package com.pocket6502.input

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

data class KeyDef(
    val id: String,
    val text: String,
    val label: String = "",
    val action: String
)

data class PositionedKeyDef(
    val keyDef: KeyDef,
    val x: Float,
    val y: Float,
    val width: Float = 1f,
    val height: Float = 1f
)

data class ViewportKeyboardLayout(
    val schemaVersion: Int,
    val id: String,
    val name: String,
    val keyboardFamily: AppleKeyboardFamily,
    val widthUnits: Float,
    val heightUnits: Float,
    val keys: List<PositionedKeyDef>
)

object ViewportKeyboardLayoutLoader {
    private const val TAG = "ViewportKeyboardLayout"
    private const val SCHEMA_VERSION = 2
    private const val DEFAULT_ASSET = "key_layouts/apple2e_viewport.json"

    fun load(context: Context, layoutId: String? = null): ViewportKeyboardLayout {
        if (layoutId != null) {
            catalog(context).firstOrNull { it.id == layoutId }?.let { return it }
        }
        val activeLayout = File(context.filesDir, "key-layouts/viewport-active.json")
        if (activeLayout.isFile) {
            runCatching {
                return parse(activeLayout.readText())
            }.onFailure {
                Log.e(TAG, "Invalid viewport keyboard profile; using bundled default", it)
            }
        }

        val json = context.assets.open(DEFAULT_ASSET)
            .bufferedReader()
            .use { it.readText() }
        return parse(json)
    }

    fun catalog(context: Context): List<ViewportKeyboardLayout> {
        val activeLayout = File(context.filesDir, "key-layouts/viewport-active.json")
            .takeIf(File::isFile)
            ?.let { file ->
                runCatching { parse(file.readText()) }
                    .onFailure { Log.e(TAG, "Invalid active viewport keyboard profile", it) }
                    .getOrNull()
            }
        val bundled = context.assets.list("key_layouts")
            .orEmpty()
            .asSequence()
            .filter { it.endsWith(".json", ignoreCase = true) }
            .mapNotNull { fileName ->
                runCatching {
                    context.assets.open("key_layouts/$fileName")
                        .bufferedReader()
                        .use { parse(it.readText()) }
                }.getOrNull()
            }
            .toList()
        return (listOfNotNull(activeLayout) + bundled)
            .distinctBy(ViewportKeyboardLayout::id)
            .sortedBy { it.name.lowercase() }
    }

    internal fun parse(json: String): ViewportKeyboardLayout {
        val root = JSONObject(json)
        val schemaVersion = root.getInt("schemaVersion")
        require(schemaVersion == SCHEMA_VERSION) {
            "Unsupported viewport keyboard schema: $schemaVersion"
        }
        val keyboardFamily = AppleKeyboardFamily.valueOf(
            root.optString("keyboardFamily", AppleKeyboardFamily.APPLE_IIE.name)
                .uppercase()
        )

        val canvas = root.getJSONObject("canvas")
        val widthUnits = canvas.getDouble("width").toFloat()
        val heightUnits = canvas.getDouble("height").toFloat()
        require(widthUnits > 0f && heightUnits > 0f) {
            "Viewport keyboard canvas dimensions must be positive"
        }

        val keysJson = canvas.getJSONArray("keys")
        require(keysJson.length() > 0) { "Viewport keyboard cannot be empty" }
        val keys = List(keysJson.length()) { index ->
            val keyJson = keysJson.getJSONObject(index)
            val action = keyJson.getString("action")
            require(KeyActionRegistry.isSupported(action, keyboardFamily)) {
                "Keyboard action $action is not supported by $keyboardFamily"
            }
            val keyDef = KeyDef(
                id = keyJson.getString("id"),
                text = keyJson.getString("text"),
                label = keyJson.optString("label"),
                action = action
            )
            val x = keyJson.getDouble("x").toFloat()
            val y = keyJson.getDouble("y").toFloat()
            val width = keyJson.optDouble("width", 1.0).toFloat()
            val height = keyJson.optDouble("height", 1.0).toFloat()
            require(keyDef.id.isNotBlank()) { "Keyboard key ID cannot be blank" }
            require(keyDef.text.isNotBlank() || action == "NONE") {
                "Keyboard key text cannot be blank"
            }
            require(x >= 0f && y >= 0f && width > 0f && height > 0f) {
                "Invalid geometry for key ${keyDef.id}"
            }
            require(x + width <= widthUnits && y + height <= heightUnits) {
                "Key ${keyDef.id} exceeds viewport keyboard canvas"
            }
            PositionedKeyDef(keyDef, x, y, width, height)
        }

        val ids = keys.map { it.keyDef.id }
        require(ids.distinct().size == ids.size) {
            "Viewport keyboard key IDs must be unique"
        }

        return ViewportKeyboardLayout(
            schemaVersion = schemaVersion,
            id = root.getString("id"),
            name = root.getString("name"),
            keyboardFamily = keyboardFamily,
            widthUnits = widthUnits,
            heightUnits = heightUnits,
            keys = keys
        )
    }
}
