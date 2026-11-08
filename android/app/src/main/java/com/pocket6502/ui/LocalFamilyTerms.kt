package com.pocket6502.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.pocket6502.core.FamilyTerms

/** How the shared texts name the family's machine, given to every screen by the activity. */
val LocalFamilyTerms = staticCompositionLocalOf<FamilyTerms> { error("no FamilyTerms provided") }
