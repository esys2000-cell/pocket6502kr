package com.rainbowdev.pocket.core

/** A key: [action] (a [KeyActionRegistry] action) is what it does; [text] and [label] what it shows. */
data class KeyDef(
    val id: String,
    val text: String,
    val label: String = "",
    val action: String
)
