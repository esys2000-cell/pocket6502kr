package com.rainbowdev.pocket.design

import androidx.compose.runtime.staticCompositionLocalOf
import com.rainbowdev.pocket.core.FamilyTerms

/** How the shared texts name the family's machine, given to every screen by the activity. */
val LocalFamilyTerms = staticCompositionLocalOf<FamilyTerms> { error("no FamilyTerms provided") }
