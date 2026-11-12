package com.rainbowdev.pocket.saves

/** The picture's shader: what loads put back. */
class MemoryShader : SavedShader {
    override var id = "off"
    val restored = mutableListOf<String?>()
    override fun restore(id: String?) { restored += id }
}
