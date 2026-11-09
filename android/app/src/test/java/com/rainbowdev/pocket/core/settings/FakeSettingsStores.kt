package com.rainbowdev.pocket.core.settings

/** Settings files held in maps, so migration steps can be tested without Android. */
class FakeSettingsStores : SettingsStores {
    val files = mutableMapOf<String, FakeSettingsFile>()

    override fun file(name: String): FakeSettingsFile = files.getOrPut(name) { FakeSettingsFile() }
}

class FakeSettingsFile : SettingsFile {
    val values = mutableMapOf<String, Any>()

    override fun contains(key: String) = key in values
    override fun getInt(key: String, default: Int) = values[key] as? Int ?: default
    override fun getFloat(key: String, default: Float) = values[key] as? Float ?: default
    override fun getBoolean(key: String, default: Boolean) = values[key] as? Boolean ?: default
    override fun getString(key: String) = values[key] as? String
    override fun putInt(key: String, value: Int) { values[key] = value }
    override fun putFloat(key: String, value: Float) { values[key] = value }
    override fun putBoolean(key: String, value: Boolean) { values[key] = value }
    override fun putString(key: String, value: String) { values[key] = value }
    override fun remove(key: String) { values.remove(key) }
}
