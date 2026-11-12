plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.compose)
}

// How a family of machines registers with an app (MachineFamily) and adds
// its own parts to the shared screens (FamilyScreens), knowing nothing of
// the screens themselves (:shared:ui).
android {
    namespace = "com.rainbowdev.pocket.family"
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:design"))
    api(project(":shared:library"))
    api(project(":shared:media"))
    api(project(":shared:roms"))
    api(project(":shared:words"))
}
