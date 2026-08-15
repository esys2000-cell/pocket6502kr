package com.pocket6502

import android.app.Application

class Pocket6502Application : Application() {

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var diskSlotManager: DiskSlotManager
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesManager = PreferencesManager(this)
        diskSlotManager = DiskSlotManager(this)
    }
}
