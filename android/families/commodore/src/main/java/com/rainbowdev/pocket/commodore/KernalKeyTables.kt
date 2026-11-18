package com.rainbowdev.pocket.commodore

/**
 * What each of the C64's keys types, as its KERNAL decodes the keyboard:
 * the four tables the screen editor reads a key's PETSCII code from, by
 * the modifier held. In matrix order ([C64KeyMatrix]), $FF where a key
 * types nothing with that modifier.
 */
internal class KernalKeyTables private constructor(private val tables: Map<KeyLevel, List<Int>>) {

    /**
     * What [key] (an action of [C64KeyMatrix.KEYS]) types at [level]; null
     * when nothing. The modifiers type nothing: the tables hold the screen
     * editor's flags for them.
     */
    fun typed(key: String, level: KeyLevel): Int? {
        val position = C64KeyMatrix.KEYS.indexOf(key)
        require(position >= 0) { "$key isn't one of the C64's keys" }
        if (key in C64KeyMatrix.MODIFIERS) return null
        return tables.getValue(level)[position].takeIf { it != NOTHING }
    }

    /**
     * How the keyboard types [code]: the first key that does, unshifted
     * first, then with SHIFT, C= and CTRL; null when no key does.
     */
    fun keyFor(code: Int): Pair<String, KeyLevel>? =
        KeyLevel.entries.firstNotNullOfOrNull { level -> C64KeyMatrix.KEYS.firstOrNull { typed(it, level) == code }?.let { it to level } }

    companion object {
        /** Where the KERNAL is in the C64's memory, and its size. */
        private const val KERNAL_START = 0xE000
        private const val KERNAL_SIZE = 0x2000
        /** The screen editor's pointers to its four tables, in [KeyLevel] order (901227-03's `$EB79`). */
        private const val TABLE_POINTERS = 0xEB79
        private const val NOTHING = 0xFF

        /** The tables in [kernal], a C64 KERNAL ROM's 8 KB. Throws if it isn't one whose pointers lead inside it. */
        fun read(kernal: ByteArray): KernalKeyTables {
            require(kernal.size == KERNAL_SIZE) { "a KERNAL is $KERNAL_SIZE bytes, not ${kernal.size}" }
            fun byte(address: Int) = kernal[address - KERNAL_START].toInt() and 0xFF
            val tables = KeyLevel.entries.associateWith { level ->
                val pointer = TABLE_POINTERS + 2 * level.ordinal
                val table = byte(pointer) or (byte(pointer + 1) shl 8)
                require(table >= KERNAL_START && table + C64KeyMatrix.SIZE <= KERNAL_START + KERNAL_SIZE) {
                    "the KERNAL's $level table pointer, ${table.toString(16)}, isn't inside it"
                }
                List(C64KeyMatrix.SIZE) { byte(table + it) }
            }
            return KernalKeyTables(tables)
        }
    }
}

/** The modifier a key is decoded with, in the KERNAL's table order. */
internal enum class KeyLevel(
    /** The key paste holds for it ([C64KeyMatrix.MODIFIERS]); null for none. */
    val held: String?,
    /** The C64's keys that give it: both SHIFTs, and SHIFT LOCK (left SHIFT, latched), for SHIFT. */
    val modifiers: Set<String>
) {
    NONE(null, emptySet()),
    SHIFT("LSHIFT", setOf("LSHIFT", "RSHIFT", "SHIFT_LOCK")),
    CBM("CBM", setOf("CBM")),
    CTRL("CTRL", setOf("CTRL"))
}
