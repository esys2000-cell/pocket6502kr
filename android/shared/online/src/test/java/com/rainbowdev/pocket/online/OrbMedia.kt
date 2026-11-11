package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.core.OrbSlots

/** The Orb's files, as its online library sees them: what its drives take, and `.orc`, an archive it can't open. */
val ORB_MEDIA = OnlineMedia(
    OrbSlots.ALL.flatMapTo(HashSet()) { it.formats },
    OrbSlots.ALL.maxOf { it.maxBytes },
    cantOpen = mapOf("orc" to "OrbArc")
)
