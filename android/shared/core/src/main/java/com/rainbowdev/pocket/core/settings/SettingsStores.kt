package com.rainbowdev.pocket.core.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * One settings file as a migration step sees it. Every change is written
 * straight away, so a step killed halfway leaves only finished changes behind
 * (and steps are written to be safe to run again).
 */
interface SettingsFile {
    fun contains(key: String): Boolean
    fun getInt(key: String, default: Int): Int
    fun getFloat(key: String, default: Float): Float
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getString(key: String): String?
    fun putInt(key: String, value: Int)
    fun putFloat(key: String, value: Float)
    fun putBoolean(key: String, value: Boolean)
    fun putString(key: String, value: String)
    fun remove(key: String)
}

/** The app's settings files, by name ("input_system", "emulator_settings", …). */
fun interface SettingsStores {
    fun file(name: String): SettingsFile
}

/** [SettingsStores] backed by Android's SharedPreferences. */
class AndroidSettingsStores(private val context: Context) : SettingsStores {
    override fun file(name: String): SettingsFile =
        SharedPreferencesFile(context.getSharedPreferences(name, Context.MODE_PRIVATE))
}

private class SharedPreferencesFile(private val prefs: SharedPreferences) : SettingsFile {
    override fun contains(key: String) = prefs.contains(key)
    override fun getInt(key: String, default: Int) = prefs.getInt(key, default)
    override fun getFloat(key: String, default: Float) = prefs.getFloat(key, default)
    override fun getBoolean(key: String, default: Boolean) = prefs.getBoolean(key, default)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putInt(key: String, value: Int) = write { putInt(key, value) }
    override fun putFloat(key: String, value: Float) = write { putFloat(key, value) }
    override fun putBoolean(key: String, value: Boolean) = write { putBoolean(key, value) }
    override fun putString(key: String, value: String) = write { putString(key, value) }
    override fun remove(key: String) = write { remove(key) }

    private fun write(change: SharedPreferences.Editor.() -> Unit) {
        check(prefs.edit().apply(change).commit()) { "Couldn't save settings" }
    }
}
